package com.androidide.presentation.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidide.data.ai.ChatMessage
import com.androidide.data.ai.ChatSession
import com.androidide.presentation.theme.IDEColors
import java.text.SimpleDateFormat
import java.util.*

// ─── Tab selector ─────────────────────────────────────────────────────────────
private enum class AiTab { CHAT, HISTORY }

@Composable
fun AiChatScreen(
    uiState           : AiUiState,
    onInputChanged    : (String) -> Unit,
    onSend            : () -> Unit,
    onStop            : () -> Unit = {},
    onClearChat       : () -> Unit,
    onSwitchToTerminal: () -> Unit = {},
    onRestoreSession  : (ChatSession) -> Unit = {},
    onDeleteSession   : (ChatSession) -> Unit = {},
    modifier          : Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf(AiTab.CHAT) }
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.messages.size, uiState.isLoading) {
        val target = uiState.messages.size - 1 + if (uiState.isLoading) 1 else 0
        if (target >= 0) listState.animateScrollToItem(target)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(IDEColors.Background)
            .imePadding()
    ) {
        // ── Header ─────────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(IDEColors.ActivityBar)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF4285F4).copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) { Text("✨", fontSize = 16.sp) }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        "Gemini AI",
                        color      = IDEColors.TextPrimary,
                        fontSize   = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        when {
                            uiState.isLoading  -> "Agent running…"
                            uiState.hasApiKey  -> "Ready"
                            else               -> "API key required"
                        },
                        color = when {
                            uiState.isLoading -> IDEColors.Cyan
                            uiState.hasApiKey -> IDEColors.Success
                            else              -> IDEColors.Warning
                        },
                        fontSize = 11.sp
                    )
                }
            }
            Row {
                if (uiState.isLoading) {
                    TextButton(
                        onClick = onSwitchToTerminal,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Terminal, null,
                            tint = IDEColors.Cyan, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Live", color = IDEColors.Cyan, fontSize = 11.sp)
                    }
                }
                IconButton(onClick = onClearChat) {
                    Icon(Icons.Default.DeleteSweep, "Clear", tint = IDEColors.TextMuted)
                }
            }
        }

        // ── Chat / History tab bar ─────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(IDEColors.SurfaceVariant)
        ) {
            listOf(AiTab.CHAT to "Chat", AiTab.HISTORY to "History").forEach { (tab, label) ->
                val selected = activeTab == tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { activeTab = tab }
                        .background(
                            if (selected) IDEColors.Background
                            else Color.Transparent
                        )
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        color = if (selected) IDEColors.Primary else IDEColors.TextMuted,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }

        HorizontalDivider(color = IDEColors.Border, thickness = 0.5.dp)

        when (activeTab) {
            AiTab.CHAT    -> ChatTabContent(
                uiState            = uiState,
                listState          = listState,
                onInputChanged     = onInputChanged,
                onSend             = onSend,
                onStop             = onStop,
                onSwitchToTerminal = onSwitchToTerminal
            )
            AiTab.HISTORY -> HistoryTabContent(
                sessions        = uiState.savedSessions,
                onRestoreSession = { session ->
                    onRestoreSession(session)
                    activeTab = AiTab.CHAT
                },
                onDeleteSession  = onDeleteSession
            )
        }
    }
}

