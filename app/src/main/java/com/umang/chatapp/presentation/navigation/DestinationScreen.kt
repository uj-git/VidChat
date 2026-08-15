package com.umang.chatapp.presentation.navigation

sealed class DestinationScreen(var route: String) {
    object SignUp : DestinationScreen("signUpScreen")
    object Login : DestinationScreen("loginScreen")
    object Profile : DestinationScreen("profileScreen")
    object Contacts : DestinationScreen("contactsScreen")
    object ChatList : DestinationScreen("chatListScreen")
    object SingleChat : DestinationScreen("singleChatScreen/{chatId}") {
        fun createRoute(chatId: String) = "singleChatScreen/$chatId"
    }
    object StatusList : DestinationScreen("statusListScreen")
    object SingleStatus : DestinationScreen("singleStatusScreen/{userId}") {
        fun createRoute(userId: String) = "singleStatusScreen/$userId"
    }
    object VideoCall : DestinationScreen("videoCallScreen/{chatId}") {
        fun createRoute(chatId: String) = "videoCallScreen/$chatId"
    }
}
