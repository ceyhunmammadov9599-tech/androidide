package com.androidide.presentation.main

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import android.os.Build
import com.androidide.core.agent.AgentFileTools
import com.androidide.core.permission.StoragePermissionHelper
import com.androidide.presentation.ai.AiChatScreen
import com.androidide.presentation.ai.AiViewModel
import com.androidide.presentation.editor.EditorScreen
import com.androidide.presentation.editor.EditorViewModel
import com.androidide.presentation.filetree.FileTreePanel
import com.androidide.presentation.filetree.FileTreeViewModel
import com.androidide.presentation.git.GitPanel
import com.androidide.presentation.git.GitViewModel
import com.androidide.presentation.settings.SettingsScreen
import com.androidide.presentation.settings.SettingsViewModel
import com.androidide.presentation.templates.NewProjectDialog
import com.androidide.presentation.templates.ProjectTemplate
import com.androidide.presentation.terminal.TerminalPanel
import com.androidide.presentation.terminal.TerminalViewModel
import com.androidide.presentation.theme.AndroidIDETheme
import com.androidide.presentation.theme.IDEColors
import dagger.hilt.android.AndroidEntryPoint
import java.io.File

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AndroidIDETheme {
                val hasPermission = remember {
                    mutableStateOf(StoragePermissionHelper.hasStoragePermission(this))
                }

                // Recheck permission every time the Activity resumes (e.g. returning from Settings)
                val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                        if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                            hasPermission.value = StoragePermissionHelper.hasStoragePermission(this@MainActivity)
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                if (hasPermission.value) {
                    IDELayout()
                } else {
                    PermissionScreen(
                        isAndroid11Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R,
                        onGrant = {
                            if (StoragePermissionHelper.needsManageStorageIntent()) {
                                val intent = StoragePermissionHelper.manageStorageSettingsIntent(this)
                                if (intent != null) startActivity(intent)
                            } else {
                                requestPermissions(
                                    StoragePermissionHelper.legacyPermissions(),
                                    100
                                )
                            }
                        },
                        onSkip = { hasPermission.value = true }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Recomposition happens via LifecycleEventObserver in Compose
    }

    // Legacy permission result handled via LifecycleEventObserver (ON_RESUME recheck)
}

enum class BottomTab { EDITOR, FILES, TERMINAL, AI, GIT, SETTINGS }

private fun Uri.toRealPath(): String? {
    val path = this.path ?: return null
    return when {
        path.startsWith("/tree/primary:")  -> "/storage/emulated/0/" + path.removePrefix("/tree/primary:")
        path.startsWith("/tree/home:")     -> "/storage/emulated/0/" + path.removePrefix("/tree/home:")
        path.contains("primary:")          -> "/storage/emulated/0/" + path.substringAfter("primary:")
        else                               -> path
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IDELayout() {
    val editorVm   : EditorViewModel   = hiltViewModel()
    val fileTreeVm : FileTreeViewModel = hiltViewModel()
    val terminalVm : TerminalViewModel = hiltViewModel()
    val aiVm       : AiViewModel       = hiltViewModel()
    val settingsVm : SettingsViewModel = hiltViewModel()
    val gitVm      : GitViewModel      = hiltViewModel()

    val editorState   by editorVm.uiState.collectAsState()
    val fileNodes     by fileTreeVm.nodes.collectAsState()
    val rootDir       by fileTreeVm.rootDir.collectAsState()
    val termState     by terminalVm.uiState.collectAsState()
    val aiState       by aiVm.uiState.collectAsState()
    val settingsState by settingsVm.uiState.collectAsState()
    val gitState      by gitVm.uiState.collectAsState()

    var activeTab         by remember { mutableStateOf(BottomTab.EDITOR) }
    var showMoreMenu      by remember { mutableStateOf(false) }
    var showNewProjectDlg by remember { mutableStateOf(false) }

    // ── Wire AI agent to terminal ─────────────────────────────────────────
    LaunchedEffect(Unit) {
        aiVm.terminalViewModel = terminalVm
    }

    // ── Project folder picker ─────────────────────────────────────────────
    val projectFolderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        val realPath = uri.toRealPath() ?: return@rememberLauncherForActivityResult
        val dir = File(realPath).also { it.mkdirs() }
        fileTreeVm.openDirectory(dir)
        terminalVm.setWorkingDir(dir)
        gitVm.setWorkDir(dir)
        activeTab = BottomTab.FILES
    }

    // ── Workspace folder picker ───────────────────────────────────────────
    val workspaceFolderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        val realPath = uri.toRealPath() ?: return@rememberLauncherForActivityResult
        settingsVm.onWorkspaceInputChanged(realPath)
        settingsVm.saveWorkspacePath()
        val dir = File(realPath).also { it.mkdirs() }
        fileTreeVm.openDirectory(dir)
        terminalVm.setWorkingDir(dir)
        gitVm.setWorkDir(dir)
    }

    // ── Auto-dismiss save status ──────────────────────────────────────────
    LaunchedEffect(editorState.statusMessage) {
        if (editorState.statusMessage != null) {
            kotlinx.coroutines.delay(1800)
            editorVm.clearStatus()
        }
    }

    // ── Agent wrote files → auto-refresh ─────────────────────────────────
    LaunchedEffect(aiState.agentWroteFiles, aiState.agentWorkspacePath) {
        if (aiState.agentWroteFiles && aiState.agentWorkspacePath.isNotBlank()) {
            val wsPath = aiState.agentWorkspacePath
            fileTreeVm.openWorkspaceAndRefresh(wsPath)
            val dir = File(wsPath)
            terminalVm.setWorkingDir(dir)
            gitVm.setWorkDir(dir)
            aiVm.onFileTreeRefreshed()
        }
    }

    Scaffold(
        containerColor = IDEColors.Background,
        topBar = {
            TopBar(
                projectName      = rootDir?.name ?: "AndroidIDE",
                activeFile       = editorState.activeTab?.name,
                isModified       = editorState.activeTab?.isModified == true,
                isSaving         = editorState.isSaving,
                statusMessage    = editorState.statusMessage,
                hasAiKey         = aiState.hasApiKey,
                gitBranch        = if (gitState.isRepo) gitState.branch else null,
                onSave           = { editorVm.saveActiveFile() },
                onSaveAll        = { editorVm.saveAllFiles() },
                onOpenFolder     = { projectFolderPicker.launch(null) },
                onNewProject     = { showNewProjectDlg = true },
                showMoreMenu     = showMoreMenu,
                onMenuToggle     = { showMoreMenu = !showMoreMenu },
                onMenuDismiss    = { showMoreMenu = false }
            )
        },
        bottomBar = {
            BottomNavBar(
                activeTab      = activeTab,
                onTabSelected  = { activeTab = it },
                modifiedCount  = editorState.tabs.count { it.isModified },
                hasAiKey       = aiState.hasApiKey,
                isTerminalBusy = termState.isRunning,
                gitChanges     = gitState.modified.size + gitState.staged.size + gitState.untracked.size
            )
        }
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding).imePadding()) {
            when (activeTab) {
                BottomTab.EDITOR -> EditorScreen(
                    uiState          = editorState,
                    onTabSelect      = { editorVm.selectTab(it) },
                    onTabClose       = { editorVm.closeTab(it) },
                    onContentChanged = { id, c -> editorVm.onContentChanged(id, c) },
                    onShowSearch     = { editorVm.showSearch() },
                    onHideSearch     = { editorVm.hideSearch() },
                    onSearchQuery    = { editorVm.onSearchQueryChanged(it) },
                    onReplaceText    = { editorVm.onReplaceTextChanged(it) },
                    onNextMatch      = { editorVm.nextMatch() },
                    onPrevMatch      = { editorVm.prevMatch() },
                    onToggleReplace  = { editorVm.toggleReplace() },
                    onReplaceCurrent = { editorVm.replaceCurrent() },
                    onReplaceAll     = { editorVm.replaceAll() },
                    modifier         = Modifier.fillMaxSize()
                )
                BottomTab.FILES -> FileTreePanel(
                    nodes          = fileNodes,
                    rootDir        = rootDir,
                    onFileClick    = { editorVm.openFile(it); activeTab = BottomTab.EDITOR },
                    onToggleExpand = { fileTreeVm.toggleExpand(it) },
                    onCreateFile   = { dir, name -> fileTreeVm.createFile(dir, name) },
                    onCreateDir    = { dir, name -> fileTreeVm.createDirectory(dir, name) },
                    onDeleteFile   = { fileTreeVm.deleteFile(it) },
                    onOpenFolder   = { projectFolderPicker.launch(null) },
                    modifier       = Modifier.fillMaxSize()
                )
                BottomTab.TERMINAL -> TerminalPanel(
                    uiState        = termState,
                    onInputChanged = { terminalVm.onInputChanged(it) },
                    onExecute      = { terminalVm.executeCommand() },
                    onHistoryUp    = { terminalVm.historyUp() },
                    onHistoryDown  = { terminalVm.historyDown() },
                    modifier       = Modifier.fillMaxSize()
                )
                BottomTab.AI -> AiChatScreen(
                    uiState            = aiState,
                    onInputChanged     = { aiVm.onInputChanged(it) },
                    onSend             = { aiVm.sendMessage() },
                    onStop             = { aiVm.stopAgent() },
                    onClearChat        = { aiVm.clearChat() },
                    onSwitchToTerminal = { activeTab = BottomTab.TERMINAL },
                    onRestoreSession   = { aiVm.restoreSession(it) },
                    onDeleteSession    = { aiVm.deleteSession(it) },
                    modifier           = Modifier.fillMaxSize()
                )
                BottomTab.GIT -> GitPanel(
                    uiState            = gitState,
                    onRefresh          = { gitVm.refresh() },
                    onStageFile        = { gitVm.stageFile(it) },
                    onUnstageFile      = { gitVm.unstageFile(it) },
                    onStageAll         = { gitVm.stageAll() },
                    onCommit           = { gitVm.commit(it) },
                    onPush             = { gitVm.push() },
                    onPull             = { gitVm.pull() },
                    onSelectFile       = { gitVm.selectFile(it) },
                    onInitRepo         = { gitVm.initRepo() },
                    onCreateBranch     = { gitVm.createBranch(it) },
                    onCheckoutBranch   = { gitVm.checkoutBranch(it) },
                    onDeleteBranch     = { gitVm.deleteBranch(it) },
                    onCloneRepo        = { url ->
                        val target = java.io.File(
                            aiState.workspacePath.ifBlank { "/sdcard" },
                            url.substringAfterLast('/').removeSuffix(".git")
                        )
                        gitVm.cloneRepo(url, target)
                    },
                    onShowBranchDialog = { gitVm.showBranchDialog() },
                    onHideBranchDialog = { gitVm.hideBranchDialog() },
                    onShowCloneDialog  = { gitVm.showCloneDialog() },
                    onHideCloneDialog  = { gitVm.hideCloneDialog() },
                    modifier           = Modifier.fillMaxSize()
                )
                BottomTab.SETTINGS -> SettingsScreen(
                    uiState               = settingsState,
                    onApiKeyChanged       = { settingsVm.onApiKeyChanged(it) },
                    onSaveApiKey          = { settingsVm.saveApiKey() },
                    onToggleShowApiKey    = { settingsVm.toggleShowApiKey() },
                    onModelChanged        = { settingsVm.setModel(it) },
                    onFontSizeChanged     = { settingsVm.setFontSize(it) },
                    onThemeChanged        = { settingsVm.setTheme(it) },
                    onWordWrapChanged     = { settingsVm.setWordWrap(it) },
                    onLineNumbersChanged  = { settingsVm.setLineNumbers(it) },
                    onAgentModeChanged    = { settingsVm.setAgentMode(it) },
                    onWorkspaceChanged    = { settingsVm.onWorkspaceInputChanged(it) },
                    onSaveWorkspace       = { settingsVm.saveWorkspacePath() },
                    onWorkspaceDownloads  = { settingsVm.setWorkspaceToDownloads() },
                    onWorkspaceDocuments  = { settingsVm.setWorkspaceToDocuments() },
                    onPickWorkspaceFolder = { workspaceFolderPicker.launch(null) },
                    onGitNameChanged      = { settingsVm.onGitNameChanged(it) },
                    onGitEmailChanged     = { settingsVm.onGitEmailChanged(it) },
                    onSaveGitSettings     = { settingsVm.saveGitSettings() },
                    onSshHostChanged      = { settingsVm.onSshHostChanged(it) },
                    onSshUserChanged      = { settingsVm.onSshUserChanged(it) },
                    onSshPortChanged      = { settingsVm.onSshPortChanged(it) },
                    onSaveSshSettings     = { settingsVm.saveSshSettings() },
                    onClearAgentMemory    = { settingsVm.clearAgentMemory() },
                    onAutoCompleteChanged = { settingsVm.setAutoComplete(it) },
                    modifier              = Modifier.fillMaxSize()
                )
            }
        }
    }

    // ── New Project Dialog ────────────────────────────────────────────────
    if (showNewProjectDlg) {
        NewProjectDialog(
            onDismiss = { showNewProjectDlg = false },
            onCreateProject = { template, projectName, packageName ->
                createProjectFromTemplate(
                    template    = template,
                    projectName = projectName,
                    packageName = packageName,
                    basePath    = settingsState.workspacePath,
                    onDone      = { dir ->
                        fileTreeVm.openDirectory(dir)
                        terminalVm.setWorkingDir(dir)
                        gitVm.setWorkDir(dir)
                        activeTab = BottomTab.FILES
                    }
                )
            }
        )
    }
}

