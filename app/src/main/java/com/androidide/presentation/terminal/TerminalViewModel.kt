package com.androidide.presentation.terminal

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.androidide.core.terminal.ShellResult
import com.androidide.core.terminal.TermuxBridge
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

data class TerminalLine(
    val text      : String,
    val isError   : Boolean = false,
    val isCommand : Boolean = false,
    val isSystem  : Boolean = false
)

data class TerminalUiState(
    val lines        : List<TerminalLine> = listOf(
        TerminalLine("AndroidIDE Terminal — powered by Termux environment", isSystem = true),
        TerminalLine("Type 'help' for commands. Termux PATH is auto-detected.", isSystem = true)
    ),
    val currentInput : String  = "",
    val isRunning    : Boolean = false,
    val workingDir   : File    = File("/storage/emulated/0"),
    val isTermuxAvailable : Boolean = false
)

@HiltViewModel
class TerminalViewModel @Inject constructor(
    @ApplicationContext private val ctx: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(TerminalUiState())
    val uiState: StateFlow<TerminalUiState> = _uiState.asStateFlow()

    private val commandHistory = mutableListOf<String>()
    private var historyIndex   = -1

    init {
        val termuxReady = TermuxBridge.isTermuxReady()
        val javaHome    = TermuxBridge.detectJavaHome()
        val shell       = TermuxBridge.detectShell()
        _uiState.value  = _uiState.value.copy(isTermuxAvailable = termuxReady)

        if (termuxReady) {
            appendLine(TerminalLine("✅ Termux detected — build support enabled", isSystem = true))
            if (javaHome.isNotEmpty())
                appendLine(TerminalLine("☕ Java: $javaHome", isSystem = true))
            else
                appendLine(TerminalLine("⚠️ Java not found. In Termux run: pkg install openjdk-17", isSystem = true))
        } else {
            appendLine(TerminalLine("⚠️ Termux bash not found — using /system/bin/sh", isSystem = true))
            appendLine(TerminalLine("For full build support: install Termux (F-Droid) & open it once", isSystem = true))
        }
        appendLine(TerminalLine("Shell: $shell", isSystem = true))
    }

    fun onInputChanged(value: String) {
        _uiState.value = _uiState.value.copy(currentInput = value)
    }

    fun executeCommand() {
        val input = _uiState.value.currentInput.trim()
        if (input.isEmpty() || _uiState.value.isRunning) return

        commandHistory.add(0, input)
        historyIndex = -1

        appendLine(TerminalLine("${_uiState.value.workingDir.path} \$ $input", isCommand = true))
        _uiState.value = _uiState.value.copy(currentInput = "", isRunning = true)

        viewModelScope.launch {
            when (input.trim()) {
                "help"  -> showHelp()
                "clear" -> clearTerminal()
                "pwd"   -> appendLine(TerminalLine(_uiState.value.workingDir.absolutePath))
                "ls", "ls -la", "ls -l" -> listDir(input.contains("-l"))
                "termux" -> openTermux()
                "env", "printenv" -> printEnv()
                else -> when {
                    input.startsWith("cd ") -> changeDir(input.removePrefix("cd ").trim())
                    input.startsWith("termux-run ") -> runInRealTermux(input.removePrefix("termux-run ").trim())
                    else -> runCommand(input)
                }
            }
            _uiState.value = _uiState.value.copy(isRunning = false)
        }
    }

    /** Run a command from the AI agent — streams output line by line */
    suspend fun runCommandForAgent(
        command    : String,
        workDir    : File? = null,
        timeoutSec : Long  = 300L,
        onLine     : ((String) -> Unit)? = null
    ): ShellResult = withContext(Dispatchers.IO) {
        val dir = workDir ?: _uiState.value.workingDir
        // Wrap gradlew commands to bypass noexec on /storage/emulated/0
        val (execDir, execCmd) = TermuxBridge.wrapForExec(dir, command)
        appendLine(TerminalLine("${dir.path} \$ $command", isCommand = true))
        if (execCmd != command) {
            appendLine(TerminalLine("⚡ noexec fix: running from Termux home", isSystem = true))
        }
        _uiState.value = _uiState.value.copy(isRunning = true)

        val result = TermuxBridge.execute(
            workDir    = execDir,
            command    = execCmd,
            timeoutSec = timeoutSec,
            ctx        = ctx,
            onLine     = { line ->
                appendLine(TerminalLine(line))
                onLine?.invoke(line)
            }
        )

        if (!result.success && result.exitCode != -2) {
            appendLine(TerminalLine("⚠️ Exit ${result.exitCode}: ${result.status}", isError = true))
        }
        _uiState.value = _uiState.value.copy(isRunning = false)
        result
    }

    fun historyUp() {
        if (commandHistory.isEmpty()) return
        historyIndex = (historyIndex + 1).coerceAtMost(commandHistory.size - 1)
        _uiState.value = _uiState.value.copy(currentInput = commandHistory[historyIndex])
    }

    fun historyDown() {
        historyIndex--
        _uiState.value = if (historyIndex < 0) {
            historyIndex = -1
            _uiState.value.copy(currentInput = "")
        } else {
            _uiState.value.copy(currentInput = commandHistory[historyIndex])
        }
    }

    fun setWorkingDir(dir: File) {
        _uiState.value = _uiState.value.copy(workingDir = dir)
        appendLine(TerminalLine("→ Working dir: ${dir.absolutePath}", isSystem = true))
    }

    // ── Internal commands ─────────────────────────────────────────────────────

    /**
     * Run a command inside the REAL F-Droid Termux via am broadcast.
     * This is the ONLY reliable way to reach real Termux environment from another app.
     *
     * Requires: Termux:API or just Termux with RUN_COMMAND permission.
     * In Termux run: termux-setup-storage (once)
     *
     * Usage in terminal: termux-run pkg install openjdk-17
     *                    termux-run java -version
     */
    private fun runInRealTermux(command: String) {
        appendLine(TerminalLine("→ Sending to Termux: $command", isSystem = true))

        val intent = android.content.Intent().apply {
            setClassName("com.termux", "com.termux.app.RunCommandService")
            action = "com.termux.RUN_COMMAND"
            putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash")
            putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-c", command))
            putExtra("com.termux.RUN_COMMAND_WORKDIR", _uiState.value.workingDir.absolutePath)
            putExtra("com.termux.RUN_COMMAND_TERMINAL", true) // open in Termux window
            putExtra("com.termux.RUN_COMMAND_SESSION_ACTION", "0")
        }

        try {
            ctx.startService(intent)
            appendLine(TerminalLine("✅ Command sent to Termux!", isSystem = true))
            appendLine(TerminalLine("   Check the Termux app for output.", isSystem = true))
            appendLine(TerminalLine("   Tip: After installing packages in Termux,", isSystem = true))
            appendLine(TerminalLine("        come back here — they'll be available.", isSystem = true))
        } catch (e: Exception) {
            appendLine(TerminalLine("⚠️  Could not reach Termux: ${e.message}", isError = true))
            appendLine(TerminalLine("   Make sure Termux is installed from F-Droid.", isSystem = true))
            appendLine(TerminalLine("   Also run in Termux: termux-setup-storage", isSystem = true))
        }
    }

    private fun showHelp() {
        listOf(
            "╔══════ AndroidIDE Terminal ══════╗",
            "  ls [-l]       — list files",
            "  cd <dir>      — change directory",
            "  pwd           — current path",
            "  termux        — open Termux app",
            "  env           — show environment",
            "  clear         — clear screen",
            "  <any command> — runs via sh/bash",
            "",
            "  ── Termux bridge commands ─────",
            "  termux-run <cmd>   — run in real",
            "                       Termux env",
            "  Examples:",
            "  termux-run java -version",
            "  termux-run pkg install openjdk-17",
            "  termux-run ./gradlew assembleDebug",
            "╚═════════════════════════════════╝"
        ).forEach { appendLine(TerminalLine(it)) }
    }

    private fun clearTerminal() {
        _uiState.value = _uiState.value.copy(lines = emptyList())
    }

    private fun changeDir(path: String) {
        val target = when {
            path == "~" || path == System.getenv("HOME") ?: "" -> File("/storage/emulated/0")
            path.startsWith("/") -> File(path)
            else -> File(_uiState.value.workingDir, path)
        }
        when {
            !target.exists()    -> appendLine(TerminalLine("cd: $path: No such file or directory", isError = true))
            !target.isDirectory -> appendLine(TerminalLine("cd: $path: Not a directory", isError = true))
            else -> {
                _uiState.value = _uiState.value.copy(workingDir = target)
                appendLine(TerminalLine("→ ${target.absolutePath}"))
            }
        }
    }

    private fun listDir(detailed: Boolean) {
        val files = _uiState.value.workingDir.listFiles() ?: run {
            appendLine(TerminalLine("Permission denied", isError = true)); return
        }
        val sorted = files.sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name })
        if (detailed) {
            sorted.forEach { f ->
                val type = if (f.isDirectory) "d" else "-"
                val size = if (f.isDirectory) "<DIR>     " else "%9d".format(f.length())
                appendLine(TerminalLine("$type  $size  ${f.name}"))
            }
        } else {
            val names = sorted.joinToString("  ") { if (it.isDirectory) "\uD83D\uDCC2 ${it.name}" else it.name }
            appendLine(TerminalLine(names.ifEmpty { "(empty)" }))
        }
    }

    private fun printEnv() {
        System.getenv().entries.sortedBy { it.key }.forEach {
            appendLine(TerminalLine("${it.key}=${it.value}"))
        }
    }

    private fun openTermux() {
        TermuxBridge.openTermux(ctx)
        appendLine(TerminalLine("Opened Termux", isSystem = true))
    }

    private fun runCommand(cmd: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val (execDir, execCmd) = TermuxBridge.wrapForExec(_uiState.value.workingDir, cmd)
            if (execCmd != cmd) {
                appendLine(TerminalLine("⚡ noexec fix: copying to Termux home...", isSystem = true))
            }
            TermuxBridge.execute(
                workDir    = execDir,
                command    = execCmd,
                timeoutSec = 300L,
                ctx        = ctx,
                onLine     = { line -> appendLine(TerminalLine(line)) }
            ).also { result ->
                if (!result.success) {
                    appendLine(TerminalLine("Exit ${result.exitCode}", isError = true))
                }
            }
        }
    }

    fun appendLine(line: TerminalLine) {
        val current = _uiState.value.lines
        // Keep max 2000 lines to avoid memory issues
        val trimmed = if (current.size > 2000) current.drop(500) else current
        _uiState.value = _uiState.value.copy(lines = trimmed + line)
    }
}
