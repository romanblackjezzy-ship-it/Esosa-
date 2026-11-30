package com.example.ui.screens

import android.net.Uri
import java.io.File
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.UiState
import com.example.data.model.CallType
import com.example.data.model.ChannelComment
import com.example.data.model.ChatKind
import com.example.data.model.ChatRoom
import com.example.data.model.MessageSearchHit
import com.example.data.model.PublicUserProfile
import com.example.data.model.RoomMessage
import com.example.data.model.RoomTypingStatus
import com.example.data.model.StoryItem
import com.example.data.model.UserProfile
import com.example.ui.components.ChatSearchBar
import com.example.ui.components.CreateStoryDialog
import com.example.ui.components.NewChatDialog
import com.example.ui.components.RoomsLoadingSkeleton
import com.example.ui.components.StoriesStrip
import com.example.ui.components.StoryViewerDialog
import com.example.ui.components.TelegramAvatarCircle
import com.example.ui.components.TypingMiniDots
import com.example.ui.components.buildHighlightedText
import com.example.ui.components.formatRelativeThreadTime
import com.example.ui.theme.InstagramBlue
import com.example.ui.theme.InstagramStoryGradient
import com.example.ui.theme.telegramColors

enum class ChatFolderFilter(val label: String, val tag: String) {
    ALL("Primary", "folder_all"),
    PERSONAL("General", "folder_personal"),
    GROUPS("Groups", "folder_groups"),
    CHANNELS("Channels", "folder_channels"),
    ARCHIVED("Archived", "folder_archived")
}

