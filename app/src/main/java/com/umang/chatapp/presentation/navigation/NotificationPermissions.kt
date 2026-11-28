package com.umang.chatapp.presentation.navigation

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * Asked once per launch after sign-in. POST_NOTIFICATIONS (Android 13+) is a runtime permission;
 * without it neither message pushes nor the incoming-call notification appear. On Android 14+ the
 * full-screen-intent permission is a special access the user may have to grant in Settings (Play
 * revokes it by default for apps that aren't calling apps); without it an incoming call while the
 * screen is off only shows as a heads-up notification instead of taking over the screen.
 */
@Composable
fun NotificationPermissions() {
    val context = LocalContext.current
    var askFullScreen by rememberSaveable { mutableStateOf(false) }
    var asked by rememberSaveable { mutableStateOf(false) }

    val needsFullScreenGrant = Build.VERSION.SDK_INT >= 34 &&
        !context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        askFullScreen = needsFullScreenGrant
    }

    LaunchedEffect(Unit) {
        if (asked) return@LaunchedEffect
        asked = true
        val needsNotificationPermission = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsNotificationPermission) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            askFullScreen = needsFullScreenGrant
        }
    }

    if (askFullScreen && Build.VERSION.SDK_INT >= 34) {
        AlertDialog(
            onDismissRequest = { askFullScreen = false },
            title = { Text("Show incoming calls on the lock screen") },
            text = { Text("Allow VidChat to use full-screen notifications so calls ring over the lock screen like a phone call.") },
            confirmButton = {
                TextButton(onClick = {
                    askFullScreen = false
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}"))
                    )
                }) { Text("Open settings") }
            },
            dismissButton = { TextButton(onClick = { askFullScreen = false }) { Text("Not now") } }
        )
    }
}
