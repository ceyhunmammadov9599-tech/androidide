package com.androidide.core.terminal

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

/**
 * AndroidIDE ↔ Termux bridge.
 *
 * ANDROID REALITY:
 *  - File("/data/data/com.termux/...").exists() → ALWAYS false due to SELinux sandbox.
 *    Other apps simply cannot see each other's /data/data/ dirs.
 *  - ProcessBuilder("bash") won't find Termux bash unless PATH includes Termux.
 *  - /storage/emulated/0 is noexec → gradlew cannot be executed from there.
 *  - /data/user/0/<our_pkg>/files → writable, noexec restrictions vary.
 *
 * STRATEGY:
 *  1. Detect Termux via PackageManager (cross-app safe).
 *  2. Build directory = app's own filesDir (always writable).
 *  3. Execute gradlew using Termux's java directly:
 *       /data/data/com.termux/files/usr/lib/jvm/java-21-openjdk/bin/java \
 *         -jar gradle/wrapper/gradle-wrapper.jar assembleDebug
 *     This avoids shell exec permission issues entirely.
 *  4. For non-gradle shell commands, try ProcessBuilder with Termux bash in PATH.
 */
object TermuxBridge {

    private const val TERMUX_PKG = "com.termux"

    // These paths are ALWAYS correct for any standard Termux install.
    // We don't need File.exists() — we pass them directly to ProcessBuilder
    // which CAN execute binaries in other apps' dirs (SELinux allows exec, blocks r/w).
    const val TERMUX_BASH   = "/data/data/com.termux/files/usr/bin/bash"
    const val TERMUX_HOME   = "/data/data/com.termux/files/home"
    const val TERMUX_PREFIX = "/data/data/com.termux/files/usr"

    private val JAVA_HOMES = listOf(
        "/data/data/com.termux/files/usr/lib/jvm/java-21-openjdk",
        "/data/data/com.termux/files/usr/lib/jvm/java-17-openjdk",
        "/data/data/com.termux/files/usr/lib/jvm/java-11-openjdk",
    )

    // ── Detection ─────────────────────────────────────────────────────────────

    fun isTermuxInstalled(ctx: Context): Boolean = try {
        ctx.packageManager.getPackageInfo(TERMUX_PKG, 0); true
    } catch (_: Exception) { false }

    /** Try executing the binary — this works even when File.exists() returns false */
    private fun canExec(binaryPath: String): Boolean = try {
        val p = ProcessBuilder(binaryPath, "--version")
            .redirectErrorStream(true).start()
        p.waitFor(3, TimeUnit.SECONDS)
        true
    } catch (_: Exception) { false }

    fun isTermuxReady(ctx: Context? = null): Boolean {
        if (ctx != null && isTermuxInstalled(ctx)) return true
        return canExec(TERMUX_BASH)
    }

    fun detectShell(ctx: Context? = null): String {
        if (ctx != null && isTermuxInstalled(ctx)) return TERMUX_BASH
        if (canExec(TERMUX_BASH)) return TERMUX_BASH
        return "/system/bin/sh"
    }

    fun detectJavaHome(ctx: Context? = null): String {
        if (ctx != null && !isTermuxInstalled(ctx)) return System.getenv("JAVA_HOME") ?: ""
        // Return the best known path — we'll verify at execution time
        for (jh in JAVA_HOMES) {
            // Try executing java from this path
            try {
                val p = ProcessBuilder("$jh/bin/java", "-version")
                    .redirectErrorStream(true).start()
                p.waitFor(3, TimeUnit.SECONDS)
                if (p.exitValue() == 0) return jh
            } catch (_: Exception) { continue }
        }
        return System.getenv("JAVA_HOME") ?: ""
    }

    // ── Main execute ──────────────────────────────────────────────────────────

    fun execute(
        workDir    : File,
        command    : String,
        timeoutSec : Long = 300L,
        onLine     : ((String) -> Unit)? = null,
        ctx        : Context? = null
    ): ShellResult {
        return if (command.contains("gradlew")) {
            runGradleBuild(workDir, command, timeoutSec, onLine, ctx)
        } else {
            val shell = detectShell(ctx)
            runSingleCommand(shell, workDir, command, timeoutSec, onLine, buildEnv(shell, ctx))
        }
    }

