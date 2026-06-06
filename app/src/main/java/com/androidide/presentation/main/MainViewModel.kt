package com.androidide.presentation.main

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import javax.inject.Inject

enum class PanelLayout { EDITOR_ONLY, WITH_FILETREE, WITH_TERMINAL, WITH_BOTH }
enum class ActivityBarItem { FILES, SEARCH, SETTINGS }

data class MainUiState(
    val openedFolder: File? = null,
    val layout: PanelLayout = PanelLayout.WITH_FILETREE,
    val activeActivityItem: ActivityBarItem = ActivityBarItem.FILES,
    val showStatusBar: Boolean = true
)

@HiltViewModel
class MainViewModel @Inject constructor() : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    fun onFolderOpened(dir: File) {
        _uiState.value = _uiState.value.copy(openedFolder = dir)
    }

    fun toggleFileTree() {
        val current = _uiState.value
        _uiState.value = current.copy(
            layout = when (current.layout) {
                PanelLayout.EDITOR_ONLY  -> PanelLayout.WITH_FILETREE
                PanelLayout.WITH_FILETREE -> PanelLayout.EDITOR_ONLY
                PanelLayout.WITH_TERMINAL -> PanelLayout.WITH_BOTH
                PanelLayout.WITH_BOTH    -> PanelLayout.WITH_TERMINAL
            }
        )
    }

    fun toggleTerminal() {
        val current = _uiState.value
        _uiState.value = current.copy(
            layout = when (current.layout) {
                PanelLayout.EDITOR_ONLY   -> PanelLayout.WITH_TERMINAL
                PanelLayout.WITH_FILETREE -> PanelLayout.WITH_BOTH
                PanelLayout.WITH_TERMINAL -> PanelLayout.EDITOR_ONLY
                PanelLayout.WITH_BOTH    -> PanelLayout.WITH_FILETREE
            }
        )
    }

    fun selectActivityItem(item: ActivityBarItem) {
        _uiState.value = _uiState.value.copy(activeActivityItem = item)
    }
}
