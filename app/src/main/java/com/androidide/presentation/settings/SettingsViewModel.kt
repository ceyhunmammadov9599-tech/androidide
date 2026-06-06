package com.androidide.presentation.settings

import android.os.Environment
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.androidide.data.ai.GeminiModel
import com.androidide.data.preferences.AppPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val geminiApiKey   : String      = "",
    val selectedModel  : GeminiModel = GeminiModel.FLASH_LITE,
    val fontSize       : Int         = 14,
    val theme          : String      = "DARK",
    val wordWrap       : Boolean     = false,
    val lineNumbers    : Boolean     = true,
    val showApiKey     : Boolean     = false,
    val isSaved        : Boolean     = false,
    val agentMode      : Boolean     = true,
    val workspacePath  : String      = "",
    val workspaceInput : String      = "",
    val workspaceSaved : Boolean     = false,
    // New settings
    val gitUserName    : String      = "",
    val gitUserEmail   : String      = "",
    val agentMemory    : String      = "",
    val autoComplete   : Boolean     = true,
    val sshHost        : String      = "",
    val sshUser        : String      = "",
    val sshPort        : Int         = 22
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefs: AppPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                prefs.geminiApiKey,
                prefs.geminiModel,
                prefs.fontSize,
                prefs.theme,
                prefs.wordWrap,
                prefs.lineNumbers,
                prefs.agentMode,
                prefs.workspacePath,
                prefs.gitUserName,
                prefs.gitUserEmail,
                prefs.agentMemory,
                prefs.autoComplete,
                prefs.sshHost,
                prefs.sshUser,
                prefs.sshPort
            ) { arr ->
                SettingsUiState(
                    geminiApiKey   = arr[0] as String,
                    selectedModel  = arr[1] as GeminiModel,
                    fontSize       = arr[2] as Int,
                    theme          = arr[3] as String,
                    wordWrap       = arr[4] as Boolean,
                    lineNumbers    = arr[5] as Boolean,
                    agentMode      = arr[6] as Boolean,
                    workspacePath  = arr[7] as String,
                    workspaceInput = arr[7] as String,
                    gitUserName    = arr[8] as String,
                    gitUserEmail   = arr[9] as String,
                    agentMemory    = arr[10] as String,
                    autoComplete   = arr[11] as Boolean,
                    sshHost        = arr[12] as String,
                    sshUser        = arr[13] as String,
                    sshPort        = arr[14] as Int
                )
            }.collect { _uiState.value = it }
        }
    }

    fun onApiKeyChanged(key: String)   = update { it.copy(geminiApiKey = key, isSaved = false) }
    fun toggleShowApiKey()             = update { it.copy(showApiKey = !it.showApiKey) }
    fun onWorkspaceInputChanged(p: String) = update { it.copy(workspaceInput = p, workspaceSaved = false) }
    fun onGitNameChanged(v: String)    = update { it.copy(gitUserName = v) }
    fun onGitEmailChanged(v: String)   = update { it.copy(gitUserEmail = v) }
    fun onSshHostChanged(v: String)    = update { it.copy(sshHost = v) }
    fun onSshUserChanged(v: String)    = update { it.copy(sshUser = v) }
    fun onSshPortChanged(v: Int)       = update { it.copy(sshPort = v) }

    fun saveApiKey() = launch {
        prefs.setGeminiApiKey(_uiState.value.geminiApiKey.trim())
        update { it.copy(isSaved = true) }
    }

    fun setModel(model: GeminiModel)   = launch { prefs.setGeminiModel(model) }
    fun setFontSize(size: Int)         = launch { prefs.setFontSize(size);   update { it.copy(fontSize = size) } }
    fun setTheme(t: String)            = launch { prefs.setTheme(t);         update { it.copy(theme = t) } }
    fun setWordWrap(v: Boolean)        = launch { prefs.setWordWrap(v);      update { it.copy(wordWrap = v) } }
    fun setLineNumbers(v: Boolean)     = launch { prefs.setLineNumbers(v);   update { it.copy(lineNumbers = v) } }
    fun setAgentMode(v: Boolean)       = launch { prefs.setAgentMode(v);     update { it.copy(agentMode = v) } }
    fun setAutoComplete(v: Boolean)    = launch { prefs.setAutoComplete(v);  update { it.copy(autoComplete = v) } }

    fun saveWorkspacePath() = launch {
        prefs.setWorkspacePath(_uiState.value.workspaceInput.trim())
        update { it.copy(workspaceSaved = true) }
    }

    fun saveGitSettings() = launch {
        prefs.setGitUserName(_uiState.value.gitUserName)
        prefs.setGitUserEmail(_uiState.value.gitUserEmail)
    }

    fun saveSshSettings() = launch {
        prefs.setSshHost(_uiState.value.sshHost)
        prefs.setSshUser(_uiState.value.sshUser)
        prefs.setSshPort(_uiState.value.sshPort)
    }

    fun clearAgentMemory() = launch {
        prefs.setAgentMemory("")
        update { it.copy(agentMemory = "") }
    }

    fun setWorkspaceToDownloads() {
        val path = "${Environment.getExternalStorageDirectory()}/AndroidIDE/workspace"
        update { it.copy(workspaceInput = path, workspaceSaved = false) }
    }

    fun setWorkspaceToDocuments() {
        val path = "${Environment.getExternalStorageDirectory()}/Documents/AndroidIDE"
        update { it.copy(workspaceInput = path, workspaceSaved = false) }
    }

    private fun update(block: (SettingsUiState) -> SettingsUiState) {
        _uiState.value = block(_uiState.value)
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
