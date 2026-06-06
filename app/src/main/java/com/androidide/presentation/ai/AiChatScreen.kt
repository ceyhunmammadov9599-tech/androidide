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
import com.androidide.presentation.theme.IDEColors

@Composable
fun AiChatScreen(
    uiState           : AiUiState,
    onInputChanged    : (String) -> Unit,
    onSend            : () -> Unit,
    onStop            : () -> Unit = {},
    onClearChat       : () -> Unit,
    onSwitchToTerminal: () -> Unit = {},
    modifier          : Modifier = Modifier
) {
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
                // "Watch in Terminal" button — visible when agent is running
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

        HorizontalDivider(color = IDEColors.Border, thickness = 0.5.dp)

        // ── No API key warning ────────────────────────────────────────────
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

        // ── Agent running banner ──────────────────────────────────────────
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Watch in Terminal",
                        color = IDEColors.Cyan.copy(alpha = 0.7f), fontSize = 11.sp)
                    Icon(Icons.Default.ChevronRight, null,
                        tint = IDEColors.Cyan.copy(alpha = 0.7f),
                        modifier = Modifier.size(14.dp))
                }
            }
        }

        // ── Messages list ─────────────────────────────────────────────────
        LazyColumn(
            state               = listState,
            modifier            = Modifier.weight(1f).fillMaxWidth(),
            contentPadding      = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(uiState.messages, key = { it.id }) { message ->
                ChatBubble(message = message)
            }
            if (uiState.isLoading) {
                item { LoadingBubble() }
            }
        }

        // ── Bottom: quick chips + input ───────────────────────────────────
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(IDEColors.Surface)
        ) {
            HorizontalDivider(color = IDEColors.Border, thickness = 0.5.dp)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QuickChip("Explain code")   { onInputChanged("Explain the code I'm working on") }
                QuickChip("Fix bug")        { onInputChanged("Help me find and fix a bug") }
                QuickChip("Best practices") { onInputChanged("What are best practices for ") }
                QuickChip("Generate")       { onInputChanged("Generate a function that ") }
                QuickChip("Build APK")      { onInputChanged("Build the APK with ./gradlew assembleDebug") }
                QuickChip("pkg install")    { onInputChanged("Install required packages with pkg") }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 10.dp, top = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(IDEColors.SurfaceVariant)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    if (uiState.inputText.isEmpty()) {
                        Text("Ask Gemini anything…",
                            color = IDEColors.TextMuted, fontSize = 14.sp)
                    }
                    BasicTextField(
                        value           = uiState.inputText,
                        onValueChange   = onInputChanged,
                        textStyle       = TextStyle(
                            color    = IDEColors.TextPrimary,
                            fontSize = 14.sp
                        ),
                        cursorBrush     = SolidColor(IDEColors.Primary),
                        keyboardOptions = KeyboardOptions(
                            imeAction      = ImeAction.Send,
                            capitalization = KeyboardCapitalization.Sentences
                        ),
                        keyboardActions = KeyboardActions(onSend = { if (uiState.isLoading) onStop() else onSend() }),
                        maxLines        = 5,
                        modifier        = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.width(8.dp))
                val canSend = uiState.inputText.isNotBlank() && !uiState.isLoading
                if (uiState.isLoading) {
                    // ── Stop button (pulsing red) ──────────────────────────
                    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
                    val alpha by infiniteTransition.animateFloat(
                        initialValue = 0.6f, targetValue = 1f, label = "alpha",
                        animationSpec = infiniteRepeatable(
                            animation = keyframes { durationMillis = 800; 1f at 400 }
                        )
                    )
                    FloatingActionButton(
                        onClick        = onStop,
                        modifier       = Modifier.size(42.dp),
                        containerColor = IDEColors.Error.copy(alpha = alpha),
                        elevation      = FloatingActionButtonDefaults.elevation(0.dp)
                    ) {
                        Icon(
                            Icons.Default.Stop, "Stop",
                            tint     = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    FloatingActionButton(
                        onClick        = { if (canSend) onSend() },
                        modifier       = Modifier.size(42.dp),
                        containerColor = if (canSend) IDEColors.Primary else IDEColors.SurfaceVariant,
                        elevation      = FloatingActionButtonDefaults.elevation(0.dp)
                    ) {
                        Icon(
                            Icons.Default.Send, "Send",
                            tint     = if (canSend) Color.White else IDEColors.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

// ─── Chat Bubble ──────────────────────────────────────────────────────────────
@Composable
private fun ChatBubble(message: ChatMessage) {
    Row(
        modifier              = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        if (!message.isUser) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF4285F4).copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) { Text("✨", fontSize = 12.sp) }
            Spacer(Modifier.width(8.dp))
        }

        Box(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(
                    RoundedCornerShape(
                        topStart    = if (message.isUser) 16.dp else 4.dp,
                        topEnd      = if (message.isUser) 4.dp else 16.dp,
                        bottomStart = 16.dp,
                        bottomEnd   = 16.dp
                    )
                )
                .background(
                    if (message.isUser) IDEColors.Primary.copy(alpha = 0.85f)
                    else IDEColors.Surface
                )
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            // Code blocks rendered in monospace
            val isCodeHeavy = message.text.contains("```") || message.text.contains("✅") ||
                              message.text.contains("▶️") || message.text.contains("🤖")
            Text(
                text       = message.text,
                color      = if (message.isUser) Color.White else IDEColors.TextPrimary,
                fontSize   = if (isCodeHeavy) 12.sp else 13.sp,
                fontFamily = if (isCodeHeavy) FontFamily.Monospace else FontFamily.Default,
                lineHeight = 18.sp
            )
        }
    }
}

// ─── Loading Bubble ───────────────────────────────────────────────────────────
@Composable
private fun LoadingBubble() {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF4285F4).copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) { Text("✨", fontSize = 12.sp) }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 16.dp))
                .background(IDEColors.Surface)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment     = Alignment.CenterVertically
            ) {
                repeat(3) { i ->
                    val infiniteTransition = rememberInfiniteTransition(label = "dot$i")
                    val alpha by infiniteTransition.animateFloat(
                        initialValue = 0.2f,
                        targetValue  = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = androidx.compose.animation.core.keyframes {
                                durationMillis = 900
                                0.2f at i * 150
                                1f   at i * 150 + 300
                                0.2f at i * 150 + 600
                            }
                        ),
                        label = "alpha$i"
                    )
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(IDEColors.Cyan.copy(alpha = alpha))
                    )
                }
            }
        }
    }
}

// ─── Quick Chip ───────────────────────────────────────────────────────────────
@Composable
private fun QuickChip(text: String, onClick: () -> Unit) {
    Surface(
        onClick      = onClick,
        shape        = RoundedCornerShape(20.dp),
        color        = IDEColors.SurfaceVariant,
        border       = androidx.compose.foundation.BorderStroke(0.5.dp, IDEColors.Border),
        modifier     = Modifier.height(28.dp)
    ) {
        Box(
            modifier         = Modifier.padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(text, color = IDEColors.TextSecondary, fontSize = 12.sp)
        }
    }
}