    // ── Gradle build — uses Termux java directly, no shell script ─────────────

    private fun runGradleBuild(
        workDir    : File,
        command    : String,
        timeoutSec : Long,
        onLine     : ((String) -> Unit)?,
        ctx        : Context?
    ): ShellResult {
        val projectName = workDir.name
        val termuxOk    = ctx != null && isTermuxInstalled(ctx)

        // Build dir in app's own filesDir — always writable
        val buildBase = ctx?.filesDir?.absolutePath ?: "/data/local/tmp"
        val buildDir  = File("$buildBase/ide_build_$projectName")

        // Find Java executable
        val javaExe = findJavaExecutable(ctx)

        onLine?.invoke("=== AndroidIDE Build ===")
        onLine?.invoke("Shell : ${detectShell(ctx)}")
        onLine?.invoke("Java  : ${javaExe ?: "NOT FOUND"}")
        onLine?.invoke("Source: ${workDir.absolutePath}")
        onLine?.invoke("Target: ${buildDir.absolutePath}")
        onLine?.invoke("")

        if (javaExe == null) {
            onLine?.invoke("⚠️  Java not found!")
            onLine?.invoke("    Open Termux and run: pkg install openjdk-17")
            onLine?.invoke("")
        }

        // ── Step 1: Prepare build dir ──────────────────────────────────────
        buildDir.deleteRecursively()
        buildDir.mkdirs()
        if (!buildDir.exists()) {
            val err = "❌ Cannot create build dir: ${buildDir.absolutePath}"
            onLine?.invoke(err)
            return ShellResult(-1, listOf(err), "mkdir failed")
        }
        onLine?.invoke("✓ Build dir ready")

        // ── Step 2: Copy project via Java (no shell needed) ────────────────
        try {
            workDir.copyRecursively(buildDir, overwrite = true)
            onLine?.invoke("✓ Project copied")
        } catch (e: Exception) {
            val err = "❌ Copy failed: ${e.message}"
            onLine?.invoke(err)
            return ShellResult(-1, listOf(err), "Copy failed")
        }

        // ── Step 3: chmod gradlew ──────────────────────────────────────────
        File(buildDir, "gradlew").apply {
            setExecutable(true, false)
            setReadable(true, false)
        }
        onLine?.invoke("✓ gradlew permissions set")

        // ── Step 4: Run build ──────────────────────────────────────────────
        val gradleArgs = command
            .replace(Regex(".*gradlew\\s+"), "").trim()
            .ifEmpty { "assembleDebug" }

        onLine?.invoke("Running: ./gradlew $gradleArgs")
        onLine?.invoke("")

        // PRIMARY STRATEGY: Use Termux java directly to invoke gradle wrapper
        // This completely bypasses the "exec permission" problem on the shell script
        val buildResult = if (javaExe != null) {
            runGradleWithJava(javaExe, buildDir, gradleArgs, timeoutSec, onLine, ctx)
        } else {
            // No java — try shell fallback with Termux bash in PATH
            val shell = detectShell(ctx)
            val env   = buildEnv(shell, ctx, "", buildBase)
            runSingleCommand(shell, buildDir,
                "./gradlew $gradleArgs --no-daemon 2>&1",
                timeoutSec, onLine, env)
        }

        // ── Step 5: Copy APK back ──────────────────────────────────────────
        val apk = File(buildDir, "app/build/outputs/apk/debug/app-debug.apk")
        if (apk.exists()) {
            val dest = File(workDir, "app-debug.apk")
            try {
                apk.copyTo(dest, overwrite = true)
                onLine?.invoke("")
                onLine?.invoke("=== BUILD SUCCESS ===")
                onLine?.invoke("APK: ${dest.absolutePath}")
            } catch (e: Exception) {
                onLine?.invoke("⚠️  APK copy failed: ${e.message}")
            }
        }

        return buildResult
    }

