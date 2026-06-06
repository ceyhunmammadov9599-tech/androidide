package com.androidide.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidide.data.ai.GeminiModel
import com.androidide.presentation.theme.IDEColors

@Composable
fun SettingsScreen(
    uiState               : SettingsUiState,
    onApiKeyChanged       : (String) -> Unit,
    onSaveApiKey          : () -> Unit,
    onToggleShowApiKey    : () -> Unit,
    onModelChanged        : (GeminiModel) -> Unit,
    onFontSizeChanged     : (Int) -> Unit,
    onThemeChanged        : (String) -> Unit,
    onWordWrapChanged     : (Boolean) -> Unit,
    onLineNumbersChanged  : (Boolean) -> Unit,
    onAgentModeChanged    : (Boolean) -> Unit,
    onWorkspaceChanged    : (String) -> Unit,
    onSaveWorkspace       : () -> Unit,
    onWorkspaceDownloads  : () -> Unit,
    onWorkspaceDocuments  : () -> Unit,
    onPickWorkspaceFolder : () -> Unit,
    onGitNameChanged      : (String) -> Unit = {},
    onGitEmailChanged     : (String) -> Unit = {},
    onSaveGitSettings     : () -> Unit = {},
    onSshHostChanged      : (String) -> Unit = {},
    onSshUserChanged      : (String) -> Unit = {},
    onSshPortChanged      : (Int) -> Unit = {},
    onSaveSshSettings     : () -> Unit = {},
    onClearAgentMemory    : () -> Unit = {},
    onAutoCompleteChanged : (Boolean) -> Unit = {},
    modifier              : Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(IDEColors.Background)
            .verticalScroll(rememberScrollState())
    ) {
        // ── Header ─────────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(IDEColors.ActivityBar)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Settings, null, tint = IDEColors.Primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text("Settings", color = IDEColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
        HorizontalDivider(color = IDEColors.Border)
        Spacer(Modifier.height(12.dp))

        // ══════════════════════════════════════════════════════════════════
        // 1. AGENT WORKSPACE
        // ══════════════════════════════════════════════════════════════════
        SectionHeader(Icons.Default.FolderOpen, "Agent Workspace", "Directory where the AI agent creates files")

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(IDEColors.Surface)
                .padding(16.dp)
        ) {
            // Agent mode toggle
            Row(
                modifier              = Modifier.fillMaxWidth(),
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Agent Mode", color = IDEColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(
                        if (uiState.agentMode) "AI creates/edits files automatically" else "AI responds with text only",
                        color = IDEColors.TextMuted, fontSize = 12.sp
                    )
                }
                Switch(
                    checked         = uiState.agentMode,
                    onCheckedChange = onAgentModeChanged,
                    colors          = SwitchDefaults.colors(
                        checkedThumbColor   = Color.White,
                        checkedTrackColor   = IDEColors.Cyan,
                        uncheckedTrackColor = IDEColors.SurfaceVariant
                    )
                )
            }

            if (uiState.agentMode) {
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = IDEColors.Border.copy(alpha = 0.5f))
                Spacer(Modifier.height(14.dp))

                Text("Workspace Path", color = IDEColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Agent will create all files in this directory",
                    color = IDEColors.TextMuted, fontSize = 11.sp
                )
                Spacer(Modifier.height(12.dp))

                // ── Current path display ──────────────────────────────────
                val displayPath = uiState.workspacePath.ifBlank { "Not set" }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(IDEColors.Background)
                        .border(1.dp, IDEColors.Border, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Folder,
                        null,
                        tint     = IDEColors.Cyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        displayPath,
                        color      = if (uiState.workspacePath.isBlank()) IDEColors.TextMuted else IDEColors.Cyan,
                        fontSize   = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier   = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(12.dp))

                // ── Primary: Browse button ────────────────────────────────
                Button(
                    onClick  = onPickWorkspaceFolder,
                    modifier = Modifier.fillMaxWidth(),
                    colors   = ButtonDefaults.buttonColors(containerColor = IDEColors.Cyan),
                    shape    = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.FolderOpen, null, tint = Color.Black, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Browse & Select Folder", color = Color.Black, fontWeight = FontWeight.SemiBold)
                }

                Spacer(Modifier.height(10.dp))

                // ── Quick shortcuts ───────────────────────────────────────
                Text("Quick shortcuts:", color = IDEColors.TextMuted, fontSize = 11.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickPathButton("📁 Storage/AndroidIDE", onClick = onWorkspaceDownloads)
                    QuickPathButton("📄 Documents/AndroidIDE", onClick = onWorkspaceDocuments)
                }

                Spacer(Modifier.height(10.dp))

                // Saved indicator
                if (uiState.workspaceSaved) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CheckCircle, null, tint = IDEColors.Success, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Workspace path saved!", color = IDEColors.Success, fontSize = 13.sp)
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // ══════════════════════════════════════════════════════════════════
        // 2. AI / GEMINI
        // ══════════════════════════════════════════════════════════════════
        SectionHeader(Icons.Default.Psychology, "AI Settings", "Gemini API & model")

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(IDEColors.Surface)
                .padding(16.dp)
        ) {
            Text("Gemini API Key", color = IDEColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Text("Get a free key at aistudio.google.com/app/apikey", color = IDEColors.TextMuted, fontSize = 11.sp)
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value         = uiState.geminiApiKey,
                onValueChange = onApiKeyChanged,
                placeholder   = { Text("AIzaSy…", color = IDEColors.TextMuted) },
                singleLine    = true,
                visualTransformation = if (uiState.showApiKey)
                    VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = onToggleShowApiKey) {
                        Icon(
                            if (uiState.showApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            null, tint = IDEColors.TextMuted
                        )
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor   = IDEColors.Primary,
                    unfocusedBorderColor = IDEColors.Border,
                    cursorColor          = IDEColors.Primary,
                    focusedTextColor     = IDEColors.TextPrimary,
                    unfocusedTextColor   = IDEColors.TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier              = Modifier.fillMaxWidth()
            ) {
                if (uiState.isSaved) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CheckCircle, null, tint = IDEColors.Success, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Saved!", color = IDEColors.Success, fontSize = 13.sp)
                    }
                } else Spacer(Modifier.width(1.dp))

                Button(
                    onClick = onSaveApiKey,
                    enabled = uiState.geminiApiKey.isNotBlank(),
                    colors  = ButtonDefaults.buttonColors(containerColor = IDEColors.Primary)
                ) {
                    Icon(Icons.Default.Save, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save API Key")
                }
            }

            HorizontalDivider(color = IDEColors.Border.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 14.dp))

            Text("AI Model", color = IDEColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(10.dp))
            GeminiModel.values().forEach { model ->
                ModelCard(
                    model    = model,
                    selected = uiState.selectedModel == model,
                    onClick  = { onModelChanged(model) }
                )
                Spacer(Modifier.height(8.dp))
            }
        }

        Spacer(Modifier.height(16.dp))

        // ══════════════════════════════════════════════════════════════════
        // 3. EDITOR
        // ══════════════════════════════════════════════════════════════════
        SectionHeader(Icons.Default.Code, "Editor", "Appearance & behaviour")

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(IDEColors.Surface)
        ) {
            Row(
                modifier              = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Font Size", color = IDEColors.TextPrimary, fontSize = 14.sp)
                    Text("${uiState.fontSize}sp", color = IDEColors.TextMuted, fontSize = 12.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilledTonalIconButton(
                        onClick  = { onFontSizeChanged(uiState.fontSize - 1) },
                        modifier = Modifier.size(32.dp),
                        enabled  = uiState.fontSize > 10
                    ) { Text("−", fontSize = 16.sp, color = IDEColors.TextPrimary) }
                    Text(
                        "${uiState.fontSize}",
                        color      = IDEColors.Primary,
                        fontSize   = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier   = Modifier.width(32.dp),
                        textAlign  = TextAlign.Center
                    )
                    FilledTonalIconButton(
                        onClick  = { onFontSizeChanged(uiState.fontSize + 1) },
                        modifier = Modifier.size(32.dp),
                        enabled  = uiState.fontSize < 24
                    ) { Text("+", fontSize = 16.sp, color = IDEColors.TextPrimary) }
                }
            }

            HorizontalDivider(color = IDEColors.Border.copy(alpha = 0.5f), modifier = Modifier.padding(horizontal = 16.dp))
            ToggleSetting("Word Wrap", "Wrap long lines", uiState.wordWrap, onWordWrapChanged)
            HorizontalDivider(color = IDEColors.Border.copy(alpha = 0.5f), modifier = Modifier.padding(horizontal = 16.dp))
            ToggleSetting("Line Numbers", "Show line numbers in gutter", uiState.lineNumbers, onLineNumbersChanged)
        }

        Spacer(Modifier.height(16.dp))

        // ══════════════════════════════════════════════════════════════════
        // 4. THEME
        // ══════════════════════════════════════════════════════════════════
        SectionHeader(Icons.Default.Palette, "Theme", "Color scheme")

        Row(
            modifier              = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ThemeCard("Dark",   "DARK",   Color(0xFF1E1E1E), Color(0xFF007ACC), uiState.theme == "DARK",   { onThemeChanged("DARK") },   Modifier.weight(1f))
            ThemeCard("Amoled", "AMOLED", Color(0xFF000000), Color(0xFF00FFD1), uiState.theme == "AMOLED", { onThemeChanged("AMOLED") }, Modifier.weight(1f))
            ThemeCard("Light",  "LIGHT",  Color(0xFFF5F5F5), Color(0xFF0078D4), uiState.theme == "LIGHT",  { onThemeChanged("LIGHT") },  Modifier.weight(1f))
        }

        Spacer(Modifier.height(16.dp))

        // About
        Column(
            modifier            = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(12.dp)).background(IDEColors.Surface).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("</> AndroidIDE", color = IDEColors.Primary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text("Version 0.7 — Full Feature Edition", color = IDEColors.TextMuted, fontSize = 12.sp)
            Text("Powered by Gemini AI", color = IDEColors.TextMuted, fontSize = 12.sp)
        }

        // ══════════════════════════════════════════════════════════════════
        // GIT SETTINGS
        // ══════════════════════════════════════════════════════════════════
        SectionHeader(Icons.Default.AccountTree, "Git Configuration", "Used for commit author info")
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(12.dp)).background(IDEColors.Surface).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value         = uiState.gitUserName,
                onValueChange = onGitNameChanged,
                label         = { Text("Git User Name", color = IDEColors.TextMuted) },
                modifier      = Modifier.fillMaxWidth(),
                singleLine    = true,
                colors        = ideTextFieldColors()
            )
            OutlinedTextField(
                value         = uiState.gitUserEmail,
                onValueChange = onGitEmailChanged,
                label         = { Text("Git User Email", color = IDEColors.TextMuted) },
                modifier      = Modifier.fillMaxWidth(),
                singleLine    = true,
                colors        = ideTextFieldColors()
            )
            Button(
                onClick  = onSaveGitSettings,
                modifier = Modifier.fillMaxWidth(),
                colors   = ButtonDefaults.buttonColors(containerColor = IDEColors.Primary)
            ) { Text("Save Git Settings") }
        }
        Spacer(Modifier.height(16.dp))

        // ══════════════════════════════════════════════════════════════════
        // SSH SETTINGS
        // ══════════════════════════════════════════════════════════════════
        SectionHeader(Icons.Default.Terminal, "SSH Remote", "Connect to remote server via SSH")
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(12.dp)).background(IDEColors.Surface).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value         = uiState.sshHost,
                onValueChange = onSshHostChanged,
                label         = { Text("Host / IP", color = IDEColors.TextMuted) },
                modifier      = Modifier.fillMaxWidth(),
                singleLine    = true,
                colors        = ideTextFieldColors()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value         = uiState.sshUser,
                    onValueChange = onSshUserChanged,
                    label         = { Text("Username", color = IDEColors.TextMuted) },
                    modifier      = Modifier.weight(2f),
                    singleLine    = true,
                    colors        = ideTextFieldColors()
                )
                OutlinedTextField(
                    value         = uiState.sshPort.toString(),
                    onValueChange = { it.toIntOrNull()?.let(onSshPortChanged) },
                    label         = { Text("Port", color = IDEColors.TextMuted) },
                    modifier      = Modifier.weight(1f),
                    singleLine    = true,
                    colors        = ideTextFieldColors()
                )
            }
            Button(
                onClick  = onSaveSshSettings,
                modifier = Modifier.fillMaxWidth(),
                colors   = ButtonDefaults.buttonColors(containerColor = IDEColors.Primary)
            ) {
                Icon(Icons.Default.Cable, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save SSH Settings")
            }
        }
        Spacer(Modifier.height(16.dp))

        // ══════════════════════════════════════════════════════════════════
        // AGENT MEMORY
        // ══════════════════════════════════════════════════════════════════
        SectionHeader(Icons.Default.Psychology, "Agent Memory", "Context the AI remembers across sessions")
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(12.dp)).background(IDEColors.Surface).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (uiState.agentMemory.isNotBlank()) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                        .background(IDEColors.SurfaceVariant).padding(10.dp)
                ) {
                    Text(uiState.agentMemory, color = IDEColors.TextSecondary,
                        fontSize = 12.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        maxLines = 6)
                }
            } else {
                Text("No memory stored yet.", color = IDEColors.TextMuted, fontSize = 13.sp)
            }
            OutlinedButton(
                onClick = onClearAgentMemory,
                modifier = Modifier.fillMaxWidth(),
                border = androidx.compose.foundation.BorderStroke(1.dp, IDEColors.Error.copy(alpha = 0.5f))
            ) {
                Icon(Icons.Default.DeleteSweep, null,
                    modifier = Modifier.size(16.dp), tint = IDEColors.Error)
                Spacer(Modifier.width(6.dp))
                Text("Clear Memory", color = IDEColors.Error)
            }
        }
        Spacer(Modifier.height(16.dp))

        // ══════════════════════════════════════════════════════════════════
        // EDITOR EXTRAS
        // ══════════════════════════════════════════════════════════════════
        SectionHeader(Icons.Default.Code, "Editor Extras", "Additional editor features")
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(12.dp)).background(IDEColors.Surface).padding(4.dp)
        ) {
            ToggleSetting("Auto Complete", "Show code suggestions while typing",
                uiState.autoComplete, onAutoCompleteChanged)
        }
        Spacer(Modifier.height(32.dp))
    }
}

