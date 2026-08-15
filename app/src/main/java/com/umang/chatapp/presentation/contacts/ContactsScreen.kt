package com.umang.chatapp.presentation.contacts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.umang.chatapp.domain.model.Contact
import com.umang.chatapp.presentation.common.components.CommonProgressBar
import com.umang.chatapp.presentation.common.components.ShowEventToast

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
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(Color(0xE6D1C021)),
                title = { Text("Contacts", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog.value = true }) {
                Icon(Icons.Filled.PersonAdd, contentDescription = "Add contact")
            }
        }
    ) { padding ->
        if (contactsViewModel.inProgress.value && contacts.isEmpty()) {
            CommonProgressBar()
        } else {
            Column(modifier = Modifier.fillMaxSize().padding(padding).background(Color(0xFFCCCCC2))) {
                if (contacts.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(text = "No Contacts Yet")
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(contacts, key = { it.contactId }) { contact ->
                            ContactRow(
                                contact = contact,
                                onFavoriteClick = { contactsViewModel.toggleFavorite(contact.contactId) },
                                onBlockClick = { contactsViewModel.toggleBlock(contact.contactId) },
                                onRemoveClick = { contactsViewModel.removeContact(contact.contactId) }
                            )
                        }
                    }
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
    onFavoriteClick: () -> Unit,
    onBlockClick: () -> Unit,
    onRemoveClick: () -> Unit
) {
    Card(
        modifier = Modifier.padding(8.dp).fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = contact.nickname?.takeIf { it.isNotBlank() }
                        ?: contact.displayName?.takeIf { it.isNotBlank() }
                        ?: contact.username,
                    fontWeight = FontWeight.Bold
                )
                Text(text = contact.phoneNumber, style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                if (contact.blocked) {
                    Text(text = "Blocked", style = MaterialTheme.typography.labelSmall, color = Color.Red)
                }
            }
            IconButton(onClick = onFavoriteClick) {
                Icon(
                    imageVector = if (contact.favorite) Icons.Filled.Star else Icons.Outlined.Star,
                    contentDescription = "Favorite",
                    tint = if (contact.favorite) Color(0xFFD1C021) else Color.Gray
                )
            }
            IconButton(onClick = onBlockClick) {
                Icon(
                    imageVector = Icons.Filled.Block,
                    contentDescription = "Block",
                    tint = if (contact.blocked) Color.Red else Color.Gray
                )
            }
            IconButton(onClick = onRemoveClick) {
                Icon(imageVector = Icons.Filled.Delete, contentDescription = "Remove", tint = Color.Gray)
            }
        }
    }
}

@Composable
private fun AddContactDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var identifier by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(onClick = { if (identifier.isNotBlank()) onAdd(identifier) }) {
                Text("Add")
            }
        },
        dismissButton = {
            Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = Color.Gray)) {
                Text("Cancel")
            }
        },
        title = { Text("Add Contact") },
        text = {
            OutlinedTextField(
                value = identifier,
                onValueChange = { identifier = it },
                label = { Text("Username, phone, or email") },
                shape = RoundedCornerShape(8.dp)
            )
        }
    )
}
