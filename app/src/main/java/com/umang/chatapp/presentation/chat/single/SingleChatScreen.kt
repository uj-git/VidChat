package com.umang.chatapp.presentation.chat.single

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.umang.chatapp.R
import com.umang.chatapp.domain.model.ChatMessage
import com.umang.chatapp.domain.model.displayLabel
import com.umang.chatapp.presentation.auth.AuthViewModel
import com.umang.chatapp.presentation.chat.list.ChatListViewModel
import com.umang.chatapp.presentation.common.components.CommonDivider
import com.umang.chatapp.presentation.common.components.CommonImage
import com.umang.chatapp.presentation.common.components.ShowEventToast
import com.umang.chatapp.presentation.navigation.DestinationScreen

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

    LaunchedEffect(Unit) { singleChatViewModel.populateMessages(peerPhoneNumber) }
    BackHandler { singleChatViewModel.depopulateMessages() }

    Column {
        SingleChatHeader(
            name = peerName,
            onBackClicked = {
                navController.popBackStack()
                singleChatViewModel.depopulateMessages()
            },
            onVideoCallClicked = { navController.navigate(DestinationScreen.VideoCall.createRoute(peerPhoneNumber)) },
            onAudioCallClicked = { }
        )
        MessageBox(
            modifier = Modifier.weight(1f),
            chatMessages = singleChatViewModel.chatMessages.value,
            currentUserPhoneNumber = myUser?.phoneNumber
        )
        ReplyBox(
            reply = reply,
            onReplyChange = { reply = it },
            onSendReply = { singleChatViewModel.onSendReply(peerPhoneNumber, reply); reply = "" }
        )
    }
}

@Composable
fun SingleChatHeader(
    name: String,
    onBackClicked: () -> Unit,
    onVideoCallClicked: () -> Unit,
    onAudioCallClicked: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().wrapContentHeight().background(Color(0xE6D1C021)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Rounded.ArrowBack, contentDescription = null,
            modifier = Modifier.clickable { onBackClicked() }.padding(8.dp).size(25.dp)
        )
        CommonImage(data = null, modifier = Modifier.padding(8.dp).size(50.dp).clip(CircleShape))
        Text(text = name, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp))
        Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Icon(
                painter = painterResource(id = R.drawable.videoicon),
                contentDescription = "Video Call",
                modifier = Modifier.clickable { onVideoCallClicked() }.padding(8.dp).size(30.dp)
            )
            Icon(
                imageVector = Icons.Default.Phone,
                contentDescription = "Audio Call",
                modifier = Modifier.clickable { onAudioCallClicked() }.padding(8.dp)
            )
        }
    }
}

@Composable
fun MessageBox(modifier: Modifier, chatMessages: List<ChatMessage>, currentUserPhoneNumber: String?) {
    LazyColumn(modifier = modifier) {
        items(chatMessages, key = { "${it.senderPhoneNumber}-${it.sentAt}-${it.payload}" }) { msg ->
            val isMine = msg.senderPhoneNumber == currentUserPhoneNumber
            val alignment = if (isMine) Alignment.End else Alignment.Start
            val color = if (isMine) Color(0xFFDAD6C4) else Color(0xFFC4C43B)
            Column(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                horizontalAlignment = alignment
            ) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = msg.payload ?: "",
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(color).padding(12.dp),
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun ReplyBox(reply: String, onReplyChange: (String) -> Unit, onSendReply: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        CommonDivider()
        Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextField(value = reply, onValueChange = onReplyChange, maxLines = 3)
            Button(onClick = onSendReply, colors = ButtonDefaults.buttonColors(Color(0xE6A3A297))) {
                Text(text = "Send")
            }
        }
    }
}