// ── Model Card ─────────────────────────────────────────────────────────────────
@Composable
private fun ModelCard(model: GeminiModel, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(
                if (selected) 2.dp else 1.dp,
                if (selected) IDEColors.Primary else IDEColors.Border,
                RoundedCornerShape(10.dp)
            )
            .background(if (selected) IDEColors.Primary.copy(alpha = 0.05f) else IDEColors.Background)
            .clickable { onClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(RoundedCornerShape(50))
                .border(2.dp, if (selected) IDEColors.Primary else IDEColors.Border, RoundedCornerShape(50))
                .background(if (selected) IDEColors.Primary else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            if (selected) Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(Color.White))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    model.displayName,
                    color      = if (selected) IDEColors.Primary else IDEColors.TextPrimary,
                    fontSize   = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (model.badge.isNotBlank()) {
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                when (model.badge) {
                                    "New"     -> IDEColors.Success.copy(alpha = 0.2f)
                                    "Preview" -> IDEColors.Warning.copy(alpha = 0.2f)
                                    else      -> IDEColors.Primary.copy(alpha = 0.2f)
                                }
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            model.badge, fontSize = 9.sp,
                            color = when (model.badge) {
                                "New"     -> IDEColors.Success
                                "Preview" -> IDEColors.Warning
                                else      -> IDEColors.Primary
                            }
                        )
                    }
                }
            }
            Text(model.description, color = IDEColors.TextMuted, fontSize = 11.sp)
            Text(model.id, color = IDEColors.TextMuted.copy(alpha = 0.6f), fontSize = 10.sp,
                fontFamily = FontFamily.Monospace)
        }
    }
}

