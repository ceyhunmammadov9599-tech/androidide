package com.androidide.presentation.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidide.presentation.theme.IDEColors

/**
 * Full-screen overlay shown when storage permission is missing.
 * onGrant  → called when user taps the primary button
 * onSkip   → called when user decides to skip (limited functionality warning)
 */
@Composable
fun PermissionScreen(
    isAndroid11Plus : Boolean,
    onGrant         : () -> Unit,
    onSkip          : () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(IDEColors.Background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Icon
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(IDEColors.Primary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = null,
                    tint     = IDEColors.Primary,
                    modifier = Modifier.size(48.dp)
                )
            }

            // Title
            Text(
                text       = "Storage Access Required",
                color      = IDEColors.TextPrimary,
                fontSize   = 22.sp,
                fontWeight = FontWeight.Bold,
                textAlign  = TextAlign.Center
            )

            // Description
            Text(
                text = if (isAndroid11Plus)
                    "AndroidIDE needs \"All Files Access\" permission to read and write project files in your storage.\n\nTap the button below to open system settings and enable it."
                else
                    "AndroidIDE needs storage permission to read and write project files.",
                color     = IDEColors.TextSecondary,
                fontSize  = 14.sp,
                textAlign = TextAlign.Center,
                lineHeight = 22.sp
            )

            // What we use it for
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(IDEColors.Surface)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PermissionBullet(
                    icon  = Icons.Default.FolderOpen,
                    title = "Read & write project files",
                    desc  = "Create, edit and delete source files in workspace"
                )
                PermissionBullet(
                    icon  = Icons.Default.Security,
                    title = "Build APKs",
                    desc  = "Gradle needs full access to compile your project"
                )
                PermissionBullet(
                    icon  = Icons.Default.Lock,
                    title = "No cloud upload",
                    desc  = "Files stay on your device, never sent anywhere"
                )
            }

            Spacer(Modifier.height(4.dp))

            // Primary button
            Button(
                onClick  = onGrant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape  = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = IDEColors.Primary)
            ) {
                Text(
                    text       = if (isAndroid11Plus) "Open Settings to Allow" else "Grant Permission",
                    fontSize   = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Skip button
            TextButton(
                onClick  = onSkip,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Skip for now (limited functionality)",
                    color    = IDEColors.TextMuted,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun PermissionBullet(
    icon  : androidx.compose.ui.graphics.vector.ImageVector,
    title : String,
    desc  : String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint     = IDEColors.Cyan,
            modifier = Modifier.size(18.dp).padding(top = 2.dp)
        )
        Column {
            Text(title, color = IDEColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(desc, color = IDEColors.TextMuted, fontSize = 12.sp)
        }
    }
}
