package com.androidide.presentation.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidide.core.editor.SyntaxHighlighter
import com.androidide.domain.model.EditorTab
import com.androidide.presentation.theme.IDEColors

@Composable
fun EditorScreen(
    uiState          : EditorUiState,
    onTabSelect      : (String) -> Unit,
    onTabClose       : (String) -> Unit,
    onContentChanged : (String, String) -> Unit,
    onShowSearch     : () -> Unit    = {},
    onHideSearch     : () -> Unit    = {},
    onSearchQuery    : (String) -> Unit = {},
    onReplaceText    : (String) -> Unit = {},
    onNextMatch      : () -> Unit    = {},
    onPrevMatch      : () -> Unit    = {},
    onToggleReplace  : () -> Unit    = {},
    onReplaceCurrent : () -> Unit    = {},
    onReplaceAll     : () -> Unit    = {},
    modifier         : Modifier      = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(IDEColors.EditorBg)
    ) {
        if (uiState.tabs.isEmpty()) {
            WelcomePanel()
        } else {
            // Tab bar + search icon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .background(IDEColors.TabBar),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState())
                ) {
                    TabBar(
                        tabs        = uiState.tabs,
                        activeTabId = uiState.activeTabId,
                        onSelect    = onTabSelect,
                        onClose     = onTabClose
                    )
                }
                // Search toggle button
                IconButton(
                    onClick  = { if (uiState.search.isVisible) onHideSearch() else onShowSearch() },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = if (uiState.search.isVisible) Icons.Default.SearchOff else Icons.Default.Search,
                        contentDescription = "Find",
                        tint = if (uiState.search.isVisible) IDEColors.Primary else IDEColors.TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(color = IDEColors.Border, thickness = 0.5.dp)

            // ── Find & Replace bar ─────────────────────────────────────────
            AnimatedVisibility(
                visible = uiState.search.isVisible,
                enter   = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                exit    = slideOutVertically(targetOffsetY = { -it }) + fadeOut()
            ) {
                SearchBar(
                    state            = uiState.search,
                    onQueryChanged   = onSearchQuery,
                    onReplaceChanged = onReplaceText,
                    onPrev           = onPrevMatch,
                    onNext           = onNextMatch,
                    onToggleReplace  = onToggleReplace,
                    onReplaceCurrent = onReplaceCurrent,
                    onReplaceAll     = onReplaceAll,
                    onClose          = onHideSearch
                )
            }

            // Active editor
            uiState.activeTab?.let { tab ->
                CodeEditor(
                    tab             = tab,
                    searchQuery     = if (uiState.search.isVisible) uiState.search.query else "",
                    onContentChange = { onContentChanged(tab.id, it) },
                    modifier        = Modifier.weight(1f)
                )
            }
        }
    }
}

// ── Search Bar ─────────────────────────────────────────────────────────────────

@Composable
private fun SearchBar(
    state            : SearchState,
    onQueryChanged   : (String) -> Unit,
    onReplaceChanged : (String) -> Unit,
    onPrev           : () -> Unit,
    onNext           : () -> Unit,
    onToggleReplace  : () -> Unit,
    onReplaceCurrent : () -> Unit,
    onReplaceAll     : () -> Unit,
    onClose          : () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(IDEColors.Surface)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // ── Find row ──────────────────────────────────────────────────────
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BasicTextField(
                value         = state.query,
                onValueChange = onQueryChanged,
                singleLine    = true,
                textStyle     = TextStyle(
                    color      = IDEColors.TextPrimary,
                    fontSize   = 13.sp,
                    fontFamily = FontFamily.Monospace
                ),
                cursorBrush   = SolidColor(IDEColors.Primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onNext() }),
                modifier      = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(IDEColors.SurfaceVariant)
                    .padding(horizontal = 10.dp, vertical = 7.dp)
                    .focusRequester(focusRequester),
                decorationBox = { inner ->
                    Box {
                        if (state.query.isEmpty()) {
                            Text("Find…", color = IDEColors.TextMuted, fontSize = 13.sp)
                        }
                        inner()
                    }
                }
            )

            // Match counter
            if (state.matchCount > 0) {
                Text(
                    "${state.currentMatch}/${state.matchCount}",
                    color    = IDEColors.TextMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.widthIn(min = 36.dp)
                )
            } else if (state.query.isNotBlank()) {
                Text("0/0", color = Color(0xFFE06C75), fontSize = 11.sp)
            }

            // Prev / Next
            IconButton(onClick = onPrev, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Default.KeyboardArrowUp, "Prev",
                    tint = IDEColors.TextSecondary, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onNext, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Default.KeyboardArrowDown, "Next",
                    tint = IDEColors.TextSecondary, modifier = Modifier.size(18.dp))
            }

            // Toggle replace
            IconButton(onClick = onToggleReplace, modifier = Modifier.size(30.dp)) {
                Icon(
                    if (state.showReplace) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    "Toggle replace",
                    tint = if (state.showReplace) IDEColors.Primary else IDEColors.TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Close
            IconButton(onClick = onClose, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Default.Close, "Close",
                    tint = IDEColors.TextMuted, modifier = Modifier.size(16.dp))
            }
        }

        // ── Replace row ───────────────────────────────────────────────────
        AnimatedVisibility(visible = state.showReplace) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BasicTextField(
                    value         = state.replaceText,
                    onValueChange = onReplaceChanged,
                    singleLine    = true,
                    textStyle     = TextStyle(
                        color      = IDEColors.TextPrimary,
                        fontSize   = 13.sp,
                        fontFamily = FontFamily.Monospace
                    ),
                    cursorBrush   = SolidColor(IDEColors.Primary),
                    modifier      = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(IDEColors.SurfaceVariant)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    decorationBox = { inner ->
                        Box {
                            if (state.replaceText.isEmpty()) {
                                Text("Replace with…", color = IDEColors.TextMuted, fontSize = 13.sp)
                            }
                            inner()
                        }
                    }
                )

                // Replace current
                TextButton(
                    onClick  = onReplaceCurrent,
                    modifier = Modifier.height(32.dp),
                    colors   = ButtonDefaults.textButtonColors(contentColor = IDEColors.Cyan)
                ) {
                    Text("Replace", fontSize = 12.sp)
                }

                // Replace all
                TextButton(
                    onClick  = onReplaceAll,
                    modifier = Modifier.height(32.dp),
                    colors   = ButtonDefaults.textButtonColors(contentColor = IDEColors.Primary)
                ) {
                    Text("All", fontSize = 12.sp)
                }
            }
        }
    }

    HorizontalDivider(color = IDEColors.Border, thickness = 0.5.dp)
}