// ── Helpers ────────────────────────────────────────────────────────────────────
@Composable
private fun QuickPathButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(IDEColors.Cyan.copy(alpha = 0.1f))
            .border(1.dp, IDEColors.Cyan.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(label, color = IDEColors.Cyan, fontSize = 11.sp)
    }
}

@Composable
private fun SectionHeader(icon: ImageVector, title: String, subtitle: String) {
    Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = IDEColors.Primary, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Column {
            Text(title, color = IDEColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = IDEColors.TextMuted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun ToggleSetting(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier              = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = IDEColors.TextPrimary, fontSize = 14.sp)
            Text(subtitle, color = IDEColors.TextMuted, fontSize = 12.sp)
        }
        Switch(
            checked         = checked,
            onCheckedChange = onChange,
            colors          = SwitchDefaults.colors(
                checkedThumbColor   = Color.White,
                checkedTrackColor   = IDEColors.Primary,
                uncheckedTrackColor = IDEColors.SurfaceVariant
            )
        )
    }
}

@Composable
private fun ThemeCard(name: String, key: String, bg: Color, accent: Color, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Column(
        modifier            = modifier
            .clip(RoundedCornerShape(12.dp))
            .border(if (selected) 2.dp else 1.dp, if (selected) IDEColors.Primary else IDEColors.Border, RoundedCornerShape(12.dp))
            .background(IDEColors.Surface)
            .clickable { onClick() }
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(6.dp)).background(bg)) {
            Column(modifier = Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(Modifier.width(40.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(accent))
                Box(Modifier.width(60.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.3f)))
                Box(Modifier.width(50.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.2f)))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(name, color = if (selected) IDEColors.Primary else IDEColors.TextSecondary, fontSize = 12.sp)
        if (selected) Icon(Icons.Default.Check, null, tint = IDEColors.Primary, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun ideTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor   = IDEColors.Primary,
    unfocusedBorderColor = IDEColors.Border,
    focusedTextColor     = IDEColors.TextPrimary,
    unfocusedTextColor   = IDEColors.TextPrimary,
    cursorColor          = IDEColors.Primary,
    focusedLabelColor    = IDEColors.Primary,
    unfocusedLabelColor  = IDEColors.TextMuted
)
