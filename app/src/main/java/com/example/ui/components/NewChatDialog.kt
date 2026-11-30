package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ChatKind
import com.example.data.model.PublicUserProfile
import com.example.data.remote.FirestoreChatSyncService
import com.example.ui.theme.InstagramBlue
import com.example.ui.theme.InstagramStoryGradient
import kotlin.math.abs

data class SuggestedContact(
    val username: String,
    val displayName: String,
    val subtitle: String = "Suggested for you",
    val isOnline: Boolean = false,
    val seedColorIndex: Int = 0,
    val uid: String? = null,
    val photoUrl: String = ""
)

val SUGGESTED_DM_CONTACTS = listOf(
    SuggestedContact("isabelladiva", "Isabella Diva", "Active now", isOnline = true, seedColorIndex = 0),
    SuggestedContact("maya_lin", "Maya Lin", "Active 15m ago", isOnline = true, seedColorIndex = 1),
    SuggestedContact("elena_rostova", "Elena Rostova", "Active 1h ago", isOnline = false, seedColorIndex = 2),
    SuggestedContact("alex_mercer", "Alex Mercer", "Active today", isOnline = false, seedColorIndex = 3),
    SuggestedContact("sophia_v", "Sophia Vance", "Active now", isOnline = true, seedColorIndex = 4),
    SuggestedContact("david_k", "David Kim", "Suggested for you", isOnline = false, seedColorIndex = 5)
)

