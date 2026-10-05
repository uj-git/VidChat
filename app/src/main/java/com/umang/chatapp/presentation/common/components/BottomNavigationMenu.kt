package com.umang.chatapp.presentation.common.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.navigation.NavController
import com.umang.chatapp.R
import com.umang.chatapp.presentation.navigation.DestinationScreen
import com.umang.chatapp.ui.theme.Elevation
import com.umang.chatapp.ui.theme.IconSize
import com.umang.chatapp.ui.theme.VidChatTheme

enum class BottomNavigationItem(val icon: Int, val navDestination: DestinationScreen) {
    ChatList(R.drawable.chaticon, DestinationScreen.ChatList),
    StatusList(R.drawable.status, DestinationScreen.StatusList),
    Profile(R.drawable.profile, DestinationScreen.Profile)
}

@Composable
fun BottomNavigationMenu(
    selectedItem: BottomNavigationItem,
    navController: NavController
) {
    NavigationBar(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .navigationBarsPadding(),
        containerColor = VidChatTheme.colors.navBarContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = Elevation.Level2
    ) {
        BottomNavigationItem.entries.forEach { item ->
            val selected = selectedItem == item
            NavigationBarItem(
                selected = selected,
                onClick = { navController.navigate(item.navDestination.route) },
                icon = {
                    Icon(
                        painter = painterResource(id = item.icon),
                        modifier = Modifier.size(IconSize.Default),
                        contentDescription = item.navDestination.route
                    )
                },
                label = { Text(text = item.name, style = MaterialTheme.typography.labelMedium) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = VidChatTheme.colors.navItemSelected,
                    selectedTextColor = VidChatTheme.colors.navItemSelected,
                    unselectedIconColor = VidChatTheme.colors.navItemUnselected,
                    unselectedTextColor = VidChatTheme.colors.navItemUnselected,
                    indicatorColor = VidChatTheme.colors.navIndicator
                )
            )
        }
    }
}