// ── Create project from template ────────────────────────────────────────────
private fun createProjectFromTemplate(
    template    : ProjectTemplate,
    projectName : String,
    packageName : String,
    basePath    : String,
    onDone      : (File) -> Unit
) {
    val dir = File("$basePath/${projectName.replace(" ", "")}").also { it.mkdirs() }
    template.files.forEach { (path, content) ->
        val adjusted = content
            .replace("com.example.myapp", packageName)
            .replace("com.example.composeapp", packageName)
            .replace("com.example.mylib", packageName)
            .replace("MyApp", projectName)
            .replace("ComposeApp", projectName)
            .replace("MyLibrary", projectName)
        val result = AgentFileTools.writeFile(dir, path, adjusted)
        if (!result.success) android.util.Log.e("Template", result.message)
    }
    onDone(dir)
}

// ─── Top App Bar ────────────────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopBar(
    projectName  : String,
    activeFile   : String?,
    isModified   : Boolean,
    isSaving     : Boolean,
    statusMessage: String?,
    hasAiKey     : Boolean,
    gitBranch    : String?,
    onSave       : () -> Unit,
    onSaveAll    : () -> Unit,
    onOpenFolder : () -> Unit,
    onNewProject : () -> Unit,
    showMoreMenu : Boolean,
    onMenuToggle : () -> Unit,
    onMenuDismiss: () -> Unit
) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor    = IDEColors.ActivityBar,
            titleContentColor = IDEColors.TextPrimary
        ),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(
                        text       = if (activeFile != null) "${if (isModified) "● " else ""}$activeFile" else projectName,
                        fontSize   = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color      = IDEColors.TextPrimary
                    )
                    if (activeFile != null) {
                        Text(projectName, fontSize = 11.sp, color = IDEColors.TextMuted)
                    }
                }
                if (gitBranch != null) {
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = IDEColors.Primary.copy(alpha = 0.12f)
                    ) {
                        Text(" $gitBranch ",
                            color = IDEColors.Primary, fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                    }
                }
            }
        },
        navigationIcon = {
            Box(
                modifier = Modifier
                    .padding(start = 12.dp)
                    .size(32.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(IDEColors.Primary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Text("</>", color = IDEColors.Primary, fontSize = 10.sp,
                    fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
        },
        actions = {
            if (isSaving) {
                CircularProgressIndicator(
                    modifier    = Modifier.size(16.dp).padding(end = 4.dp),
                    color       = IDEColors.Cyan,
                    strokeWidth = 2.dp
                )
            } else if (statusMessage != null) {
                Text(statusMessage, color = IDEColors.Success, fontSize = 12.sp,
                    modifier = Modifier.padding(end = 8.dp))
            }

            if (!hasAiKey) {
                Icon(Icons.Default.Warning, "No AI key", tint = IDEColors.Warning,
                    modifier = Modifier.size(18.dp).padding(end = 4.dp))
            }

            if (activeFile != null) {
                IconButton(onClick = onSave) {
                    Icon(Icons.Default.Save, "Save", tint = IDEColors.TextSecondary)
                }
            }

            Box {
                IconButton(onClick = onMenuToggle) {
                    Icon(Icons.Default.MoreVert, "More", tint = IDEColors.TextSecondary)
                }
                DropdownMenu(
                    expanded         = showMoreMenu,
                    onDismissRequest = onMenuDismiss,
                    containerColor   = IDEColors.Surface
                ) {
                    DropdownMenuItem(
                        text        = { Text("New Project", color = IDEColors.TextPrimary) },
                        onClick     = { onMenuDismiss(); onNewProject() },
                        leadingIcon = { Icon(Icons.Default.Add, null, tint = IDEColors.Primary) }
                    )
                    DropdownMenuItem(
                        text        = { Text("Open Folder", color = IDEColors.TextPrimary) },
                        onClick     = { onMenuDismiss(); onOpenFolder() },
                        leadingIcon = { Icon(Icons.Default.FolderOpen, null, tint = IDEColors.Primary) }
                    )
                    DropdownMenuItem(
                        text        = { Text("Save All", color = IDEColors.TextPrimary) },
                        onClick     = { onMenuDismiss(); onSaveAll() },
                        leadingIcon = { Icon(Icons.Default.SaveAlt, null, tint = IDEColors.Primary) }
                    )
                }
            }
        }
    )
}

// ─── Bottom Navigation Bar ──────────────────────────────────────────────────
@Composable
private fun BottomNavBar(
    activeTab      : BottomTab,
    onTabSelected  : (BottomTab) -> Unit,
    modifiedCount  : Int,
    hasAiKey       : Boolean,
    isTerminalBusy : Boolean = false,
    gitChanges     : Int     = 0
) {
    NavigationBar(
        containerColor = IDEColors.ActivityBar,
        tonalElevation = 0.dp
    ) {
        data class TabItem(
            val tab   : BottomTab,
            val icon  : ImageVector,
            val label : String,
            val badge : String? = null
        )

        val tabs = listOf(
            TabItem(BottomTab.EDITOR,   Icons.Default.Code,        "Editor",
                if (modifiedCount > 0) "$modifiedCount" else null),
            TabItem(BottomTab.FILES,    Icons.Default.FolderOpen,  "Files"),
            TabItem(BottomTab.TERMINAL, Icons.Default.Terminal,    "Terminal",
                if (isTerminalBusy) "▶" else null),
            TabItem(BottomTab.AI,       Icons.Default.AutoAwesome, "AI",
                if (!hasAiKey) "!" else null),
            TabItem(BottomTab.GIT,      Icons.Default.AccountTree, "Git",
                if (gitChanges > 0) "$gitChanges" else null),
            TabItem(BottomTab.SETTINGS, Icons.Default.Settings,    "More")
        )

        tabs.forEach { item ->
            NavigationBarItem(
                selected = activeTab == item.tab,
                onClick  = { onTabSelected(item.tab) },
                icon = {
                    BadgedBox(badge = {
                        if (item.badge != null) {
                            Badge(containerColor = when (item.badge) {
                                "!" -> IDEColors.Warning
                                "▶" -> IDEColors.Cyan
                                else -> IDEColors.Primary
                            }) { Text(item.badge, fontSize = 9.sp) }
                        }
                    }) {
                        Icon(item.icon, item.label, modifier = Modifier.size(22.dp))
                    }
                },
                label = { Text(item.label, fontSize = 10.sp) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor   = IDEColors.Primary,
                    selectedTextColor   = IDEColors.Primary,
                    unselectedIconColor = IDEColors.TextMuted,
                    unselectedTextColor = IDEColors.TextMuted,
                    indicatorColor      = IDEColors.Primary.copy(alpha = 0.12f)
                )
            )
        }
    }
}