    /**
     * Run Gradle by invoking Java directly:
     *   java -jar gradle/wrapper/gradle-wrapper.jar assembleDebug
     * This avoids any shell script exec permission issues.
     */
    private fun runGradleWithJava(
        javaExe    : String,
        buildDir   : File,
        gradleArgs : String,
        timeoutSec : Long,
        onLine     : ((String) -> Unit)?,
        ctx        : Context?
    ): ShellResult {
        val wrapperJar = File(buildDir, "gradle/wrapper/gradle-wrapper.jar")

        // Determine GRADLE_USER_HOME
        val gradleHome = ctx?.filesDir?.let { File(it, ".gradle").absolutePath }
            ?: "$TERMUX_HOME/.gradle"

        // Determine JAVA_HOME from javaExe path
        val javaHome = File(javaExe).parentFile?.parent ?: ""

        val args = mutableListOf(
            javaExe,
            "-Xmx512m", "-Xms128m",
            "-Dorg.gradle.daemon=false",
            "-Dorg.gradle.jvmargs=-Xmx512m",
            "-Duser.home=$gradleHome",
        )

        if (wrapperJar.exists()) {
            // Use gradle wrapper jar directly — most reliable
            args += listOf(
                "-classpath", wrapperJar.absolutePath,
                "org.gradle.wrapper.GradleWrapperMain"
            )
        } else {
            // Fallback: use gradlew shell script (still needs exec permission)
            onLine?.invoke("⚠️  gradle-wrapper.jar not found, using gradlew script...")
            return runSingleCommand(
                javaExe.replace("/bin/java", "/bin/bash").let {
                    if (canExec(it)) it else "/system/bin/sh"
                },
                buildDir,
                "$javaExe -jar gradle/wrapper/gradle-wrapper.jar $gradleArgs --no-daemon",
                timeoutSec, onLine, buildEnv(detectShell(ctx), ctx, javaHome, gradleHome)
            )
        }

        args += gradleArgs.split(" ").filter { it.isNotBlank() }
        args += "--no-daemon"

        val envMap = buildMap<String, String> {
            System.getenv().forEach { (k, v) -> put(k, v) }
            put("JAVA_HOME", javaHome)
            put("GRADLE_USER_HOME", gradleHome)
            put("HOME", gradleHome)
            put("TERM", "dumb")
            put("ANDROID_SDK_ROOT", System.getenv("ANDROID_SDK_ROOT") ?: "")
            put("PATH", "$javaHome/bin:$TERMUX_PREFIX/bin:/system/bin:${System.getenv("PATH") ?: ""}")
        }

        return try {
            val pb = ProcessBuilder(args)
                .directory(buildDir)
                .redirectErrorStream(true)
            pb.environment().putAll(envMap)

            val process = pb.start()
            val lines   = java.util.Collections.synchronizedList(mutableListOf<String>())

            val reader = Thread {
                try {
                    BufferedReader(InputStreamReader(process.inputStream)).use { r ->
                        var line: String?
                        while (r.readLine().also { line = it } != null) {
                            val l = line ?: continue
                            lines += l
                            onLine?.invoke(l)
                        }
                    }
                } catch (_: Exception) {}
            }
            reader.isDaemon = true
            reader.start()

            val done = process.waitFor(timeoutSec, TimeUnit.SECONDS)
            reader.join(5000)

            if (!done) {
                process.destroyForcibly()
                ShellResult(-1, lines + "⏱️ Timeout after ${timeoutSec}s", "Timeout")
            } else {
                val exit = process.exitValue()
                ShellResult(exit, lines, if (exit == 0) "OK" else "Exit $exit")
            }
        } catch (e: Exception) {
            ShellResult(-1, listOf("❌ ${e.message}"), e.message ?: "Error")
        }
    }

    /** Find the actual java executable that works on this device */
    private fun findJavaExecutable(ctx: Context?): String? {
        if (ctx != null && !isTermuxInstalled(ctx)) return null

        for (jh in JAVA_HOMES) {
            val exe = "$jh/bin/java"
            try {
                val p = ProcessBuilder(exe, "-version")
                    .redirectErrorStream(true).start()
                p.waitFor(5, TimeUnit.SECONDS)
                if (p.exitValue() == 0) return exe
            } catch (_: Exception) { continue }
        }
        // Try system java
        try {
            val p = ProcessBuilder("java", "-version")
                .redirectErrorStream(true).start()
            p.waitFor(3, TimeUnit.SECONDS)
            if (p.exitValue() == 0) return "java"
        } catch (_: Exception) {}
        return null
    }

