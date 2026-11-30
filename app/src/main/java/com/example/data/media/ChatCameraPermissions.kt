package com.example.data.media

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Stable
class ChatCameraPermissionState internal constructor(
    private val context: Context,
    initialCameraGranted: Boolean,
    initialAudioGranted: Boolean,
    private val onLaunchCaptureFlow: () -> Unit,
    private val onRequestMultiPermissions: (Array<String>) -> Unit,
    private val onRequestAudioPermission: (String) -> Unit
) {
    var hasCameraPermission by mutableStateOf(initialCameraGranted)
        internal set

    var hasAudioPermission by mutableStateOf(initialAudioGranted)
        internal set

    var showCameraDeniedBanner by mutableStateOf(false)
        internal set

    var isCameraPermanentlyDenied by mutableStateOf(false)
        internal set

    var isAudioPermanentlyDenied by mutableStateOf(false)
        internal set

    internal var awaitingSettingsReturn by mutableStateOf(false)

    fun refreshPermissions() {
        val camGranted = hasCameraPermission(context)
        val audioGranted = hasRecordAudioPermission(context)
        hasCameraPermission = camGranted
        hasAudioPermission = audioGranted
        if (camGranted) {
            showCameraDeniedBanner = false
            isCameraPermanentlyDenied = false
        }
        if (audioGranted) {
            isAudioPermanentlyDenied = false
        }
        if (camGranted && awaitingSettingsReturn) {
            awaitingSettingsReturn = false
            onLaunchCaptureFlow()
        }
    }

    /**
     * Requests CAMERA (and RECORD_AUDIO if not yet granted) so the user can capture both
     * photos and videos with audio. If CAMERA is already granted, immediately invokes the
     * capture flow (even if RECORD_AUDIO was previously declined—Video mode records muted
     * and offers an in-camera mic toggle).
     */
    fun requestCameraAndAudioOrLaunch() {
        val camGranted = hasCameraPermission(context)
        val audioGranted = hasRecordAudioPermission(context)
        hasCameraPermission = camGranted
        hasAudioPermission = audioGranted

        if (camGranted) {
            showCameraDeniedBanner = false
            onLaunchCaptureFlow()
            return
        }

        val permissionsToRequest = buildList {
            add(Manifest.permission.CAMERA)
            if (!audioGranted) {
                add(Manifest.permission.RECORD_AUDIO)
            }
        }.toTypedArray()
        onRequestMultiPermissions(permissionsToRequest)
    }

    /**
     * Requests RECORD_AUDIO when the user explicitly enables microphone audio in Video capture mode.
     */
    fun requestMicrophoneForVideo() {
        if (hasRecordAudioPermission(context)) {
            hasAudioPermission = true
            isAudioPermanentlyDenied = false
            return
        }
        onRequestAudioPermission(Manifest.permission.RECORD_AUDIO)
    }

    fun dismissCameraDeniedBanner() {
        showCameraDeniedBanner = false
    }

    fun openAppSettings() {
        awaitingSettingsReturn = true
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    companion object {
        fun hasCameraPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED

        fun hasRecordAudioPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
    }
}

@Composable
fun rememberChatCameraPermissionState(
    onOpenCameraCapture: () -> Unit
): ChatCameraPermissionState {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    lateinit var state: ChatCameraPermissionState

    val multiPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val camGranted = grants[Manifest.permission.CAMERA]
            ?: ChatCameraPermissionState.hasCameraPermission(context)
        val audioGranted = grants[Manifest.permission.RECORD_AUDIO]
            ?: ChatCameraPermissionState.hasRecordAudioPermission(context)

        state.hasCameraPermission = camGranted
        state.hasAudioPermission = audioGranted

        if (camGranted) {
            state.showCameraDeniedBanner = false
            state.isCameraPermanentlyDenied = false
            onOpenCameraCapture()
        } else {
            val activity = context.findActivity()
            val canShowRationale = activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.CAMERA
                )
            state.isCameraPermanentlyDenied = !canShowRationale
            state.showCameraDeniedBanner = true
        }

        if (!audioGranted) {
            val activity = context.findActivity()
            val canShowAudioRationale = activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.RECORD_AUDIO
                )
            state.isAudioPermanentlyDenied = !canShowAudioRationale
        } else {
            state.isAudioPermanentlyDenied = false
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        state.hasAudioPermission = granted
        if (!granted) {
            val activity = context.findActivity()
            val canShowRationale = activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.RECORD_AUDIO
                )
            state.isAudioPermanentlyDenied = !canShowRationale
        } else {
            state.isAudioPermanentlyDenied = false
        }
    }

    state = remember(context) {
        ChatCameraPermissionState(
            context = context,
            initialCameraGranted = ChatCameraPermissionState.hasCameraPermission(context),
            initialAudioGranted = ChatCameraPermissionState.hasRecordAudioPermission(context),
            onLaunchCaptureFlow = onOpenCameraCapture,
            onRequestMultiPermissions = { permissions -> multiPermissionLauncher.launch(permissions) },
            onRequestAudioPermission = { permission -> audioPermissionLauncher.launch(permission) }
        )
    }

    DisposableEffect(lifecycleOwner, state) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                state.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    return state
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