@Composable
fun MessagesScreen(
    currentUserId: String,
    roomsState: UiState<List<ChatRoom>>,
    selectedRoomId: String?,
    activeRoom: ChatRoom?,
    activeMessagesState: UiState<List<RoomMessage>>,
    userProfile: UserProfile = UserProfile(),
    publicProfiles: List<PublicUserProfile> = emptyList(),
    stories: List<StoryItem> = emptyList(),
    typingUsers: List<RoomTypingStatus> = emptyList(),
    roomTypingMap: Map<String, List<RoomTypingStatus>> = emptyMap(),
    searchQuery: String = "",
    matchingMessages: List<MessageSearchHit> = emptyList(),
    isSearchingMessages: Boolean = false,
    highlightedMessageId: String? = null,
    actionError: String?,
    isBusy: Boolean,
    isSendingMessage: Boolean = false,
    photoUploadProgress: Float? = null,
    photoUploadPreviewUri: String? = null,
    replyingToMessage: RoomMessage? = null,
    editingMessage: RoomMessage? = null,
    channelCommentsMap: Map<String, List<ChannelComment>> = emptyMap(),
    onOpenRoom: (String?) -> Unit,
    onSearchQueryChanged: (String) -> Unit = {},
    onOpenSearchResult: (String, String?) -> Unit = { roomId, _ -> onOpenRoom(roomId) },
    onClearHighlight: () -> Unit = {},
    onCreateRoom: (String, String, ChatKind) -> Unit,
    onStartDirectChat: ((targetUid: String?, targetUsername: String, targetDisplayName: String, targetPhotoUrl: String) -> Unit)? = null,
    onJoinRoomByCode: (String) -> Unit = {},
    onTogglePinRoom: (String) -> Unit = {},
    onToggleArchiveRoom: (String) -> Unit = {},
    onToggleMuteRoom: (String) -> Unit = {},
    onToggleBlockRoom: (String, Boolean) -> Unit = { _, _ -> },
    onReportRoom: (ChatRoom) -> Unit = {},
    onToggleChannelSubscribe: (String) -> Unit = {},
    onAddGroupMember: (String, String) -> Unit = { _, _ -> },
    onRemoveGroupMember: (String, String) -> Unit = { _, _ -> },
    onToggleGroupAdmin: (String, String) -> Unit = { _, _ -> },
    onUpdateGroupDescription: (String, String) -> Unit = { _, _ -> },
    onSetDisappearingTimer: (String, Int) -> Unit = { _, _ -> },
    onSetRoomWallpaper: (String, String) -> Unit = { _, _ -> },
    onDraftChanged: (ChatRoom?, String) -> Unit = { _, _ -> },
    onStopTyping: (ChatRoom?) -> Unit = {},
    onSendMessage: (ChatRoom, String) -> Unit,
    onScheduleMessage: (ChatRoom, String, Long) -> Unit = { _, _, _ -> },
    onSendVoiceNote: (ChatRoom, Int, File?) -> Unit = { _, _, _ -> },
    onSendStickerOrGif: (ChatRoom, String, Boolean, String?) -> Unit = { _, _, _, _ -> },
    onSendDocumentAttachment: (ChatRoom, Uri) -> Unit = { _, _ -> },
    onSendCapturedPhoto: (ChatRoom, Uri, String, () -> Unit) -> Unit = { _, _, _, cleanup -> cleanup() },
    onSendCapturedVideo: (ChatRoom, Uri, String, () -> Unit) -> Unit = { _, _, _, cleanup -> cleanup() },
    onReplyMessage: (RoomMessage) -> Unit = {},
    onEditMessage: (RoomMessage) -> Unit = {},
    onCancelComposerMode: () -> Unit = {},
    onForwardMessage: (RoomMessage, ChatRoom) -> Unit = { _, _ -> },
    onPinMessage: (String, RoomMessage?) -> Unit = { _, _ -> },
    onAddChannelComment: (String, String, String) -> Unit = { _, _, _ -> },
    onStartCall: (ChatRoom, CallType) -> Unit = { _, _ -> },
    onOpenStory: (StoryItem) -> Unit = {},
    onPostStory: (String) -> Unit = {},
    onReportError: (String) -> Unit = {},
    onToggleReaction: (String, String, String) -> Unit = { _, _, _ -> },
    onDeleteMessage: (String, String) -> Unit,
    onDeleteRoomMessage: ((String, RoomMessage) -> Unit)? = null,
    onDeleteRoom: (ChatRoom) -> Unit,
    onClearError: () -> Unit,
    onUsernameClick: (String) -> Unit = {},
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showInspector by rememberSaveable { mutableStateOf(false) }
    val allRooms = (roomsState as? UiState.Success)?.data.orEmpty()
    val activeMessages = (activeMessagesState as? UiState.Success)?.data.orEmpty()

    if (onBack != null && selectedRoomId == null) {
        BackHandler { onBack() }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isSplitWorkspace = maxWidth >= 700.dp
        val isThreeColumnDesktop = maxWidth >= 1024.dp

        if (isSplitWorkspace) {
            Row(modifier = Modifier.fillMaxSize()) {
                InstagramInboxView(
                    currentUserId = currentUserId,
                    userProfile = userProfile,
                    publicProfiles = publicProfiles,
                    roomsState = roomsState,
                    stories = stories,
                    selectedRoomId = selectedRoomId,
                    roomTypingMap = roomTypingMap,
                    searchQuery = searchQuery,
                    matchingMessages = matchingMessages,
                    isSearchingMessages = isSearchingMessages,
                    actionError = actionError,
                    isBusy = isBusy,
                    onSearchQueryChanged = onSearchQueryChanged,
                    onOpenRoom = { onOpenRoom(it) },
                    onOpenSearchResult = onOpenSearchResult,
                    onCreateRoom = onCreateRoom,
                    onStartDirectChat = onStartDirectChat,
                    onJoinRoomByCode = onJoinRoomByCode,
                    onTogglePinRoom = onTogglePinRoom,
                    onToggleArchiveRoom = onToggleArchiveRoom,
                    onToggleMuteRoom = onToggleMuteRoom,
                    onStartVoiceCall = { room -> onStartCall(room, CallType.VOICE) },
                    onDeleteRoom = onDeleteRoom,
                    onOpenStory = onOpenStory,
                    onPostStory = onPostStory,
                    onClearError = onClearError,
                    onBack = onBack,
                    modifier = Modifier
                        .widthIn(min = 300.dp, max = 360.dp)
                        .fillMaxHeight()
                )

                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                if (selectedRoomId != null && activeRoom != null) {
                    ConversationScreen(
                        currentUserId = currentUserId,
                        room = activeRoom,
                        allRooms = allRooms,
                        messagesState = activeMessagesState,
                        typingUsers = typingUsers,
                        highlightedMessageId = highlightedMessageId,
                        actionError = actionError,
                        isSendingMessage = isSendingMessage,
                        photoUploadProgress = photoUploadProgress,
                        photoUploadPreviewUri = photoUploadPreviewUri,
                        defaultWallpaper = userProfile.wallpaper,
                        replyingToMessage = replyingToMessage,
                        editingMessage = editingMessage,
                        channelCommentsMap = channelCommentsMap,
                        showBackButton = false,
                        applyNavigationBarInsets = true,
                        onBack = { onOpenRoom(null) },
                        onOpenInfo = { showInspector = !showInspector },
                        onStartCall = { type -> onStartCall(activeRoom, type) },
                        onClearHighlight = onClearHighlight,
                        onDraftChanged = onDraftChanged,
                        onStopTyping = onStopTyping,
                        onSendMessage = { text -> onSendMessage(activeRoom, text) },
                        onScheduleMessage = { text, millis -> onScheduleMessage(activeRoom, text, millis) },
                        onSendVoiceNote = { sec, file -> onSendVoiceNote(activeRoom, sec, file) },
                        onSendStickerOrGif = { text, isGif, lbl -> onSendStickerOrGif(activeRoom, text, isGif, lbl) },
                        onSendDocumentAttachment = { uri -> onSendDocumentAttachment(activeRoom, uri) },
                        onSendCapturedPhoto = { uri, caption, cleanup ->
                            onSendCapturedPhoto(activeRoom, uri, caption, cleanup)
                        },
                        onSendCapturedVideo = { uri, caption, cleanup ->
                            onSendCapturedVideo(activeRoom, uri, caption, cleanup)
                        },
                        onReplyMessage = onReplyMessage,
                        onEditMessage = onEditMessage,
                        onCancelComposerMode = onCancelComposerMode,
                        onForwardMessage = onForwardMessage,
                        onPinMessage = { msg -> onPinMessage(activeRoom.id, msg) },
                        onAddChannelComment = { postId, commentText ->
                            onAddChannelComment(activeRoom.id, postId, commentText)
                        },
                        onReportError = onReportError,
                        onToggleReaction = { msgId, emoji -> onToggleReaction(activeRoom.id, msgId, emoji) },
                        onDeleteMessage = { msg ->
                            if (onDeleteRoomMessage != null) onDeleteRoomMessage(activeRoom.id, msg)
                            else onDeleteMessage(activeRoom.id, msg.id)
                        },
                        onTogglePin = { onTogglePinRoom(activeRoom.id) },
                        onToggleArchive = { onToggleArchiveRoom(activeRoom.id) },
                        onToggleMute = { onToggleMuteRoom(activeRoom.id) },
                        onDeleteRoom = { onDeleteRoom(activeRoom) },
                        onClearError = onClearError,
                        onUsernameClick = onUsernameClick,
                        modifier = Modifier.weight(1f)
                    )

                    if (isThreeColumnDesktop && showInspector) {
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ChatInfoInspectorPanel(
                            room = activeRoom,
                            messages = activeMessages,
                            defaultWallpaper = userProfile.wallpaper,
                            onClose = { showInspector = false },
                            onStartCall = { type -> onStartCall(activeRoom, type) },
                            onToggleMute = { onToggleMuteRoom(activeRoom.id) },
                            onTogglePin = { onTogglePinRoom(activeRoom.id) },
                            onToggleBlock = { blocked -> onToggleBlockRoom(activeRoom.id, blocked) },
                            onReport = { onReportRoom(activeRoom) },
                            onToggleSubscribe = { onToggleChannelSubscribe(activeRoom.id) },
                            onAddMember = { name -> onAddGroupMember(activeRoom.id, name) },
                            onRemoveMember = { name -> onRemoveGroupMember(activeRoom.id, name) },
                            onToggleAdmin = { name -> onToggleGroupAdmin(activeRoom.id, name) },
                            onUpdateDescription = { desc -> onUpdateGroupDescription(activeRoom.id, desc) },
                            onSetDisappearingTimer = { sec -> onSetDisappearingTimer(activeRoom.id, sec) },
                            onSetWallpaper = { wp -> onSetRoomWallpaper(activeRoom.id, wp.id) },
                            modifier = Modifier.width(320.dp)
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onBackground),
                                color = Color.Transparent,
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.ChatBubbleOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Your messages",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "Select a conversation on the left or send a private message to a friend.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        } else {
            if (selectedRoomId != null) {
                BackHandler { onOpenRoom(null) }
                ConversationScreen(
                    currentUserId = currentUserId,
                    room = activeRoom,
                    allRooms = allRooms,
                    messagesState = activeMessagesState,
                    typingUsers = typingUsers,
                    highlightedMessageId = highlightedMessageId,
                    actionError = actionError,
                    isSendingMessage = isSendingMessage,
                    photoUploadProgress = photoUploadProgress,
                    photoUploadPreviewUri = photoUploadPreviewUri,
                    defaultWallpaper = userProfile.wallpaper,
                    replyingToMessage = replyingToMessage,
                    editingMessage = editingMessage,
                    channelCommentsMap = channelCommentsMap,
                    showBackButton = true,
                    applyNavigationBarInsets = true,
                    onBack = { onOpenRoom(null) },
                    onOpenInfo = { showInspector = true },
                    onStartCall = { type -> activeRoom?.let { onStartCall(it, type) } },
                    onClearHighlight = onClearHighlight,
                    onDraftChanged = onDraftChanged,
                    onStopTyping = onStopTyping,
                    onSendMessage = { text -> activeRoom?.let { onSendMessage(it, text) } },
                    onScheduleMessage = { text, millis ->
                        activeRoom?.let { onScheduleMessage(it, text, millis) }
                    },
                    onSendVoiceNote = { sec, file -> activeRoom?.let { onSendVoiceNote(it, sec, file) } },
                    onSendStickerOrGif = { text, isGif, lbl ->
                        activeRoom?.let { onSendStickerOrGif(it, text, isGif, lbl) }
                    },
                    onSendDocumentAttachment = { uri ->
                        activeRoom?.let { onSendDocumentAttachment(it, uri) }
                    },
                    onSendCapturedPhoto = { uri, caption, cleanup ->
                        val targetRoom = activeRoom
                        if (targetRoom != null) onSendCapturedPhoto(targetRoom, uri, caption, cleanup)
                        else cleanup()
                    },
                    onSendCapturedVideo = { uri, caption, cleanup ->
                        val targetRoom = activeRoom
                        if (targetRoom != null) onSendCapturedVideo(targetRoom, uri, caption, cleanup)
                        else cleanup()
                    },
                    onReplyMessage = onReplyMessage,
                    onEditMessage = onEditMessage,
                    onCancelComposerMode = onCancelComposerMode,
                    onForwardMessage = onForwardMessage,
                    onPinMessage = { msg -> activeRoom?.let { onPinMessage(it.id, msg) } },
                    onAddChannelComment = { postId, commentText ->
                        activeRoom?.let { onAddChannelComment(it.id, postId, commentText) }
                    },
                    onReportError = onReportError,
                    onToggleReaction = { msgId, emoji -> onToggleReaction(selectedRoomId, msgId, emoji) },
                    onDeleteMessage = { msg ->
                        if (onDeleteRoomMessage != null) onDeleteRoomMessage(selectedRoomId, msg)
                        else onDeleteMessage(selectedRoomId, msg.id)
                    },
                    onTogglePin = { activeRoom?.let { onTogglePinRoom(it.id) } },
                    onToggleArchive = { activeRoom?.let { onToggleArchiveRoom(it.id) } },
                    onToggleMute = { activeRoom?.let { onToggleMuteRoom(it.id) } },
                    onDeleteRoom = { activeRoom?.let { onDeleteRoom(it) } },
                    onClearError = onClearError,
                    onUsernameClick = onUsernameClick,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                InstagramInboxView(
                    currentUserId = currentUserId,
                    userProfile = userProfile,
                    publicProfiles = publicProfiles,
                    roomsState = roomsState,
                    stories = stories,
                    selectedRoomId = null,
                    roomTypingMap = roomTypingMap,
                    searchQuery = searchQuery,
                    matchingMessages = matchingMessages,
                    isSearchingMessages = isSearchingMessages,
                    actionError = actionError,
                    isBusy = isBusy,
                    onSearchQueryChanged = onSearchQueryChanged,
                    onOpenRoom = { onOpenRoom(it) },
                    onOpenSearchResult = onOpenSearchResult,
                    onCreateRoom = onCreateRoom,
                    onStartDirectChat = onStartDirectChat,
                    onJoinRoomByCode = onJoinRoomByCode,
                    onTogglePinRoom = onTogglePinRoom,
                    onToggleArchiveRoom = onToggleArchiveRoom,
                    onToggleMuteRoom = onToggleMuteRoom,
                    onStartVoiceCall = { room -> onStartCall(room, CallType.VOICE) },
                    onDeleteRoom = onDeleteRoom,
                    onOpenStory = onOpenStory,
                    onPostStory = onPostStory,
                    onClearError = onClearError,
                    onBack = onBack,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Modal Inspector for compact or 2-column screens
        if (showInspector && activeRoom != null && !isThreeColumnDesktop) {
            Dialog(
                onDismissRequest = { showInspector = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                ChatInfoInspectorPanel(
                    room = activeRoom,
                    messages = activeMessages,
                    defaultWallpaper = userProfile.wallpaper,
                    onClose = { showInspector = false },
                    onStartCall = { type ->
                        showInspector = false
                        onStartCall(activeRoom, type)
                    },
                    onToggleMute = { onToggleMuteRoom(activeRoom.id) },
                    onTogglePin = { onTogglePinRoom(activeRoom.id) },
                    onToggleBlock = { blocked -> onToggleBlockRoom(activeRoom.id, blocked) },
                    onReport = { onReportRoom(activeRoom) },
                    onToggleSubscribe = { onToggleChannelSubscribe(activeRoom.id) },
                    onAddMember = { name -> onAddGroupMember(activeRoom.id, name) },
                    onRemoveMember = { name -> onRemoveGroupMember(activeRoom.id, name) },
                    onToggleAdmin = { name -> onToggleGroupAdmin(activeRoom.id, name) },
                    onUpdateDescription = { desc -> onUpdateGroupDescription(activeRoom.id, desc) },
                    onSetDisappearingTimer = { sec -> onSetDisappearingTimer(activeRoom.id, sec) },
                    onSetWallpaper = { wp -> onSetRoomWallpaper(activeRoom.id, wp.id) },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InstagramInboxView(
    currentUserId: String,
    userProfile: UserProfile,
    publicProfiles: List<PublicUserProfile>,
    roomsState: UiState<List<ChatRoom>>,
    stories: List<StoryItem>,
    selectedRoomId: String?,
    roomTypingMap: Map<String, List<RoomTypingStatus>> = emptyMap(),
    searchQuery: String,
    matchingMessages: List<MessageSearchHit>,
    isSearchingMessages: Boolean,
    actionError: String?,
    isBusy: Boolean,
    onSearchQueryChanged: (String) -> Unit,
    onOpenRoom: (String) -> Unit,
    onOpenSearchResult: (String, String?) -> Unit,
    onCreateRoom: (String, String, ChatKind) -> Unit,
    onStartDirectChat: ((targetUid: String?, targetUsername: String, targetDisplayName: String, targetPhotoUrl: String) -> Unit)? = null,
    onJoinRoomByCode: (String) -> Unit = {},
    onTogglePinRoom: (String) -> Unit,
    onToggleArchiveRoom: (String) -> Unit,
    onToggleMuteRoom: (String) -> Unit,
    onStartVoiceCall: (ChatRoom) -> Unit = {},
    onDeleteRoom: (ChatRoom) -> Unit,
    onOpenStory: (StoryItem) -> Unit,
    onPostStory: (String) -> Unit,
    onClearError: () -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val telegram = MaterialTheme.telegramColors
    var showCreateDialog by remember { mutableStateOf(false) }
    var showRequestsSheet by remember { mutableStateOf(false) }
    var selectedFolder by rememberSaveable { mutableStateOf(ChatFolderFilter.ALL) }
    var viewingStory by remember { mutableStateOf<StoryItem?>(null) }
    var showCreateStory by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                TopAppBar(
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("inbox_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    },
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showCreateDialog = true }
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = userProfile.username.ifBlank { stringResource(R.string.app_name) },
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 21.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = "New message options",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showCreateDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("top_bar_new_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "New Message",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                        actionIconContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.surface)
        ) {
            AnimatedVisibility(visible = actionError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = actionError.orEmpty(),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onClearError) { Text("Dismiss") }
                    }
                }
            }

            when (roomsState) {
                is UiState.Loading -> RoomsLoadingSkeleton()

                is UiState.Error -> {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Could not load messages", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = roomsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                is UiState.Success -> {
                    val rooms = roomsState.data
                    val trimmedQuery = remember(searchQuery) { searchQuery.trim() }
                    val cleanRooms = remember(rooms) {
                        rooms.filterNot {
                            it.chatKind == ChatKind.SAVED ||
                                it.id == "saved_messages" ||
                                it.id.startsWith("saved_") ||
                                it.title.equals("Saved Messages", ignoreCase = true)
                        }
                    }
                    val archivedCount = remember(cleanRooms) { cleanRooms.count { it.isArchived } }
                    val requestRooms = remember(cleanRooms) { cleanRooms.filter { it.isArchived } }

                    val matchingRoomIdsFromMessages = remember(matchingMessages) {
                        matchingMessages.map { it.room.id }.toSet()
                    }
                    val folderFilteredRooms = remember(cleanRooms, selectedFolder, trimmedQuery, matchingRoomIdsFromMessages) {
                        val base = if (trimmedQuery.isNotEmpty()) {
                            cleanRooms
                        } else {
                            when (selectedFolder) {
                                ChatFolderFilter.ALL -> cleanRooms.filterNot { it.isArchived }
                                ChatFolderFilter.PERSONAL -> cleanRooms.filter {
                                    !it.isArchived && it.chatKind == ChatKind.DIRECT
                                }
                                ChatFolderFilter.GROUPS -> cleanRooms.filter { !it.isArchived && it.chatKind == ChatKind.GROUP }
                                ChatFolderFilter.CHANNELS -> cleanRooms.filter { !it.isArchived && it.chatKind == ChatKind.CHANNEL }
                                ChatFolderFilter.ARCHIVED -> cleanRooms.filter { it.isArchived }
                            }
                        }

                        if (trimmedQuery.isEmpty()) base
                        else base.filter { room ->
                            room.title.contains(trimmedQuery, ignoreCase = true) ||
                                room.topic.contains(trimmedQuery, ignoreCase = true) ||
                                room.handle.contains(trimmedQuery, ignoreCase = true) ||
                                room.lastMessageText.contains(trimmedQuery, ignoreCase = true) ||
                                room.lastMessageSenderName.contains(trimmedQuery, ignoreCase = true) ||
                                room.memberNames.any { it.contains(trimmedQuery, ignoreCase = true) } ||
                                room.adminNames.any { it.contains(trimmedQuery, ignoreCase = true) } ||
                                matchingRoomIdsFromMessages.contains(room.id)
                        }
                    }

                    if (rooms.isNotEmpty() || searchQuery.isNotEmpty()) {
                        ChatSearchBar(
                            query = searchQuery,
                            onQueryChange = onSearchQueryChanged,
                            placeholder = stringResource(R.string.search_chats_placeholder),
                            clearContentDescription = stringResource(R.string.search_chats_clear),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }

                    if (trimmedQuery.isEmpty()) {
                        StoriesStrip(
                            userProfile = userProfile,
                            stories = stories,
                            onOpenStory = { story ->
                                viewingStory = story
                                onOpenStory(story)
                            },
                            onAddStoryClick = { showCreateStory = true }
                        )
                    }

                    if (trimmedQuery.isEmpty() && rooms.isNotEmpty()) {
                        val visibleFolders = remember(archivedCount) {
                            if (archivedCount > 0) ChatFolderFilter.entries
                            else ChatFolderFilter.entries.filterNot { it == ChatFolderFilter.ARCHIVED }
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(visibleFolders, key = { it.name }) { folder ->
                                val selected = selectedFolder == folder
                                val label = if (folder == ChatFolderFilter.ARCHIVED) {
                                    "Archived ($archivedCount)"
                                } else folder.label
                                Surface(
                                    selected = selected,
                                    onClick = { selectedFolder = folder },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    contentColor = if (selected) {
                                        MaterialTheme.colorScheme.surface
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag(folder.tag)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (trimmedQuery.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Messages",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            TextButton(
                                onClick = { showRequestsSheet = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("requests_link")
                            ) {
                                Text(
                                    text = if (requestRooms.isNotEmpty()) {
                                        "Requests (${requestRooms.size})"
                                    } else {
                                        "Requests"
                                    },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = InstagramBlue
                                )
                            }
                        }
                    }

                    if (rooms.isEmpty() && trimmedQuery.isEmpty()) {
                        EmptyEsosaChatsState(onCreateClick = { showCreateDialog = true })
                    } else if (trimmedQuery.isNotEmpty() &&
                        folderFilteredRooms.isEmpty() &&
                        matchingMessages.isEmpty() &&
                        !isSearchingMessages
                    ) {
                        EmptySearchResultsState(
                            query = trimmedQuery,
                            onClearClick = { onSearchQueryChanged("") }
                        )
                    } else if (trimmedQuery.isEmpty() && folderFilteredRooms.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("No messages in ${selectedFolder.label}", style = MaterialTheme.typography.titleMedium)
                                OutlinedButton(onClick = { selectedFolder = ChatFolderFilter.ALL }) {
                                    Text("Show Primary")
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 2.dp, bottom = 32.dp)
                        ) {
                            if (trimmedQuery.isEmpty()) {
                                items(folderFilteredRooms, key = { it.id }) { room ->
                                    val roomTypingList = roomTypingMap[room.id].orEmpty()
                                    InstagramDmChatRow(
                                        room = room,
                                        isSelected = room.id == selectedRoomId,
                                        searchQuery = "",
                                        roomTypingList = roomTypingList,
                                        onClick = { onOpenRoom(room.id) },
                                        onTogglePin = { onTogglePinRoom(room.id) },
                                        onToggleArchive = { onToggleArchiveRoom(room.id) },
                                        onToggleMute = { onToggleMuteRoom(room.id) },
                                        onStartVoiceCall = { onStartVoiceCall(room) },
                                        onDelete = { onDeleteRoom(room) }
                                    )
                                }
                            } else {
                                if (folderFilteredRooms.isNotEmpty()) {
                                    item(key = "header_conversations") {
                                        Text(
                                            text = "${stringResource(R.string.search_results_conversations)} (${folderFilteredRooms.size})",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                                .testTag("search_conversations_header")
                                        )
                                    }
                                    items(folderFilteredRooms, key = { "room_${it.id}" }) { room ->
                                        val roomTypingList = roomTypingMap[room.id].orEmpty()
                                        InstagramDmChatRow(
                                            room = room,
                                            isSelected = room.id == selectedRoomId,
                                            searchQuery = trimmedQuery,
                                            roomTypingList = roomTypingList,
                                            onClick = { onOpenRoom(room.id) },
                                            onTogglePin = { onTogglePinRoom(room.id) },
                                            onToggleArchive = { onToggleArchiveRoom(room.id) },
                                            onToggleMute = { onToggleMuteRoom(room.id) },
                                            onStartVoiceCall = { onStartVoiceCall(room) },
                                            onDelete = { onDeleteRoom(room) }
                                        )
                                    }
                                }

                                if (isSearchingMessages || matchingMessages.isNotEmpty()) {
                                    item(key = "header_messages") {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier
                                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                                .testTag("search_messages_header")
                                        ) {
                                            Text(
                                                text = if (matchingMessages.isNotEmpty()) {
                                                    "${stringResource(R.string.search_results_messages)} (${matchingMessages.size})"
                                                } else {
                                                    stringResource(R.string.search_results_messages)
                                                },
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                            if (isSearchingMessages) {
                                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                            }
                                        }
                                    }
                                    items(
                                        items = matchingMessages,
                                        key = { "msg_${it.room.id}_${it.message.id}" }
                                    ) { hit ->
                                        MessageSearchResultCard(
                                            hit = hit,
                                            searchQuery = trimmedQuery,
                                            onClick = { onOpenSearchResult(hit.room.id, hit.message.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRequestsSheet) {
        val archivedRequests = ((roomsState as? UiState.Success)?.data.orEmpty()).filter { it.isArchived }
        ModalBottomSheet(
            onDismissRequest = { showRequestsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
                    .testTag("message_requests_sheet"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Message requests",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                if (archivedRequests.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "No message requests",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "Messages from people you don't follow or archived threads appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    archivedRequests.forEach { requestRoom ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    showRequestsSheet = false
                                    onOpenRoom(requestRoom.id)
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            TelegramAvatarCircle(
                                title = requestRoom.title,
                                seedKey = requestRoom.id,
                                chatKind = requestRoom.chatKind,
                                avatarKey = requestRoom.avatarKey,
                                photoUrl = requestRoom.photoUrl.takeIf { it.isNotBlank() },
                                isOnline = requestRoom.isOnline,
                                size = 46.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = requestRoom.title,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = requestRoom.lastMessageText.ifBlank { "Tap to view request" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = { onToggleArchiveRoom(requestRoom.id) }
                            ) {
                                Text("Accept", color = InstagramBlue)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        NewChatDialog(
            isBusy = isBusy,
            onDismiss = { showCreateDialog = false },
            onConfirm = { title, topic, kind ->
                onCreateRoom(title, topic, kind)
                showCreateDialog = false
            },
            onJoinByCode = { code ->
                onJoinRoomByCode(code)
                showCreateDialog = false
            },
            publicProfiles = publicProfiles,
            currentUserId = currentUserId,
            onSelectDirectProfile = if (onStartDirectChat != null) {
                { contact ->
                    onStartDirectChat(
                        contact.uid,
                        contact.username,
                        contact.displayName,
                        contact.photoUrl
                    )
                    showCreateDialog = false
                }
            } else null
        )
    }

    val activeStory = viewingStory
    if (activeStory != null) {
        StoryViewerDialog(
            story = activeStory,
            onDismiss = { viewingStory = null }
        )
    }

    if (showCreateStory) {
        CreateStoryDialog(
            onDismiss = { showCreateStory = false },
            onPost = { text ->
                onPostStory(text)
                showCreateStory = false
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun InstagramDmChatRow(
    room: ChatRoom,
    isSelected: Boolean,
    searchQuery: String,
    roomTypingList: List<RoomTypingStatus> = emptyList(),
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleArchive: () -> Unit,
    onToggleMute: () -> Unit,
    onStartVoiceCall: () -> Unit,
    onDelete: () -> Unit
) {
    val telegram = MaterialTheme.telegramColors
    val highlightBg = MaterialTheme.colorScheme.primaryContainer
    val highlightFg = MaterialTheme.colorScheme.onPrimaryContainer
    var showMenu by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                else MaterialTheme.colorScheme.surface
            )
            .minimumInteractiveComponentSize()
            .combinedClickable(
                onClick = onClick,
                onLongClick = { showMenu = true },
                onLongClickLabel = "Message options"
            )
            .testTag("room_card_${room.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val showUnreadRing = room.unreadCount > 0 && room.chatKind == ChatKind.DIRECT
            Box(
                modifier = if (showUnreadRing) {
                    Modifier
                        .size(62.dp)
                        .border(2.dp, Brush.linearGradient(InstagramStoryGradient), CircleShape)
                        .padding(3.dp)
                } else {
                    Modifier.size(56.dp)
                },
                contentAlignment = Alignment.Center
            ) {
                TelegramAvatarCircle(
                    title = room.title,
                    seedKey = room.id,
                    chatKind = room.chatKind,
                    avatarKey = room.avatarKey,
                    photoUrl = room.photoUrl.takeIf { it.isNotBlank() },
                    isOnline = room.isOnline,
                    size = 56.dp
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = buildHighlightedText(
                            text = room.title,
                            query = searchQuery,
                            highlightBackground = highlightBg,
                            highlightTextColor = highlightFg
                        ),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = if (room.unreadCount > 0) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (room.isPinned) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = "Pinned",
                            tint = telegram.pinnedTint,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    if (room.isMuted) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsOff,
                            contentDescription = "Muted",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                if (roomTypingList.isNotEmpty()) {
                    val firstTyper = roomTypingList[0].displayName
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "$firstTyper is typing",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = InstagramBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        TypingMiniDots(color = InstagramBlue)
                    }
                } else {
                    val cleanSearch = searchQuery.trim()
                    val matchingMember = if (cleanSearch.isNotEmpty() &&
                        !room.title.contains(cleanSearch, ignoreCase = true) &&
                        !room.lastMessageText.contains(cleanSearch, ignoreCase = true)
                    ) {
                        room.memberNames.firstOrNull { it.contains(cleanSearch, ignoreCase = true) }
                            ?: room.adminNames.firstOrNull { it.contains(cleanSearch, ignoreCase = true) }
                    } else null

                    val previewBase = when {
                        matchingMember != null -> "Member: $matchingMember"
                        room.lastMessageSenderName.isNotBlank() && room.lastMessageText.isNotBlank() ->
                            "${room.lastMessageSenderName}: ${room.lastMessageText}"
                        room.lastMessageText.isNotBlank() -> room.lastMessageText
                        room.topic.isNotBlank() -> room.topic
                        else -> "Sent a message"
                    }
                    val timeSuffix = if (room.lastMessageAtMillis > 0L) {
                        " · ${formatRelativeThreadTime(room.lastMessageAtMillis)}"
                    } else {
                        ""
                    }
                    Text(
                        text = buildHighlightedText(
                            text = "$previewBase$timeSuffix",
                            query = searchQuery,
                            highlightBackground = highlightBg,
                            highlightTextColor = highlightFg
                        ),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (room.unreadCount > 0) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (room.unreadCount > 0) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (room.unreadCount > 0) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(InstagramBlue)
                    )
                }
                IconButton(
                    onClick = onClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("chat_camera_shortcut_${room.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoCamera,
                        contentDescription = "Open camera reply",
                        tint = if (room.unreadCount > 0) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            if ((room.chatKind == ChatKind.DIRECT || room.chatKind == ChatKind.GROUP) && !room.isBlocked) {
                DropdownMenuItem(
                    text = { Text("Voice Call") },
                    leadingIcon = { Icon(Icons.Filled.Call, contentDescription = null) },
                    onClick = { showMenu = false; onStartVoiceCall() }
                )
            }
            DropdownMenuItem(
                text = { Text(if (room.isPinned) "Unpin" else "Pin to Top") },
                leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                onClick = { showMenu = false; onTogglePin() }
            )
            DropdownMenuItem(
                text = { Text(if (room.isMuted) "Unmute messages" else "Mute messages") },
                leadingIcon = { Icon(Icons.Filled.NotificationsOff, contentDescription = null) },
                onClick = { showMenu = false; onToggleMute() }
            )
            DropdownMenuItem(
                text = { Text(if (room.isArchived) "Move to Primary" else "Move to Requests / Archive") },
                leadingIcon = {
                    Icon(if (room.isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive, contentDescription = null)
                },
                onClick = { showMenu = false; onToggleArchive() }
            )
            DropdownMenuItem(
                text = { Text("Delete chat") },
                leadingIcon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null) },
                onClick = { showMenu = false; onDelete() }
            )
        }
    }
}

@Composable
private fun EmptyEsosaChatsState(onCreateClick: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.widthIn(max = 380.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(34.dp))
            }
            Text("No messages yet", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
            Text(
                text = "Tap the compose icon to start a direct message or group chat.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onCreateClick,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = InstagramBlue, contentColor = Color.White),
                modifier = Modifier.padding(top = 6.dp).testTag("empty_create_room_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("New Message")
            }
        }
    }
}

@Composable
private fun EmptySearchResultsState(query: String, onClearClick: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().padding(28.dp).testTag("search_no_results_state"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(30.dp))
            }
            Text(stringResource(R.string.search_no_results_title), style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Nothing matched \"$query\". ${stringResource(R.string.search_no_results_subtitle)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onClearClick,
                modifier = Modifier.padding(top = 4.dp).minimumInteractiveComponentSize().testTag("empty_search_clear_button")
            ) {
                Text(stringResource(R.string.search_chats_clear))
            }
        }
    }
}

@Composable
private fun MessageSearchResultCard(
    hit: MessageSearchHit,
    searchQuery: String,
    onClick: () -> Unit
) {
    val highlightBg = MaterialTheme.colorScheme.primaryContainer
    val highlightFg = MaterialTheme.colorScheme.onPrimaryContainer
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 5.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("search_message_result_${hit.message.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    TelegramAvatarCircle(
                        title = hit.room.title,
                        seedKey = hit.room.id,
                        chatKind = hit.room.chatKind,
                        avatarKey = hit.room.avatarKey,
                        photoUrl = hit.room.photoUrl.takeIf { it.isNotBlank() },
                        size = 24.dp
                    )
                    Text(
                        text = hit.room.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatRelativeThreadTime(hit.message.createdAtMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val hitSnippet = when {
                hit.message.text.isNotBlank() -> hit.message.text
                !hit.message.imageUrl.isNullOrBlank() -> "📷 ${stringResource(R.string.room_photo_message_label)}"
                else -> ""
            }
            Text(
                text = buildHighlightedText(
                    text = "${hit.message.senderName}: $hitSnippet",
                    query = searchQuery,
                    highlightBackground = highlightBg,
                    highlightTextColor = highlightFg
                ),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
