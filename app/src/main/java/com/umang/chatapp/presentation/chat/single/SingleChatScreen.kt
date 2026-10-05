package com.umang.chatapp.presentation.chat.single

import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavController
import com.umang.chatapp.domain.model.ChatMessage
import com.umang.chatapp.domain.model.displayLabel
import com.umang.chatapp.presentation.auth.AuthViewModel
import com.umang.chatapp.presentation.chat.list.ChatListViewModel
import com.umang.chatapp.presentation.common.components.EmptyState
import com.umang.chatapp.presentation.common.components.MessageBubble
import com.umang.chatapp.presentation.common.components.MessageInputBar
import com.umang.chatapp.presentation.common.components.ShowEventToast
import com.umang.chatapp.presentation.common.components.UserAvatar
import com.umang.chatapp.presentation.common.components.toClockTime
import com.umang.chatapp.presentation.navigation.DestinationScreen
import com.umang.chatapp.ui.theme.ComponentSize
import com.umang.chatapp.ui.theme.Spacing
import com.umang.chatapp.ui.theme.VidChatTheme

@Composable
fun SingleChatScreen(
    authViewModel: AuthViewModel,
    chatListViewModel: ChatListViewModel,
    singleChatViewModel: SingleChatViewModel,
    navController: NavController,
    peerPhoneNumber: String
) {
    ShowEventToast(singleChatViewModel.event.value)
    var reply by rememberSaveable { mutableStateOf("") }

    val myUser = authViewModel.userData.value
    val peer = chatListViewModel.chats.value.firstOrNull { it.phoneNumber == peerPhoneNumber }
    val peerName = peer?.displayLabel ?: peerPhoneNumber
    val chatMessages = singleChatViewModel.chatMessages.value

    LaunchedEffect(Unit) { singleChatViewModel.populateMessages(peerPhoneNumber) }
    BackHandler { singleChatViewModel.depopulateMessages() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SingleChatHeader(
                name = peerName,
                phoneNumber = peerPhoneNumber,
                onBackClicked = {
                    navController.popBackStack()
                    singleChatViewModel.depopulateMessages()
                },
                onVideoCallClicked = {
                    navController.navigate(DestinationScreen.VideoCall.createRoute(peerPhoneNumber))
                },
                onAudioCallClicked = { }
            )
        },
        bottomBar = {
            MessageInputBar(
                value = reply,
                onValueChange = { reply = it },
                onSend = {
                    singleChatViewModel.onSendReply(peerPhoneNumber, reply)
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
            currentUserPhoneNumber = myUser?.phoneNumber
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SingleChatHeader(
    name: String,
    phoneNumber: String,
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
                        text = phoneNumber,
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
    currentUserPhoneNumber: String?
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
    LaunchedEffect(chatMessages.size) {
        listState.animateScrollToItem(chatMessages.lastIndex)
    }

    LazyColumn(
        modifier = modifier,
        state = listState,
        contentPadding = PaddingValues(horizontal = Spacing.Medium, vertical = Spacing.Small),
        verticalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall)
    ) {
        items(chatMessages, key = { "${it.senderPhoneNumber}-${it.sentAt}-${it.payload}" }) { msg ->
            MessageBubble(
                text = msg.payload.orEmpty(),
                timeLabel = msg.sentAt.toClockTime(),
                isMine = msg.senderPhoneNumber == currentUserPhoneNumber,
                status = msg.status
            )
        }
    }
}
