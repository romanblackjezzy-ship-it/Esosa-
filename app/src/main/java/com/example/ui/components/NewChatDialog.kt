package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ChatKind
import com.example.data.repository.ChatRepository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewChatDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (title: String, topic: String, kind: ChatKind) -> Unit,
    onJoinByCode: (String) -> Unit
) {
    var emailInput by remember { mutableStateOf("") }
    var groupTitleInput by remember { mutableStateOf("") }
    var groupTopicInput by remember { mutableStateOf("") }
    var roomCodeInput by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf(0) } // 0: Direct, 1: Group/Channel, 2: Join Code

    val trimmedEmail = emailInput.trim()
    val isValidEmail = ChatRepository.isValidEmail(trimmedEmail)
    val trimmedCode = roomCodeInput.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .widthIn(max = 520.dp)
            .testTag("new_chat_dialog"),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "New Message",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                TabRow(selectedTabIndex = activeTab) {
                    Tab(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        text = { Text("Direct") }
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        text = { Text("Group") }
                    )
                    Tab(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        text = { Text("Join Code") }
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (activeTab) {
                    0 -> {
                        Text(
                            text = "Enter a user's email address to start an encrypted direct message.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = emailInput,
                            onValueChange = { if (it.length <= 120) emailInput = it },
                            label = { Text("User Email") },
                            placeholder = { Text("teammate@esosa.app") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_room_email_input")
                        )
                    }
                    1 -> {
                        Text(
                            text = "Create a group chat for team collaboration and media sharing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = groupTitleInput,
                            onValueChange = { if (it.length <= 80) groupTitleInput = it },
                            label = { Text("Group Name") },
                            placeholder = { Text("Design Squad") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_room_title_input")
                        )
                        OutlinedTextField(
                            value = groupTopicInput,
                            onValueChange = { if (it.length <= 160) groupTopicInput = it },
                            label = { Text("Description / Topic (optional)") },
                            placeholder = { Text("App redesign syncs & specs") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_room_topic_input")
                        )
                    }
                    else -> {
                        Text(
                            text = "Enter a public room invite code to join an existing group or channel.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = roomCodeInput,
                            onValueChange = { if (it.length <= 16) roomCodeInput = it.uppercase() },
                            label = { Text("Room Invite Code") },
                            placeholder = { Text("ES1001") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("join_room_code_input")
                        )
                    }
                }
            }
        },
        confirmButton = {
            when (activeTab) {
                0 -> {
                    Button(
                        onClick = {
                            if (isValidEmail) {
                                onConfirm(trimmedEmail.lowercase(), "", ChatKind.DIRECT)
                            }
                        },
                        enabled = isValidEmail && !isBusy,
                        modifier = Modifier.testTag("confirm_create_room_button")
                    ) {
                        Text("Start Chat")
                    }
                }
                1 -> {
                    val isValidGroup = groupTitleInput.trim().isNotBlank()
                    Button(
                        onClick = {
                            if (isValidGroup) {
                                onConfirm(groupTitleInput.trim(), groupTopicInput.trim(), ChatKind.GROUP)
                            }
                        },
                        enabled = isValidGroup && !isBusy,
                        modifier = Modifier.testTag("confirm_create_room_button")
                    ) {
                        Text("Create Group")
                    }
                }
                else -> {
                    val isValidCode = trimmedCode.length in 4..16
                    Button(
                        onClick = {
                            if (isValidCode) {
                                onJoinByCode(trimmedCode)
                            }
                        },
                        enabled = isValidCode && !isBusy,
                        modifier = Modifier.testTag("confirm_join_room_button")
                    ) {
                        Text("Join Room")
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
