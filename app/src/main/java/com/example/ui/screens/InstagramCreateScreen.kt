package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.media.CameraPhotoHelper
import com.example.data.model.CreateFormat
import com.example.data.model.HashtagHelper
import com.example.data.model.MediaCropSpec
import com.example.data.model.PostFilter
import com.example.data.model.SocialMediaType
import com.example.ui.components.CreateCropAndFilterStep
import com.example.ui.components.CreateMediaPickerStep
import com.example.ui.components.CreateStep
import com.example.ui.components.PostPreviewDialog
import com.example.ui.components.TagPeopleBottomSheet
import com.example.ui.components.rememberVideoThumbnailBitmap
import com.example.ui.theme.InstagramBlue
import com.example.ui.theme.InstagramHairline
import com.example.ui.theme.InstagramHeartRed
import java.io.File

private enum class PendingCameraCapture {
    PHOTO,
    VIDEO
}

private val QuickSuggestedLocations = listOf(
    "Lagos",
    "London",
    "New York",
    "Tokyo",
    "Paris",
    "Los Angeles",
    "Toronto",
    "Seoul",
    "Dubai",
    "Berlin"
)

private val QuickSuggestedPhotoHashtags = listOf(
    "photography",
    "dailylife",
    "goldenhour",
    "travel",
    "streetstyle",
    "art",
    "creators",
    "lifestyle"
)

private val QuickSuggestedVideoHashtags = listOf(
    "reels",
    "video",
    "creators",
    "behindthescenes",
    "travel",
    "music",
    "vibes",
    "trending"
)