// ─── Chat tab ─────────────────────────────────────────────────────────────────
@Composable
private fun ChatTabContent(
    uiState            : AiUiState,
    listState          : androidx.compose.foundation.lazy.LazyListState,
    onInputChanged     : (String) -> Unit,
    onSend             : () -> Unit,
    onStop             : () -> Unit,
    onSwitchToTerminal : () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {

        // No API key warning
        if (!uiState.hasApiKey) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(IDEColors.Warning.copy(alpha = 0.1f))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Warning, null, tint = IDEColors.Warning,
                    modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Add your Gemini API key in Settings → AI Settings.",
                    color = IDEColors.Warning, fontSize = 12.sp)
            }
        }

        // Agent running banner
        if (uiState.isLoading) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(IDEColors.Cyan.copy(alpha = 0.08f))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .clickable { onSwitchToTerminal() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier    = Modifier.size(12.dp),
                        color       = IDEColors.Cyan,
                        strokeWidth = 1.5.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Agent is working…",
                        color = IDEColors.Cyan, fontSize = 12.sp)
                }
                Text("→ Terminal", color = IDEColors.Cyan.copy(alpha = 0.6f), fontSize = 11.sp)
            }
        }

        // Messages
        LazyColumn(
            state    = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(uiState.messages, key = { it.id }) { msg ->
                MessageBubble(msg)
            }
            if (uiState.isLoading) {
                item { ThinkingBubble() }
            }
        }

        // Quick action chips
        if (uiState.messages.size <= 1 && !uiState.isLoading) {
            val chips = listOf("Explain code", "Fix bug", "Best practices", "Generate", "Build APK")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                chips.forEach { chip ->
                    Surface(
                        modifier  = Modifier.clickable { onInputChanged(chip) },
                        shape     = RoundedCornerShape(16.dp),
                        color     = IDEColors.Surface,
                        tonalElevation = 1.dp
                    ) {
                        Text(chip,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            color    = IDEColors.TextSecondary,
                            fontSize = 12.sp)
                    }
                }
            }
        }

        HorizontalDivider(color = IDEColors.Border, thickness = 0.5.dp)

        // Input row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(IDEColors.Surface)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value         = uiState.inputText,
                onValueChange = onInputChanged,
                textStyle     = TextStyle(
                    color    = IDEColors.TextPrimary,
                    fontSize = 14.sp
                ),
                cursorBrush     = SolidColor(IDEColors.Primary),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction      = ImeAction.Send
                ),
                keyboardActions = KeyboardActions(onSend = { onSend() }),
                modifier        = Modifier.weight(1f),
                decorationBox   = { inner ->
                    if (uiState.inputText.isEmpty()) {
                        Text("Ask Gemini anything…",
                            color    = IDEColors.TextMuted,
                            fontSize = 14.sp)
                    }
                    inner()
                }
            )
            Spacer(Modifier.width(8.dp))
            if (uiState.isLoading) {
                IconButton(
                    onClick  = onStop,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(IDEColors.Error.copy(alpha = 0.15f))
                ) {
                    Icon(Icons.Default.Stop, "Stop",
                        tint     = IDEColors.Error,
                        modifier = Modifier.size(20.dp))
                }
            } else {
                IconButton(
                    onClick  = onSend,
                    enabled  = uiState.inputText.isNotBlank() && uiState.hasApiKey,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (uiState.inputText.isNotBlank() && uiState.hasApiKey)
                                IDEColors.Primary.copy(alpha = 0.2f)
                            else Color.Transparent
                        )
                ) {
                    Icon(Icons.Default.Send, "Send",
                        tint     = if (uiState.inputText.isNotBlank() && uiState.hasApiKey)
                                       IDEColors.Primary else IDEColors.TextMuted,
                        modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

// ─── History tab ──────────────────────────────────────────────────────────────
@Composable
private fun HistoryTabContent(
    sessions         : List<ChatSession>,
    onRestoreSession : (ChatSession) -> Unit,
    onDeleteSession  : (ChatSession) -> Unit
) {
    if (sessions.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🕐", fontSize = 40.sp)
                Spacer(Modifier.height(12.dp))
                Text("No saved sessions yet",
                    color    = IDEColors.TextMuted,
                    fontSize = 14.sp)
                Spacer(Modifier.height(4.dp))
                Text("Sessions are saved when you clear the chat",
                    color    = IDEColors.TextMuted.copy(alpha = 0.6f),
                    fontSize = 12.sp)
            }
        }
        return
    }

    LazyColumn(
        modifier       = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(sessions, key = { it.id }) { session ->
            SessionCard(
                session          = session,
                onRestore        = { onRestoreSession(session) },
                onDelete         = { onDeleteSession(session) }
            )
        }
    }
}

