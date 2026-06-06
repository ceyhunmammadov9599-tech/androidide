package com.androidide.presentation.filetree

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidide.domain.model.FileNode
import com.androidide.presentation.theme.IDEColors
import java.io.File

@Composable
fun FileTreePanel(
    nodes: List<FileNode>,
    rootDir: File?,
    onFileClick: (File) -> Unit,
    onToggleExpand: (FileNode) -> Unit,
    onCreateFile: (File, String) -> Unit,
    onCreateDir: (File, String) -> Unit,
    onDeleteFile: (File) -> Unit,
    onOpenFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf<Pair<File, Boolean>?>(null) }
    var contextMenuNode by remember { mutableStateOf<FileNode?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(IDEColors.FileTreeBg)
    ) {
        // ── Header ────────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "FILES",
                    color = IDEColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )
                if (rootDir != null) {
                    Text(
                        text = rootDir.name,
                        color = IDEColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (rootDir != null) {
                    // New file
                    FilledTonalIconButton(
                        onClick = { showCreateDialog = rootDir to false },
                        modifier = Modifier.size(36.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = IDEColors.SurfaceVariant
                        )
                    ) {
                        Icon(Icons.Default.Add, "New File", tint = IDEColors.TextPrimary, modifier = Modifier.size(18.dp))
                    }
                    // New folder
                    FilledTonalIconButton(
                        onClick = { showCreateDialog = rootDir to true },
                        modifier = Modifier.size(36.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = IDEColors.SurfaceVariant
                        )
                    ) {
                        Icon(Icons.Default.CreateNewFolder, "New Folder", tint = IDEColors.TextPrimary, modifier = Modifier.size(18.dp))
                    }
                }
                // Open folder button
                FilledTonalIconButton(
                    onClick = onOpenFolder,
                    modifier = Modifier.size(36.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = IDEColors.Primary.copy(alpha = 0.2f)
                    )
                ) {
                    Icon(Icons.Default.FolderOpen, "Open Folder", tint = IDEColors.Primary, modifier = Modifier.size(18.dp))
                }
            }
        }

        HorizontalDivider(color = IDEColors.Border, thickness = 0.5.dp)

        // ── Content ───────────────────────────────────────────────────────
        if (nodes.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.FolderOpen,
                        contentDescription = null,
                        tint = IDEColors.TextMuted,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("No folder open", color = IDEColors.TextMuted, fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    FilledTonalButton(
                        onClick = onOpenFolder,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = IDEColors.Primary.copy(alpha = 0.15f)
                        )
                    ) {
                        Icon(Icons.Default.FolderOpen, null, tint = IDEColors.Primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Folder", color = IDEColors.Primary, fontSize = 13.sp)
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(nodes, key = { it.path }) { node ->
                    FileTreeItem(
                        node          = node,
                        onClick       = {
                            if (node.isDirectory) onToggleExpand(node)
                            else onFileClick(node.file)
                        },
                        onLongClick   = { contextMenuNode = node }
                    )
                }
            }
        }
    }

    // ── Create dialog ─────────────────────────────────────────────────────
    showCreateDialog?.let { (parentDir, isDir) ->
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = null },
            containerColor   = IDEColors.SurfaceVariant,
            title = {
                Text(
                    if (isDir) "New Folder" else "New File",
                    color = IDEColors.TextPrimary
                )
            },
            text = {
                OutlinedTextField(
                    value         = name,
                    onValueChange = { name = it },
                    placeholder   = { Text(if (isDir) "folder-name" else "File.kt") },
                    singleLine    = true,
                    colors        = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor   = IDEColors.Primary,
                        unfocusedBorderColor = IDEColors.Border,
                        cursorColor          = IDEColors.Primary,
                        focusedTextColor     = IDEColors.TextPrimary,
                        unfocusedTextColor   = IDEColors.TextPrimary
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            if (isDir) onCreateDir(parentDir, name)
                            else onCreateFile(parentDir, name)
                        }
                        showCreateDialog = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IDEColors.Primary)
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = null }) {
                    Text("Cancel", color = IDEColors.TextSecondary)
                }
            }
        )
    }

    // ── Context menu ──────────────────────────────────────────────────────
    contextMenuNode?.let { node ->
        AlertDialog(
            onDismissRequest = { contextMenuNode = null },
            containerColor   = IDEColors.SurfaceVariant,
            title = {
                Text(node.name, color = IDEColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (node.isDirectory) {
                        OutlinedButton(
                            onClick = { showCreateDialog = node.file to false; contextMenuNode = null },
                            modifier = Modifier.fillMaxWidth(),
                            border = ButtonDefaults.outlinedButtonBorder.copy()
                        ) { Text("New File Here", color = IDEColors.TextPrimary) }
                        OutlinedButton(
                            onClick = { showCreateDialog = node.file to true; contextMenuNode = null },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("New Folder Here", color = IDEColors.TextPrimary) }
                    }
                    Button(
                        onClick = { onDeleteFile(node.file); contextMenuNode = null },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = IDEColors.Error.copy(alpha = 0.15f))
                    ) {
                        Icon(Icons.Default.Delete, null, tint = IDEColors.Error, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Delete", color = IDEColors.Error)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { contextMenuNode = null }) {
                    Text("Cancel", color = IDEColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun FileTreeItem(
    node: FileNode,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val indent = (node.depth * 20).dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                onClick      = onClick,
                onClickLabel = node.name
            )
            .padding(start = 12.dp + indent, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Arrow for directories
        if (node.isDirectory) {
            Icon(
                imageVector  = if (node.isExpanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowRight,
                contentDescription = null,
                tint         = IDEColors.TextMuted,
                modifier     = Modifier.size(16.dp)
            )
        } else {
            Spacer(Modifier.width(16.dp))
        }
        Spacer(Modifier.width(4.dp))

        // File/folder icon
        Icon(
            imageVector      = if (node.isDirectory) {
                if (node.isExpanded) Icons.Default.FolderOpen else Icons.Default.Folder
            } else fileIcon(node.extension),
            contentDescription = null,
            tint             = if (node.isDirectory) IDEColors.FolderColor else fileIconColor(node.extension),
            modifier         = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))

        // Name
        Text(
            text     = node.name,
            color    = IDEColors.TextPrimary,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        // Long-press button (3 dots)
        IconButton(
            onClick  = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onLongClick() },
            modifier = Modifier.size(28.dp)
        ) {
            Icon(Icons.Default.MoreVert, "Options", tint = IDEColors.TextMuted, modifier = Modifier.size(14.dp))
        }
    }
}

private fun fileIcon(ext: String) = when (ext) {
    "kt", "kts"  -> Icons.Default.Code
    "java"        -> Icons.Default.Code
    "py"          -> Icons.Default.Code
    "xml"         -> Icons.Default.Code
    "json"        -> Icons.Default.DataObject
    "md"          -> Icons.Default.Description
    "gradle"      -> Icons.Default.Build
    "txt"         -> Icons.Default.TextSnippet
    else          -> Icons.Default.InsertDriveFile
}

private fun fileIconColor(ext: String) = when (ext) {
    "kt", "kts"  -> Color(0xFF7F52FF)
    "java"        -> Color(0xFFE76F00)
    "py"          -> Color(0xFF3572A5)
    "xml"         -> Color(0xFFE44D26)
    "json"        -> Color(0xFFDCDCAA)
    "md"          -> Color(0xFF4EC9B0)
    else          -> IDEColors.TextSecondary
}
