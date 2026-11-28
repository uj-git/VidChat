package com.umang.chatapp.presentation.chat.list

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import com.umang.chatapp.R
import com.umang.chatapp.presentation.common.components.BottomNavigationItem
import com.umang.chatapp.presentation.common.components.BottomNavigationMenu
import com.umang.chatapp.presentation.common.components.CommonProgressBar
import com.umang.chatapp.presentation.common.components.ConversationMeta
import com.umang.chatapp.presentation.common.components.ConversationRow
import com.umang.chatapp.presentation.common.components.ShowEventToast
import com.umang.chatapp.presentation.common.components.toListTime
import com.umang.chatapp.presentation.common.components.EmptyState
import com.umang.chatapp.presentation.common.components.SectionTitle
import com.umang.chatapp.presentation.common.components.navigateTo
import com.umang.chatapp.presentation.navigation.DestinationScreen
import com.umang.chatapp.ui.theme.ComponentSize
import com.umang.chatapp.ui.theme.Spacing
import com.umang.chatapp.ui.theme.VidChatTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatListScreen(
    chatListViewModel: ChatListViewModel,
    navController: NavController
) {
    ShowEventToast(chatListViewModel.event.value)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { chatListViewModel.refresh() }
    }

    if (!chatListViewModel.loaded.value) {
        CommonProgressBar()
        return
    }

    val chats = chatListViewModel.conversations.value
    val me = chatListViewModel.myPhoneNumber

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = VidChatTheme.colors.topBarContainer,
                    titleContentColor = VidChatTheme.colors.onTopBarContainer,
                    actionIconContentColor = VidChatTheme.colors.onTopBarContainer
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.logo),
                            contentDescription = null,
                            modifier = Modifier
                                .size(ComponentSize.LogoSmall)
                                .clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.width(Spacing.Medium))
                        Text(text = "VidChat", style = MaterialTheme.typography.titleLarge)
                    }
                },
                actions = {
                    IconButton(onClick = { navigateTo(navController, DestinationScreen.Contacts.route) }) {
                        Icon(
                            imageVector = Icons.Default.Contacts,
                            contentDescription = "Contacts"
                        )
                    }
                }
            )
        },
        bottomBar = {
            BottomNavigationMenu(
                selectedItem = BottomNavigationItem.ChatList,
                navController = navController
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            SectionTitle(text = "Chats")

            if (chats.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    EmptyState(
                        icon = Icons.Outlined.ChatBubbleOutline,
                        title = "No chats yet",
                        subtitle = "Open Contacts to start a conversation"
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = Spacing.Small)
                ) {
                    items(chats, key = { it.peerPhoneNumber }) { conversation ->
                        val last = conversation.lastMessage
                        val preview = last?.payload?.let { text ->
                            if (last.senderPhoneNumber == me) "You: $text" else text
                        }
                        ConversationRow(
                            name = conversation.peerLabel,
                            subtitle = preview ?: conversation.peerPhoneNumber,
                            trailing = {
                                ConversationMeta(
                                    time = last?.sentAt.toListTime(),
                                    unreadCount = conversation.unreadCount
                                )
                            },
                            onClick = {
                                navigateTo(
                                    navController,
                                    DestinationScreen.SingleChat.createRoute(conversation.peerPhoneNumber)
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}
