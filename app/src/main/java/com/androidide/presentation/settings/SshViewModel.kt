package com.androidide.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.androidide.core.ssh.SshConfig
import com.androidide.core.ssh.SshManager
import com.androidide.data.preferences.AppPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SshUiState(
    val host        : String  = "",
    val user        : String  = "",
    val port        : Int     = 22,
    val password    : String  = "",
    val privateKey  : String  = "",
    val isConnected : Boolean = false,
    val isConnecting: Boolean = false,
    val lastOutput  : String  = "",
    val error       : String? = null,
    val showPassword: Boolean = false
)

@HiltViewModel
class SshViewModel @Inject constructor(
    private val prefs: AppPreferences
) : ViewModel() {

    private val _state = MutableStateFlow(SshUiState())
    val state: StateFlow<SshUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                prefs.sshHost,
                prefs.sshUser,
                prefs.sshPort
            ) { host, user, port ->
                _state.value.copy(host = host, user = user, port = port)
            }.collect { _state.value = it }
        }
    }

    fun onHostChanged(v: String)     { _state.value = _state.value.copy(host = v, error = null) }
    fun onUserChanged(v: String)     { _state.value = _state.value.copy(user = v, error = null) }
    fun onPortChanged(v: Int)        { _state.value = _state.value.copy(port = v) }
    fun onPasswordChanged(v: String) { _state.value = _state.value.copy(password = v, error = null) }
    fun onKeyChanged(v: String)      { _state.value = _state.value.copy(privateKey = v, error = null) }
    fun toggleShowPassword()         { _state.value = _state.value.copy(showPassword = !_state.value.showPassword) }

    fun saveAndConnect() {
        val s = _state.value
        if (s.host.isBlank() || s.user.isBlank()) {
            _state.value = s.copy(error = "Host and username are required")
            return
        }
        viewModelScope.launch {
            // Persist
            prefs.setSshHost(s.host)
            prefs.setSshUser(s.user)
            prefs.setSshPort(s.port)

            _state.value = _state.value.copy(isConnecting = true, error = null, lastOutput = "")

            val config = SshConfig(
                host       = s.host,
                user       = s.user,
                port       = s.port,
                password   = s.password,
                privateKey = s.privateKey
            )

            val result = SshManager.connect(config)
            _state.value = _state.value.copy(
                isConnecting = false,
                isConnected  = result.isSuccess,
                error        = result.exceptionOrNull()?.message,
                lastOutput   = if (result.isSuccess) "✅ Connected to ${s.user}@${s.host}:${s.port}" else ""
            )
        }
    }

    fun disconnect() {
        SshManager.disconnect()
        _state.value = _state.value.copy(isConnected = false, lastOutput = "Disconnected.")
    }

    fun runCommand(cmd: String) {
        if (!SshManager.isConnected) {
            _state.value = _state.value.copy(error = "Not connected. Connect first.")
            return
        }
        viewModelScope.launch {
            val lines = mutableListOf<String>()
            _state.value = _state.value.copy(lastOutput = "▶ $cmd\n")
            val result = SshManager.exec(cmd, onLine = { line ->
                lines += line
                _state.value = _state.value.copy(
                    lastOutput = "▶ $cmd\n" + lines.joinToString("\n")
                )
            })
            _state.value = _state.value.copy(
                lastOutput = "▶ $cmd\n" + result.output +
                    if (!result.success) "\n⚠️ Exit code: ${result.exitCode}" else "\n✅ Done"
            )
        }
    }
}
