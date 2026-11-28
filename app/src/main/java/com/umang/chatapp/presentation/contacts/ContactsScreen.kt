package com.umang.chatapp.presentation.contacts

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavController
import com.umang.chatapp.domain.model.Contact
import com.umang.chatapp.domain.model.displayLabel
import com.umang.chatapp.presentation.common.components.CommonProgressBar
import com.umang.chatapp.presentation.common.components.EmptyState
import com.umang.chatapp.presentation.common.components.ShowEventToast
import com.umang.chatapp.presentation.common.components.UserAvatar
import com.umang.chatapp.presentation.navigation.DestinationScreen
import com.umang.chatapp.ui.theme.Elevation
import com.umang.chatapp.ui.theme.IconSize
import com.umang.chatapp.ui.theme.Spacing
import com.umang.chatapp.ui.theme.VidChatTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsScreen(
    contactsViewModel: ContactsViewModel,
    navController: NavController
) {
    ShowEventToast(contactsViewModel.event.value)
    LaunchedEffect(Unit) { contactsViewModel.loadContacts() }

    val showAddDialog = remember { mutableStateOf(false) }
    val contacts = contactsViewModel.contacts.value

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = VidChatTheme.colors.topBarContainer,
                    titleContentColor = VidChatTheme.colors.onTopBarContainer,
                    navigationIconContentColor = VidChatTheme.colors.onTopBarContainer
                ),
                title = { Text(text = "Contacts", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog.value = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = MaterialTheme.shapes.large
            ) {
                Icon(Icons.Filled.PersonAdd, contentDescription = "Add contact")
            }
        }
    ) { padding ->
        when {
            contactsViewModel.inProgress.value && contacts.isEmpty() -> CommonProgressBar()

            contacts.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                EmptyState(
                    icon = Icons.Outlined.PersonOutline,
                    title = "No contacts yet",
                    subtitle = "Tap + to add someone by username or phone"
                )
            }

            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(vertical = Spacing.Small)
            ) {
                items(contacts, key = { it.contactId }) { contact ->
                    ContactRow(
                        contact = contact,
                        onClick = {
                            navController.navigate(DestinationScreen.SingleChat.createRoute(contact.phoneNumber))
                        },
                        onFavoriteClick = { contactsViewModel.toggleFavorite(contact.contactId) },
                        onBlockClick = { contactsViewModel.toggleBlock(contact.contactId) },
                        onRemoveClick = { contactsViewModel.removeContact(contact.contactId) }
                    )
                }
            }
        }
    }

    if (showAddDialog.value) {
        AddContactDialog(
            onDismiss = { showAddDialog.value = false },
            onAdd = { identifier ->
                contactsViewModel.addContact(identifier)
                showAddDialog.value = false
            }
        )
    }
}

@Composable
private fun ContactRow(
    contact: Contact,
    onClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onBlockClick: () -> Unit,
    onRemoveClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.Medium, vertical = Spacing.ExtraSmall)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.Level1)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.Medium),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(name = contact.displayLabel)
            Spacer(modifier = Modifier.width(Spacing.Medium))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = contact.displayLabel,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = contact.phoneNumber,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (contact.blocked) {
                    Text(
                        text = "Blocked",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier
                            .padding(top = Spacing.ExtraSmall)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(MaterialTheme.colorScheme.errorContainer)
                            .padding(horizontal = Spacing.Small, vertical = Spacing.Tiny)
                    )
                }
            }

            IconButton(onClick = onFavoriteClick) {
                Icon(
                    imageVector = if (contact.favorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    contentDescription = if (contact.favorite) "Unfavorite" else "Favorite",
                    tint = if (contact.favorite) {
                        VidChatTheme.colors.favoriteActive
                    } else {
                        VidChatTheme.colors.iconMuted
                    },
                    modifier = Modifier.size(IconSize.Default)
                )
            }
            IconButton(onClick = onBlockClick) {
                Icon(
                    imageVector = Icons.Filled.Block,
                    contentDescription = if (contact.blocked) "Unblock" else "Block",
                    tint = if (contact.blocked) {
                        MaterialTheme.colorScheme.error
                    } else {
                        VidChatTheme.colors.iconMuted
                    },
                    modifier = Modifier.size(IconSize.Default)
                )
            }
            IconButton(onClick = onRemoveClick) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Remove",
                    tint = VidChatTheme.colors.iconMuted,
                    modifier = Modifier.size(IconSize.Default)
                )
            }
        }
    }
}

@Composable
private fun AddContactDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var identifier by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        title = { Text(text = "Add contact", style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = identifier,
                onValueChange = { identifier = it },
                label = {
                    Text(
                        text = "Username, phone, or email",
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                textStyle = MaterialTheme.typography.bodyLarge,
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (identifier.isNotBlank()) onAdd(identifier) },
                enabled = identifier.isNotBlank()
            ) {
                Text(text = "Add", style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Cancel",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}