@Composable
private fun SessionCard(
    session   : ChatSession,
    onRestore : () -> Unit,
    onDelete  : () -> Unit
) {
    val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
    val dateStr = remember(session.timestamp) { fmt.format(Date(session.timestamp)) }

    Surface(
        modifier       = Modifier.fillMaxWidth(),
        shape          = RoundedCornerShape(10.dp),
        color          = IDEColors.Surface,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier            = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment   = Alignment.CenterVertically
            ) {
                Text(
                    dateStr,
                    color    = IDEColors.TextMuted,
                    fontSize = 11.sp
                )
                Text(
                    "${session.messageCount} messages",
                    color    = IDEColors.TextMuted,
                    fontSize = 11.sp
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                session.preview,
                color    = IDEColors.TextSecondary,
                fontSize = 13.sp,
                maxLines = 2
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick      = onRestore,
                    modifier     = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    border       = androidx.compose.foundation.BorderStroke(
                        0.5.dp, IDEColors.Primary.copy(alpha = 0.5f))
                ) {
                    Icon(Icons.Default.RestoreFromTrash, null,
                        tint     = IDEColors.Primary,
                        modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Restore", color = IDEColors.Primary, fontSize = 12.sp)
                }
                IconButton(
                    onClick  = onDelete,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Default.DeleteOutline, "Delete",
                        tint     = IDEColors.Error.copy(alpha = 0.7f),
                        modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

// ─── Message bubble ───────────────────────────────────────────────────────────
@Composable
private fun MessageBubble(msg: ChatMessage) {
    val align = if (msg.isUser) Alignment.End else Alignment.Start
    Column(
        modifier            = Modifier.fillMaxWidth(),
        horizontalAlignment = align
    ) {
        if (!msg.isUser) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFF4285F4).copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) { Text("✨", fontSize = 10.sp) }
                Spacer(Modifier.width(6.dp))
                Text("Gemini", color = IDEColors.TextMuted, fontSize = 11.sp)
            }
        }

        Box(
            modifier = Modifier
                .widthIn(max = 280.dp)
                .clip(
                    RoundedCornerShape(
                        topStart    = if (msg.isUser) 16.dp else 4.dp,
                        topEnd      = if (msg.isUser) 4.dp  else 16.dp,
                        bottomStart = 16.dp,
                        bottomEnd   = 16.dp
                    )
                )
                .background(
                    if (msg.isUser) IDEColors.Primary.copy(alpha = 0.18f)
                    else            IDEColors.Surface
                )
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            val text = msg.text
            val parts = remember(text) { parseMessageParts(text) }
            Column {
                parts.forEach { part ->
                    when (part) {
                        is MsgPart.Code -> {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFF0D1117)
                            ) {
                                val scroll = rememberScrollState()
                                Text(
                                    part.text,
                                    modifier   = Modifier
                                        .horizontalScroll(scroll)
                                        .padding(8.dp),
                                    color      = Color(0xFF79C0FF),
                                    fontSize   = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight  = 16.sp
                                )
                            }
                        }
                        is MsgPart.Plain -> Text(
                            part.text,
                            color      = IDEColors.TextPrimary,
                            fontSize   = 13.sp,
                            lineHeight = 19.sp
                        )
                    }
                }
            }
        }
    }
}

// ─── Thinking indicator ───────────────────────────────────────────────────────
@Composable
private fun ThinkingBubble() {
    val transition = rememberInfiniteTransition(label = "dots")
    val dotAlpha by transition.animateFloat(
        initialValue    = 0.3f,
        targetValue     = 1f,
        animationSpec   = infiniteRepeatable(keyframes {
            durationMillis = 1000
            0.3f at 0; 1f at 500; 0.3f at 1000
        }),
        label = "dotAlpha"
    )
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp,
                bottomStart = 16.dp, bottomEnd = 16.dp))
            .background(IDEColors.Surface)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        repeat(3) { i ->
            val a = if (i == 0) dotAlpha else if (i == 1) (dotAlpha + 0.3f).coerceAtMost(1f) else 0.3f
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(IDEColors.Cyan.copy(alpha = a))
            )
        }
    }
}

// ─── Text parser ─────────────────────────────────────────────────────────────
private sealed class MsgPart {
    data class Plain(val text: String) : MsgPart()
    data class Code(val text: String)  : MsgPart()
}

private fun parseMessageParts(text: String): List<MsgPart> {
    val result = mutableListOf<MsgPart>()
    val regex  = Regex("```[\\w]*\\n?([\\s\\S]*?)```")
    var last   = 0
    regex.findAll(text).forEach { m ->
        if (m.range.first > last) result += MsgPart.Plain(text.substring(last, m.range.first))
        result += MsgPart.Code(m.groupValues[1].trimEnd())
        last = m.range.last + 1
    }
    if (last < text.length) result += MsgPart.Plain(text.substring(last))
    return result.ifEmpty { listOf(MsgPart.Plain(text)) }
}
