package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.R
import com.example.data.media.CameraPhotoHelper
import com.example.ui.theme.InstagramBlue
import java.io.File
import java.util.Locale

enum class CameraCaptureMode {
    PHOTO,
    VIDEO
}

private sealed interface CapturedMediaPreview {
    val uri: Uri
    val file: File

    data class Photo(override val uri: Uri, override val file: File) : CapturedMediaPreview
    data class Video(override val uri: Uri, override val file: File) : CapturedMediaPreview
}

@Composable
fun ChatCameraCaptureDialog(
    initialDraftCaption: String,
    hasAudioPermission: Boolean,
    isAudioPermanentlyDenied: Boolean,
    onRequestAudioPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenGallery: () -> Unit,
    onFallbackSystemCamera: (CameraCaptureMode) -> Unit,
    onSendCapturedPhoto: (Uri, String, () -> Unit) -> Unit,
    onSendCapturedVideo: (Uri, String, () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }

    var captureMode by remember { mutableStateOf(CameraCaptureMode.PHOTO) }
    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var recordAudioEnabled by remember(hasAudioPermission) { mutableStateOf(hasAudioPermission) }
    var isTakingPhoto by remember { mutableStateOf(false) }
    var isRecordingVideo by remember { mutableStateOf(false) }
    var recordingDurationMs by remember { mutableLongStateOf(0L) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var pendingReview by remember { mutableStateOf<CapturedMediaPreview?>(null) }
    var caption by remember { mutableStateOf(initialDraftCaption) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var isPreviewMuted by remember { mutableStateOf(false) }

    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    LaunchedEffect(context) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener(
            {
                runCatching { future.get() }
                    .onSuccess { provider -> cameraProvider = provider }
                    .onFailure { err ->
                        cameraError = err.localizedMessage
                            ?: context.getString(R.string.room_camera_unavailable)
                    }
            },
            mainExecutor
        )
    }

    LaunchedEffect(cameraProvider, captureMode, lensFacing, pendingReview) {
        val provider = cameraProvider ?: return@LaunchedEffect
        if (pendingReview != null) {
            runCatching { provider.unbindAll() }
            return@LaunchedEffect
        }

        val desiredSelector = CameraSelector.Builder()
            .requireLensFacing(lensFacing)
            .build()
        val fallbackSelector = when {
            runCatching { provider.hasCamera(desiredSelector) }.getOrDefault(false) -> desiredSelector
            runCatching { provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) }.getOrDefault(false) ->
                CameraSelector.DEFAULT_BACK_CAMERA
            runCatching { provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }.getOrDefault(false) ->
                CameraSelector.DEFAULT_FRONT_CAMERA
            else -> null
        }

        if (fallbackSelector == null) {
            cameraError = context.getString(R.string.room_camera_unavailable)
            return@LaunchedEffect
        }

        runCatching {
            provider.unbindAll()
            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }

            if (captureMode == CameraCaptureMode.PHOTO) {
                val imgCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                videoCapture = null
                imageCapture = imgCapture
                provider.bindToLifecycle(lifecycleOwner, fallbackSelector, preview, imgCapture)
            } else {
                val recorder = Recorder.Builder()
                    .setQualitySelector(
                        QualitySelector.from(
                            Quality.HD,
                            FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
                        )
                    )
                    .build()
                val vidCapture = VideoCapture.withOutput(recorder)
                imageCapture = null
                videoCapture = vidCapture
                provider.bindToLifecycle(lifecycleOwner, fallbackSelector, preview, vidCapture)
            }
            cameraError = null
        }.onFailure { err ->
            cameraError = err.localizedMessage
                ?: context.getString(R.string.room_camera_unavailable)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { activeRecording?.stop() }
            activeRecording = null
            runCatching { cameraProvider?.unbindAll() }
            pendingReview?.file?.delete()
        }
    }

    Dialog(
        onDismissRequest = {
            if (!isRecordingVideo && !isTakingPhoto) {
                pendingReview?.file?.delete()
                onDismiss()
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !isRecordingVideo,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            color = Color.Black,
            modifier = Modifier
                .fillMaxSize()
                .testTag("chat_camera_modal")
        ) {
            val review = pendingReview
            if (review != null) {
                CameraCaptureReviewContent(
                    review = review,
                    caption = caption,
                    isPreviewMuted = isPreviewMuted,
                    onCaptionChange = { caption = it },
                    onTogglePreviewMute = { isPreviewMuted = !isPreviewMuted },
                    onRetake = {
                        review.file.delete()
                        pendingReview = null
                    },
                    onSend = {
                        val targetFile = review.file
                        val cleanCaption = caption.trim()
                        pendingReview = null
                        when (review) {
                            is CapturedMediaPreview.Photo -> {
                                onSendCapturedPhoto(review.uri, cleanCaption) { targetFile.delete() }
                            }
                            is CapturedMediaPreview.Video -> {
                                onSendCapturedVideo(review.uri, cleanCaption) { targetFile.delete() }
                            }
                        }
                        onDismiss()
                    },
                    onClose = {
                        review.file.delete()
                        pendingReview = null
                        onDismiss()
                    }
                )
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (cameraError == null) {
                        AndroidView(
                            factory = { previewView },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        CameraUnavailableFallback(
                            errorMessage = cameraError.orEmpty(),
                            captureMode = captureMode,
                            onUseSystemCamera = { onFallbackSystemCamera(captureMode) },
                            onOpenGallery = onOpenGallery,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    // Top controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                if (isRecordingVideo) {
                                    runCatching { activeRecording?.stop() }
                                }
                                onDismiss()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .testTag("camera_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.room_photo_preview_close),
                                tint = Color.White
                            )
                        }

                        if (isRecordingVideo) {
                            Surface(
                                color = Color(0xFFD32F2F),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.testTag("camera_recording_timer")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                    )
                                    Text(
                                        text = formatVideoDurationMs(recordingDurationMs),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                }
                            }
                        } else if (captureMode == CameraCaptureMode.VIDEO) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable {
                                        if (hasAudioPermission) {
                                            recordAudioEnabled = !recordAudioEnabled
                                        } else if (isAudioPermanentlyDenied) {
                                            onOpenAppSettings()
                                        } else {
                                            onRequestAudioPermission()
                                        }
                                    }
                                    .testTag("camera_audio_permission_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val activeMic = hasAudioPermission && recordAudioEnabled
                                    Icon(
                                        imageVector = if (activeMic) Icons.Filled.Mic else Icons.Filled.MicOff,
                                        contentDescription = null,
                                        tint = if (activeMic) Color(0xFF4CAF50) else Color(0xFFFFB74D),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = when {
                                            !hasAudioPermission -> stringResource(R.string.room_camera_enable_mic)
                                            recordAudioEnabled -> "Mic on"
                                            else -> "Mic muted"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                if (!isRecordingVideo) {
                                    lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                        CameraSelector.LENS_FACING_FRONT
                                    } else {
                                        CameraSelector.LENS_FACING_BACK
                                    }
                                }
                            },
                            enabled = !isRecordingVideo && cameraError == null,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .testTag("camera_switch_lens_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Cameraswitch,
                                contentDescription = stringResource(R.string.room_camera_switch_lens),
                                tint = Color.White
                            )
                        }
                    }

                    // Bottom mode switcher + shutter controls
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(Color.Black.copy(alpha = 0.42f))
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (captureMode == CameraCaptureMode.VIDEO && !hasAudioPermission && !isRecordingVideo) {
                            Text(
                                text = stringResource(R.string.room_camera_audio_permission_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f),
                                textAlign = TextAlign.Center
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CameraModePill(
                                label = stringResource(R.string.room_camera_mode_photo),
                                selected = captureMode == CameraCaptureMode.PHOTO,
                                enabled = !isRecordingVideo && !isTakingPhoto,
                                tag = "camera_mode_photo",
                                onClick = { captureMode = CameraCaptureMode.PHOTO }
                            )
                            CameraModePill(
                                label = stringResource(R.string.room_camera_mode_video),
                                selected = captureMode == CameraCaptureMode.VIDEO,
                                enabled = !isRecordingVideo && !isTakingPhoto,
                                tag = "camera_mode_video",
                                onClick = { captureMode = CameraCaptureMode.VIDEO }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onOpenGallery,
                                enabled = !isRecordingVideo && !isTakingPhoto,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.16f))
                                    .testTag("camera_gallery_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PhotoLibrary,
                                    contentDescription = stringResource(R.string.conversation_media_gallery),
                                    tint = Color.White
                                )
                            }

                            CameraShutterButton(
                                mode = captureMode,
                                isRecording = isRecordingVideo,
                                isBusy = isTakingPhoto,
                                enabled = cameraError == null && !isTakingPhoto,
                                onClick = {
                                    if (captureMode == CameraCaptureMode.PHOTO) {
                                        val capture = imageCapture ?: return@CameraShutterButton
                                        isTakingPhoto = true
                                        val (uri, file) = CameraPhotoHelper.createTempPhotoTarget(context)
                                        val outputOptions = ImageCapture.OutputFileOptions.Builder(file).build()
                                        capture.takePicture(
                                            outputOptions,
                                            mainExecutor,
                                            object : ImageCapture.OnImageSavedCallback {
                                                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                                    isTakingPhoto = false
                                                    pendingReview = CapturedMediaPreview.Photo(uri, file)
                                                }

                                                override fun onError(exception: ImageCaptureException) {
                                                    isTakingPhoto = false
                                                    file.delete()
                                                    cameraError = exception.localizedMessage
                                                        ?: context.getString(R.string.room_camera_unavailable)
                                                }
                                            }
                                        )
                                    } else {
                                        if (isRecordingVideo) {
                                            activeRecording?.stop()
                                            return@CameraShutterButton
                                        }
                                        val vidCapture = videoCapture ?: return@CameraShutterButton
                                        val (uri, file) = CameraPhotoHelper.createTempVideoTarget(context)
                                        val fileOutputOptions = FileOutputOptions.Builder(file).build()
                                        var pending = vidCapture.output.prepareRecording(context, fileOutputOptions)
                                        val canRecordAudio = recordAudioEnabled &&
                                            ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED
                                        if (canRecordAudio) {
                                            pending = pending.withAudioEnabled()
                                        }
                                        recordingDurationMs = 0L
                                        isRecordingVideo = true
                                        activeRecording = pending.start(mainExecutor) { event ->
                                            when (event) {
                                                is VideoRecordEvent.Start -> {
                                                    isRecordingVideo = true
                                                }
                                                is VideoRecordEvent.Status -> {
                                                    recordingDurationMs = event.recordingStats.recordedDurationNanos / 1_000_000L
                                                }
                                                is VideoRecordEvent.Finalize -> {
                                                    isRecordingVideo = false
                                                    activeRecording = null
                                                    if (!event.hasError()) {
                                                        pendingReview = CapturedMediaPreview.Video(uri, file)
                                                    } else {
                                                        file.delete()
                                                        cameraError = "Video recording error (${event.error})."
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            )

                            Spacer(modifier = Modifier.size(48.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraModePill(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) Color.White else Color.White.copy(alpha = 0.16f),
        contentColor = if (selected) Color.Black else Color.White,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = enabled, role = Role.Tab, onClick = onClick)
            .testTag(tag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun CameraShutterButton(
    mode: CameraCaptureMode,
    isRecording: Boolean,
    isBusy: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val innerColor by animateColorAsState(
        targetValue = when {
            mode == CameraCaptureMode.VIDEO -> Color(0xFFFF3B30)
            else -> Color.White
        },
        label = "shutter_color"
    )
    Box(
        modifier = Modifier
            .size(78.dp)
            .clip(CircleShape)
            .border(4.dp, Color.White, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .testTag("camera_shutter_button"),
        contentAlignment = Alignment.Center
    ) {
        if (isBusy) {
            CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier.size(30.dp),
                strokeWidth = 3.dp
            )
        } else if (isRecording) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFFFF3B30))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .clip(CircleShape)
                    .background(innerColor)
            )
        }
    }
}

@Composable
private fun CameraUnavailableFallback(
    errorMessage: String,
    captureMode: CameraCaptureMode,
    onUseSystemCamera: () -> Unit,
    onOpenGallery: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.VideocamOff,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.8f),
            modifier = Modifier.size(48.dp)
        )
        Text(
            text = errorMessage.ifBlank { stringResource(R.string.room_camera_unavailable) },
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onOpenGallery,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f))
            ) {
                Text(stringResource(R.string.conversation_media_gallery), color = Color.White)
            }
            Button(
                onClick = onUseSystemCamera,
                colors = ButtonDefaults.buttonColors(containerColor = InstagramBlue)
            ) {
                Text(
                    text = if (captureMode == CameraCaptureMode.VIDEO) "System Video Camera"
                    else stringResource(R.string.room_camera_use_system)
                )
            }
        }
    }
}