    // ── Single command runner ──────────────────────────────────────────────

    fun runSingleCommand(
        shell      : String,
        workDir    : File,
        command    : String,
        timeoutSec : Long,
        onLine     : ((String) -> Unit)?,
        env        : Map<String, String>? = null
    ): ShellResult {
        val envMap  = env ?: buildEnv(shell, null)
        val safeDir = if (workDir.exists()) workDir
                      else File("/data/local/tmp").also { it.mkdirs() }
        return try {
            val pb = ProcessBuilder(shell, "-c", command)
                .directory(safeDir)
                .redirectErrorStream(true)
            pb.environment().putAll(envMap)

            val process = pb.start()
            val lines   = java.util.Collections.synchronizedList(mutableListOf<String>())

            val reader = Thread {
                try {
                    BufferedReader(InputStreamReader(process.inputStream)).use { r ->
                        var line: String?
                        while (r.readLine().also { line = it } != null) {
                            val l = line ?: continue
                            lines += l
                            onLine?.invoke(l)
                        }
                    }
                } catch (_: Exception) {}
            }
            reader.isDaemon = true
            reader.start()

            val done = process.waitFor(timeoutSec, TimeUnit.SECONDS)
            reader.join(3000)

            if (!done) {
                process.destroyForcibly()
                ShellResult(-1, lines + "⏱️ Timeout after ${timeoutSec}s", "Timeout")
            } else {
                val exit = process.exitValue()
                ShellResult(exit, lines, if (exit == 0) "OK" else "Exit $exit")
            }
        } catch (e: Exception) {
            ShellResult(-1, listOf("❌ ${e.message}"), e.message ?: "Error")
        }
    }

    // Legacy alias
    fun runDirect(
        shell: String, workDir: File, command: String,
        timeoutSec: Long, onLine: ((String) -> Unit)?
    ) = runSingleCommand(shell, workDir, command, timeoutSec, onLine)

    // ── Environment ────────────────────────────────────────────────────────

    private fun buildEnv(
        shell    : String,
        ctx      : Context?,
        javaHome : String = "",
        homeDir  : String = TERMUX_HOME
    ): Map<String, String> {
        val jh = javaHome.ifEmpty { System.getenv("JAVA_HOME") ?: "" }
        val isTermuxShell = shell.contains("termux") || shell == TERMUX_BASH

        return buildMap {
            System.getenv().forEach { (k, v) -> put(k, v) }
            val pathParts = mutableListOf<String>()
            if (jh.isNotEmpty()) pathParts.add("$jh/bin")
            if (isTermuxShell) {
                pathParts.add("$TERMUX_PREFIX/bin")
                pathParts.add("$TERMUX_PREFIX/bin/applets")
                put("PREFIX", TERMUX_PREFIX)
                put("LANG", "en_US.UTF-8")
            }
            pathParts.addAll(listOf("/system/bin", "/system/xbin"))
            pathParts.add(System.getenv("PATH") ?: "")
            put("PATH", pathParts.filter { it.isNotBlank() }.joinToString(":"))
            put("HOME", homeDir)
            put("TERM", "dumb")
            put("GRADLE_USER_HOME", "$homeDir/.gradle")
            if (jh.isNotEmpty()) put("JAVA_HOME", jh)
        }
    }

    // ── Helpers ────────────────────────────────────────────────────────────

    fun wrapForExec(workDir: File, command: String): Pair<File, String> = Pair(workDir, command)

    fun openTermux(ctx: Context) {
        val intent = ctx.packageManager.getLaunchIntentForPackage(TERMUX_PKG)
        if (intent != null) ctx.startActivity(intent)
        else ctx.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://f-droid.org/packages/com.termux/"))
        )
    }
}

data class ShellResult(
    val exitCode: Int,
    val lines   : List<String>,
    val status  : String
) {
    val success get() = exitCode == 0
    val output  get() = lines.joinToString("\n")
}
