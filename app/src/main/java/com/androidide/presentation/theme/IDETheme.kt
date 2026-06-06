package com.androidide.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

object IDEColors {
    val Background      = Color(0xFF1E1E1E)   // VS Code dark bg
    val Surface         = Color(0xFF252526)
    val SurfaceVariant  = Color(0xFF2D2D30)
    val TabBar          = Color(0xFF2D2D30)
    val ActivityBar     = Color(0xFF333333)
    val StatusBar       = Color(0xFF007ACC)
    val Primary         = Color(0xFF007ACC)
    val Cyan            = Color(0xFF4EC9B0)
    val Border          = Color(0xFF3E3E42)
    val TextPrimary     = Color(0xFFD4D4D4)
    val TextSecondary   = Color(0xFF858585)
    val TextMuted       = Color(0xFF6A6A6A)
    val Error           = Color(0xFFF44747)
    val Warning         = Color(0xFFDCDCAA)
    val Success         = Color(0xFF6A9955)

    // Editor
    val EditorBg        = Color(0xFF1E1E1E)
    val EditorLineNum   = Color(0xFF858585)
    val EditorGutter    = Color(0xFF1E1E1E)
    val EditorSelection = Color(0xFF264F78)
    val EditorCursor    = Color(0xFFAEAFAD)

    // File tree
    val FileTreeBg      = Color(0xFF252526)
    val FileSelected    = Color(0xFF37373D)
    val FolderColor     = Color(0xFFDCB67A)
}

private val DarkColorScheme = darkColorScheme(
    primary         = IDEColors.Primary,
    background      = IDEColors.Background,
    surface         = IDEColors.Surface,
    surfaceVariant  = IDEColors.SurfaceVariant,
    onPrimary       = Color.White,
    onBackground    = IDEColors.TextPrimary,
    onSurface       = IDEColors.TextPrimary,
    outline         = IDEColors.Border,
    error           = IDEColors.Error
)

@Composable
fun AndroidIDETheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        content     = content
    )
}
