package com.umang.chatapp.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.umang.chatapp.presentation.auth.AuthViewModel
import com.umang.chatapp.presentation.auth.LoginScreen
import com.umang.chatapp.presentation.auth.SignUpScreen
import com.umang.chatapp.presentation.chat.list.ChatListScreen
import com.umang.chatapp.presentation.chat.single.SingleChatScreen
import com.umang.chatapp.presentation.common.components.ShowEventToast
import com.umang.chatapp.presentation.contacts.ContactsScreen
import com.umang.chatapp.presentation.profile.ProfileScreen
import com.umang.chatapp.presentation.videocall.VideoCallScreen

/**
 * Only [AuthViewModel] lives at the root: it is the session, and Login/SignUp/Profile share it.
 * Every other ViewModel is scoped to its own back-stack entry (`hiltViewModel()` inside the
 * destination), so leaving a screen discards its state instead of leaking it into the next visit.
 */
@Composable
fun NavGraph(openChatWith: String? = null, onOpenChatHandled: () -> Unit = {}) {
    val navController = rememberNavController()
    val authViewModel = hiltViewModel<AuthViewModel>()
    val signedIn = authViewModel.signIn.value

    ShowEventToast(authViewModel.event.value)
    if (signedIn) NotificationPermissions()

    // A tapped message notification: open that chat on top of the chat list.
    LaunchedEffect(openChatWith, signedIn) {
        if (openChatWith != null && signedIn) {
            navController.navigate(DestinationScreen.SingleChat.createRoute(openChatWith)) {
                popUpTo(DestinationScreen.ChatList.route)
                launchSingleTop = true
            }
            onOpenChatHandled()
        }
    }

    // The one place that leaves the authenticated UI, for both logout and a 401. Clearing the
    // whole back stack is what stops system Back from returning to a screen with no session.
    var wasSignedIn by remember { mutableStateOf(signedIn) }
    LaunchedEffect(signedIn) {
        if (wasSignedIn && !signedIn) {
            navController.navigate(DestinationScreen.Login.route) {
                popUpTo(0)
                launchSingleTop = true
            }
        }
        wasSignedIn = signedIn
    }

    val start = if (signedIn) DestinationScreen.ChatList.route else DestinationScreen.SignUp.route
    NavHost(navController = navController, startDestination = start) {
        composable(DestinationScreen.SignUp.route) {
            SignUpScreen(navController = navController, viewModel = authViewModel)
        }
        composable(DestinationScreen.Login.route) {
            LoginScreen(viewModel = authViewModel, navController = navController)
        }
        composable(DestinationScreen.ChatList.route) {
            ChatListScreen(chatListViewModel = hiltViewModel(), navController = navController)
        }
        composable(DestinationScreen.Contacts.route) {
            ContactsScreen(contactsViewModel = hiltViewModel(), navController = navController)
        }
        composable(DestinationScreen.Profile.route) {
            ProfileScreen(
                authViewModel = authViewModel,
                profileViewModel = hiltViewModel(),
                navController = navController
            )
        }
        composable(DestinationScreen.SingleChat.route) {
            val peerPhoneNumber = it.arguments?.getString("peerPhoneNumber") ?: return@composable
            SingleChatScreen(
                authViewModel = authViewModel,
                singleChatViewModel = hiltViewModel(),
                navController = navController,
                peerPhoneNumber = peerPhoneNumber
            )
        }
        composable(DestinationScreen.VideoCall.route) {
            val peerPhoneNumber = it.arguments?.getString("peerPhoneNumber") ?: return@composable
            VideoCallScreen(navController = navController, peerPhoneNumber = peerPhoneNumber)
        }
    }
}
