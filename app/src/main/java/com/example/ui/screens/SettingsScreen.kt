package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.example.data.media.CameraPhotoHelper
import com.example.data.media.ImageCompressionPreset
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.SocialFormatters
import com.example.data.model.SocialStory
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.example.BuildConfig
import com.example.data.model.ActiveSession
import com.example.data.model.AppThemeMode
import com.example.data.model.AppUpdateInfo
import com.example.data.model.ChatKind
import com.example.data.model.ChatRoom
import com.example.data.model.ChatWallpaper
import com.example.data.model.InAppInstallStage
import com.example.data.model.PostReport
import com.example.data.model.StorageUsageSummary
import com.example.data.model.UpdateErrorState
import com.example.data.model.UserProfile
import com.example.notifications.EsosaNotificationManager
import com.example.ui.components.TelegramAvatarCircle
import com.example.ui.theme.InstagramBlue
import com.example.ui.theme.InstagramHairline
import com.example.ui.theme.InstagramHeartRed

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    userProfile: UserProfile,
    notificationManager: EsosaNotificationManager,
    availableUpdate: AppUpdateInfo?,
    updateStatusSummary: String,
    isCheckingUpdates: Boolean,
    autoUpdateCheckEnabled: Boolean,
    githubUpdateRepo: String,
    remoteManifestUrl: String = "",
    installStage: InAppInstallStage = InAppInstallStage.Idle,
    updateError: UpdateErrorState? = null,
    isPlayStoreDistribution: Boolean = false,
    activeSessions: List<ActiveSession> = emptyList(),
    blockedRooms: List<ChatRoom> = emptyList(),
    onUpdateLocalProfile: (String, String, String) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onSendTestNotification: () -> Boolean,
    onUpdateThemeMode: (AppThemeMode) -> Unit = {},
    onUpdateWallpaper: (ChatWallpaper) -> Unit = {},
    onUpdateLanguage: (String) -> Unit = {},
    onSetTwoStepPin: (Boolean, String) -> Unit = { _, _ -> },
    onToggleContactSync: (Boolean) -> Unit = {},
    onToggleReadReceipts: (Boolean) -> Unit = {},
    onUpdateLastSeenVisibility: (String) -> Unit = {},
    onUpdateDefaultDisappearSeconds: (Int) -> Unit = {},
    onTerminateSession: (String) -> Unit = {},
    onTerminateAllOtherSessions: () -> Unit = {},
    onUnblockRoom: (String) -> Unit = {},
    onLogout: () -> Unit = {},
    onToggleAutoUpdateCheck: (Boolean) -> Unit,
    onSaveGithubRepo: (String) -> Boolean,
    onSaveRemoteManifestUrl: (String) -> Boolean = { true },
    onCheckForUpdatesNow: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onRestartAndInstall: () -> Unit = {},
    onUpdateProfilePhoto: (ByteArray, (String) -> Unit) -> Unit = { _, _ -> },
    storageUsageSummary: StorageUsageSummary = StorageUsageSummary(),
    isModerator: Boolean = userProfile.isModerator,
    onUpdateStorageThreshold: (Int) -> Unit = {},
    postReports: List<PostReport> = emptyList(),
    onDismissPostReport: (PostReport) -> Unit = {},
    onRemoveReportedPost: (PostReport) -> Unit = {},
    archivedStories: List<SocialStory> = emptyList(),
    onOpenArchivedStory: (SocialStory) -> Unit = {},
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showSessionsDialog by remember { mutableStateOf(false) }
    var showBlockedDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showArchiveDialog by remember { mutableStateOf(false) }
    var hasOsPermission by remember { mutableStateOf(notificationManager.hasNotificationPermission()) }
    var testStatus by remember { mutableStateOf<String?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasOsPermission = granted || notificationManager.hasNotificationPermission()
        if (granted) {
            onToggleNotifications(true)
        }
    }

    var isUploadingDirectPhoto by remember { mutableStateOf(false) }
    var pendingDirectCaptureUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var pendingDirectCaptureFile by remember { mutableStateOf<java.io.File?>(null) }

    val directTakePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingDirectCaptureUri
        val file = pendingDirectCaptureFile
        pendingDirectCaptureUri = null
        pendingDirectCaptureFile = null
        if (success && uri != null) {
            isUploadingDirectPhoto = true
            scope.launch {
                val bytes = runCatching {
                    CameraPhotoHelper.compressUriToJpegBytesWithSizeCap(
                        context = context,
                        uri = uri,
                        preset = ImageCompressionPreset.PROFILE_AVATAR
                    )
                }.getOrNull()
                file?.delete()
                if (bytes != null && bytes.isNotEmpty()) {
                    onUpdateProfilePhoto(bytes) {
                        isUploadingDirectPhoto = false
                    }
                } else {
                    isUploadingDirectPhoto = false
                }
            }
        } else {
            file?.delete()
            isUploadingDirectPhoto = false
        }
    }

    val directCameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val (uri, file) = CameraPhotoHelper.createTempPhotoTarget(context)
            pendingDirectCaptureUri = uri
            pendingDirectCaptureFile = file
            directTakePictureLauncher.launch(uri)
        }
    }

    val launchDirectCamera: () -> Unit = {
        val hasCam = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasCam) {
            val (uri, file) = CameraPhotoHelper.createTempPhotoTarget(context)
            pendingDirectCaptureUri = uri
            pendingDirectCaptureFile = file
            directTakePictureLauncher.launch(uri)
        } else {
            directCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Settings and privacy",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Instagram-Style Accounts Center Banner Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showEditProfileDialog = true }
                    .testTag("settings_accounts_center_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Accounts Center",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = InstagramBlue
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            TelegramAvatarCircle(
                                title = userProfile.displayName,
                                seedKey = userProfile.id,
                                chatKind = ChatKind.DIRECT,
                                avatarKey = userProfile.avatarKey,
                                photoUrl = userProfile.photoUrl,
                                isOnline = true,
                                size = 48.dp
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userProfile.displayName.ifBlank { "Esosa User" },
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (userProfile.username.isNotBlank()) "@${userProfile.username}" else userProfile.phoneOrEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "Manage your connected experiences and account settings across Esosa profiles.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(2.dp))

            // Section: How you use Esosa
            Text(
                text = "How you use Esosa",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SettingsRowItem(
                        icon = Icons.Outlined.History,
                        title = "Archive",
                        subtitle = "${archivedStories.size} archived & expired stories",
                        onClick = { showArchiveDialog = true }
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = InstagramHairline)
                    SettingsRowItem(
                        icon = Icons.Filled.Notifications,
                        title = "Notifications",
                        subtitle = "Push notifications & alerts",
                        onClick = {
                            hasOsPermission = notificationManager.hasNotificationPermission()
                            if (!hasOsPermission) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onToggleNotifications(!userProfile.notificationsEnabled)
                            }
                        }
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = InstagramHairline)
                    SettingsRowItem(
                        icon = Icons.Filled.Palette,
                        title = "Appearance & Theme",
                        subtitle = userProfile.themeMode.label,
                        testTag = "settings_theme_row",
                        onClick = { showThemeDialog = true }
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = userProfile.themeMode == mode,
                                onClick = { onUpdateThemeMode(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                            )
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = InstagramHairline)
                    SettingsRowItem(
                        icon = Icons.Filled.Language,
                        title = "Language",
                        subtitle = userProfile.language,
                        onClick = { showLanguageDialog = true }
                    )
                }
            }

            // Section: Who can see your content
            Text(
                text = "Who can see your content",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SettingsRowItem(
                        icon = Icons.Filled.Block,
                        title = "Blocked accounts",
                        subtitle = "${blockedRooms.size} blocked user(s)",
                        onClick = { showBlockedDialog = true }
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = InstagramHairline)
                    SettingsRowItem(
                        icon = Icons.Filled.Visibility,
                        title = "Online status & Last seen",
                        subtitle = userProfile.lastSeenVisibility,
                        onClick = {
                            val next = when (userProfile.lastSeenVisibility) {
                                "Everyone" -> "Contacts"
                                "Contacts" -> "Nobody"
                                else -> "Everyone"
                            }
                            onUpdateLastSeenVisibility(next)
                        }
                    )
                }
            }

            // Section: Security and privacy
            Text(
                text = "Security and privacy",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SettingsRowItem(
                        icon = Icons.Filled.Lock,
                        title = "Two-step verification",
                        subtitle = if (userProfile.twoStepPinEnabled) "PIN Lock Active" else "Off",
                        testTag = "settings_two_step_row",
                        onClick = { showPinDialog = true }
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = InstagramHairline)
                    SettingsRowItem(
                        icon = Icons.Filled.Devices,
                        title = "Login activity & Active sessions",
                        subtitle = "${activeSessions.size} device(s) connected",
                        testTag = "settings_sessions_row",
                        onClick = { showSessionsDialog = true }
                    )
                }
            }

            // Section: More info and support
            Text(
                text = "More info and support",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SettingsRowItem(
                        icon = Icons.Filled.Help,
                        title = "Help & Support",
                        subtitle = "Community guidelines & FAQ",
                        onClick = { showAboutDialog = true }
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = InstagramHairline)
                    SettingsRowItem(
                        icon = Icons.Filled.Info,
                        title = "About Esosa",
                        subtitle = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                        onClick = { showAboutDialog = true }
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = InstagramHairline)
                    SettingsRowItem(
                        icon = Icons.AutoMirrored.Filled.Logout,
                        title = "Log out",
                        subtitle = "Sign out of your account",
                        titleColor = InstagramHeartRed,
                        onClick = onLogout
                    )
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }

    // Edit Profile Dialog
    if (showEditProfileDialog) {
        var nameDraft by remember { mutableStateOf(userProfile.displayName) }
        var usernameDraft by remember { mutableStateOf(userProfile.username) }
        var bioDraft by remember { mutableStateOf(userProfile.bio) }

        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            title = { Text("Edit profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = usernameDraft,
                        onValueChange = { usernameDraft = it },
                        label = { Text("Username") },
                        prefix = { Text("@") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bioDraft,
                        onValueChange = { bioDraft = it },
                        label = { Text("Bio") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateLocalProfile(nameDraft, usernameDraft, bioDraft)
                        showEditProfileDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = InstagramBlue)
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

    // Theme Dialog
    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Appearance") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = userProfile.themeMode == mode,
                            onClick = {
                                onUpdateThemeMode(mode)
                                showThemeDialog = false
                            },
                            label = { Text(mode.label) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text("Close") }
            }
        )
    }

    // Language Dialog
    if (showLanguageDialog) {
        val languages = listOf("English", "Español", "Français", "Deutsch", "Português", "Italiano", "日本語", "한국어")
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text("Language") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    languages.forEach { lang ->
                        TextButton(
                            onClick = {
                                onUpdateLanguage(lang)
                                showLanguageDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(lang, fontWeight = if (userProfile.language == lang) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Two-Step PIN Dialog
    if (showPinDialog) {
        TwoStepPinDialog(
            currentlyEnabled = userProfile.twoStepPinEnabled,
            onDismiss = { showPinDialog = false },
            onSave = { enabled, pin ->
                onSetTwoStepPin(enabled, pin)
                showPinDialog = false
            }
        )
    }

    // Active Sessions Dialog
    if (showSessionsDialog) {
        ActiveSessionsDialog(
            sessions = activeSessions,
            onDismiss = { showSessionsDialog = false },
            onTerminateSession = onTerminateSession,
            onTerminateAllOthers = onTerminateAllOtherSessions
        )
    }

    // Blocked Users Dialog
    if (showBlockedDialog) {
        BlockedUsersDialog(
            blockedRooms = blockedRooms,
            onDismiss = { showBlockedDialog = false },
            onUnblock = onUnblockRoom
        )
    }

    // Stories Archive Dialog (private tab to view & playback expired stories)
    if (showArchiveDialog) {
        AlertDialog(
            onDismissRequest = { showArchiveDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = "Stories Archive",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text("Stories Archive", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                if (archivedStories.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = "No archived stories",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Stories you share will appear here after they expire, only you can see them.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(archivedStories.chunked(3)) { rowStories ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowStories.forEach { story ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(0.68f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFF222228))
                                            .clickable {
                                                showArchiveDialog = false
                                                onOpenArchivedStory(story)
                                            }
                                            .testTag("archived_story_card_${story.id}")
                                    ) {
                                        if (story.imageUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = story.imageUrl,
                                                contentDescription = story.caption,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        androidx.compose.ui.graphics.Brush.verticalGradient(
                                                            listOf(Color(0xFF833AB4), Color(0xFFFD1D1D))
                                                        )
                                                    )
                                            )
                                        }
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.65f),
                                            shape = RoundedCornerShape(4.dp),
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(4.dp)
                                        ) {
                                            Text(
                                                text = SocialFormatters.formatArchiveDate(story.createdAtMillis),
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                repeat(3 - rowStories.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showArchiveDialog = false },
                    modifier = Modifier.testTag("close_archive_dialog")
                ) {
                    Text("Close")
                }
            }
        )
    }

    // About Dialog
    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("About Esosa") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Esosa is a modern social chat and sharing application combining Instagram media feeds, reels, and stories with secure Telegram-style messaging.")
                    Text("Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                    Text("Cloud backend powered by Firebase Firestore & Authentication.")
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun SettingsRowItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    titleColor: Color = Color.Unspecified,
    testTag: String = "",
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (titleColor != Color.Unspecified) titleColor else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = if (titleColor != Color.Unspecified) titleColor else MaterialTheme.colorScheme.onSurface
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(20.dp)
        )
    }
}
