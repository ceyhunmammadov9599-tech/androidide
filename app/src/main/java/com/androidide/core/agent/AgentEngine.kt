package com.androidide.core.agent

import android.content.Context
import com.androidide.core.terminal.ShellResult
import com.androidide.core.terminal.TermuxBridge
import com.androidide.data.ai.ChatMessage
import com.androidide.data.ai.GeminiModel
import com.androidide.data.ai.GeminiRepository
import com.androidide.data.ai.GeminiResult
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class AgentStep(
    val type    : StepType,
    val label   : String,
    val detail  : String  = "",
    val success : Boolean = true
)

enum class StepType { THINKING, FILE_OP, COMMAND, ERROR, DONE }

data class AgentRunResult(
    val reply        : String,
    val steps        : List<AgentStep>,
    val filesCreated : List<String>
)

/** Injected by Hilt — optional. Provides live terminal streaming. */
interface AgentTerminalBridge {
    suspend fun runCommand(
        command    : String,
        workDir    : File,
        timeoutSec : Long = 300L,
        onLine     : ((String) -> Unit)? = null
    ): ShellResult
}

@Singleton
class AgentEngine @Inject constructor(
    private val gemini: GeminiRepository
) {
    companion object {
        val GRADLEW_CONTENT = """
#!/usr/bin/env sh
##############################################################################
# Gradle startup script for UN*X
##############################################################################
APP_HOME="${'$'}( cd "${'$'}( dirname "${'$'}0" )" && pwd )"
APP_BASE_NAME="${'$'}(basename "${'$'}0")"
DEFAULT_JVM_OPTS='"-Xmx512m" "-Xms256m"'
MAX_FD="maximum"

warn () { echo "${'$'}*"; }
die  () { echo; echo "${'$'}*"; echo; exit 1; }

cygwin=false; msys=false; darwin=false; nonstop=false
case "${'$'}( uname )" in
  CYGWIN* ) cygwin=true ;;
  Darwin* ) darwin=true ;;
  MSYS* | MINGW* ) msys=true ;;
  NONSTOP* ) nonstop=true ;;
esac

CLASSPATH="${'$'}APP_HOME/gradle/wrapper/gradle-wrapper.jar"

if [ -n "${'$'}JAVA_HOME" ] ; then
    JAVACMD="${'$'}JAVA_HOME/bin/java"
    [ ! -x "${'$'}JAVACMD" ] && die "ERROR: JAVA_HOME is invalid: ${'$'}JAVA_HOME"
else
    JAVACMD="java"
    which java >/dev/null 2>&1 || die "ERROR: JAVA_HOME not set and java not found."
fi

exec "${'$'}JAVACMD" ${'$'}DEFAULT_JVM_OPTS ${'$'}JAVA_OPTS ${'$'}GRADLE_OPTS \
  "-Dorg.gradle.appname=${'$'}APP_BASE_NAME" \
  -classpath "${'$'}CLASSPATH" \
  org.gradle.wrapper.GradleWrapperMain "${'$'}@"
""".trimIndent()

        val GRADLE_WRAPPER_PROPS = """
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-8.7-bin.zip
networkTimeout=10000
validateDistributionUrl=true
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
""".trimIndent()
    }

    // Injected at runtime from AiViewModel — gives agent access to the live terminal
    var terminalBridge: AgentTerminalBridge? = null
    // App context for TermuxBridge (needed to detect Termux via PackageManager)
    var appContext: Context? = null

    suspend fun run(
        apiKey         : String,
        model          : GeminiModel,
        workspace      : File,
        history        : List<ChatMessage>,
        userMsg        : String,
        existingMemory : String = ""
    ): AgentRunResult {
        val steps        = mutableListOf<AgentStep>()
        val filesCreated = mutableListOf<String>()

        // Ensure workspace exists
        workspace.mkdirs()

        steps += AgentStep(StepType.THINKING, "Thinking…", "Sending to ${model.displayName}")

        return try {
            runInternal(apiKey, model, workspace, history, userMsg, existingMemory, steps, filesCreated)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e  // Let coroutine cancellation propagate
        } catch (e: Exception) {
            val errMsg = "❌ Error: ${e.message ?: "Unknown error"}"
            steps += AgentStep(StepType.ERROR, "Exception", e.message ?: "", false)
            AgentRunResult(errMsg, steps, filesCreated)
        }
    }

    private suspend fun runInternal(
        apiKey         : String,
        model          : GeminiModel,
        workspace      : File,
        history        : List<ChatMessage>,
        userMsg        : String,
        existingMemory : String,
        steps          : MutableList<AgentStep>,
        filesCreated   : MutableList<String>
    ): AgentRunResult {
        val systemPrompt = buildSystemPrompt(workspace, existingMemory)
        val fullPrompt   = "$systemPrompt\n\n---\nUSER REQUEST: $userMsg"

        val result = gemini.sendMessage(apiKey, model, history, fullPrompt)

        if (result is GeminiResult.Error) {
            steps += AgentStep(StepType.ERROR, "AI Error", result.message, false)
            return AgentRunResult("❌ Gemini API Error: ${result.message}\n\nCheck your API key in Settings.", steps, filesCreated)
        }

        val rawReply = (result as GeminiResult.Success).text
        steps += AgentStep(StepType.THINKING, "Parsing operations…")

        val ops = AgentResponseParser.parse(rawReply)

        if (ops.isEmpty()) {
            return AgentRunResult(rawReply, steps, filesCreated)
        }

        val fileOps = ops.filter { it.type != OpType.RUN_COMMAND }
        val cmdOps  = ops.filter { it.type == OpType.RUN_COMMAND }

        steps += AgentStep(
            StepType.THINKING,
            "Found ${fileOps.size} file op(s) + ${cmdOps.size} cmd(s)",
            fileOps.take(5).joinToString(", ") { it.path.substringAfterLast('/') }
        )

        workspace.mkdirs()
        val sb = StringBuilder()

        val displayReply = cleanReply(rawReply)
        if (displayReply.length > 10) { sb.appendLine(displayReply); sb.appendLine() }

        sb.appendLine("─────────────────────────────")
        sb.appendLine("🤖 Agent executed ${ops.size} operation(s):")
        sb.appendLine()

        // ── Write files ───────────────────────────────────────────────────────
        for (op in fileOps) {
            val content = if (op.path.endsWith("gradlew") && !op.path.endsWith(".bat")) {
                GRADLEW_CONTENT
            } else op.content

            val toolResult = when (op.type) {
                OpType.CREATE_FILE, OpType.WRITE_FILE ->
                    AgentFileTools.writeFile(workspace, op.path, content).also {
                        if (it.success) filesCreated += op.path
                    }
                OpType.DELETE_FILE -> AgentFileTools.deleteFile(workspace, op.path)
                OpType.CREATE_DIR  -> AgentFileTools.createDirectory(workspace, op.path)
                OpType.READ_FILE   -> AgentFileTools.readFile(workspace, op.path)
                OpType.LIST_DIR    -> AgentFileTools.listDirectory(workspace, op.path)
                OpType.RUN_COMMAND -> continue
            }
            steps += AgentStep(StepType.FILE_OP, toolResult.message, toolResult.output.take(120), toolResult.success)
            sb.appendLine(toolResult.message)
        }

        // ── Auto-inject gradlew if agent wants to build but didn't write it ──
        val wantsBuild = cmdOps.any { it.command.contains("gradlew") }
        val hasGradlew = File(workspace, "gradlew").exists()

        if (wantsBuild && !hasGradlew) {
            AgentFileTools.writeFile(workspace, "gradlew", GRADLEW_CONTENT).also {
                if (it.success) {
                    filesCreated += "gradlew"
                    steps += AgentStep(StepType.FILE_OP, "✅ Auto-wrote: gradlew", "", true)
                    sb.appendLine("✅ Auto-wrote: gradlew")
                }
            }
            val wrapperProps = File(workspace, "gradle/wrapper/gradle-wrapper.properties")
            if (!wrapperProps.exists()) {
                AgentFileTools.writeFile(workspace, "gradle/wrapper/gradle-wrapper.properties", GRADLE_WRAPPER_PROPS).also {
                    if (it.success) {
                        filesCreated += "gradle/wrapper/gradle-wrapper.properties"
                        steps += AgentStep(StepType.FILE_OP, "✅ Auto-wrote: gradle-wrapper.properties", "", true)
                        sb.appendLine("✅ Auto-wrote: gradle-wrapper.properties")
                    }
                }
            }
        }

        // ── Run shell commands via TermuxBridge ───────────────────────────────
        for (op in cmdOps) {
            val cmd = op.command.trim()

            // ── Handle natively (no shell needed — prevents blocking) ──────
            when {
                cmd.startsWith("mkdir") -> {
                    // Already handled by file ops — skip
                    steps += AgentStep(StepType.COMMAND, "✅ mkdir (native)", cmd)
                    sb.appendLine("✅ mkdir: ${cmd.substringAfter("mkdir").trim()}")
                    continue
                }
                cmd.startsWith("rm ") || cmd.startsWith("rm	") -> {
                    // Handle rm natively with Java File API — no blocking shell
                    val rmResult = handleRmNative(cmd, workspace)
                    steps += AgentStep(StepType.COMMAND, rmResult.first, cmd, rmResult.second)
                    sb.appendLine("${if (rmResult.second) "✅" else "⚠️"} ${rmResult.first}")
                    continue
                }
                cmd.startsWith("chmod ") -> {
                    // chmod +x — handle natively
                    val target = cmd.split(" ").drop(2).joinToString(" ").trim()
                    val f = if (target.startsWith("/")) File(target) else File(workspace, target)
                    f.setExecutable(true, false)
                    steps += AgentStep(StepType.COMMAND, "✅ chmod +x: ${f.name}", cmd, true)
                    sb.appendLine("✅ chmod +x: ${f.name}")
                    continue
                }
            }

            // ── Shell commands (gradlew builds, pkg install, git, etc.) ────
            val isGradleBuild = cmd.contains("gradlew")
            val timeout       = if (isGradleBuild) 600L else 30L

            steps += AgentStep(StepType.COMMAND, "▶️ Running: ${cmd.take(60)}")
            sb.appendLine("▶️ Running: $cmd")

            val outputLines = mutableListOf<String>()
            val shellResult = executeCommand(workspace, cmd, timeout) { line ->
                outputLines += line
            }

            val success = shellResult.success ||
                (isGradleBuild && shellResult.output.contains("BUILD SUCCESSFUL"))

            steps += AgentStep(StepType.COMMAND, shellResult.status,
                shellResult.output.takeLast(300), success)
            sb.appendLine(if (success) "✅ ${shellResult.status}" else "⚠️ ${shellResult.status}")

            val lastOutput = outputLines.takeLast(8).joinToString("\n")
            if (lastOutput.isNotBlank()) {
                sb.appendLine("```")
                sb.appendLine(lastOutput)
                sb.appendLine("```")
            }

            if (isGradleBuild && success) {
                val apkDest = File(workspace, "app-debug.apk")
                if (apkDest.exists()) {
                    filesCreated += "app-debug.apk"
                    steps += AgentStep(StepType.FILE_OP, "📦 APK ready!", apkDest.absolutePath, true)
                    sb.appendLine("\n📦 APK: ${apkDest.absolutePath}")
                }
            }
        }

        if (filesCreated.isNotEmpty()) {
            sb.appendLine("\n✅ ${filesCreated.size} file(s) written to:\n${workspace.absolutePath}")
        }

        steps += AgentStep(StepType.DONE,
            "Done! ${filesCreated.size} file(s)",
            filesCreated.take(5).joinToString(", ") { it.substringAfterLast('/') })

        return AgentRunResult(sb.toString(), steps, filesCreated)
    }  // end runInternal

    // ─── Native rm handler — avoids blocking shell for simple deletes ──────────
    private fun handleRmNative(cmd: String, workspace: File): Pair<String, Boolean> {
        return try {
            // Parse: rm [-rf] path1 path2 ...
            val args = cmd.trim().split(Regex("\\s+")).drop(1) // drop "rm"
            val paths = args.filter { !it.startsWith("-") }
            val deleted = mutableListOf<String>()
            for (path in paths) {
                val f = if (path.startsWith("/")) File(path) else File(workspace, path)
                if (f.exists()) {
                    if (f.isDirectory) f.deleteRecursively() else f.delete()
                    deleted += f.name
                }
            }
            if (deleted.isEmpty()) Pair("rm: nothing to delete", true)
            else Pair("✅ Deleted: ${deleted.joinToString(", ")}", true)
        } catch (e: Exception) {
            Pair("⚠️ rm failed: ${e.message}", false)
        }
    }

    // ─── Execute via bridge (live terminal) or TermuxBridge directly ──────────
    private suspend fun executeCommand(
        workspace  : File,
        command    : String,
        timeoutSec : Long,
        onLine     : ((String) -> Unit)? = null
    ): ShellResult {
        val bridge = terminalBridge
        return if (bridge != null) {
            // Route through live terminal (shows in Terminal tab)
            try {
                bridge.runCommand(command, workspace, timeoutSec, onLine)
            } catch (e: Exception) {
                // Bridge failed — fall back to direct execution
                TermuxBridge.execute(workspace, command, timeoutSec, onLine, appContext)
            }
        } else {
            TermuxBridge.execute(workspace, command, timeoutSec, onLine, appContext)
        }
    }

    // ─── System prompt ────────────────────────────────────────────────────────
    private fun buildSystemPrompt(workspace: File, memory: String = ""): String = """
You are an autonomous Android development agent inside AndroidIDE on Android.
Workspace: ${workspace.absolutePath}
${if (memory.isNotBlank()) "\n── MEMORY FROM PREVIOUS SESSIONS ──\n$memory\n────────────────────────────────────" else ""}

You have FULL access to the device via Termux shell (bash, java, gradle, git, pkg, etc.).

═══════════════════════════════════════════════
STRICT FILE CREATION RULES:
═══════════════════════════════════════════════

RULE 1: Write ALL files using fenced code blocks with the path after the language tag.
Format: ```kotlin:relative/path/File.kt
        <full file content>
        ```

RULE 2: NEVER use shell commands (mkdir, echo, touch, cat >) to create files.
        Files are ONLY created via fenced code blocks.

RULE 3: Use <run_command> ONLY for build/install/test commands:
        <run_command>./gradlew assembleDebug --no-daemon 2>&1 | tail -40</run_command>
        <run_command>chmod +x gradlew</run_command>
        <run_command>pkg install python</run_command>
        <run_command>git clone https://github.com/example/repo.git</run_command>

RULE 4: DO NOT write gradlew — it is auto-generated.

RULE 5: Write COMPLETE file contents — never truncate or use "// rest unchanged".

═══════════════════════════════════════════════
REQUIRED FILES FOR ANY ANDROID PROJECT:
═══════════════════════════════════════════════
1. settings.gradle.kts
2. build.gradle.kts (root)
3. app/build.gradle.kts
4. app/src/main/AndroidManifest.xml
5. app/src/main/java/<package>/MainActivity.kt
6. app/src/main/res/values/strings.xml
7. app/src/main/res/values/themes.xml
8. gradle/wrapper/gradle-wrapper.properties

═══════════════════════════════════════════════
SHELL ENVIRONMENT AVAILABLE:
═══════════════════════════════════════════════
- Termux bash at /data/data/com.termux/files/usr/bin/bash
- Java/JDK via: java, javac (if installed via pkg install openjdk-17)
- Gradle wrapper: ./gradlew (auto-injected by system)
- Package manager: pkg install <package>
- Standard Unix tools: ls, cp, mv, cat, grep, sed, awk

Workspace: ${workspace.absolutePath}
""".trimIndent()

    private fun cleanReply(text: String): String = text
        .replace(Regex("""<(create|write)_file[^>]*>[\s\S]*?</\1_file>"""), "")
        .replace(Regex("""<delete_file[^>]*/?>"""), "")
        .replace(Regex("""<create_dir[^>]*/?>"""), "")
        .replace(Regex("""<run_command>[\s\S]*?</run_command>"""), "")
        .replace(Regex("""```[a-zA-Z]*:[^\n]+\n[\s\S]*?```"""), "")
        .trim()
}
