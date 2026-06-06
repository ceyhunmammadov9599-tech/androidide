package com.androidide.presentation.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.androidide.domain.model.EditorTab
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

data class SearchState(
    val query       : String  = "",
    val replaceText : String  = "",
    val isVisible   : Boolean = false,
    val matchCount  : Int     = 0,
    val currentMatch: Int     = 0,
    val showReplace : Boolean = false
)

data class EditorUiState(
    val tabs          : List<EditorTab> = emptyList(),
    val activeTabId   : String?         = null,
    val isSaving      : Boolean         = false,
    val statusMessage : String?         = null,
    val search        : SearchState     = SearchState()
) {
    val activeTab: EditorTab? get() = tabs.find { it.id == activeTabId }
}

@HiltViewModel
class EditorViewModel @Inject constructor() : ViewModel() {

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    // ── File operations ───────────────────────────────────────────────────────

    fun openFile(file: File) {
        val existing = _uiState.value.tabs.find { it.file.absolutePath == file.absolutePath }
        if (existing != null) {
            _uiState.value = _uiState.value.copy(activeTabId = existing.id)
            return
        }
        viewModelScope.launch {
            // Read lazily — don't keep massive files fully in memory until opened
            val content = withContext(Dispatchers.IO) {
                runCatching {
                    // Cap at 512 KB to avoid OOM
                    val bytes = file.length()
                    if (bytes > 512 * 1024) {
                        "[File too large to display inline: ${bytes / 1024}KB]\n" +
                        file.bufferedReader().useLines { it.take(500).joinToString("\n") }
                    } else {
                        file.readText()
                    }
                }.getOrDefault("")
            }
            val tab = EditorTab(file = file, content = content)
            _uiState.value = _uiState.value.copy(
                tabs        = _uiState.value.tabs + tab,
                activeTabId = tab.id
            )
        }
    }

    fun closeTab(tabId: String) {
        val current  = _uiState.value
        val idx      = current.tabs.indexOfFirst { it.id == tabId }
        val newTabs  = current.tabs.filter { it.id != tabId }
        val newActive = when {
            current.activeTabId != tabId -> current.activeTabId
            newTabs.isEmpty()            -> null
            idx > 0                      -> newTabs[idx - 1].id
            else                         -> newTabs.first().id
        }
        _uiState.value = current.copy(tabs = newTabs, activeTabId = newActive)
    }

    fun selectTab(tabId: String) {
        _uiState.value = _uiState.value.copy(activeTabId = tabId)
    }

    fun onContentChanged(tabId: String, newContent: String) {
        _uiState.value = _uiState.value.copy(
            tabs = _uiState.value.tabs.map { tab ->
                if (tab.id == tabId) tab.copy(content = newContent, isModified = true) else tab
            }
        )
        // Update search match count if search is active
        if (_uiState.value.search.isVisible && _uiState.value.search.query.isNotBlank()) {
            updateSearchMatches(newContent)
        }
    }

    fun saveActiveFile() {
        val tab = _uiState.value.activeTab ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true)
            withContext(Dispatchers.IO) { runCatching { tab.file.writeText(tab.content) } }
            _uiState.value = _uiState.value.copy(
                isSaving      = false,
                statusMessage = "Saved",
                tabs = _uiState.value.tabs.map { t ->
                    if (t.id == tab.id) t.copy(isModified = false) else t
                }
            )
        }
    }

    fun saveAllFiles() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true)
            withContext(Dispatchers.IO) {
                _uiState.value.tabs.filter { it.isModified }.forEach { tab ->
                    runCatching { tab.file.writeText(tab.content) }
                }
            }
            _uiState.value = _uiState.value.copy(
                isSaving      = false,
                statusMessage = "All saved",
                tabs = _uiState.value.tabs.map { it.copy(isModified = false) }
            )
        }
    }

    fun renameTab(tabId: String, newName: String) {
        val tab = _uiState.value.tabs.find { it.id == tabId } ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val newFile = File(tab.file.parent, newName)
            val ok = tab.file.renameTo(newFile)
            if (ok) {
                _uiState.value = _uiState.value.copy(
                    tabs = _uiState.value.tabs.map { t ->
                        if (t.id == tabId) t.copy(file = newFile) else t
                    }
                )
            }
        }
    }

    fun clearStatus() {
        _uiState.value = _uiState.value.copy(statusMessage = null)
    }

    // ── Find & Replace ────────────────────────────────────────────────────────

    fun showSearch() {
        _uiState.value = _uiState.value.copy(
            search = _uiState.value.search.copy(isVisible = true)
        )
        // Count matches for current query
        val q = _uiState.value.search.query
        if (q.isNotBlank()) updateSearchMatches(_uiState.value.activeTab?.content ?: "")
    }

    fun hideSearch() {
        _uiState.value = _uiState.value.copy(
            search = SearchState()
        )
    }

    fun onSearchQueryChanged(q: String) {
        val content = _uiState.value.activeTab?.content ?: ""
        val count = if (q.isBlank()) 0
                    else Regex(Regex.escape(q), RegexOption.IGNORE_CASE).findAll(content).count()
        _uiState.value = _uiState.value.copy(
            search = _uiState.value.search.copy(
                query        = q,
                matchCount   = count,
                currentMatch = if (count > 0) 1 else 0
            )
        )
    }

    fun onReplaceTextChanged(r: String) {
        _uiState.value = _uiState.value.copy(
            search = _uiState.value.search.copy(replaceText = r)
        )
    }

    fun toggleReplace() {
        _uiState.value = _uiState.value.copy(
            search = _uiState.value.search.copy(
                showReplace = !_uiState.value.search.showReplace
            )
        )
    }

    fun nextMatch() {
        val s = _uiState.value.search
        if (s.matchCount == 0) return
        _uiState.value = _uiState.value.copy(
            search = s.copy(currentMatch = if (s.currentMatch >= s.matchCount) 1 else s.currentMatch + 1)
        )
    }

    fun prevMatch() {
        val s = _uiState.value.search
        if (s.matchCount == 0) return
        _uiState.value = _uiState.value.copy(
            search = s.copy(currentMatch = if (s.currentMatch <= 1) s.matchCount else s.currentMatch - 1)
        )
    }

    /** Replace current occurrence */
    fun replaceCurrent() {
        val tab = _uiState.value.activeTab ?: return
        val s   = _uiState.value.search
        if (s.query.isBlank()) return
        val regex = Regex(Regex.escape(s.query), RegexOption.IGNORE_CASE)
        var count  = 0
        val newContent = regex.replace(tab.content) { match ->
            count++
            if (count == s.currentMatch) s.replaceText else match.value
        }
        onContentChanged(tab.id, newContent)
    }

    /** Replace all occurrences */
    fun replaceAll() {
        val tab = _uiState.value.activeTab ?: return
        val s   = _uiState.value.search
        if (s.query.isBlank()) return
        val regex      = Regex(Regex.escape(s.query), RegexOption.IGNORE_CASE)
        val newContent = regex.replace(tab.content, s.replaceText)
        onContentChanged(tab.id, newContent)
    }

    private fun updateSearchMatches(content: String) {
        val q = _uiState.value.search.query
        val count = if (q.isBlank()) 0
                    else Regex(Regex.escape(q), RegexOption.IGNORE_CASE).findAll(content).count()
        _uiState.value = _uiState.value.copy(
            search = _uiState.value.search.copy(
                matchCount   = count,
                currentMatch = if (count > 0) _uiState.value.search.currentMatch.coerceAtLeast(1) else 0
            )
        )
    }
}