@Composable
fun InstagramCreateScreen(
    initialFormat: CreateFormat = CreateFormat.POST,
    isPublishing: Boolean,
    uploadProgress: Float?,
    actionError: String?,
    suggestedUsernames: List<String> = emptyList(),
    authorUsername: String = "you",
    authorDisplayName: String = "You",
    authorPhotoUrl: String = "",
    initialSelectedUri: Uri? = null,
    initialSelectedUris: List<Uri> = emptyList(),
    initialIsVideo: Boolean = false,
    onPublishPostOrReel: (
        imageUris: List<Uri>,
        mediaType: SocialMediaType,
        caption: String,
        location: String,
        audioLabel: String,
        aspectRatio: Float,
        isVideo: Boolean,
        cropSpec: MediaCropSpec,
        filter: PostFilter,
        taggedUsernames: List<String>
    ) -> Unit,
    onPublishStory: (
        imageUri: Uri?,
        caption: String,
        isVideo: Boolean,
        cropSpec: MediaCropSpec,
        filter: PostFilter
    ) -> Unit,
    onClearError: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var format by remember(initialFormat) { mutableStateOf(initialFormat) }
    var currentStep by remember { mutableStateOf(CreateStep.PICKER) }
    val resolvedInitialUris = remember(initialSelectedUri, initialSelectedUris) {
        if (initialSelectedUris.isNotEmpty()) initialSelectedUris.take(10)
        else listOfNotNull(initialSelectedUri)
    }
    var selectedUris by remember(resolvedInitialUris) { mutableStateOf(resolvedInitialUris) }
    var activeMediaIndex by remember(resolvedInitialUris) { mutableIntStateOf(0) }
    var isVideo by remember(resolvedInitialUris, initialIsVideo) { mutableStateOf(initialIsVideo) }
    var stagedFilesByUri by remember { mutableStateOf<Map<Uri, File>>(emptyMap()) }
    var pendingStagingCount by remember { mutableIntStateOf(0) }
    val isStagingMedia = pendingStagingCount > 0
    var appendGallerySelection by remember { mutableStateOf(false) }

    var cropSpec by remember(initialFormat) {
        mutableStateOf(
            MediaCropSpec(
                targetAspectRatio = if (initialFormat == CreateFormat.REEL || initialFormat == CreateFormat.STORY) 0.8f else 1f
            )
        )
    }
    var selectedFilter by remember { mutableStateOf(PostFilter.NORMAL) }
    var caption by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var audioLabel by remember { mutableStateOf("") }
    var taggedUsernames by remember { mutableStateOf<List<String>>(emptyList()) }

    var showTagPeopleSheet by remember { mutableStateOf(false) }
    var showHashtagsEditor by remember { mutableStateOf(false) }
    var showLocationEditor by remember { mutableStateOf(false) }
    var showPostPreview by remember { mutableStateOf(false) }
    var cameraTempFile by remember { mutableStateOf<File?>(null) }
    var cameraTempUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCaptureMode by remember { mutableStateOf(PendingCameraCapture.PHOTO) }
    var localError by remember { mutableStateOf<String?>(null) }

    fun clearAllMedia() {
        stagedFilesByUri.values.forEach { it.delete() }
        stagedFilesByUri = emptyMap()
        selectedUris = emptyList()
        activeMediaIndex = 0
        isVideo = false
    }

    fun removeMediaAt(index: Int) {
        val target = selectedUris.getOrNull(index) ?: return
        stagedFilesByUri[target]?.delete()
        stagedFilesByUri = stagedFilesByUri - target
        val updated = selectedUris.toMutableList().apply { removeAt(index) }
        selectedUris = updated
        activeMediaIndex = if (updated.isEmpty()) 0 else activeMediaIndex.coerceAtMost(updated.lastIndex)
        if (updated.isEmpty()) {
            isVideo = false
        }
    }

    fun stageSingleIncomingUri(
        rawUri: Uri,
        forcedIsVideo: Boolean? = null,
        sourceTempFile: File? = null
    ) {
        pendingStagingCount += 1
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { CameraPhotoHelper.stageSelectedMediaForUpload(context, rawUri) }
            }
            pendingStagingCount = (pendingStagingCount - 1).coerceAtLeast(0)
            result.onSuccess { staged ->
                stagedFilesByUri[rawUri]?.let { oldFile ->
                    if (oldFile != staged.file) oldFile.delete()
                }
                stagedFilesByUri = stagedFilesByUri + (staged.fileUri to staged.file)
                selectedUris = selectedUris.map { existing ->
                    if (existing == rawUri) staged.fileUri else existing
                }.distinct()
                if (selectedUris.size == 1 && (forcedIsVideo ?: staged.isVideo)) {
                    isVideo = true
                }
                sourceTempFile?.delete()
            }.onFailure { err ->
                localError = err.localizedMessage ?: "Selected image URI could not be read. Please choose another file."
            }
        }
    }

    fun handleIncomingGalleryUris(
        rawUris: List<Uri>,
        append: Boolean,
        forcedIsVideo: Boolean? = null,
        sourceTempFile: File? = null
    ) {
        if (rawUris.isEmpty()) {
            sourceTempFile?.delete()
            return
        }
        localError = null
        onClearError()

        if (format != CreateFormat.POST || forcedIsVideo == true) {
            val single = rawUris.first()
            val detectedVideo = forcedIsVideo ?: CameraPhotoHelper.isVideoUri(context, single)
            clearAllMedia()
            selectedUris = listOf(single)
            activeMediaIndex = 0
            isVideo = detectedVideo
            cropSpec = MediaCropSpec(
                targetAspectRatio = if (format == CreateFormat.REEL || format == CreateFormat.STORY) 0.8f else 1f
            )
            selectedFilter = PostFilter.NORMAL
            stageSingleIncomingUri(single, forcedIsVideo = detectedVideo, sourceTempFile = sourceTempFile)
            return
        }

        // Post format: check for videos vs photos
        val videoUris = rawUris.filter { CameraPhotoHelper.isVideoUri(context, it) }
        val photoUris = rawUris.filterNot { CameraPhotoHelper.isVideoUri(context, it) }

        if (photoUris.isEmpty() && videoUris.isNotEmpty() && !append) {
            val singleVideo = videoUris.first()
            clearAllMedia()
            selectedUris = listOf(singleVideo)
            activeMediaIndex = 0
            isVideo = true
            cropSpec = MediaCropSpec(targetAspectRatio = 1f)
            selectedFilter = PostFilter.NORMAL
            stageSingleIncomingUri(singleVideo, forcedIsVideo = true, sourceTempFile = sourceTempFile)
            return
        }

        if (videoUris.isNotEmpty() && photoUris.isNotEmpty()) {
            localError = "Carousel posts support up to 10 photos. Videos were skipped."
        } else if (photoUris.isEmpty()) {
            sourceTempFile?.delete()
            return
        }

        val incomingPhotos = photoUris.take(10)
        if (append && !isVideo && selectedUris.isNotEmpty()) {
            val remainingSlots = (10 - selectedUris.size).coerceAtLeast(0)
            val toAdd = incomingPhotos.filterNot { it in selectedUris }.take(remainingSlots)
            if (toAdd.isEmpty()) {
                if (selectedUris.size >= 10) {
                    localError = "You can select up to 10 photos per post."
                }
                sourceTempFile?.delete()
                return
            }
            val firstNewIndex = selectedUris.size
            selectedUris = (selectedUris + toAdd).take(10)
            activeMediaIndex = firstNewIndex.coerceAtMost(selectedUris.lastIndex)
            toAdd.forEachIndexed { idx, uri ->
                stageSingleIncomingUri(
                    rawUri = uri,
                    forcedIsVideo = false,
                    sourceTempFile = if (idx == 0) sourceTempFile else null
                )
            }
        } else {
            clearAllMedia()
            selectedUris = incomingPhotos
            activeMediaIndex = 0
            isVideo = false
            cropSpec = MediaCropSpec(targetAspectRatio = 1f)
            selectedFilter = PostFilter.NORMAL
            incomingPhotos.forEachIndexed { idx, uri ->
                stageSingleIncomingUri(
                    rawUri = uri,
                    forcedIsVideo = false,
                    sourceTempFile = if (idx == 0) sourceTempFile else null
                )
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stagedFilesByUri.values.forEach { it.delete() }
        }
    }

    val singleMediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            handleIncomingGalleryUris(listOf(uri), append = false)
        }
    }

    val multiMediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        val shouldAppend = appendGallerySelection
        appendGallerySelection = false
        if (uris.isNotEmpty()) {
            handleIncomingGalleryUris(uris, append = shouldAppend)
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { saved ->
        val capturedUri = cameraTempUri
        val tempFile = cameraTempFile
        cameraTempUri = null
        cameraTempFile = null
        if (saved && capturedUri != null) {
            val shouldAppend = format == CreateFormat.POST && !isVideo && selectedUris.isNotEmpty() && selectedUris.size < 10
            handleIncomingGalleryUris(
                rawUris = listOf(capturedUri),
                append = shouldAppend,
                forcedIsVideo = false,
                sourceTempFile = tempFile
            )
        } else {
            tempFile?.delete()
        }
    }

    val captureVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { saved ->
        val capturedUri = cameraTempUri
        val tempFile = cameraTempFile
        cameraTempUri = null
        cameraTempFile = null
        if (saved && capturedUri != null) {
            handleIncomingGalleryUris(
                rawUris = listOf(capturedUri),
                append = false,
                forcedIsVideo = true,
                sourceTempFile = tempFile
            )
        } else {
            tempFile?.delete()
        }
    }

    fun startCapture(mode: PendingCameraCapture) {
        when (mode) {
            PendingCameraCapture.PHOTO -> {
                runCatching { CameraPhotoHelper.createTempPhotoTarget(context) }
                    .onSuccess { (uri, file) ->
                        cameraTempUri = uri
                        cameraTempFile = file
                        takePictureLauncher.launch(uri)
                    }
                    .onFailure { localError = "Could not open camera." }
            }
            PendingCameraCapture.VIDEO -> {
                runCatching { CameraPhotoHelper.createTempVideoTarget(context) }
                    .onSuccess { (uri, file) ->
                        cameraTempUri = uri
                        cameraTempFile = file
                        captureVideoLauncher.launch(uri)
                    }
                    .onFailure { localError = "Could not start video recorder." }
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startCapture(pendingCaptureMode)
        } else {
            localError = "Camera permission is required to capture photos or video."
        }
    }

    fun launchCameraCapture(mode: PendingCameraCapture) {
        pendingCaptureMode = mode
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startCapture(mode)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun stepBack() {
        when (currentStep) {
            CreateStep.PICKER -> onCancel()
            CreateStep.EDIT -> currentStep = CreateStep.PICKER
            CreateStep.DETAILS -> {
                currentStep = if (selectedUris.isNotEmpty()) CreateStep.EDIT else CreateStep.PICKER
            }
        }
    }

    fun performShare() {
        when (format) {
            CreateFormat.POST -> if (selectedUris.isNotEmpty()) {
                onPublishPostOrReel(
                    selectedUris,
                    SocialMediaType.PHOTO,
                    caption,
                    location,
                    if (isVideo) audioLabel else "",
                    cropSpec.targetAspectRatio,
                    isVideo,
                    cropSpec,
                    selectedFilter,
                    taggedUsernames
                )
            }
            CreateFormat.REEL -> selectedUris.firstOrNull()?.let { uri ->
                onPublishPostOrReel(
                    listOf(uri),
                    SocialMediaType.REEL,
                    caption,
                    location,
                    audioLabel.ifBlank { "Original audio" },
                    cropSpec.targetAspectRatio,
                    isVideo,
                    cropSpec,
                    selectedFilter,
                    taggedUsernames
                )
            }
            CreateFormat.STORY -> onPublishStory(
                selectedUris.firstOrNull(),
                caption,
                isVideo,
                cropSpec,
                selectedFilter
            )
        }
    }

    BackHandler(enabled = currentStep != CreateStep.PICKER && !isPublishing) {
        stepBack()
    }

    val canShare = !isPublishing && !isStagingMedia && when (format) {
        CreateFormat.POST, CreateFormat.REEL -> selectedUris.isNotEmpty()
        CreateFormat.STORY -> selectedUris.isNotEmpty() || caption.isNotBlank()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("instagram_create_screen")
    ) {
        // Top Instagram Create Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = ::stepBack,
                enabled = !isPublishing,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(if (currentStep == CreateStep.PICKER) "create_close_button" else "create_back_button")
            ) {
                Icon(
                    imageVector = if (currentStep == CreateStep.PICKER) Icons.Filled.Close
                    else Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = if (currentStep == CreateStep.PICKER) "Cancel" else "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = when (currentStep) {
                        CreateStep.PICKER -> when (format) {
                            CreateFormat.POST -> "New post"
                            CreateFormat.REEL -> "New reel"
                            CreateFormat.STORY -> "Add to story"
                        }
                        CreateStep.EDIT -> "Edit & crop"
                        CreateStep.DETAILS -> when (format) {
                            CreateFormat.POST -> "New post"
                            CreateFormat.REEL -> "New reel"
                            CreateFormat.STORY -> "Story details"
                        }
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = when (currentStep) {
                        CreateStep.PICKER -> "Step 1 of 3 · Select media"
                        CreateStep.EDIT -> "Step 2 of 3 · Crop & filters"
                        CreateStep.DETAILS -> "Step 3 of 3 · Caption & tags"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            when (currentStep) {
                CreateStep.PICKER -> {
                    val canAdvanceFromPicker = !isPublishing && (selectedUris.isNotEmpty() || format == CreateFormat.STORY)
                    TextButton(
                        onClick = {
                            currentStep = if (selectedUris.isNotEmpty()) CreateStep.EDIT else CreateStep.DETAILS
                        },
                        enabled = canAdvanceFromPicker,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("create_picker_next_button")
                    ) {
                        Text(
                            text = "Next",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            ),
                            color = if (canAdvanceFromPicker) InstagramBlue else InstagramBlue.copy(alpha = 0.4f)
                        )
                    }
                }
                CreateStep.EDIT -> {
                    TextButton(
                        onClick = { currentStep = CreateStep.DETAILS },
                        enabled = !isPublishing,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("create_edit_next_button")
                    ) {
                        Text(
                            text = "Next",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            ),
                            color = InstagramBlue
                        )
                    }
                }
                CreateStep.DETAILS -> {
                    TextButton(
                        onClick = ::performShare,
                        enabled = canShare,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("create_share_button")
                    ) {
                        Text(
                            text = if (isPublishing) "Sharing…" else "Share",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            ),
                            color = if (canShare) InstagramBlue else InstagramBlue.copy(alpha = 0.4f)
                        )
                    }
                }
            }
        }

        if (isPublishing) {
            LinearProgressIndicator(
                progress = { (uploadProgress ?: 0.2f).coerceIn(0f, 1f) },
                color = InstagramBlue,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
            )
        } else {
            HorizontalDivider(thickness = 0.5.dp, color = InstagramHairline)
        }

        val err = localError ?: actionError
        if (!err.isNullOrBlank()) {
            Surface(
                color = InstagramHeartRed.copy(alpha = 0.1f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = err,
                    color = InstagramHeartRed,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        AnimatedContent(
            targetState = currentStep,
            transitionSpec = {
                val forward = targetState.ordinal >= initialState.ordinal
                (slideInHorizontally { width -> if (forward) width / 3 else -width / 3 } + fadeIn())
                    .togetherWith(slideOutHorizontally { width -> if (forward) -width / 3 else width / 3 } + fadeOut())
            },
            label = "create_step_transition",
            modifier = Modifier.weight(1f)
        ) { step ->
            when (step) {
                CreateStep.PICKER -> CreateMediaPickerStep(
                    format = format,
                    selectedUris = selectedUris,
                    activeIndex = activeMediaIndex,
                    isVideo = isVideo,
                    isPublishing = isPublishing,
                    cropSpec = cropSpec,
                    onSelectFormat = { chosen ->
                        format = chosen
                        if (chosen != CreateFormat.POST && selectedUris.size > 1) {
                            val kept = selectedUris.first()
                            selectedUris.drop(1).forEach { dropped ->
                                stagedFilesByUri[dropped]?.delete()
                                stagedFilesByUri = stagedFilesByUri - dropped
                            }
                            selectedUris = listOf(kept)
                            activeMediaIndex = 0
                        }
                        cropSpec = cropSpec.copy(
                            targetAspectRatio = if (chosen == CreateFormat.REEL || chosen == CreateFormat.STORY) 0.8f else 1f
                        )
                    },
                    onActiveIndexChange = { nextIdx ->
                        activeMediaIndex = nextIdx.coerceIn(0, (selectedUris.size - 1).coerceAtLeast(0))
                    },
                    onOpenGallery = {
                        appendGallerySelection = false
                        if (format == CreateFormat.POST) {
                            multiMediaPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        } else {
                            singleMediaPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        }
                    },
                    onAddMorePhotos = {
                        appendGallerySelection = true
                        multiMediaPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onTakePhoto = { launchCameraCapture(PendingCameraCapture.PHOTO) },
                    onRecordVideo = { launchCameraCapture(PendingCameraCapture.VIDEO) },
                    onRemoveMediaAt = ::removeMediaAt,
                    onClearMedia = ::clearAllMedia,
                    onContinue = {
                        currentStep = if (selectedUris.isNotEmpty()) CreateStep.EDIT else CreateStep.DETAILS
                    }
                )

                CreateStep.EDIT -> {
                    LaunchedEffect(selectedUris) {
                        if (selectedUris.isEmpty()) {
                            currentStep = CreateStep.PICKER
                        }
                    }
                    if (selectedUris.isNotEmpty()) {
                        CreateCropAndFilterStep(
                            mediaUris = selectedUris,
                            activeIndex = activeMediaIndex,
                            onActiveIndexChange = { nextIdx ->
                                activeMediaIndex = nextIdx.coerceIn(0, (selectedUris.size - 1).coerceAtLeast(0))
                            },
                            isVideo = isVideo,
                            cropSpec = cropSpec,
                            selectedFilter = selectedFilter,
                            onCropSpecChange = { cropSpec = it },
                            onSelectFilter = { selectedFilter = it },
                            onNext = { currentStep = CreateStep.DETAILS }
                        )
                    }
                }

                CreateStep.DETAILS -> CreatePostDetailsStep(
                    format = format,
                    selectedUris = selectedUris,
                    isVideo = isVideo,
                    selectedFilter = selectedFilter,
                    caption = caption,
                    location = location,
                    audioLabel = audioLabel,
                    taggedUsernames = taggedUsernames,
                    showHashtagsEditor = showHashtagsEditor,
                    showLocationEditor = showLocationEditor,
                    isPublishing = isPublishing,
                    uploadProgress = uploadProgress,
                    canShare = canShare,
                    onEditMedia = {
                        currentStep = if (selectedUris.isNotEmpty()) CreateStep.EDIT else CreateStep.PICKER
                    },
                    onCaptionChange = { if (it.length <= 2200) caption = it },
                    onToggleHashtagsEditor = { showHashtagsEditor = !showHashtagsEditor },
                    onAddHashtag = { tag ->
                        caption = HashtagHelper.addHashtagToCaption(caption, tag)
                    },
                    onRemoveHashtag = { tag ->
                        caption = HashtagHelper.removeHashtagFromCaption(caption, tag)
                    },
                    onOpenTagPeople = { showTagPeopleSheet = true },
                    onRemoveTag = { tag -> taggedUsernames = taggedUsernames.filterNot { it == tag } },
                    onToggleLocationEditor = { showLocationEditor = !showLocationEditor },
                    onLocationChange = { if (it.length <= 80) location = it },
                    onAudioLabelChange = { if (it.length <= 80) audioLabel = it },
                    onOpenPreview = { showPostPreview = true },
                    onShareClick = ::performShare
                )
            }
        }
    }

    if (showTagPeopleSheet) {
        TagPeopleBottomSheet(
            selectedUsernames = taggedUsernames,
            suggestedUsernames = suggestedUsernames,
            onToggleUsername = { target ->
                val clean = target.trim().removePrefix("@")
                if (clean.isNotBlank()) {
                    taggedUsernames = if (taggedUsernames.contains(clean)) {
                        taggedUsernames.filterNot { it == clean }
                    } else {
                        (taggedUsernames + clean).take(20)
                    }
                }
            },
            onAddCustomUsername = { custom ->
                val clean = custom.trim().removePrefix("@").take(32)
                if (clean.isNotBlank() && !taggedUsernames.contains(clean)) {
                    taggedUsernames = (taggedUsernames + clean).take(20)
                }
            },
            onDismiss = { showTagPeopleSheet = false }
        )
    }

    if (showPostPreview && (selectedUris.isNotEmpty() || format == CreateFormat.STORY)) {
        PostPreviewDialog(
            authorUsername = authorUsername,
            authorDisplayName = authorDisplayName,
            authorPhotoUrl = authorPhotoUrl,
            format = format,
            mediaUris = selectedUris,
            isVideo = isVideo,
            cropSpec = cropSpec,
            selectedFilter = selectedFilter,
            caption = caption,
            location = location,
            audioLabel = audioLabel,
            taggedUsernames = taggedUsernames,
            isPublishing = isPublishing,
            onEditMedia = {
                currentStep = if (selectedUris.isNotEmpty()) CreateStep.EDIT else CreateStep.PICKER
            },
            onDismiss = { showPostPreview = false },
            onPublish = ::performShare
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreatePostDetailsStep(
    format: CreateFormat,
    selectedUris: List<Uri>,
    isVideo: Boolean,
    selectedFilter: PostFilter,
    caption: String,
    location: String,
    audioLabel: String,
    taggedUsernames: List<String>,
    showHashtagsEditor: Boolean,
    showLocationEditor: Boolean,
    isPublishing: Boolean,
    uploadProgress: Float?,
    canShare: Boolean,
    onEditMedia: () -> Unit,
    onCaptionChange: (String) -> Unit,
    onToggleHashtagsEditor: () -> Unit,
    onAddHashtag: (String) -> Unit,
    onRemoveHashtag: (String) -> Unit,
    onOpenTagPeople: () -> Unit,
    onRemoveTag: (String) -> Unit,
    onToggleLocationEditor: () -> Unit,
    onLocationChange: (String) -> Unit,
    onAudioLabelChange: (String) -> Unit,
    onOpenPreview: () -> Unit,
    onShareClick: () -> Unit
) {
    val thumbMatrix = remember(selectedFilter) { ColorMatrix(selectedFilter.colorMatrixValues()) }
    val coverUri = selectedUris.firstOrNull()
    val videoThumb by rememberVideoThumbnailBitmap(if (isVideo) coverUri else null)
    val activeHashtags = remember(caption) { HashtagHelper.extractHashtags(caption) }
    var hashtagDraft by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Thumbnail + Caption Header Row (Instagram style)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            if (coverUri != null) {
                Box(
                    modifier = Modifier
                        .size(82.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(0.75.dp, InstagramHairline, RoundedCornerShape(10.dp))
                        .clickable(enabled = !isPublishing, onClick = onEditMedia)
                        .testTag("create_details_thumbnail"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isVideo) {
                        val extracted = videoThumb
                        if (extracted != null) {
                            Image(
                                bitmap = extracted,
                                contentDescription = "Video cover thumbnail",
                                contentScale = ContentScale.Crop,
                                colorFilter = ColorFilter.colorMatrix(thumbMatrix),
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Surface(
                                color = Color(0xFF1C1C1E),
                                modifier = Modifier.fillMaxSize()
                            ) {}
                        }
                        Surface(
                            color = Color.Black.copy(alpha = 0.6f),
                            shape = CircleShape,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (extracted != null) Icons.Filled.PlayArrow else Icons.Filled.Videocam,
                                    contentDescription = "Edit video",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else {
                        AsyncImage(
                            model = coverUri,
                            contentDescription = "Edit cropped photo",
                            contentScale = ContentScale.Crop,
                            colorFilter = ColorFilter.colorMatrix(thumbMatrix),
                            modifier = Modifier.fillMaxSize()
                        )
                        if (selectedUris.size > 1) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .testTag("create_details_carousel_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.FilterNone,
                                        contentDescription = "Carousel post",
                                        tint = Color.White,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = "${selectedUris.size}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        ),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    value = caption,
                    onValueChange = onCaptionChange,
                    label = {
                        Text(
                            if (format == CreateFormat.STORY) "Story caption or status"
                            else "Write a caption..."
                        )
                    },
                    placeholder = { Text("Add a caption, #hashtags, or @mentions") },
                    minLines = 3,
                    maxLines = 6,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = InstagramBlue,
                        unfocusedBorderColor = InstagramHairline
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_caption_input")
                )
                Text(
                    text = "${caption.length}/2,200",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }

        if (format != CreateFormat.STORY) {
            HorizontalDivider(thickness = 0.5.dp, color = InstagramHairline)

            // Add Hashtags Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable(enabled = !isPublishing, onClick = onToggleHashtagsEditor)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("create_hashtags_row"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tag,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "Add hashtags",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                if (activeHashtags.isNotEmpty()) {
                    Text(
                        text = if (activeHashtags.size == 1) "#${activeHashtags.first()}"
                        else "${activeHashtags.size} tags",
                        style = MaterialTheme.typography.labelLarge,
                        color = InstagramBlue
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Add hashtags",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (showHashtagsEditor || activeHashtags.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activeHashtags.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            activeHashtags.forEach { tag ->
                                FilterChip(
                                    selected = true,
                                    onClick = { if (!isPublishing) onRemoveHashtag(tag) },
                                    label = { Text("#$tag") },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Remove #$tag",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = InstagramBlue.copy(alpha = 0.12f),
                                        selectedLabelColor = InstagramBlue
                                    ),
                                    modifier = Modifier.testTag("hashtag_chip_$tag")
                                )
                            }
                        }
                    }

                    if (showHashtagsEditor) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = hashtagDraft,
                                onValueChange = { raw ->
                                    if (raw.length <= 42) hashtagDraft = raw
                                },
                                label = { Text("Add #hashtag") },
                                placeholder = { Text("e.g. photography") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Tag,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = InstagramBlue,
                                    unfocusedBorderColor = InstagramHairline
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("create_hashtag_input")
                            )
                            val cleanDraftTag = HashtagHelper.sanitizeTag(hashtagDraft)
                            Button(
                                onClick = {
                                    if (cleanDraftTag.isNotBlank()) {
                                        onAddHashtag(cleanDraftTag)
                                        hashtagDraft = ""
                                    }
                                },
                                enabled = !isPublishing && cleanDraftTag.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = InstagramBlue,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("create_hashtag_add_button")
                            ) {
                                Text("Add")
                            }
                        }

                        val suggestedPool = remember(isVideo, format) {
                            if (isVideo || format == CreateFormat.REEL) QuickSuggestedVideoHashtags
                            else QuickSuggestedPhotoHashtags
                        }
                        val availableSuggestions = suggestedPool.filter { candidate ->
                            activeHashtags.none { it.equals(candidate, ignoreCase = true) }
                        }
                        if (availableSuggestions.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                availableSuggestions.forEach { tag ->
                                    SuggestionChip(
                                        onClick = { if (!isPublishing) onAddHashtag(tag) },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Filled.Add,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        },
                                        label = { Text("#$tag") },
                                        modifier = Modifier.testTag("hashtag_suggestion_$tag")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = InstagramHairline)

            // Tag People Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable(enabled = !isPublishing, onClick = onOpenTagPeople)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("create_tag_people_row"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.PersonOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "Tag people",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                if (taggedUsernames.isNotEmpty()) {
                    Text(
                        text = if (taggedUsernames.size == 1) "@${taggedUsernames.first()}"
                        else "${taggedUsernames.size} people",
                        style = MaterialTheme.typography.labelLarge,
                        color = InstagramBlue
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Open tag people picker",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (taggedUsernames.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    taggedUsernames.forEach { tagged ->
                        FilterChip(
                            selected = true,
                            onClick = { if (!isPublishing) onRemoveTag(tagged) },
                            label = { Text("@$tagged") },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Remove @$tagged",
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = InstagramBlue.copy(alpha = 0.12f),
                                selectedLabelColor = InstagramBlue
                            ),
                            modifier = Modifier.testTag("tagged_chip_$tagged")
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = InstagramHairline)

            // Add Location Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable(enabled = !isPublishing, onClick = onToggleLocationEditor)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("create_location_row"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = if (location.isBlank()) "Add location" else location,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = if (location.isBlank()) MaterialTheme.colorScheme.onBackground else InstagramBlue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (location.isNotBlank()) {
                    IconButton(
                        onClick = { onLocationChange("") },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear location",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Add location",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (showLocationEditor || location.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = location,
                        onValueChange = onLocationChange,
                        label = { Text("Location (optional)") },
                        placeholder = { Text("Search or type a city or venue") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = InstagramBlue,
                            unfocusedBorderColor = InstagramHairline
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_location_input")
                    )

                    val filteredLocations = remember(location) {
                        val query = location.trim().lowercase()
                        if (query.isBlank() || QuickSuggestedLocations.any { it.equals(query, ignoreCase = true) }) {
                            QuickSuggestedLocations.take(6)
                        } else {
                            QuickSuggestedLocations.filter { it.lowercase().contains(query) }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        filteredLocations.forEach { city ->
                            val isSelectedCity = location.equals(city, ignoreCase = true)
                            if (isSelectedCity) {
                                FilterChip(
                                    selected = true,
                                    onClick = { onLocationChange("") },
                                    label = { Text(city) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag("location_suggestion_$city")
                                )
                            } else {
                                SuggestionChip(
                                    onClick = { onLocationChange(city) },
                                    label = { Text(city) },
                                    modifier = Modifier.testTag("location_suggestion_$city")
                                )
                            }
                        }
                    }
                }
            }

            if (format == CreateFormat.REEL || isVideo) {
                HorizontalDivider(thickness = 0.5.dp, color = InstagramHairline)
                OutlinedTextField(
                    value = audioLabel,
                    onValueChange = onAudioLabelChange,
                    label = { Text("Audio label (optional)") },
                    placeholder = { Text("Original audio") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.MusicNote,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = InstagramBlue,
                        unfocusedBorderColor = InstagramHairline
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("create_audio_input")
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        if (selectedUris.isNotEmpty() && format != CreateFormat.STORY) {
            OutlinedButton(
                onClick = onOpenPreview,
                enabled = !isPublishing,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(48.dp)
                    .testTag("create_preview_post_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Visibility,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Preview Post",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        val shareProgressText = if (isPublishing && uploadProgress != null) {
            "Sharing… ${(uploadProgress.coerceIn(0f, 1f) * 100).toInt()}%"
        } else if (isPublishing) {
            "Sharing…"
        } else {
            "Share"
        }

        Button(
            onClick = onShareClick,
            enabled = canShare,
            colors = ButtonDefaults.buttonColors(
                containerColor = InstagramBlue,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(50.dp)
                .testTag("create_bottom_share_button")
        ) {
            Text(
                text = shareProgressText,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}
