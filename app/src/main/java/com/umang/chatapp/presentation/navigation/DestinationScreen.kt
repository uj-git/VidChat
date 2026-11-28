package com.umang.chatapp.presentation.navigation

sealed class DestinationScreen(var route: String) {
    object SignUp : DestinationScreen("signUpScreen")
    object Login : DestinationScreen("loginScreen")
    object Profile : DestinationScreen("profileScreen")
    object Contacts : DestinationScreen("contactsScreen")
    object ChatList : DestinationScreen("chatListScreen")
    object SingleChat : DestinationScreen("singleChatScreen/{peerPhoneNumber}") {
        fun createRoute(peerPhoneNumber: String) = "singleChatScreen/$peerPhoneNumber"
    }
    object VideoCall : DestinationScreen("videoCallScreen/{peerPhoneNumber}") {
        fun createRoute(peerPhoneNumber: String) = "videoCallScreen/$peerPhoneNumber"
    }
}