@Composable
private fun CameraCaptureReviewContent(
    review: CapturedMediaPreview,
    caption: String,
    isPreviewMuted: Boolean,
    onCaptionChange: (String) -> Unit,
    onTogglePreviewMute: () -> Unit,
    onRetake: () -> Unit,
    onSend: () -> Unit,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("camera_capture_review")
    ) {
        when (review) {
            is CapturedMediaPreview.Photo -> {
                AsyncImage(
                    model = review.uri,
                    contentDescription = stringResource(R.string.room_photo_message_label),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
            is CapturedMediaPreview.Video -> {
                SocialVideoPlayer(
                    videoUrl = review.uri.toString(),
                    isMuted = isPreviewMuted,
                    isPaused = false,
                    centerCrop = false,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f))
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
            }

            if (review is CapturedMediaPreview.Video) {
                IconButton(
                    onClick = onTogglePreviewMute,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f))
                ) {
                    Icon(
                        imageVector = if (isPreviewMuted) Icons.AutoMirrored.Filled.VolumeOff
                        else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (isPreviewMuted) "Unmute preview" else "Mute preview",
                        tint = Color.White
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(Color.Black.copy(alpha = 0.65f))
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TextField(
                value = caption,
                onValueChange = { if (it.length <= 2000) onCaptionChange(it) },
                placeholder = {
                    Text(
                        text = stringResource(R.string.room_camera_caption_placeholder),
                        color = Color.White.copy(alpha = 0.7f)
                    )
                },
                maxLines = 3,
                shape = RoundedCornerShape(24.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.White.copy(alpha = 0.16f),
                    unfocusedContainerColor = Color.White.copy(alpha = 0.16f),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onRetake,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                    modifier = Modifier.testTag("camera_retake_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.room_camera_retake), color = Color.White)
                }

                Button(
                    onClick = onSend,
                    colors = ButtonDefaults.buttonColors(containerColor = InstagramBlue),
                    modifier = Modifier.testTag("camera_send_button")
                ) {
                    Text(
                        text = if (review is CapturedMediaPreview.Video) {
                            stringResource(R.string.room_camera_send_video)
                        } else {
                            stringResource(R.string.room_camera_send_photo)
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

private fun formatVideoDurationMs(durationMs: Long): String {
    val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