// ── Welcome panel ──────────────────────────────────────────────────────────────

@Composable
private fun WelcomePanel() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(IDEColors.EditorBg),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("</>", color = IDEColors.Primary, fontSize = 48.sp,
                fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            Spacer(Modifier.height(4.dp))
            Text("AndroidIDE", color = IDEColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("Open a file from the Files tab", color = IDEColors.TextMuted, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Kotlin", "Java", "Python", "XML").forEach { lang ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(IDEColors.SurfaceVariant)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) { Text(lang, color = IDEColors.TextSecondary, fontSize = 11.sp) }
                }
            }
        }
    }
}

// ── Tab bar ────────────────────────────────────────────────────────────────────

@Composable
private fun TabBar(
    tabs        : List<EditorTab>,
    activeTabId : String?,
    onSelect    : (String) -> Unit,
    onClose     : (String) -> Unit
) {
    tabs.forEach { tab ->
        val isActive = tab.id == activeTabId
        Row(
            modifier = Modifier
                .height(40.dp)
                .background(if (isActive) IDEColors.EditorBg else IDEColors.TabBar)
                .clickable { onSelect(tab.id) }
                .padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (tab.isModified) {
                Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(IDEColors.Primary))
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text     = tab.name,
                color    = if (isActive) IDEColors.TextPrimary else IDEColors.TextSecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 110.dp)
            )
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = { onClose(tab.id) }, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Default.Close, "Close", tint = IDEColors.TextMuted, modifier = Modifier.size(13.dp))
            }
            if (isActive) {
                Box(Modifier.width(1.dp).height(40.dp).background(IDEColors.Border))
            }
        }
    }
}

// ── Code editor ────────────────────────────────────────────────────────────────

@Composable
private fun CodeEditor(
    tab             : EditorTab,
    searchQuery     : String,
    onContentChange : (String) -> Unit,
    modifier        : Modifier = Modifier
) {
    val vertScroll  = rememberScrollState()
    val horizScroll = rememberScrollState()
    var textValue by remember(tab.id) { mutableStateOf(TextFieldValue(tab.content)) }

    // Update textValue when content changes externally (e.g. agent writes)
    LaunchedEffect(tab.content) {
        if (tab.content != textValue.text) {
            textValue = TextFieldValue(tab.content)
        }
    }

    val highlighted by remember(textValue.text, tab.extension) {
        derivedStateOf { SyntaxHighlighter.highlight(textValue.text, tab.extension) }
    }

    Row(modifier = modifier.fillMaxSize()) {
        // Line number gutter
        Column(
            modifier = Modifier
                .width(44.dp)
                .fillMaxHeight()
                .background(IDEColors.EditorGutter)
                .verticalScroll(vertScroll)
                .padding(top = 8.dp, bottom = 32.dp, end = 6.dp),
            horizontalAlignment = Alignment.End
        ) {
            val lineCount = textValue.text.count { it == '\n' } + 1
            repeat(lineCount) { i ->
                Text(
                    text       = "${i + 1}",
                    color      = IDEColors.EditorLineNum,
                    fontSize   = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 22.sp
                )
            }
        }

        Box(Modifier.width(0.5.dp).fillMaxHeight().background(IDEColors.Border))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(vertScroll)
                .horizontalScroll(horizScroll)
                .padding(start = 10.dp, end = 16.dp, top = 8.dp, bottom = 48.dp)
        ) {
            BasicTextField(
                value         = textValue,
                onValueChange = { new ->
                    textValue = new
                    if (new.text != tab.content) onContentChange(new.text)
                },
                textStyle     = TextStyle(
                    color      = IDEColors.TextPrimary,
                    fontSize   = 14.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 22.sp
                ),
                cursorBrush   = SolidColor(IDEColors.EditorCursor),
                modifier      = Modifier.fillMaxWidth()
            )
        }
    }
}
