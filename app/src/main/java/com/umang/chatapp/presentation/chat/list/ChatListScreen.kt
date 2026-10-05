package com.umang.chatapp.presentation.chat.list

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.umang.chatapp.R
import com.umang.chatapp.domain.model.displayLabel
import com.umang.chatapp.presentation.common.components.BottomNavigationItem
import com.umang.chatapp.presentation.common.components.BottomNavigationMenu
import com.umang.chatapp.presentation.common.components.ChatCard
import com.umang.chatapp.presentation.common.components.CommonProgressBar
import com.umang.chatapp.presentation.common.components.navigateTo
import com.umang.chatapp.presentation.navigation.DestinationScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatListScreen(
    chatListViewModel: ChatListViewModel,
    navController: NavController
) {
    LaunchedEffect(Unit) { chatListViewModel.loadChats() }

    if (chatListViewModel.inProcessChats.value) {
        CommonProgressBar()
        return
    }

    val chats = chatListViewModel.chats.value

    Scaffold(
        modifier = Modifier.navigationBarsPadding(),
        topBar = {
            TopAppBar(
                modifier = Modifier.shadow(25.dp),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xE6D1C021)),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Start) {
                        Image(
                            painter = painterResource(id = R.drawable.logo),
                            contentDescription = "Chat Logo",
                            modifier = Modifier.size(50.dp).clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "VidChat", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                    }
                },
                actions = {
                    IconButton(onClick = { navigateTo(navController, DestinationScreen.Contacts.route) }) {
                        Icon(imageVector = Icons.Default.Contacts, contentDescription = "Contacts", tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding()
                .background(Color(0xFFCCCCC2))
        ) {
            Text(text = "Chats", fontWeight = FontWeight.Bold, fontSize = 25.sp, modifier = Modifier.padding(8.dp))

            if (chats.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(text = "No Chats Available — add a contact to start one")
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(chats, key = { it.contactId }) { contact ->
                        ChatCard(imageUrl = null, name = contact.displayLabel) {
                            navigateTo(navController, DestinationScreen.SingleChat.createRoute(contact.phoneNumber))
                        }
                    }
                }
            }
            BottomNavigationMenu(selectedItem = BottomNavigationItem.ChatList, navController = navController)
        }
    }
}
