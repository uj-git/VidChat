package com.umang.chatapp.presentation.groupchat

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Videocam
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavController
import com.umang.chatapp.domain.model.GroupMessage
import com.umang.chatapp.presentation.auth.AuthViewModel
import com.umang.chatapp.presentation.common.components.MessageBubble
import com.umang.chatapp.presentation.common.components.MessageInputBar
import com.umang.chatapp.presentation.common.components.UserAvatar
import com.umang.chatapp.ui.theme.ComponentSize
import com.umang.chatapp.ui.theme.Spacing
import com.umang.chatapp.ui.theme.VidChatTheme

@Composable
fun GroupChatScreen(
    authViewModel: AuthViewModel,
    groupChatViewModel: GroupChatViewModel,
    navController: NavController,
    groupId: String
) {
    var reply by rememberSaveable { mutableStateOf("") }
    val myUser = authViewModel.userData.value
    val currentGroup = groupChatViewModel.groupChats.value.firstOrNull { it.groupId == groupId }

    LaunchedEffect(Unit) { groupChatViewModel.populateGroupChats(groupId) }
    BackHandler { groupChatViewModel.depopulateGroupChats() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            GroupChatHeader(
                groupName = currentGroup?.groupName.orEmpty(),
                memberCount = currentGroup?.members?.size ?: 0,
                onBackClicked = {
                    navController.popBackStack()
                    groupChatViewModel.depopulateGroupChats()
                },
                onVideoCallClicked = { },
                onAudioCallClicked = { }
            )
        },
        bottomBar = {
            MessageInputBar(
                value = reply,
                onValueChange = { reply = it },
                onSend = {
                    groupChatViewModel.onSendGroupMessage(groupId, reply)
                    reply = ""
                }
            )
        }
    ) { padding ->
        GroupMessageBox(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            groupMessages = groupChatViewModel.groupChatMessages.value,
            currentUserId = myUser?.phoneNumber.orEmpty()
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupChatHeader(
    groupName: String,
    memberCount: Int,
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
            Column {
                Text(
                    text = groupName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (memberCount > 0) {
                    Text(
                        text = "$memberCount members",
                        style = MaterialTheme.typography.labelSmall,
                        color = VidChatTheme.colors.onTopBarContainerMuted
                    )
                }
            }
        },
        actions = {
            IconButton(onClick = onVideoCallClicked) {
                Icon(Icons.Default.Videocam, contentDescription = "Group video call")
            }
            IconButton(onClick = onAudioCallClicked) {
                Icon(Icons.Default.Phone, contentDescription = "Group audio call")
            }
        }
    )
}

@Composable
private fun GroupMessageBox(
    modifier: Modifier,
    groupMessages: List<GroupMessage>,
    currentUserId: String
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = Spacing.Medium, vertical = Spacing.Small),
        verticalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall)
    ) {
        items(groupMessages) { msg ->
            val isMine = msg.senderId == currentUserId
            MessageBubble(
                text = msg.message.orEmpty(),
                timeLabel = "",
                isMine = isMine,
                // Group bubbles carry the sender's avatar so overlapping
                // speakers stay distinguishable; 1:1 chats don't need it.
                leading = if (isMine) {
                    null
                } else {
                    { UserAvatar(name = msg.senderId, size = ComponentSize.AvatarSmall) }
                }
            )
        }
    }
}
