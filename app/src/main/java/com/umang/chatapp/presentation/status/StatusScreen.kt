package com.umang.chatapp.presentation.status

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import com.umang.chatapp.presentation.auth.AuthViewModel
import com.umang.chatapp.presentation.common.components.BottomNavigationItem
import com.umang.chatapp.presentation.common.components.BottomNavigationMenu
import com.umang.chatapp.presentation.common.components.CommonDivider
import com.umang.chatapp.presentation.common.components.CommonProgressBar
import com.umang.chatapp.presentation.common.components.ConversationRow
import com.umang.chatapp.presentation.common.components.EmptyState
import com.umang.chatapp.presentation.common.components.SectionTitle
import com.umang.chatapp.presentation.common.components.navigateTo
import com.umang.chatapp.presentation.navigation.DestinationScreen
import com.umang.chatapp.ui.theme.Spacing
import com.umang.chatapp.ui.theme.VidChatTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusScreen(
    authViewModel: AuthViewModel,
    statusViewModel: StatusViewModel,
    navController: NavController
) {
    val statuses = statusViewModel.status.value
    val userData = authViewModel.userData.value
    val myStatus = statuses.filter { it.user.userId == userData?.phoneNumber }
    val otherStatus = statuses.filter { it.user.userId != userData?.phoneNumber }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { statusViewModel.uploadStatus(it) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = VidChatTheme.colors.topBarContainer,
                    titleContentColor = VidChatTheme.colors.onTopBarContainer
                ),
                title = { Text(text = "Status", style = MaterialTheme.typography.titleLarge) }
            )
        },
        bottomBar = {
            BottomNavigationMenu(
                selectedItem = BottomNavigationItem.StatusList,
                navController = navController
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { launcher.launch("image/*") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = MaterialTheme.shapes.large
            ) {
                Icon(imageVector = Icons.Rounded.Edit, contentDescription = "Add status")
            }
        }
    ) { padding ->
        if (statusViewModel.inProgressStatus.value) {
            CommonProgressBar()
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (statuses.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState(
                        icon = Icons.Outlined.AddAPhoto,
                        title = "No statuses yet",
                        subtitle = "Share a photo to post your first one"
                    )
                }
                return@Column
            }

            if (myStatus.isNotEmpty()) {
                SectionTitle(text = "Your status")
                ConversationRow(
                    name = myStatus[0].user.name,
                    imageUrl = myStatus[0].user.imageUrl,
                    onClick = {
                        navigateTo(
                            navController,
                            DestinationScreen.SingleStatus.createRoute(myStatus[0].user.userId!!)
                        )
                    }
                )
                CommonDivider(modifier = Modifier.padding(horizontal = Spacing.Medium))
            }

            SectionTitle(text = "Recent updates")
            LazyColumn(contentPadding = PaddingValues(bottom = Spacing.Small)) {
                items(otherStatus.map { it.user }.distinct()) { user ->
                    ConversationRow(
                        name = user.name,
                        imageUrl = user.imageUrl,
                        onClick = {
                            navigateTo(
                                navController,
                                DestinationScreen.SingleStatus.createRoute(user.userId!!)
                            )
                        }
                    )
                }
            }
        }
    }
}
