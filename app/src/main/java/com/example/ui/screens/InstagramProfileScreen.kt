package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.PersonPin
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.widthIn
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.core.UiState
import com.example.data.media.CameraPhotoHelper
import com.example.data.media.ImageCompressionPreset
import com.example.data.model.PostComment
import com.example.data.model.PublicUserProfile
import com.example.data.model.SocialFormatters
import com.example.data.model.SocialMediaType
import com.example.data.model.SocialPost
import com.example.data.model.SocialStory
import com.example.data.model.StoryHighlight
import com.example.data.model.UserFollowEdge
import com.example.core.LocalProfilePreferences
import com.example.data.model.UserProfile
import com.example.data.repository.SocialRepository
import com.example.ui.components.InstagramUserAvatar
import com.example.ui.components.SocialStoryViewerDialog
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

import com.example.ui.theme.InstagramBlue
import com.example.ui.theme.InstagramHairline
import com.example.ui.theme.InstagramHeartRed
import com.example.ui.theme.TelegramAvatarPairs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Share
import java.io.File
import kotlin.math.abs

private enum class ProfileGridTab {
    POSTS,
    REELS,
    TAGGED,
    SAVED,
    ARCHIVE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstagramProfileScreen(
    currentUid: String,
    userProfile: UserProfile,
    postsState: UiState<List<SocialPost>>,
    savedPostIds: Set<String>,
    followEdges: List<UserFollowEdge>,
    onOpenCreate: () -> Unit,
    onSelectPost: (SocialPost) -> Unit,
    onOpenMessages: () -> Unit,
    onOpenCalls: () -> Unit,
    onOpenSettings: () -> Unit,
    onUpdateLocalProfile: (displayName: String, username: String, bio: String) -> Unit,
    onUpdateProfilePhoto: (ByteArray, (String) -> Unit) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    stories: List<SocialStory> = emptyList(),
    archivedStories: List<SocialStory> = emptyList(),
    highlights: List<StoryHighlight> = emptyList(),
    onCreateHighlight: (title: String, storyIds: List<String>, coverUrl: String?) -> Unit = { _, _, _ -> },
    onDeleteHighlight: (String) -> Unit = {},
    onOpenHighlight: (StoryHighlight) -> Unit = {},
    onOpenStory: (SocialStory) -> Unit = {},
    onOpenArchivedStory: (SocialStory) -> Unit = onOpenStory,
    onAddStoryClick: () -> Unit = {},
    viewingUsername: String? = null,
    viewedPublicProfile: PublicUserProfile? = null,
    onBack: (() -> Unit)? = null,
    onToggleFollow: ((String, String) -> Unit)? = null,
    onMessageUser: ((String, String) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeGridTab by remember { mutableStateOf(ProfileGridTab.POSTS) }
    var showMenuSheet by remember { mutableStateOf(false) }
    var showSavedPostsSheet by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showAvatarChoiceSheet by remember { mutableStateOf(false) }
    var showCreateHighlightDialog by remember { mutableStateOf(false) }
    var activeHighlightViewer by remember { mutableStateOf<StoryHighlight?>(null) }
    var isUploadingAvatar by remember { mutableStateOf(false) }
    var cameraTempFile by remember { mutableStateOf<File?>(null) }
    var cameraTempUri by remember { mutableStateOf<Uri?>(null) }

    fun handleAvatarUri(uri: Uri) {
        isUploadingAvatar = true
        scope.launch {
            val bytesResult = withContext(Dispatchers.IO) {
                runCatching {
                    CameraPhotoHelper.compressUriToJpegBytesWithSizeCap(
                        context = context,
                        uri = uri,
                        maxBytes = ImageCompressionPreset.PROFILE_AVATAR.hardMaxBytes,
                        preset = ImageCompressionPreset.PROFILE_AVATAR
                    )
                }
            }
            bytesResult.onSuccess { bytes ->
                onUpdateProfilePhoto(bytes) {
                    isUploadingAvatar = false
                }
            }.onFailure {
                isUploadingAvatar = false
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) handleAvatarUri(uri)
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { saved ->
        val capturedUri = cameraTempUri
        if (saved && capturedUri != null) {
            cameraTempUri = null
            handleAvatarUri(capturedUri)
        } else {
            cameraTempFile?.delete()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            runCatching { CameraPhotoHelper.createTempPhotoTarget(context) }
                .onSuccess { (uri, file) ->
                    cameraTempUri = uri
                    cameraTempFile = file
                    takePictureLauncher.launch(uri)
                }
        }
    }

    fun launchCameraForAvatar() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            runCatching { CameraPhotoHelper.createTempPhotoTarget(context) }
                .onSuccess { (uri, file) ->
                    cameraTempUri = uri
                    cameraTempFile = file
                    takePictureLauncher.launch(uri)
                }
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val resolvedOwnHandle = remember(userProfile.username, userProfile.displayName, userProfile.phoneOrEmail, currentUid) {
        SocialRepository.resolveUsername(
            preferredUsername = userProfile.username,
            displayName = userProfile.displayName,
            email = userProfile.phoneOrEmail.takeIf { it.contains("@") },
            uid = currentUid
        )
    }

    val isCurrentUser = remember(viewingUsername, userProfile.username, resolvedOwnHandle) {
        val cleanViewing = viewingUsername?.trim()?.removePrefix("@").orEmpty()
        cleanViewing.isBlank() ||
            (userProfile.username.isNotBlank() && cleanViewing.equals(userProfile.username.trim().removePrefix("@"), ignoreCase = true)) ||
            cleanViewing.equals(resolvedOwnHandle.trim().removePrefix("@"), ignoreCase = true)
    }

    if (!isCurrentUser) {
        BackHandler { onBack?.invoke() }
    }

    val handleLabel = userProfile.username.ifBlank { resolvedOwnHandle }
    val targetHandle = remember(viewingUsername, handleLabel) {
        if (!viewingUsername.isNullOrBlank()) viewingUsername.trim().removePrefix("@")
        else handleLabel.trim().removePrefix("@")
    }

    val allPosts = (postsState as? UiState.Success)?.data.orEmpty()
    val authorSamplePost = remember(allPosts, targetHandle, viewedPublicProfile) {
        allPosts.firstOrNull {
            it.authorUsername.trim().removePrefix("@").equals(targetHandle, ignoreCase = true) ||
                it.authorDisplayName.trim().equals(targetHandle, ignoreCase = true) ||
                (!viewedPublicProfile?.userId.isNullOrBlank() && it.authorId == viewedPublicProfile?.userId)
        }
    }
    val authorSampleStory = remember(stories, targetHandle, viewedPublicProfile) {
        stories.firstOrNull {
            it.authorUsername.trim().removePrefix("@").equals(targetHandle, ignoreCase = true) ||
                (!viewedPublicProfile?.userId.isNullOrBlank() && it.authorId == viewedPublicProfile?.userId)
        }
    }
    val matchedPublicProfile = remember(viewedPublicProfile, targetHandle, authorSamplePost, authorSampleStory) {
        viewedPublicProfile?.takeIf { pub ->
            val cleanPubUser = pub.username.trim().removePrefix("@")
            val candidateUid = authorSamplePost?.authorId ?: authorSampleStory?.authorId
            (candidateUid != null && pub.userId == candidateUid) ||
                (cleanPubUser.isNotBlank() && cleanPubUser.equals(targetHandle, ignoreCase = true)) ||
                pub.displayName.trim().equals(targetHandle, ignoreCase = true) ||
                candidateUid == null
        } ?: viewedPublicProfile
    }
    val resolvedTargetHandle = if (isCurrentUser) {
        handleLabel.trim().removePrefix("@")
    } else {
        matchedPublicProfile?.username?.trim()?.removePrefix("@")?.takeIf { it.isNotBlank() } ?: targetHandle
    }
    val effectiveUid = if (isCurrentUser) {
        currentUid
    } else {
        matchedPublicProfile?.userId?.takeIf { it.isNotBlank() }
            ?: authorSamplePost?.authorId
            ?: authorSampleStory?.authorId
            ?: "user_$resolvedTargetHandle"
    }
    val effectiveDisplayName = if (isCurrentUser) {
        userProfile.displayName.ifBlank { handleLabel }
    } else {
        matchedPublicProfile?.displayName?.takeIf { it.isNotBlank() }
            ?: authorSamplePost?.authorDisplayName?.takeIf { it.isNotBlank() }
            ?: resolvedTargetHandle
    }
    val effectivePhotoUrl = if (isCurrentUser) {
        userProfile.photoUrl
    } else {
        matchedPublicProfile?.photoUrl?.takeIf { it.isNotBlank() }
            ?: authorSamplePost?.authorPhotoUrl?.takeIf { it.isNotBlank() }
            ?: authorSampleStory?.authorPhotoUrl.orEmpty()
    }
    val effectiveBio = if (isCurrentUser) {
        userProfile.bio
    } else {
        viewedPublicProfile?.bio?.takeIf { it.isNotBlank() }
            ?: matchedPublicProfile?.bio.orEmpty()
    }
    val effectiveHandleLabel = if (isCurrentUser) handleLabel else "@$resolvedTargetHandle"

    val profilePosts = remember(allPosts, effectiveUid, resolvedTargetHandle, isCurrentUser, currentUid) {
        if (isCurrentUser) allPosts.filter { it.authorId == currentUid }
        else allPosts.filter {
            it.authorUsername.trim().removePrefix("@").equals(resolvedTargetHandle, ignoreCase = true) ||
                (effectiveUid.isNotBlank() && it.authorId == effectiveUid)
        }
    }
    val profileReels = remember(profilePosts) { profilePosts.filter { it.mediaType == SocialMediaType.REEL } }
    val profileTaggedPosts = remember(allPosts, resolvedTargetHandle, handleLabel, isCurrentUser) {
        val checkHandle = if (isCurrentUser) handleLabel.trim().removePrefix("@") else resolvedTargetHandle
        allPosts.filter { post ->
            checkHandle.isNotBlank() && post.taggedUsernames.any { tag ->
                tag.trim().removePrefix("@").equals(checkHandle, ignoreCase = true)
            }
        }
    }
    val savedPosts = remember(allPosts, savedPostIds) { allPosts.filter { savedPostIds.contains(it.id) } }

    val displayedPosts = when (activeGridTab) {
        ProfileGridTab.POSTS -> profilePosts
        ProfileGridTab.REELS -> profileReels
        ProfileGridTab.TAGGED -> profileTaggedPosts
        ProfileGridTab.SAVED -> savedPosts
        ProfileGridTab.ARCHIVE -> emptyList()
    }
    val chunkedRows = remember(displayedPosts) { displayedPosts.chunked(3) }
    val chunkedArchiveRows = remember(archivedStories) { archivedStories.chunked(3) }

    val isFollowingTarget = remember(followEdges, currentUid, effectiveUid, resolvedTargetHandle, isCurrentUser) {
        if (isCurrentUser) false
        else followEdges.any {
            it.followerId == currentUid &&
                (it.targetUid == effectiveUid || it.targetUsername.trim().removePrefix("@").equals(resolvedTargetHandle, ignoreCase = true))
        }
    }
    val targetFollowersCount = remember(followEdges, effectiveUid, resolvedTargetHandle, profilePosts.size) {
        val count = followEdges.count {
            it.targetUid == effectiveUid || it.targetUsername.trim().removePrefix("@").equals(resolvedTargetHandle, ignoreCase = true)
        }
        if (count > 0) count else if (profilePosts.isNotEmpty()) 1 else 0
    }
    val targetFollowingCount = remember(followEdges, effectiveUid) {
        followEdges.count { it.followerId == effectiveUid }
    }
    val followersCount = remember(followEdges, currentUid) {
        followEdges.count { it.targetUid == currentUid }
    }
    val followingCount = remember(followEdges, currentUid) {
        followEdges.count { it.followerId == currentUid }
    }

    val activeStoryForUser = remember(stories, effectiveUid, resolvedTargetHandle, isCurrentUser, currentUid) {
        if (isCurrentUser) stories.firstOrNull { it.authorId == currentUid && it.isActiveStory() }
        else stories.firstOrNull {
            (it.authorId == effectiveUid || it.authorUsername.trim().removePrefix("@").equals(resolvedTargetHandle, ignoreCase = true)) && it.isActiveStory()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("instagram_profile_screen")
    ) {
        // Instagram Profile Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = if (isCurrentUser) 16.dp else 4.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (!isCurrentUser) {
                IconButton(
                    onClick = { onBack?.invoke() },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("profile_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
            Text(
                text = effectiveHandleLabel,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 21.sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isCurrentUser) {
                    IconButton(
                        onClick = onOpenCreate,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("profile_add_post_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddBox,
                            contentDescription = "Create post",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                    IconButton(
                        onClick = { showMenuSheet = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("profile_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Menu,
                            contentDescription = "Menu",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                } else {
                    IconButton(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Check out $effectiveHandleLabel on Esosa!")
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(sendIntent, "Share profile"))
                            }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = "Share",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            // Profile Header Section
            item(key = "profile_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            contentAlignment = Alignment.BottomEnd,
                            modifier = Modifier
                                .clickable {
                                    if (isCurrentUser) {
                                        showAvatarChoiceSheet = true
                                    } else if (activeStoryForUser != null) {
                                        onOpenStory(activeStoryForUser)
                                    }
                                }
                                .testTag("profile_avatar_button")
                        ) {
                            InstagramUserAvatar(
                                displayName = effectiveDisplayName,
                                photoUrl = effectivePhotoUrl,
                                seedKey = effectiveUid,
                                size = 86.dp,
                                showStoryRing = activeStoryForUser != null,
                                isStoryViewed = false
                            )
                            if (isCurrentUser) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(InstagramBlue)
                                        .border(2.dp, MaterialTheme.colorScheme.background, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CameraAlt,
                                        contentDescription = "Update photo",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.width(20.dp))

                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            ProfileStatColumn(
                                count = SocialFormatters.formatCompactCount(profilePosts.size),
                                label = "posts"
                            )
                            ProfileStatColumn(
                                count = SocialFormatters.formatCompactCount(if (isCurrentUser) followersCount else targetFollowersCount),
                                label = "followers"
                            )
                            ProfileStatColumn(
                                count = SocialFormatters.formatCompactCount(if (isCurrentUser) followingCount else targetFollowingCount),
                                label = "following"
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = effectiveDisplayName,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = effectiveBio.ifBlank { if (isCurrentUser) "No bio:" else "No bio yet" },
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                        color = if (effectiveBio.isNotBlank()) {
                            MaterialTheme.colorScheme.onBackground
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.testTag("profile_bio_text")
                    )
                    if (isUploadingAvatar && isCurrentUser) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Updating profile photo…",
                            style = MaterialTheme.typography.bodySmall,
                            color = InstagramBlue
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    // Instagram Action Buttons: Edit profile & Share profile (if self) or Follow & Message (if other user)
                    if (isCurrentUser) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ProfileSecondaryButton(
                                label = "Edit profile",
                                onClick = { showEditProfileDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_edit_button")
                            )
                            ProfileSecondaryButton(
                                label = "Share profile",
                                onClick = {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "Follow @$handleLabel on Esosa!")
                                    }
                                    runCatching {
                                        context.startActivity(Intent.createChooser(sendIntent, "Share profile"))
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_share_button")
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onToggleFollow?.invoke(effectiveUid, resolvedTargetHandle) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isFollowingTarget) MaterialTheme.colorScheme.surfaceVariant else InstagramBlue,
                                    contentColor = if (isFollowingTarget) MaterialTheme.colorScheme.onSurfaceVariant else Color.White
                                ),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_follow_button")
                            ) {
                                Text(if (isFollowingTarget) "Following" else "Follow", fontWeight = FontWeight.SemiBold)
                            }
                            ProfileSecondaryButton(
                                label = "Message",
                                onClick = { onMessageUser?.invoke(effectiveUid, resolvedTargetHandle) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_message_button")
                            )
                        }
                    }
                }
            }

            // Instagram Story Highlights Section
            item(key = "profile_highlights_section") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 4.dp)
                ) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_highlights_row"),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // "New" Highlight Action
                        if (isCurrentUser) {
                            item(key = "new_highlight_action") {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .clickable { showCreateHighlightDialog = true }
                                        .testTag("create_highlight_button")
                                ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f),
                                            shape = CircleShape
                                        )
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = "New Highlight",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Text(
                                    text = "New",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Existing Highlights
                        items(highlights, key = { it.id }) { highlight ->
                            var showHighlightMenu by remember { mutableStateOf(false) }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clickable {
                                        activeHighlightViewer = highlight
                                        onOpenHighlight(highlight)
                                    }
                                    .testTag("highlight_item_${highlight.id}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = 2.dp,
                                            brush = Brush.linearGradient(
                                                colors = listOf(
                                                    Color(0xFF833AB4),
                                                    Color(0xFFFD1D1D),
                                                    Color(0xFFFCB045)
                                                )
                                            ),
                                            shape = CircleShape
                                        )
                                        .padding(3.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val candidateCover = highlight.coverUrl.ifBlank {
                                        val firstStory = (stories + archivedStories).firstOrNull { it.id in highlight.storyIds }
                                        firstStory?.imageUrl.orEmpty()
                                    }
                                    if (candidateCover.isNotBlank()) {
                                        AsyncImage(
                                            model = candidateCover,
                                            contentDescription = highlight.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Text(
                                            text = highlight.title.take(1).uppercase(),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = highlight.title,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 68.dp),
                                        textAlign = TextAlign.Center
                                    )
                                    DropdownMenu(
                                        expanded = showHighlightMenu,
                                        onDismissRequest = { showHighlightMenu = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Delete highlight", color = MaterialTheme.colorScheme.error) },
                                            onClick = {
                                                showHighlightMenu = false
                                                onDeleteHighlight(highlight.id)
                                            },
                                            modifier = Modifier.testTag("delete_highlight_${highlight.id}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4-Tab Switcher: Posts | Reels | Tagged | Archive
            item(key = "profile_tabs") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    ProfileGridTabItem(
                        icon = Icons.Outlined.GridOn,
                        contentDescription = "Posts",
                        selected = activeGridTab == ProfileGridTab.POSTS,
                        onClick = { activeGridTab = ProfileGridTab.POSTS },
                        modifier = Modifier.weight(1f).testTag("profile_tab_posts")
                    )
                    ProfileGridTabItem(
                        icon = Icons.Outlined.PlayCircle,
                        contentDescription = "Reels",
                        selected = activeGridTab == ProfileGridTab.REELS,
                        onClick = { activeGridTab = ProfileGridTab.REELS },
                        modifier = Modifier.weight(1f).testTag("profile_tab_reels")
                    )
                    ProfileGridTabItem(
                        icon = Icons.Outlined.PersonPin,
                        contentDescription = "Tagged",
                        selected = activeGridTab == ProfileGridTab.TAGGED,
                        onClick = { activeGridTab = ProfileGridTab.TAGGED },
                        modifier = Modifier.weight(1f).testTag("profile_tab_tagged")
                    )
                    if (isCurrentUser) {
                        ProfileGridTabItem(
                            icon = Icons.Outlined.BookmarkBorder,
                            contentDescription = "Saved",
                            selected = activeGridTab == ProfileGridTab.SAVED,
                            onClick = { activeGridTab = ProfileGridTab.SAVED },
                            modifier = Modifier.weight(1f).testTag("profile_tab_saved")
                        )
                        ProfileGridTabItem(
                            icon = Icons.Outlined.History,
                            contentDescription = "Archive",
                            selected = activeGridTab == ProfileGridTab.ARCHIVE,
                            onClick = { activeGridTab = ProfileGridTab.ARCHIVE },
                            modifier = Modifier.weight(1f).testTag("profile_tab_archive")
                        )
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = InstagramHairline)
            }

            if (activeGridTab == ProfileGridTab.ARCHIVE) {
                item(key = "profile_archive_header") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("profile_archive_section")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Stories Archive",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Surface(
                                    color = InstagramBlue.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "${archivedStories.size} saved",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = InstagramBlue,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Expired stories are saved here privately after 24 hours.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (archivedStories.isEmpty()) {
                    item(key = "profile_archive_empty") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 32.dp, vertical = 44.dp)
                                .testTag("profile_archive_empty"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(38.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "No archived stories yet",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Stories disappear from your profile ring after 24 hours and stay saved here so you can replay them anytime.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(14.dp))
                            TextButton(onClick = onAddStoryClick) {
                                Text(
                                    text = "Create a story",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = InstagramBlue
                                )
                            }
                        }
                    }
                } else {
                    items(chunkedArchiveRows) { rowStories ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 1.5.dp),
                            horizontalArrangement = Arrangement.spacedBy(1.5.dp)
                        ) {
                            for (index in 0 until 3) {
                                val archivedStory = rowStories.getOrNull(index)
                                if (archivedStory != null) {
                                    val pair = TelegramAvatarPairs[
                                        ((archivedStory.authorId.hashCode() + index) and 0x7fffffff) % TelegramAvatarPairs.size
                                    ]
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(0.72f)
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                            .clickable { onOpenArchivedStory(archivedStory) }
                                            .testTag("profile_archive_tile_${archivedStory.id}")
                                    ) {
                                        if (archivedStory.imageUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = archivedStory.imageUrl,
                                                contentDescription = archivedStory.caption.ifBlank { "Archived story" },
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        Brush.verticalGradient(
                                                            listOf(pair.first, pair.second, Color(0xFF141414))
                                                        )
                                                    )
                                                    .padding(10.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = archivedStory.caption.ifBlank { "Story" },
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = Color.White,
                                                    maxLines = 4,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }

                                        Surface(
                                            color = Color.Black.copy(alpha = 0.58f),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(6.dp)
                                        ) {
                                            Text(
                                                text = SocialFormatters.formatArchiveDate(archivedStory.createdAtMillis),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 10.sp
                                                ),
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }

                                        if (archivedStory.hasVideo) {
                                            Icon(
                                                imageVector = Icons.Outlined.PlayCircle,
                                                contentDescription = "Video story",
                                                tint = Color.White,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(6.dp)
                                                    .size(18.dp)
                                            )
                                        }

                                        val reactionTotal = archivedStory.totalReactionsCount()
                                        if (reactionTotal > 0) {
                                            Surface(
                                                color = Color.Black.copy(alpha = 0.58f),
                                                shape = RoundedCornerShape(999.dp),
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(6.dp)
                                            ) {
                                                Text(
                                                    text = "❤️ $reactionTotal",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 10.sp
                                                    ),
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f).aspectRatio(0.72f))
                                }
                            }
                        }
                    }
                }
            } else if (displayedPosts.isEmpty()) {
                item(key = "profile_empty_grid") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp, vertical = 52.dp)
                            .testTag("profile_empty_grid"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val (title, subtitle) = when (activeGridTab) {
                            ProfileGridTab.POSTS -> "Capture the moment" to "Photos you share will appear on your profile grid."
                            ProfileGridTab.REELS -> "No Reels yet" to "Share a vertical Reel to showcase it here."
                            ProfileGridTab.TAGGED -> "Photos and videos of you" to "When people tag @$handleLabel in posts, they'll appear here."
                            ProfileGridTab.SAVED -> "Saved posts" to "Posts you bookmark will appear here."
                            ProfileGridTab.ARCHIVE -> "" to ""
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (activeGridTab != ProfileGridTab.TAGGED) {
                            Spacer(Modifier.height(14.dp))
                            TextButton(onClick = onOpenCreate) {
                                Text(
                                    text = if (activeGridTab == ProfileGridTab.REELS) "Create Reel" else "Share first photo",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = InstagramBlue
                                )
                            }
                        }
                    }
                }
            } else {
                items(chunkedRows) { rowPosts ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 1.5.dp),
                        horizontalArrangement = Arrangement.spacedBy(1.5.dp)
                    ) {
                        for (index in 0 until 3) {
                            val post = rowPosts.getOrNull(index)
                            if (post != null) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable { onSelectPost(post) }
                                        .testTag("profile_grid_tile_${post.id}")
                                ) {
                                    AsyncImage(
                                        model = post.displayImageUrls.firstOrNull().orEmpty(),
                                        contentDescription = post.caption.ifBlank { "Post" },
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (post.mediaType == SocialMediaType.REEL || post.hasVideo) {
                                        Icon(
                                            imageVector = Icons.Outlined.PlayCircle,
                                            contentDescription = if (post.mediaType == SocialMediaType.REEL) "Reel" else "Video",
                                            tint = Color.White,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .size(18.dp)
                                        )
                                    } else if (post.isCarousel) {
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.48f),
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(5.dp)
                                                .testTag("profile_grid_carousel_badge_${post.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.FilterNone,
                                                contentDescription = "Multiple photos",
                                                tint = Color.White,
                                                modifier = Modifier
                                                    .padding(3.dp)
                                                    .size(14.dp)
                                            )
                                        }
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMenuSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMenuSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp)
                    .testTag("profile_menu_sheet")
            ) {
                MenuSheetItem(
                    icon = Icons.Outlined.Forum,
                    label = "Messages",
                    onClick = {
                        showMenuSheet = false
                        onOpenMessages()
                    }
                )
                MenuSheetItem(
                    icon = Icons.Outlined.Call,
                    label = "Voice & Video Calls",
                    onClick = {
                        showMenuSheet = false
                        onOpenCalls()
                    }
                )
                MenuSheetItem(
                    icon = Icons.Outlined.History,
                    label = "Archive (${archivedStories.size})",
                    modifier = Modifier.testTag("profile_menu_archive"),
                    onClick = {
                        showMenuSheet = false
                        activeGridTab = ProfileGridTab.ARCHIVE
                    }
                )
                MenuSheetItem(
                    icon = Icons.Outlined.BookmarkBorder,
                    label = "Saved posts (${savedPosts.size})",
                    modifier = Modifier.testTag("profile_menu_saved_posts"),
                    onClick = {
                        showMenuSheet = false
                        showSavedPostsSheet = true
                    }
                )
                MenuSheetItem(
                    icon = Icons.Outlined.Settings,
                    label = "Settings, Privacy & Updates",
                    onClick = {
                        showMenuSheet = false
                        onOpenSettings()
                    }
                )
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                ListItem(
                    leadingContent = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = null,
                            tint = InstagramHeartRed
                        )
                    },
                    headlineContent = {
                        Text(
                            text = "Log out",
                            color = InstagramHeartRed,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    modifier = Modifier.clickable {
                        showMenuSheet = false
                        onSignOut()
                    }
                )
            }
        }
    }

    if (showSavedPostsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSavedPostsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .padding(bottom = 24.dp)
                    .testTag("profile_saved_posts_sheet")
            ) {
                Text(
                    text = "Saved posts",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                if (savedPosts.isEmpty()) {
                    Text(
                        text = "Tap the bookmark icon on any post to save it here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    val savedRows = savedPosts.chunked(3)
                    LazyColumn(
                        modifier = Modifier.height(340.dp),
                        verticalArrangement = Arrangement.spacedBy(1.5.dp)
                    ) {
                        items(savedRows) { rowPosts ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(1.5.dp)
                            ) {
                                for (idx in 0 until 3) {
                                    val savedItem = rowPosts.getOrNull(idx)
                                    if (savedItem != null) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                                .clickable {
                                                    showSavedPostsSheet = false
                                                    onSelectPost(savedItem)
                                                }
                                        ) {
                                            AsyncImage(
                                                model = savedItem.displayImageUrls.firstOrNull().orEmpty(),
                                                contentDescription = savedItem.caption.ifBlank { "Saved post" },
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            if (savedItem.mediaType == SocialMediaType.REEL) {
                                                Icon(
                                                    imageVector = Icons.Outlined.PlayCircle,
                                                    contentDescription = "Reel",
                                                    tint = Color.White,
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(6.dp)
                                                        .size(18.dp)
                                                )
                                            } else if (savedItem.isCarousel) {
                                                Surface(
                                                    color = Color.Black.copy(alpha = 0.48f),
                                                    shape = RoundedCornerShape(6.dp),
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(5.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.FilterNone,
                                                        contentDescription = "Multiple photos",
                                                        tint = Color.White,
                                                        modifier = Modifier
                                                            .padding(3.dp)
                                                            .size(14.dp)
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAvatarChoiceSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAvatarChoiceSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp)
            ) {
                Text(
                    text = if (activeStoryForUser != null) "Profile & Story" else "Update profile photo",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
                if (activeStoryForUser != null) {
                    MenuSheetItem(
                        icon = Icons.Outlined.PlayCircle,
                        label = "View your story",
                        onClick = {
                            showAvatarChoiceSheet = false
                            onOpenStory(activeStoryForUser)
                        }
                    )
                }
                MenuSheetItem(
                    icon = Icons.Outlined.AddCircleOutline,
                    label = "Add to your story",
                    onClick = {
                        showAvatarChoiceSheet = false
                        onAddStoryClick()
                    }
                )
                MenuSheetItem(
                    icon = Icons.Outlined.CameraAlt,
                    label = "Take photo with camera",
                    onClick = {
                        showAvatarChoiceSheet = false
                        launchCameraForAvatar()
                    }
                )
                MenuSheetItem(
                    icon = Icons.Outlined.GridOn,
                    label = "Choose from library",
                    onClick = {
                        showAvatarChoiceSheet = false
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
            }
        }
    }

    if (showEditProfileDialog) {
        val firebaseUser = Firebase.auth.currentUser
        val loginDisplayName = remember(showEditProfileDialog, userProfile.phoneOrEmail, firebaseUser) {
            LocalProfilePreferences.resolveFirebaseDisplayName(
                displayName = firebaseUser?.displayName,
                email = firebaseUser?.email ?: userProfile.phoneOrEmail.takeIf { it.contains("@") }
            )
        }
        val initialRestoredName = remember(showEditProfileDialog, userProfile.displayName, loginDisplayName) {
            userProfile.displayName.trim()
                .takeIf { it.isNotBlank() && !LocalProfilePreferences.isPlaceholderName(it) }
                ?: loginDisplayName
        }
        var nameDraft by remember(showEditProfileDialog, userProfile) { mutableStateOf(initialRestoredName) }
        var usernameDraft by remember(showEditProfileDialog, userProfile) { mutableStateOf(userProfile.username) }
        var bioDraft by remember(showEditProfileDialog, userProfile) { mutableStateOf(userProfile.bio) }

        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            title = { Text("Edit profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { if (it.length <= 60) nameDraft = it },
                        label = { Text("Name") },
                        placeholder = if (loginDisplayName.isNotBlank()) {
                            { Text(loginDisplayName) }
                        } else null,
                        trailingIcon = if (loginDisplayName.isNotBlank() && nameDraft.trim() != loginDisplayName) {
                            {
                                IconButton(
                                    onClick = { nameDraft = loginDisplayName },
                                    modifier = Modifier.testTag("restore_login_name_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Restore,
                                        contentDescription = "Restore login name"
                                    )
                                }
                            }
                        } else null,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_name_input")
                    )
                    val canChange = userProfile.canChangeUsername()
                    val remainingChanges = userProfile.remainingMonthlyUsernameChanges()
                    OutlinedTextField(
                        value = usernameDraft,
                        onValueChange = { if (canChange && it.length <= 32) usernameDraft = it },
                        label = { Text("Username") },
                        placeholder = { Text("Enter username") },
                        prefix = { Text("@") },
                        singleLine = true,
                        enabled = canChange,
                        supportingText = {
                            if (!canChange) {
                                Text("You have reached the limit of 3 username changes this month.", color = MaterialTheme.colorScheme.error)
                            } else {
                                Text("You can change your username $remainingChanges more time(s) this month.")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_username_input")
                    )
                    OutlinedTextField(
                        value = bioDraft,
                        onValueChange = { if (it.length <= 140) bioDraft = it },
                        label = { Text("Bio") },
                        placeholder = { Text("Write a bio") },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_bio_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalName = nameDraft.trim().ifBlank { loginDisplayName }
                        onUpdateLocalProfile(finalName, usernameDraft, bioDraft)
                        showEditProfileDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = InstagramBlue),
                    modifier = Modifier.testTag("edit_profile_done_button")
                ) {
                    Text("Done", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showCreateHighlightDialog) {
        val availableStories = remember(stories, archivedStories) {
            (stories + archivedStories).distinctBy { it.id }.sortedByDescending { it.createdAtMillis }
        }
        var highlightTitleDraft by remember { mutableStateOf("") }
        val selectedStoryIds = remember { mutableStateListOf<String>() }
        var selectedCoverUrl by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showCreateHighlightDialog = false },
            title = {
                Text(
                    text = "New Highlight",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = highlightTitleDraft,
                        onValueChange = { if (it.length <= 40) highlightTitleDraft = it },
                        label = { Text("Highlight Name") },
                        placeholder = { Text("e.g. Travel, Memories") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("highlight_title_input")
                    )

                    Text(
                        text = if (availableStories.isEmpty()) "No stories available. Create stories first!"
                        else "Select Stories (${selectedStoryIds.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (availableStories.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(availableStories, key = { it.id }) { storyItem ->
                                val isSelected = selectedStoryIds.contains(storyItem.id)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            if (isSelected) {
                                                selectedStoryIds.remove(storyItem.id)
                                                if (selectedCoverUrl == storyItem.imageUrl) {
                                                    selectedCoverUrl = selectedStoryIds.firstOrNull()?.let { id ->
                                                        availableStories.firstOrNull { it.id == id }?.imageUrl
                                                    }.orEmpty()
                                                }
                                            } else {
                                                selectedStoryIds.add(storyItem.id)
                                                if (selectedCoverUrl.isBlank()) {
                                                    selectedCoverUrl = storyItem.imageUrl
                                                }
                                            }
                                        }
                                        .padding(vertical = 4.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (storyItem.imageUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = storyItem.imageUrl,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Text(
                                                text = "Story",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = storyItem.caption.ifBlank { "Story" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = SocialFormatters.formatArchiveDate(storyItem.createdAtMillis),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { checked ->
                                            if (checked) {
                                                if (!selectedStoryIds.contains(storyItem.id)) {
                                                    selectedStoryIds.add(storyItem.id)
                                                    if (selectedCoverUrl.isBlank()) {
                                                        selectedCoverUrl = storyItem.imageUrl
                                                    }
                                                }
                                            } else {
                                                selectedStoryIds.remove(storyItem.id)
                                            }
                                        },
                                        modifier = Modifier.testTag("highlight_story_checkbox_${storyItem.id}")
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val effectiveCover = selectedCoverUrl.ifBlank {
                            selectedStoryIds.firstOrNull()?.let { id ->
                                availableStories.firstOrNull { it.id == id }?.imageUrl
                            }.orEmpty()
                        }
                        onCreateHighlight(
                            highlightTitleDraft.ifBlank { "Highlight" },
                            selectedStoryIds.toList(),
                            effectiveCover
                        )
                        showCreateHighlightDialog = false
                    },
                    enabled = highlightTitleDraft.isNotBlank() && selectedStoryIds.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = InstagramBlue),
                    modifier = Modifier.testTag("save_highlight_button")
                ) {
                    Text("Save", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateHighlightDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    val currentHighlight = activeHighlightViewer
    if (currentHighlight != null) {
        val allStories = (stories + archivedStories).distinctBy { it.id }
        val highlightStories = allStories.filter { it.id in currentHighlight.storyIds }
        LaunchedEffect(currentHighlight.id, highlightStories) {
            if (highlightStories.isEmpty()) {
                activeHighlightViewer = null
            }
        }
        if (highlightStories.isNotEmpty()) {
            SocialStoryViewerDialog(
                stories = highlightStories,
                currentUid = currentUid,
                onDeleteStory = { activeHighlightViewer = null },
                onDismiss = { activeHighlightViewer = null }
            )
        }
    }
}

@Composable
private fun ProfileStatColumn(count: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            ),
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun ProfileSecondaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ProfileGridTabItem(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(Modifier.height(2.dp))
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (selected) MaterialTheme.colorScheme.onBackground
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.5.dp)
                .background(if (selected) MaterialTheme.colorScheme.onBackground else Color.Transparent)
        )
    }
}

@Composable
private fun MenuSheetItem(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    ListItem(
        leadingContent = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface
            )
        },
        headlineContent = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
            )
        },
        modifier = modifier.clickable(onClick = onClick)
    )
}
