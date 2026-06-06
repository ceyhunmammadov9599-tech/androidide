package com.androidide.presentation.terminal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidide.presentation.theme.IDEColors

@Composable
fun TerminalPanel(
    uiState       : TerminalUiState,
    onInputChanged: (String) -> Unit,
    onExecute     : () -> Unit,
    onHistoryUp   : () -> Unit,
    onHistoryDown : () -> Unit,
    modifier      : Modifier = Modifier
) {
    val listState = rememberLazyListState()

    // Auto-scroll to latest output
    LaunchedEffect(uiState.lines.size) {
        if (uiState.lines.isNotEmpty()) {
            listState.animateScrollToItem(uiState.lines.size - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0C0C0C))
            .imePadding()
    ) {
        // ── Header bar ──────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .background(IDEColors.SurfaceVariant)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Terminal, null,
                    tint     = IDEColors.Cyan,
                    modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text("TERMINAL", color = IDEColors.TextSecondary,
                    fontSize = 11.sp, letterSpacing = 0.5.sp)
                Spacer(Modifier.width(8.dp))
                Text(uiState.workingDir.name,
                    color    = IDEColors.TextMuted,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Termux availability indicator
                if (uiState.isTermuxAvailable) {
                    Surface(
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
                        color = IDEColors.Success.copy(alpha = 0.15f)
                    ) {
                        Text("  Termux  ",
                            color    = IDEColors.Success,
                            fontSize = 9.sp,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                }
                // Running spinner
                if (uiState.isRunning) {
                    CircularProgressIndicator(
                        modifier    = Modifier.size(12.dp),
                        color       = IDEColors.Cyan,
                        strokeWidth = 1.5.dp
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("running…", color = IDEColors.Cyan, fontSize = 10.sp)
                }
            }
        }

        // ── Agent banner when running ─────────────────────────────────────
        if (uiState.isRunning) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(IDEColors.Cyan.copy(alpha = 0.06f))
                    .padding(horizontal = 14.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("🤖  Agent is executing commands — output streams below",
                    color    = IDEColors.Cyan.copy(alpha = 0.8f),
                    fontSize = 11.sp)
            }
        }

        // ── Output area ───────────────────────────────────────────────────
        LazyColumn(
            state   = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            items(uiState.lines) { line ->
                Text(
                    text   = line.text,
                    color  = when {
                        line.isCommand -> IDEColors.Cyan
                        line.isError   -> IDEColors.Error
                        line.isSystem  -> IDEColors.TextMuted
                        else           -> IDEColors.TextPrimary
                    },
                    fontSize   = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 17.sp
                )
            }
        }

        HorizontalDivider(color = IDEColors.Border.copy(alpha = 0.3f), thickness = 0.5.dp)

        // ── Input row ─────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF111111))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Path prompt
            Text(
                "$ ",
                color      = IDEColors.Success,
                fontSize   = 13.sp,
                fontFamily = FontFamily.Monospace
            )

            BasicTextField(
                value         = uiState.currentInput,
                onValueChange = onInputChanged,
                textStyle     = TextStyle(
                    color      = IDEColors.TextPrimary,
                    fontSize   = 13.sp,
                    fontFamily = FontFamily.Monospace
                ),
                cursorBrush     = SolidColor(IDEColors.Cyan),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onExecute() }),
                singleLine      = true,
                modifier        = Modifier.weight(1f)
            )

            // History up/down
            IconButton(onClick = onHistoryUp, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.KeyboardArrowUp, "History up",
                    tint     = IDEColors.TextMuted,
                    modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = onHistoryDown, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.KeyboardArrowDown, "History down",
                    tint     = IDEColors.TextMuted,
                    modifier = Modifier.size(16.dp))
            }

            // Run button
            IconButton(onClick = onExecute, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.PlayArrow, "Run",
                    tint     = if (uiState.isRunning) IDEColors.TextMuted else IDEColors.Cyan,
                    modifier = Modifier.size(20.dp))
            }
        }
    }
}
