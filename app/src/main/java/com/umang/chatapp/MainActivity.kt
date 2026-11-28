package com.umang.chatapp

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import com.umang.chatapp.data.push.PushIntents
import com.umang.chatapp.presentation.navigation.NavGraph
import com.umang.chatapp.ui.theme.ChatAppTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    /** Peer whose chat a tapped message notification asked for; consumed by NavGraph once signed in. */
    private val openChatWith = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) readDeepLink(intent)
        setContent {
            ChatAppTheme {
                NavGraph(
                    openChatWith = openChatWith.value,
                    onOpenChatHandled = { openChatWith.value = null }
                )
            }
        }
    }

    // singleTask: a notification tap while the app is open lands here instead of stacking a copy.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readDeepLink(intent)
    }

    // Our own notifications and FCM's system-tray ones both carry the push data keys as extras.
    private fun readDeepLink(intent: Intent?) {
        val extras = intent?.extras ?: return
        if (extras.getString(PushIntents.KEY_TYPE) == PushIntents.TYPE_CHAT) {
            openChatWith.value = extras.getString(PushIntents.KEY_SENDER)
        }
    }
}
