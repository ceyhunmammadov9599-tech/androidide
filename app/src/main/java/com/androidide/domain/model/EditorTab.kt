package com.androidide.domain.model

import java.io.File

data class EditorTab(
    val id: String = java.util.UUID.randomUUID().toString(),
    val file: File,
    val content: String = "",
    val isModified: Boolean = false
) {
    val name: String get() = file.name
    val extension: String get() = file.extension.lowercase()
}