private val AVATAR_GRADIENTS = listOf(
    listOf(Color(0xFF7C3AED), Color(0xFFC026D3)),
    listOf(Color(0xFF2563EB), Color(0xFF06B6D4)),
    listOf(Color(0xFFF43F5E), Color(0xFFFB923C)),
    listOf(Color(0xFF10B981), Color(0xFF059669)),
    listOf(Color(0xFF8B5CF6), Color(0xFFEC4899)),
    listOf(Color(0xFF0284C7), Color(0xFF38BDF8))
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewChatDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (title: String, topic: String, kind: ChatKind) -> Unit,
    onJoinByCode: (String) -> Unit,
    publicProfiles: List<PublicUserProfile> = emptyList(),
    currentUserId: String = "",
    onSelectDirectProfile: ((SuggestedContact) -> Unit)? = null
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedUsername by remember { mutableStateOf<String?>(null) }
    var groupTitleInput by remember { mutableStateOf("") }
    var groupTopicInput by remember { mutableStateOf("") }
    var roomCodeInput by remember { mutableStateOf("") }
    var activeTab by remember { mutableIntStateOf(0) } // 0: Direct, 1: Group, 2: Join Code

    val trimmedSearch = searchQuery.trim().removePrefix("@")
    val trimmedCode = roomCodeInput.trim()

    val allContacts = remember(publicProfiles, currentUserId) {
        val now = System.currentTimeMillis()
        val liveContacts = publicProfiles.asSequence()
            .filter { it.userId.isNotBlank() && it.userId != currentUserId }
            .mapNotNull { profile ->
                val cleanUsername = profile.username.trim().removePrefix("@").ifBlank {
                    profile.displayName.trim().lowercase().replace(Regex("[^a-z0-9._-]+"), "_")
                }
                if (cleanUsername.isBlank()) return@mapNotNull null
                val liveOnline = profile.isOnline &&
                    profile.lastActiveAtMillis > 0L &&
                    (now - profile.lastActiveAtMillis) <= FirestoreChatSyncService.PRESENCE_STALE_WINDOW_MS
                val subtitle = when {
                    liveOnline -> "Active now"
                    profile.bio.isNotBlank() -> profile.bio.take(36)
                    else -> "Tap to chat"
                }
                SuggestedContact(
                    username = cleanUsername,
                    displayName = profile.displayName.ifBlank { cleanUsername },
                    subtitle = subtitle,
                    isOnline = liveOnline,
                    seedColorIndex = abs(profile.userId.hashCode()) % AVATAR_GRADIENTS.size,
                    uid = profile.userId,
                    photoUrl = profile.photoUrl
                )
            }
            .toList()
        val seenHandles = liveContacts.mapTo(hashSetOf()) { it.username.lowercase() }
        liveContacts + SUGGESTED_DM_CONTACTS.filterNot { it.username.lowercase() in seenHandles }
    }

    val filteredContacts = remember(trimmedSearch, allContacts) {
        if (trimmedSearch.isBlank()) {
            allContacts
        } else {
            allContacts.filter {
                it.username.contains(trimmedSearch, ignoreCase = true) ||
                    it.displayName.contains(trimmedSearch, ignoreCase = true)
            }
        }
    }

    val canChatDirect = selectedUsername != null || trimmedSearch.isNotBlank()
    val canCreateGroup = groupTitleInput.trim().isNotBlank()
    val canJoinCode = trimmedCode.length in 4..16

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 520.dp)
                .clip(RoundedCornerShape(20.dp))
                .testTag("new_chat_dialog"),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                // Header Bar (Instagram Direct Style)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("close_new_message_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Text(
                        text = when (activeTab) {
                            0 -> "New message"
                            1 -> "New group"
                            else -> "Join room"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    TextButton(
                        onClick = {
                            when (activeTab) {
                                0 -> {
                                    val target = selectedUsername ?: trimmedSearch
                                    if (target.isNotBlank()) {
                                        val matched = allContacts.firstOrNull {
                                            it.username.equals(target, ignoreCase = true)
                                        }
                                        if (onSelectDirectProfile != null) {
                                            onSelectDirectProfile(
                                                matched ?: SuggestedContact(
                                                    username = target,
                                                    displayName = target
                                                )
                                            )
                                        } else {
                                            onConfirm(target, "", ChatKind.DIRECT)
                                        }
                                    }
                                }
                                1 -> {
                                    if (canCreateGroup) {
                                        onConfirm(groupTitleInput.trim(), groupTopicInput.trim(), ChatKind.GROUP)
                                    }
                                }
                                else -> {
                                    if (canJoinCode) {
                                        onJoinByCode(trimmedCode)
                                    }
                                }
                            }
                        },
                        enabled = !isBusy && when (activeTab) {
                            0 -> canChatDirect
                            1 -> canCreateGroup
                            else -> canJoinCode
                        },
                        modifier = Modifier.testTag("confirm_create_room_button")
                    ) {
                        Text(
                            text = when (activeTab) {
                                0 -> "Chat"
                                1 -> "Create"
                                else -> "Join"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = if (when (activeTab) {
                                    0 -> canChatDirect
                                    1 -> canCreateGroup
                                    else -> canJoinCode
                                } && !isBusy) InstagramBlue else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                            )
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Mode Selector Tabs (Direct, Group, Join Code)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Direct", "Group", "Join Code").forEachIndexed { index, title ->
                        val selected = activeTab == index
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .clickable { activeTab = index }
                                .clip(RoundedCornerShape(20.dp))
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                when (activeTab) {
                    0 -> {
                        // Instagram "To:" Search Bar
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "To: ",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search name or username…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = {
                                        searchQuery = it
                                        selectedUsername = null
                                    },
                                    textStyle = TextStyle(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 14.5.sp
                                    ),
                                    cursorBrush = SolidColor(InstagramBlue),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("new_message_search_input")
                                        .testTag("create_room_email_input") // Backward compatibility for tests
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable {
                                            searchQuery = ""
                                            selectedUsername = null
                                        }
                                )
                            }
                        }

                        // Section Label: "Suggested"
                        Text(
                            text = if (trimmedSearch.isBlank()) "Suggested" else "Search results",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.padding(start = 18.dp, top = 8.dp, bottom = 4.dp)
                        )

                        // Contact Suggestions List
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp)
                        ) {
                            // If typed a custom username that isn't in list, offer direct message to that handle
                            if (trimmedSearch.isNotBlank() && filteredContacts.none { it.username.equals(trimmedSearch, ignoreCase = true) }) {
                                item(key = "custom_$trimmedSearch") {
                                    val isSelected = selectedUsername == trimmedSearch
                                    ContactRow(
                                        contact = SuggestedContact(
                                            username = trimmedSearch.lowercase(),
                                            displayName = "@$trimmedSearch",
                                            subtitle = "Start chat with @$trimmedSearch",
                                            isOnline = true,
                                            seedColorIndex = 0
                                        ),
                                        isSelected = isSelected,
                                        onClick = {
                                            selectedUsername = trimmedSearch
                                            if (onSelectDirectProfile != null) {
                                                onSelectDirectProfile(
                                                    SuggestedContact(
                                                        username = trimmedSearch.lowercase(),
                                                        displayName = trimmedSearch
                                                    )
                                                )
                                            } else {
                                                onConfirm(trimmedSearch, "", ChatKind.DIRECT)
                                            }
                                        }
                                    )
                                }
                            }

                            items(filteredContacts, key = { it.username }) { contact ->
                                val isSelected = selectedUsername == contact.username || (trimmedSearch.isNotBlank() && trimmedSearch.equals(contact.username, ignoreCase = true))
                                ContactRow(
                                    contact = contact,
                                    isSelected = isSelected,
                                    onClick = {
                                        selectedUsername = contact.username
                                        searchQuery = contact.username
                                    }
                                )
                            }
                        }
                    }

                    1 -> {
                        // Group Name and Topic
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = groupTitleInput,
                                onValueChange = { if (it.length <= 80) groupTitleInput = it },
                                label = { Text("Group Name") },
                                placeholder = { Text("Friends & Creators") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("create_room_title_input")
                            )
                            OutlinedTextField(
                                value = groupTopicInput,
                                onValueChange = { if (it.length <= 160) groupTopicInput = it },
                                label = { Text("Topic or description (optional)") },
                                placeholder = { Text("Photos, collabs & updates") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("create_room_topic_input")
                            )
                        }
                    }

                    2 -> {
                        // Join via Room Code
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Enter an invite code to join an existing group chat or broadcast channel.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = roomCodeInput,
                                onValueChange = { if (it.length <= 16) roomCodeInput = it.uppercase() },
                                label = { Text("Room Code") },
                                placeholder = { Text("ES1001") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("join_room_code_input")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactRow(
    contact: SuggestedContact,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val gradientColors = AVATAR_GRADIENTS[contact.seedColorIndex % AVATAR_GRADIENTS.size]
    val initials = contact.displayName
        .trim()
        .removePrefix("@")
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { contact.username.take(1).uppercase() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 9.dp)
            .testTag("new_message_user_item_${contact.username}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Circular Avatar with online indicator
        Box(modifier = Modifier.size(46.dp)) {
            if (contact.photoUrl.isNotBlank()) {
                TelegramAvatarCircle(
                    title = contact.displayName,
                    seedKey = contact.uid ?: contact.username,
                    chatKind = ChatKind.DIRECT,
                    photoUrl = contact.photoUrl,
                    isOnline = false,
                    size = 46.dp
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(Brush.linearGradient(gradientColors)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initials,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }
            if (contact.isOnline) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF22C55E))
                        .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                )
            }
        }

        // Names & Handle
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = contact.displayName,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "@${contact.username} • ${contact.subtitle}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Instagram Style Selection Check Circle
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(
                    if (isSelected) InstagramBlue else Color.Transparent
                )
                .border(
                    width = if (isSelected) 0.dp else 1.5.dp,
                    color = if (isSelected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isSelected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Selected",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
