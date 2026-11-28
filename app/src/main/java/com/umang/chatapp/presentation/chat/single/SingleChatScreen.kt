package com.umang.chatapp.presentation.chat.single

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavController
import com.umang.chatapp.domain.model.ChatMessage
import com.umang.chatapp.presentation.auth.AuthViewModel
import com.umang.chatapp.presentation.common.components.EmptyState
import com.umang.chatapp.presentation.common.components.MessageBubble
import com.umang.chatapp.presentation.common.components.MessageInputBar
import com.umang.chatapp.presentation.common.components.ShowEventToast
import com.umang.chatapp.presentation.common.components.UserAvatar
import com.umang.chatapp.presentation.common.components.toClockTime
import com.umang.chatapp.presentation.common.components.toPresenceLabel
import com.umang.chatapp.presentation.call.CallActivity
import com.umang.chatapp.ui.theme.ComponentSize
import com.umang.chatapp.ui.theme.Spacing
import com.umang.chatapp.ui.theme.VidChatTheme

@Composable
fun SingleChatScreen(
    authViewModel: AuthViewModel,
    singleChatViewModel: SingleChatViewModel,
    navController: NavController,
    peerPhoneNumber: String
) {
    ShowEventToast(singleChatViewModel.event.value)
    var reply by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current

    // Calls need the mic; video also asks for the camera but goes ahead without it (receive-only video).
    var pendingVideoCall by remember { mutableStateOf(false) }
    val callPermissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results[Manifest.permission.RECORD_AUDIO] != true) {
            Toast.makeText(context, "Microphone permission is needed for calls", Toast.LENGTH_LONG).show()
            return@rememberLauncherForActivityResult
        }
        singleChatViewModel.startCall(pendingVideoCall)
        CallActivity.show(context)
    }
    fun call(video: Boolean) {
        pendingVideoCall = video
        callPermissions.launch(
            if (video) arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
            else arrayOf(Manifest.permission.RECORD_AUDIO)
        )
    }

    val peerName = singleChatViewModel.peerName.value ?: peerPhoneNumber
    val chatMessages = singleChatViewModel.chatMessages.value
    val subtitle = when {
        singleChatViewModel.peerTyping.value -> "typing…"
        else -> singleChatViewModel.presence.value.toPresenceLabel() ?: peerPhoneNumber
    }

    // The ViewModel is scoped to this back-stack entry, so there is nothing to tear down on the
    // way out: system Back and the toolbar arrow both just pop, and the entry's state goes with it.
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SingleChatHeader(
                name = peerName,
                subtitle = subtitle,
                onBackClicked = { navController.popBackStack() },
                onVideoCallClicked = { call(video = true) },
                onAudioCallClicked = { call(video = false) }
            )
        },
        bottomBar = {
            MessageInputBar(
                value = reply,
                onValueChange = {
                    reply = it
                    singleChatViewModel.onDraftChanged(it)
                },
                onSend = {
                    singleChatViewModel.onSendReply(reply)
                    reply = ""
                }
            )
        }
    ) { padding ->
        MessageBox(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            chatMessages = chatMessages,
            currentUserPhoneNumber = singleChatViewModel.myPhoneNumber ?: authViewModel.userData.value?.phoneNumber,
            onReachedTop = singleChatViewModel::loadOlder,
            onVisible = singleChatViewModel::onMessagesVisible
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SingleChatHeader(
    name: String,
    subtitle: String,
    onBackClicked: () -> Unit,
    onVideoCallClicked: () -> Unit,
    onAudioCallClicked: () -> Unit
) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = VidChatTheme.colors.topBarContainer,
            titleContentColor = VidChatTheme.colors.onTopBarContainer,
            navigationIconContentColor = VidChatTheme.colors.onTopBarContainer,
            actionIconContentColor = VidChatTheme.colors.onTopBarContainer
        ),
        navigationIcon = {
            IconButton(onClick = onBackClicked) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
        },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UserAvatar(name = name, size = ComponentSize.AvatarSmall)
                Spacer(modifier = Modifier.width(Spacing.Medium))
                Column {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = VidChatTheme.colors.onTopBarContainerMuted,
                        maxLines = 1
                    )
                }
            }
        },
        actions = {
            IconButton(onClick = onVideoCallClicked) {
                Icon(Icons.Default.Videocam, contentDescription = "Video call")
            }
            IconButton(onClick = onAudioCallClicked) {
                Icon(Icons.Default.Phone, contentDescription = "Audio call")
            }
        }
    )
}

@Composable
private fun MessageBox(
    modifier: Modifier,
    chatMessages: List<ChatMessage>,
    currentUserPhoneNumber: String?,
    onReachedTop: () -> Unit,
    onVisible: (List<String>) -> Unit
) {
    if (chatMessages.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            EmptyState(
                icon = Icons.Outlined.ChatBubbleOutline,
                title = "No messages yet",
                subtitle = "Say hello to get the conversation going"
            )
        }
        return
    }

    val listState = rememberLazyListState()
    val lastId = chatMessages.last().id
    // Jump (no animation) to the newest message on open, then follow new ones. Until that first jump
    // the list sits at index 0, which must not count as "scrolled to the top" and page in history.
    var initialScrollDone by remember { mutableStateOf(false) }
    LaunchedEffect(lastId) {
        if (initialScrollDone) {
            listState.animateScrollToItem(chatMessages.lastIndex)
        } else {
            listState.scrollToItem(chatMessages.lastIndex)
            initialScrollDone = true
        }
    }

    // SEEN means "actually read": only report what is on screen while the screen is resumed,
    // not what loaded behind the lock screen or under another app.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentOnVisible by rememberUpdatedState(onVisible)
    val currentOnReachedTop by rememberUpdatedState(onReachedTop)
    LaunchedEffect(listState, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            snapshotFlow { listState.layoutInfo.visibleItemsInfo.map { it.key } }
                .collect { keys -> currentOnVisible(keys.filterIsInstance<String>()) }
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow { initialScrollDone && listState.firstVisibleItemIndex == 0 }
            .collect { atTop -> if (atTop) currentOnReachedTop() }
    }

    LazyColumn(
        modifier = modifier,
        state = listState,
        contentPadding = PaddingValues(horizontal = Spacing.Medium, vertical = Spacing.Small),
        verticalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall)
    ) {
        items(chatMessages, key = { it.id ?: "${it.senderPhoneNumber}-${it.sentAt}-${it.payload}" }) { msg ->
            MessageBubble(
                text = msg.payload.orEmpty(),
                timeLabel = msg.sentAt.toClockTime(),
                isMine = msg.senderPhoneNumber == currentUserPhoneNumber,
                status = msg.status
            )
        }
    }
}
