package com.androidide.presentation.ai

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.androidide.core.agent.AgentEngine
import com.androidide.core.agent.AgentStep
import com.androidide.core.agent.AgentTerminalBridge
import com.androidide.core.terminal.ShellResult
import com.androidide.data.ai.ChatMessage
import com.androidide.data.ai.ChatSession
import com.androidide.data.ai.GeminiModel
import com.androidide.data.ai.GeminiRepository
import com.androidide.data.ai.GeminiResult
import com.androidide.data.preferences.AppPreferences
import com.androidide.presentation.terminal.TerminalLine
import com.androidide.presentation.terminal.TerminalViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class AiUiState(
    val messages           : List<ChatMessage> = listOf(
        ChatMessage(
            text   = "👋 Hi! I'm your AI coding agent powered by Gemini.\n\n" +
                     "I can:\n" +
                     "• 🗂️ Create & edit files in your workspace\n" +
                     "• ▶️ Run shell commands via Termux\n" +
                     "• 📦 Build APKs with Gradle automatically\n" +
                     "• 🔧 Install packages via pkg\n" +
                     "• 💬 Answer any coding question\n\n" +
                     "Set your workspace in Settings → Agent Workspace.\n" +
                     "Just tell me what to build!",
            isUser = false
        )
    ),
    val inputText          : String          = "",
    val isLoading          : Boolean         = false,
    val hasApiKey          : Boolean         = false,
    val selectedModel      : GeminiModel     = GeminiModel.FLASH_LITE,
    val agentMode          : Boolean         = true,
    val workspacePath      : String          = "",
    val lastSteps          : List<AgentStep> = emptyList(),
    val errorMessage       : String?         = null,
    val agentWroteFiles    : Boolean         = false,
    val agentWorkspacePath : String          = "",
    val isTermuxAvailable  : Boolean         = false,
    val savedSessions      : List<ChatSession> = emptyList()
)

