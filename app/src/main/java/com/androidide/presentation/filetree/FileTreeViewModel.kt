package com.androidide.presentation.filetree

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.androidide.data.preferences.AppPreferences
import com.androidide.domain.model.FileNode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltViewModel
class FileTreeViewModel @Inject constructor(
    private val prefs: AppPreferences
) : ViewModel() {

    private val _nodes   = MutableStateFlow<List<FileNode>>(emptyList())
    val nodes: StateFlow<List<FileNode>> = _nodes.asStateFlow()

    private val _rootDir = MutableStateFlow<File?>(null)
    val rootDir: StateFlow<File?> = _rootDir.asStateFlow()

    init {
        // Auto-load workspace path on startup
        viewModelScope.launch {
            prefs.workspacePath.first().let { path ->
                if (path.isNotBlank()) {
                    val dir = File(path)
                    if (dir.exists() && dir.isDirectory) {
                        openDirectory(dir)
                    }
                }
            }
        }
    }

    fun openDirectory(dir: File) {
        _rootDir.value = dir
        _nodes.value = buildNodes(dir, 0)
        // Persist the opened path
        viewModelScope.launch {
            prefs.setWorkspacePath(dir.absolutePath)
        }
    }

    /** Refresh current directory — call this after agent writes files */
    fun refresh() {
        _rootDir.value?.let { dir ->
            if (dir.exists()) {
                _nodes.value = buildNodes(dir, 0)
            }
        }
    }

    /** Open workspace dir and refresh — called when agent finishes */
    fun openWorkspaceAndRefresh(workspacePath: String) {
        val dir = File(workspacePath)
        dir.mkdirs()
        openDirectory(dir)
    }

    fun toggleExpand(node: FileNode) {
        val current = _nodes.value.toMutableList()
        val idx = current.indexOfFirst { it.path == node.path }
        if (idx < 0) return

        if (node.isExpanded) {
            current[idx] = node.copy(isExpanded = false)
            val toRemove = current.drop(idx + 1).takeWhile { it.depth > node.depth }
            current.removeAll(toRemove.toSet())
        } else {
            current[idx] = node.copy(isExpanded = true)
            val children = buildNodes(node.file, node.depth + 1)
            current.addAll(idx + 1, children)
        }
        _nodes.value = current
    }

    fun createFile(parentDir: File, name: String): File? {
        val file = File(parentDir, name)
        return if (file.createNewFile()) {
            _rootDir.value?.let { openDirectory(it) }
            file
        } else null
    }

    fun createDirectory(parentDir: File, name: String): File? {
        val dir = File(parentDir, name)
        return if (dir.mkdir()) {
            _rootDir.value?.let { openDirectory(it) }
            dir
        } else null
    }

    fun deleteFile(file: File) {
        file.deleteRecursively()
        _rootDir.value?.let { openDirectory(it) }
    }

    fun renameFile(file: File, newName: String): File? {
        val renamed = File(file.parent, newName)
        return if (file.renameTo(renamed)) {
            _rootDir.value?.let { openDirectory(it) }
            renamed
        } else null
    }

    private fun buildNodes(dir: File, depth: Int): List<FileNode> {
        val entries = dir.listFiles() ?: return emptyList()
        return entries
            .sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() })
            .map { FileNode(file = it, depth = depth) }
    }
}
