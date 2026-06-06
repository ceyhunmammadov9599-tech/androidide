package com.androidide.core.permission

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Centralized storage permission logic.
 *
 * Android < 10  → READ_EXTERNAL_STORAGE sufficient
 * Android 10    → READ + WRITE (maxSdkVersion 28 handled by manifest)
 * Android 11+   → MANAGE_EXTERNAL_STORAGE via special intent
 * Android 13+   → READ_MEDIA_* granular permissions (we request them too)
 */
object StoragePermissionHelper {

    /** Returns true if the app currently has the required storage access */
    fun hasStoragePermission(ctx: Context): Boolean {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                // Android 11+ — needs MANAGE_EXTERNAL_STORAGE
                Environment.isExternalStorageManager()
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                // Android 13+ granular — READ_MEDIA_*
                ContextCompat.checkSelfPermission(
                    ctx, Manifest.permission.READ_MEDIA_IMAGES
                ) == PackageManager.PERMISSION_GRANTED
            }
            else -> {
                ContextCompat.checkSelfPermission(
                    ctx, Manifest.permission.READ_EXTERNAL_STORAGE
                ) == PackageManager.PERMISSION_GRANTED
            }
        }
    }

    /**
     * For Android 11+ returns the system settings intent that grants
     * MANAGE_EXTERNAL_STORAGE. The caller should startActivity(intent).
     * For older versions returns null — use the ActivityResultLauncher instead.
     */
    fun manageStorageSettingsIntent(ctx: Context): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${ctx.packageName}")
            )
        } else null
    }

    /**
     * Classic permissions needed for requestPermissions() on API < 30.
     */
    fun legacyPermissions(): Array<String> {
        val perms = mutableListOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            perms += Manifest.permission.WRITE_EXTERNAL_STORAGE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms += Manifest.permission.READ_MEDIA_IMAGES
            perms += Manifest.permission.READ_MEDIA_VIDEO
            perms += Manifest.permission.READ_MEDIA_AUDIO
        }
        return perms.toTypedArray()
    }

    /** Whether we're on Android 11+ where special intent is needed */
    fun needsManageStorageIntent(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
}