@HiltViewModel
class AiViewModel @Inject constructor(
    application        : Application,
    private val gemini : GeminiRepository,
    private val agent  : AgentEngine,
    private val prefs  : AppPreferences
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(AiUiState())
    val uiState: StateFlow<AiUiState> = _uiState.asStateFlow()

    private var agentJob: kotlinx.coroutines.Job? = null

    init {
        // Give agent access to app context for Termux detection via PackageManager
        agent.appContext = application.applicationContext
    }

    // Set from MainActivity after Hilt injection
    var terminalViewModel: TerminalViewModel? = null
        set(value) {
            field = value
            if (value != null) {
                agent.terminalBridge = object : AgentTerminalBridge {
                    override suspend fun runCommand(
                        command    : String,
                        workDir    : File,
                        timeoutSec : Long,
                        onLine     : ((String) -> Unit)?
                    ): ShellResult = value.runCommandForAgent(command, workDir, timeoutSec, onLine)
                }
            }
        }

    init {
        viewModelScope.launch {
            combine(
                prefs.geminiApiKey,
                prefs.geminiModel,
                prefs.agentMode,
                prefs.workspacePath
            ) { key, model, agentMode, workspace ->
                _uiState.value.copy(
                    hasApiKey     = key.isNotBlank(),
                    selectedModel = model,
                    agentMode     = agentMode,
                    workspacePath = workspace
                )
            }.collect { _uiState.value = it }
        }
    }

    fun onInputChanged(text: String) {
        _uiState.value = _uiState.value.copy(inputText = text)
    }

    fun onFileTreeRefreshed() {
        _uiState.value = _uiState.value.copy(agentWroteFiles = false, agentWorkspacePath = "")
    }

    fun sendMessage() {
        val text = _uiState.value.inputText.trim()
        if (text.isBlank()) return
        // If loading, stop current job then start new one
        if (_uiState.value.isLoading) stopAgent()
        if (_uiState.value.agentMode) runAgent(text) else sendChat(text)
    }

    fun stopAgent() {
        agentJob?.cancel()
        agentJob = null
        val messages = _uiState.value.messages.toMutableList()
        // Replace last "thinking" bubble with stopped message
        val lastIdx = messages.indexOfLast { !it.isUser }
        if (lastIdx >= 0 && (messages[lastIdx].text.startsWith("⏳") ||
                messages[lastIdx].text == "…")) {
            messages[lastIdx] = messages[lastIdx].copy(text = "⛔ Agent stopped by user.")
        } else {
            messages.add(com.androidide.data.ai.ChatMessage(
                text = "⛔ Agent stopped by user.", isUser = false))
        }
        _uiState.value = _uiState.value.copy(
            messages  = messages,
            isLoading = false
        )
    }

    // ── Agent Mode ────────────────────────────────────────────────────────────
    private fun runAgent(userMsg: String) {
        // Cancel any previous job first
        agentJob?.cancel()

        // Immediately update UI — user message + loading state
        addUserMessage(userMsg)
        _uiState.value = _uiState.value.copy(
            inputText       = "",
            isLoading       = true,
            lastSteps       = emptyList(),
            agentWroteFiles = false
        )

        agentJob = viewModelScope.launch {
            val apiKey    = prefs.geminiApiKey.first()
            val model     = prefs.geminiModel.first()
            val wsPath    = prefs.workspacePath.first()

            // Validate API key before running
            if (apiKey.isBlank()) {
                updateThinkingOrAdd(null,
                    "❌ No API key set. Go to Settings → Gemini API Key and add your key.")
                _uiState.value = _uiState.value.copy(isLoading = false)
                return@launch
            }

            val workspace = if (wsPath.isNotBlank()) File(wsPath)
                            else File("/storage/emulated/0/AndroidIDE")

            terminalViewModel?.appendLine(
                TerminalLine("🤖 Agent started: ${userMsg.take(60)}", isSystem = true)
            )

            val thinkingId = addBotMessageMutable(
                "⏳ Agent working…\nWorkspace: ${workspace.absolutePath}"
            )

            // Inject existing memory into agent context
            val existingMemory = prefs.agentMemory.first()

            try {
                val result = agent.run(apiKey, model, workspace, chatHistory(), userMsg, existingMemory)

                // Save memory from this session
                if (result.filesCreated.isNotEmpty()) {
                    val memNote = buildMemoryNote(userMsg, result.filesCreated, workspace)
                    prefs.appendAgentMemory(memNote)
                }

                val messages = _uiState.value.messages.toMutableList()
                val idx = messages.indexOfFirst { it.id == thinkingId }
                if (idx >= 0) messages[idx] = messages[idx].copy(text = result.reply)
                else messages.add(com.androidide.data.ai.ChatMessage(text = result.reply, isUser = false))

                terminalViewModel?.appendLine(
                    TerminalLine("✅ Agent done — ${result.filesCreated.size} file(s) written", isSystem = true)
                )

                _uiState.value = _uiState.value.copy(
                    messages           = messages,
                    isLoading          = false,
                    lastSteps          = result.steps,
                    agentWroteFiles    = result.filesCreated.isNotEmpty(),
                    agentWorkspacePath = if (result.filesCreated.isNotEmpty()) workspace.absolutePath else ""
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                // User pressed Stop — already handled by stopAgent()
                throw e
            } catch (e: Exception) {
                val errMsg = "❌ Agent error: ${e.message ?: "Unknown error"}\n\nCheck your API key and internet connection."
                updateThinkingOrAdd(thinkingId, errMsg)
                terminalViewModel?.appendLine(TerminalLine("❌ Agent error: ${e.message}", isError = true))
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        }
    }

    private fun updateThinkingOrAdd(thinkingId: String?, text: String) {
        val messages = _uiState.value.messages.toMutableList()
        val idx = if (thinkingId != null) messages.indexOfFirst { it.id == thinkingId } else -1
        if (idx >= 0) messages[idx] = messages[idx].copy(text = text)
        else messages.add(com.androidide.data.ai.ChatMessage(text = text, isUser = false))
        _uiState.value = _uiState.value.copy(messages = messages)
    }

    /** Builds a concise memory note to persist after each agent run */
    private fun buildMemoryNote(
        userMsg      : String,
        filesCreated : List<String>,
        workspace    : File
    ): String {
        val shortRequest = userMsg.take(80).replace('\n', ' ')
        val fileList = filesCreated.take(5).joinToString(", ") { it.substringAfterLast('/') }
        val extra = if (filesCreated.size > 5) " (+${filesCreated.size - 5} more)" else ""
        return "[$shortRequest] → wrote $fileList$extra in ${workspace.name}"
    }

    // ── Chat Mode ─────────────────────────────────────────────────────────────
    private fun sendChat(text: String) {
        viewModelScope.launch {
            val apiKey = prefs.geminiApiKey.first()
            val model  = prefs.geminiModel.first()
            addUserMessage(text)
            _uiState.value = _uiState.value.copy(inputText = "", isLoading = true)
            when (val r = gemini.sendMessage(apiKey, model, chatHistory(), text)) {
                is GeminiResult.Success -> addBotMessage(r.text)
                is GeminiResult.Error   -> addBotMessage("❌ ${r.message}")
            }
            _uiState.value = _uiState.value.copy(isLoading = false)
        }
    }

    // ── Quick actions ─────────────────────────────────────────────────────────
    fun explainCode(code: String, language: String) =
        sendChat("Explain this $language code:\n\n```$language\n$code\n```")

    fun fixBug(code: String, language: String, errorMsg: String = "") {
        viewModelScope.launch {
            val apiKey = prefs.geminiApiKey.first()
            val model  = prefs.geminiModel.first()
            addUserMessage("🐛 Fix bug in $language")
            setLoading(true)
            when (val r = gemini.fixBug(apiKey, model, code, language, errorMsg)) {
                is GeminiResult.Success -> addBotMessage(r.text)
                is GeminiResult.Error   -> addBotMessage("❌ ${r.message}")
            }
            setLoading(false)
        }
    }

    fun generateCode(prompt: String, language: String) {
        if (_uiState.value.agentMode) runAgent("Generate $language code: $prompt")
        else viewModelScope.launch {
            val apiKey = prefs.geminiApiKey.first()
            val model  = prefs.geminiModel.first()
            addUserMessage("✨ Generate $language: $prompt")
            setLoading(true)
            when (val r = gemini.generateCode(apiKey, model, prompt, language)) {
                is GeminiResult.Success -> addBotMessage(r.text)
                is GeminiResult.Error   -> addBotMessage("❌ ${r.message}")
            }
            setLoading(false)
        }
    }

    fun reviewCode(code: String, language: String) {
        viewModelScope.launch {
            val apiKey = prefs.geminiApiKey.first()
            val model  = prefs.geminiModel.first()
            addUserMessage("🔍 Review $language code")
            setLoading(true)
            when (val r = gemini.reviewCode(apiKey, model, code, language)) {
                is GeminiResult.Success -> addBotMessage(r.text)
                is GeminiResult.Error   -> addBotMessage("❌ ${r.message}")
            }
            setLoading(false)
        }
    }

    fun restoreSession(session: ChatSession) {
        _uiState.value = _uiState.value.copy(
            messages = session.messages
        )
    }

    fun deleteSession(session: ChatSession) {
        _uiState.value = _uiState.value.copy(
            savedSessions = _uiState.value.savedSessions.filter { it.id != session.id }
        )
    }

    fun clearChat() {
        // Save current session to history before clearing
        val current = _uiState.value.messages.filter { it.text != "Chat cleared. Ready!" }
        if (current.size > 1) {
            val firstUserMsg = current.firstOrNull { it.isUser }?.text ?: current.firstOrNull()?.text ?: ""
            val session = ChatSession(
                messageCount = current.size,
                preview      = firstUserMsg.take(120).replace('\n', ' '),
                messages     = current
            )
            val updated = (_uiState.value.savedSessions + session).takeLast(30) // keep last 30
            _uiState.value = _uiState.value.copy(savedSessions = updated)
        }
        _uiState.value = _uiState.value.copy(
            messages  = listOf(ChatMessage(text = "Chat cleared. Ready!", isUser = false)),
            lastSteps = emptyList()
        )
    }

    // ── Helpers ───────────────────────────────────────────────────────────────
    private fun chatHistory() = _uiState.value.messages
        .filter {
            !it.text.startsWith("👋") &&
            !it.text.startsWith("⏳") &&
            !it.text.startsWith("Chat cleared")
        }
        .takeLast(20)

    private fun addUserMessage(text: String) {
        _uiState.value = _uiState.value.copy(
            messages = _uiState.value.messages + ChatMessage(text = text, isUser = true)
        )
    }

    private fun addBotMessage(text: String) {
        _uiState.value = _uiState.value.copy(
            messages = _uiState.value.messages + ChatMessage(text = text, isUser = false)
        )
    }

    private fun addBotMessageMutable(text: String): String {
        val msg = ChatMessage(text = text, isUser = false)
        _uiState.value = _uiState.value.copy(messages = _uiState.value.messages + msg)
        return msg.id
    }

    private fun setLoading(v: Boolean) {
        _uiState.value = _uiState.value.copy(isLoading = v)
    }
}
