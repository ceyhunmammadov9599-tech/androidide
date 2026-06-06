package com.androidide.presentation.git

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidide.core.git.GitManager
import com.androidide.presentation.theme.IDEColors

data class GitUiState(
    val isRepo           : Boolean                     = false,
    val branch           : String                      = "",
    val modified         : List<String>                = emptyList(),
    val staged           : List<String>                = emptyList(),
    val untracked        : List<String>                = emptyList(),
    val log              : List<GitManager.CommitInfo> = emptyList(),
    val branches         : List<String>                = emptyList(),
    val diffContent      : String                      = "",
    val selectedFile     : String?                     = null,
    val isLoading        : Boolean                     = false,
    val message          : String                      = "",
    val lastCommit       : String                      = "",
    val ahead            : Int                         = 0,
    val behind           : Int                         = 0,
    val outputMessage    : String                      = "",
    val showBranchDialog : Boolean                     = false,
    val showCloneDialog  : Boolean                     = false
)

@Composable
fun GitPanel(
    uiState            : GitUiState,
    onRefresh          : () -> Unit,
    onStageFile        : (String) -> Unit,
    onUnstageFile      : (String) -> Unit,
    onStageAll         : () -> Unit,
    onCommit           : (String) -> Unit,
    onPush             : () -> Unit,
    onPull             : () -> Unit,
    onSelectFile       : (String) -> Unit,
    onInitRepo         : () -> Unit,
    onCreateBranch     : (String) -> Unit   = {},
    onCheckoutBranch   : (String) -> Unit   = {},
    onDeleteBranch     : (String) -> Unit   = {},
    onCloneRepo        : (String) -> Unit   = {},
    onShowBranchDialog : () -> Unit         = {},
    onHideBranchDialog : () -> Unit         = {},
    onShowCloneDialog  : () -> Unit         = {},
    onHideCloneDialog  : () -> Unit         = {},
    modifier           : Modifier           = Modifier
) {
    var commitMsg      by remember { mutableStateOf("") }
    var showLog        by remember { mutableStateOf(false) }
    var showDiff       by remember { mutableStateOf(false) }
    var newBranchName  by remember { mutableStateOf("") }
    var cloneUrl       by remember { mutableStateOf("") }

    // ── Branch Dialog ─────────────────────────────────────────────────────────
    if (uiState.showBranchDialog) {
        AlertDialog(
            onDismissRequest = onHideBranchDialog,
            containerColor   = IDEColors.Surface,
            title = {
                Text("Create Branch", color = IDEColors.TextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value         = newBranchName,
                        onValueChange = { newBranchName = it },
                        label         = { Text("Branch name", color = IDEColors.TextMuted) },
                        singleLine    = true,
                        colors        = OutlinedTextFieldDefaults.colors(
                            focusedTextColor    = IDEColors.TextPrimary,
                            unfocusedTextColor  = IDEColors.TextPrimary,
                            focusedBorderColor  = IDEColors.Primary,
                            unfocusedBorderColor= IDEColors.Border
                        )
                    )
                    if (uiState.branches.isNotEmpty()) {
                        Text("Existing branches:", color = IDEColors.TextMuted, fontSize = 11.sp)
                        uiState.branches.forEach { b ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable { onCheckoutBranch(b) }
                                    .padding(6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AccountTree, null,
                                        tint = if (b == uiState.branch) IDEColors.Primary else IDEColors.TextMuted,
                                        modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(b,
                                        color    = if (b == uiState.branch) IDEColors.Primary else IDEColors.TextPrimary,
                                        fontSize = 13.sp,
                                        fontFamily = FontFamily.Monospace)
                                }
                                if (b != uiState.branch) {
                                    IconButton(onClick = { onDeleteBranch(b) },
                                        modifier = Modifier.size(24.dp)) {
                                        Icon(Icons.Default.Delete, null,
                                            tint = IDEColors.TextMuted, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newBranchName.isNotBlank()) {
                        onCreateBranch(newBranchName)
                        newBranchName = ""
                    }
                }) { Text("Create", color = IDEColors.Primary) }
            },
            dismissButton = {
                TextButton(onClick = onHideBranchDialog) {
                    Text("Cancel", color = IDEColors.TextMuted)
                }
            }
        )
    }

    // ── Clone Dialog ──────────────────────────────────────────────────────────
    if (uiState.showCloneDialog) {
        AlertDialog(
            onDismissRequest = onHideCloneDialog,
            containerColor   = IDEColors.Surface,
            title = {
                Text("Clone Repository", color = IDEColors.TextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                OutlinedTextField(
                    value         = cloneUrl,
                    onValueChange = { cloneUrl = it },
                    label         = { Text("Repository URL", color = IDEColors.TextMuted) },
                    placeholder   = { Text("https://github.com/user/repo.git", color = IDEColors.TextMuted, fontSize = 12.sp) },
                    singleLine    = true,
                    colors        = OutlinedTextFieldDefaults.colors(
                        focusedTextColor    = IDEColors.TextPrimary,
                        unfocusedTextColor  = IDEColors.TextPrimary,
                        focusedBorderColor  = IDEColors.Primary,
                        unfocusedBorderColor= IDEColors.Border
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (cloneUrl.isNotBlank()) {
                        onCloneRepo(cloneUrl)
                        cloneUrl = ""
                    }
                }) { Text("Clone", color = IDEColors.Primary) }
            },
            dismissButton = {
                TextButton(onClick = onHideCloneDialog) {
                    Text("Cancel", color = IDEColors.TextMuted)
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(IDEColors.Background)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(IDEColors.ActivityBar)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AccountTree, null,
                    tint = IDEColors.Primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Git", color = IDEColors.TextPrimary,
                    fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                if (uiState.isRepo) {
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = IDEColors.Primary.copy(alpha = 0.15f)
                    ) {
                        Text(" ${uiState.branch} ",
                            color    = IDEColors.Primary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                    }
                }
            }
            Row {
                if (uiState.isLoading) {
                    CircularProgressIndicator(Modifier.size(16.dp), color = IDEColors.Cyan, strokeWidth = 2.dp)
                }
                IconButton(onClick = onRefresh, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Refresh, "Refresh",
                        tint = IDEColors.TextMuted, modifier = Modifier.size(18.dp))
                }
            }
        }

        if (!uiState.isRepo) {
            // Not a git repo
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.AccountTree, null,
                    tint = IDEColors.TextMuted, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(12.dp))
                Text("Not a Git repository", color = IDEColors.TextMuted, fontSize = 14.sp)
                Spacer(Modifier.height(4.dp))
                Text("Initialize one to start tracking changes",
                    color = IDEColors.TextMuted.copy(alpha = 0.6f), fontSize = 12.sp)
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = onInitRepo,
                    colors  = ButtonDefaults.buttonColors(containerColor = IDEColors.Primary)
                ) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("git init")
                }
            }
            return@Column
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            // Push/Pull row
            if (uiState.ahead > 0 || uiState.behind > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(IDEColors.Warning.copy(alpha = 0.1f))
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (uiState.ahead > 0) {
                        Text("↑ ${uiState.ahead} ahead", color = IDEColors.Success, fontSize = 12.sp)
                    }
                    if (uiState.behind > 0) {
                        Text("↓ ${uiState.behind} behind", color = IDEColors.Warning, fontSize = 12.sp)
                    }
                }
            }

            // Last commit
            if (uiState.lastCommit.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Commit, null,
                        tint = IDEColors.TextMuted, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(uiState.lastCommit,
                        color = IDEColors.TextMuted, fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.weight(1f))
                }
            }

            HorizontalDivider(color = IDEColors.Border, modifier = Modifier.padding(horizontal = 12.dp))

            // ── Commit section ─────────────────────────────────────────────
            Column(modifier = Modifier.padding(12.dp)) {
                Text("Commit", color = IDEColors.TextSecondary,
                    fontSize = 11.sp, letterSpacing = 0.5.sp,
                    modifier = Modifier.padding(bottom = 6.dp))

                OutlinedTextField(
                    value         = commitMsg,
                    onValueChange = { commitMsg = it },
                    placeholder   = { Text("Commit message…", color = IDEColors.TextMuted, fontSize = 13.sp) },
                    modifier      = Modifier.fillMaxWidth(),
                    colors        = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor   = IDEColors.Primary,
                        unfocusedBorderColor = IDEColors.Border,
                        focusedTextColor     = IDEColors.TextPrimary,
                        unfocusedTextColor   = IDEColors.TextPrimary,
                        cursorColor          = IDEColors.Primary
                    ),
                    singleLine = true,
                    textStyle  = androidx.compose.ui.text.TextStyle(
                        fontSize   = 13.sp,
                        fontFamily = FontFamily.Monospace
                    )
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onStageAll,
                        modifier = Modifier.weight(1f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, IDEColors.Border)
                    ) {
                        Text("Stage All", color = IDEColors.TextSecondary, fontSize = 12.sp)
                    }
                    Button(
                        onClick = { if (commitMsg.isNotBlank()) { onCommit(commitMsg); commitMsg = "" } },
                        modifier = Modifier.weight(1f),
                        colors   = ButtonDefaults.buttonColors(containerColor = IDEColors.Primary),
                        enabled  = commitMsg.isNotBlank() && uiState.staged.isNotEmpty()
                    ) {
                        Icon(Icons.Default.Check, null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Commit", fontSize = 12.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp)) {
                    OutlinedButton(
                        onClick  = onPull,
                        modifier = Modifier.weight(1f),
                        border   = androidx.compose.foundation.BorderStroke(1.dp, IDEColors.Border)
                    ) {
                        Icon(Icons.Default.Download, null, modifier = Modifier.size(14.dp),
                            tint = IDEColors.Cyan)
                        Spacer(Modifier.width(4.dp))
                        Text("Pull", color = IDEColors.Cyan, fontSize = 12.sp)
                    }
                    Button(
                        onClick = onPush,
                        modifier = Modifier.weight(1f),
                        colors   = ButtonDefaults.buttonColors(containerColor = IDEColors.Cyan.copy(alpha = 0.2f)),
                        elevation = ButtonDefaults.buttonElevation(0.dp)
                    ) {
                        Icon(Icons.Default.Upload, null, modifier = Modifier.size(14.dp),
                            tint = IDEColors.Cyan)
                        Spacer(Modifier.width(4.dp))
                        Text("Push", color = IDEColors.Cyan, fontSize = 12.sp)
                    }
                }
                // Branch + Clone buttons
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp)) {
                    OutlinedButton(
                        onClick  = onShowBranchDialog,
                        modifier = Modifier.weight(1f),
                        border   = androidx.compose.foundation.BorderStroke(1.dp, IDEColors.Border)
                    ) {
                        Icon(Icons.Default.AccountTree, null, modifier = Modifier.size(14.dp),
                            tint = IDEColors.TextSecondary)
                        Spacer(Modifier.width(4.dp))
                        Text("Branch", color = IDEColors.TextSecondary, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick  = onShowCloneDialog,
                        modifier = Modifier.weight(1f),
                        border   = androidx.compose.foundation.BorderStroke(1.dp, IDEColors.Border)
                    ) {
                        Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(14.dp),
                            tint = IDEColors.TextSecondary)
                        Spacer(Modifier.width(4.dp))
                        Text("Clone", color = IDEColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            }

            HorizontalDivider(color = IDEColors.Border, modifier = Modifier.padding(horizontal = 12.dp))

            // ── Staged files ───────────────────────────────────────────────
            if (uiState.staged.isNotEmpty()) {
                FileSection("Staged Changes", uiState.staged, IDEColors.Success,
                    onAction = onUnstageFile, actionLabel = "−")
            }

            // ── Modified files ─────────────────────────────────────────────
            if (uiState.modified.isNotEmpty()) {
                FileSection("Changes", uiState.modified, IDEColors.Warning,
                    onAction = onStageFile, actionLabel = "+",
                    onSelect = onSelectFile)
            }

            // ── Untracked files ────────────────────────────────────────────
            if (uiState.untracked.isNotEmpty()) {
                FileSection("Untracked", uiState.untracked, IDEColors.TextMuted,
                    onAction = onStageFile, actionLabel = "+")
            }

            // ── Diff viewer ────────────────────────────────────────────────
            if (uiState.diffContent.isNotBlank()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                            .background(IDEColors.SurfaceVariant)
                            .clickable { showDiff = !showDiff }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Diff: ${uiState.selectedFile ?: ""}",
                            color = IDEColors.TextSecondary, fontSize = 12.sp)
                        Icon(
                            if (showDiff) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            null, tint = IDEColors.TextMuted, modifier = Modifier.size(16.dp)
                        )
                    }
                    AnimatedVisibility(showDiff) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                                .background(Color(0xFF0C0C0C))
                                .padding(8.dp)
                        ) {
                            Text(uiState.diffContent,
                                color      = IDEColors.TextPrimary,
                                fontSize   = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                lineHeight = 16.sp)
                        }
                    }
                }
            }

            // ── Commit log ─────────────────────────────────────────────────
            if (uiState.log.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showLog = !showLog }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("COMMIT HISTORY",
                        color = IDEColors.TextMuted, fontSize = 11.sp, letterSpacing = 0.5.sp)
                    Icon(
                        if (showLog) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        null, tint = IDEColors.TextMuted, modifier = Modifier.size(16.dp)
                    )
                }
                AnimatedVisibility(showLog) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp)) {
                        uiState.log.forEach { commit ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(commit.hash,
                                    color      = IDEColors.Cyan,
                                    fontSize   = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    modifier   = Modifier.width(60.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(commit.message,
                                        color    = IDEColors.TextPrimary,
                                        fontSize = 12.sp,
                                        maxLines = 1)
                                    Text("${commit.author} · ${commit.date}",
                                        color    = IDEColors.TextMuted,
                                        fontSize = 10.sp)
                                }
                            }
                            HorizontalDivider(color = IDEColors.Border.copy(alpha = 0.3f))
                        }
                    }
                }
            }

            // ── Output message ───────────────────────────────────────────────
            if (uiState.outputMessage.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(IDEColors.Surface)
                        .padding(10.dp)
                ) {
                    Text(
                        uiState.outputMessage,
                        color      = IDEColors.TextSecondary,
                        fontSize   = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines   = 6
                    )
                }
            }

            Spacer(Modifier.height(80.dp))
        }
    }
}

@Composable
private fun FileSection(
    title       : String,
    files       : List<String>,
    color       : Color,
    onAction    : (String) -> Unit,
    actionLabel : String,
    onSelect    : ((String) -> Unit)? = null
) {
    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
        Text(title.uppercase(),
            color = color.copy(alpha = 0.8f), fontSize = 10.sp,
            letterSpacing = 0.5.sp,
            modifier = Modifier.padding(bottom = 4.dp))
        files.forEach { file ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .then(if (onSelect != null) Modifier.clickable { onSelect(file) } else Modifier)
                    .padding(vertical = 4.dp, horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.InsertDriveFile, null,
                        tint     = color.copy(alpha = 0.6f),
                        modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(file, color = IDEColors.TextPrimary,
                        fontSize = 12.sp, fontFamily = FontFamily.Monospace,
                        maxLines = 1)
                }
                Surface(
                    onClick = { onAction(file) },
                    shape   = RoundedCornerShape(4.dp),
                    color   = color.copy(alpha = 0.15f),
                    modifier = Modifier.size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(actionLabel, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
