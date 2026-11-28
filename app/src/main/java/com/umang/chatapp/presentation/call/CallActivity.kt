package com.umang.chatapp.presentation.call

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.umang.chatapp.data.call.CallService
import com.umang.chatapp.domain.model.CallDirection
import com.umang.chatapp.domain.model.CallState
import com.umang.chatapp.ui.theme.ChatAppTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * Every call surface: incoming, outgoing, in call. A separate activity rather than a NavGraph
 * destination because it has to show over the lock screen and turn the screen on (which must not
 * apply to the rest of the app), and because the full-screen intent of the incoming-call
 * notification needs an activity of its own to land on. It lives in its own task, so finishing it
 * returns to whatever was there before, and MainActivity's singleTask launches can't clear it.
 */
@AndroidEntryPoint
class CallActivity : ComponentActivity() {

    private val viewModel: CallViewModel by viewModels()

    private val acceptWithPermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        // Answer either way: declining the mic prompt shouldn't silently turn into declining the call.
        // The media layer handles a missing permission (no mic track / camera off).
        viewModel.accept()
        CallService.refreshFromForeground(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showOverLockScreen()
        handle(intent)
        setContent {
            ChatAppTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                LaunchedEffect(state) { if (state is CallState.Idle) finish() }
                CallScreen(
                    state = state,
                    names = viewModel.names.value,
                    onAccept = ::acceptCall,
                    onDecline = viewModel::reject,
                    onHangUp = viewModel::hangUp
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        if (intent?.action == ACTION_ACCEPT) acceptCall()
    }

    private fun acceptCall() {
        val ringing = viewModel.state.value as? CallState.Ringing ?: return
        if (ringing.call.direction != CallDirection.INCOMING) return
        val permissions = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (ringing.call.isVideo) add(Manifest.permission.CAMERA)
        }
        acceptWithPermissions.launch(permissions.toTypedArray())
    }

    private fun showOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    companion object {
        const val ACTION_SHOW = "com.umang.chatapp.call.SHOW"
        const val ACTION_ACCEPT = "com.umang.chatapp.call.ACCEPT"
    }
}
