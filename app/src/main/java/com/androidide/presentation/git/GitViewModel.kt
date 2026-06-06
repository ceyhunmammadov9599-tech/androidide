package com.androidide.presentation.git

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.androidide.core.git.GitManager
import com.androidide.core.terminal.TermuxBridge
import com.androidide.data.preferences.AppPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltViewModel
class GitViewModel @Inject constructor(
    private val prefs: AppPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(GitUiState())
    val uiState: StateFlow<GitUiState> = _uiState.asStateFlow()

    private var workDir: File = File("/sdcard")

    fun setWorkDir(dir: File) {
        workDir = dir
        refresh()
    }

    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.value = _uiState.value.copy(isLoading = true, outputMessage = "")
            val status = GitManager.status(workDir)
            val log    = if (status.isRepo) GitManager.log(workDir, 20) else emptyList()
            val branches = if (status.isRepo) GitManager.listBranches(workDir) else emptyList()
            _uiState.value = _uiState.value.copy(
                isRepo       = status.isRepo,
                branch       = status.branch,
                modified     = status.modified,
                staged       = status.staged,
                untracked    = status.untracked,
                log          = log,
                branches     = branches,
                ahead        = status.ahead,
                behind       = status.behind,
                lastCommit   = status.lastCommit,
                isLoading    = false
            )
        }
    }

    fun stageAll() = viewModelScope.launch(Dispatchers.IO) {
        GitManager.stageAll(workDir)
        refresh()
    }

    fun stageFile(path: String) = viewModelScope.launch(Dispatchers.IO) {
        GitManager.stageFile(workDir, path)
        refresh()
    }

    fun unstageFile(path: String) = viewModelScope.launch(Dispatchers.IO) {
        GitManager.unstageFile(workDir, path)
        refresh()
    }

    fun commit(message: String) = viewModelScope.launch(Dispatchers.IO) {
        val name  = prefs.gitUserName.first()
        val email = prefs.gitUserEmail.first()
        // FIX: use TermuxBridge directly — not a private GitManager extension
        if (name.isNotBlank())  TermuxBridge.execute(workDir, "git config user.name \"$name\"", 15)
        if (email.isNotBlank()) TermuxBridge.execute(workDir, "git config user.email \"$email\"", 15)
        val result = GitManager.commit(workDir, message)
        _uiState.value = _uiState.value.copy(outputMessage = result.output)
        refresh()
    }

    fun push() = viewModelScope.launch(Dispatchers.IO) {
        _uiState.value = _uiState.value.copy(isLoading = true)
        val result = GitManager.push(workDir)
        _uiState.value = _uiState.value.copy(outputMessage = result.output)
        refresh()
    }

    fun pull() = viewModelScope.launch(Dispatchers.IO) {
        _uiState.value = _uiState.value.copy(isLoading = true)
        val result = GitManager.pull(workDir)
        _uiState.value = _uiState.value.copy(outputMessage = result.output)
        refresh()
    }

    fun selectFile(path: String) = viewModelScope.launch(Dispatchers.IO) {
        val diff = GitManager.diff(workDir, path)
        _uiState.value = _uiState.value.copy(selectedFile = path, diffContent = diff)
    }

    fun initRepo() = viewModelScope.launch(Dispatchers.IO) {
        val name  = prefs.gitUserName.first()
        val email = prefs.gitUserEmail.first()
        GitManager.init(workDir, name, email)
        refresh()
    }

    // ── Branch operations ─────────────────────────────────────────────────────

    fun createBranch(name: String) = viewModelScope.launch(Dispatchers.IO) {
        val result = GitManager.createBranch(workDir, name)
        _uiState.value = _uiState.value.copy(
            outputMessage  = result.output,
            showBranchDialog = false
        )
        refresh()
    }

    fun checkoutBranch(name: String) = viewModelScope.launch(Dispatchers.IO) {
        val result = GitManager.checkoutBranch(workDir, name)
        _uiState.value = _uiState.value.copy(outputMessage = result.output)
        refresh()
    }

    fun deleteBranch(name: String) = viewModelScope.launch(Dispatchers.IO) {
        val result = GitManager.deleteBranch(workDir, name)
        _uiState.value = _uiState.value.copy(outputMessage = result.output)
        refresh()
    }

    // ── Clone ─────────────────────────────────────────────────────────────────

    fun cloneRepo(url: String, targetDir: File) = viewModelScope.launch(Dispatchers.IO) {
        _uiState.value = _uiState.value.copy(
            isLoading      = true,
            outputMessage  = "Cloning $url…",
            showCloneDialog = false
        )
        val result = GitManager.clone(url, targetDir)
        _uiState.value = _uiState.value.copy(
            isLoading     = false,
            outputMessage = if (result.success) "✅ Cloned to ${targetDir.absolutePath}" else "❌ ${result.output}"
        )
        if (result.success) {
            workDir = targetDir
            refresh()
        }
    }

    // ── UI toggles ─────────────────────────────────────────────────────────────

    fun showBranchDialog()  { _uiState.value = _uiState.value.copy(showBranchDialog  = true) }
    fun hideBranchDialog()  { _uiState.value = _uiState.value.copy(showBranchDialog  = false) }
    fun showCloneDialog()   { _uiState.value = _uiState.value.copy(showCloneDialog   = true) }
    fun hideCloneDialog()   { _uiState.value = _uiState.value.copy(showCloneDialog   = false) }
    fun clearOutput()       { _uiState.value = _uiState.value.copy(outputMessage     = "") }
}
