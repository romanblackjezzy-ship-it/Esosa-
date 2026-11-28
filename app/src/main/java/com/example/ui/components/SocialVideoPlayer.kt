package com.example.ui.components

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.media.rememberPlayableMediaUri

private class TextureMediaPlayerHolder {
    var mediaPlayer: MediaPlayer? = null
    var surface: Surface? = null
    var isPrepared: Boolean = false
    var isReleased: Boolean = false

    fun release() {
        if (isReleased) return
        isReleased = true
        isPrepared = false
        val player = mediaPlayer
        mediaPlayer = null
        if (player != null) {
            runCatching {
                if (player.isPlaying) player.stop()
            }
            runCatching { player.release() }
        }
        val surf = surface
        surface = null
        if (surf != null) {
            runCatching { surf.release() }
        }
    }
}

@Composable
fun SocialVideoPlayer(
    videoUrl: String,
    isMuted: Boolean,
    isPaused: Boolean,
    centerCrop: Boolean,
    modifier: Modifier = Modifier,
    onFirstFrameRendered: () -> Unit = {}
) {
    val playableUri = rememberPlayableMediaUri(videoUrl) ?: return
    key(playableUri) {
        val currentIsMuted by rememberUpdatedState(isMuted)
        val currentIsPaused by rememberUpdatedState(isPaused)
        val currentOnFirstFrame by rememberUpdatedState(onFirstFrameRendered)
        var isPrepared by remember { mutableStateOf(false) }
        var videoWidth by remember { mutableIntStateOf(0) }
        var videoHeight by remember { mutableIntStateOf(0) }
        val holder = remember { TextureMediaPlayerHolder() }

        DisposableEffect(playableUri) {
            onDispose {
                holder.release()
                isPrepared = false
            }
        }

        if (playableUri.isNotBlank()) {
            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).apply {
                        isOpaque = true
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            override fun onSurfaceTextureAvailable(
                                surfaceTexture: SurfaceTexture,
                                width: Int,
                                height: Int
                            ) {
                                if (holder.isReleased) return
                                val surface = Surface(surfaceTexture)
                                holder.surface = surface
                                val player = MediaPlayer()
                                holder.mediaPlayer = player
                                runCatching {
                                    player.setAudioAttributes(
                                        AudioAttributes.Builder()
                                            .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                                            .setUsage(AudioAttributes.USAGE_MEDIA)
                                            .build()
                                    )
                                    player.setSurface(surface)
                                    player.isLooping = true
                                    player.setOnVideoSizeChangedListener { _, w, h ->
                                        videoWidth = w
                                        videoHeight = h
                                        updateTextureViewTransform(this@apply, w, h, centerCrop)
                                    }
                                    player.setOnInfoListener { _, what, _ ->
                                        if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                                            currentOnFirstFrame()
                                        }
                                        false
                                    }
                                    player.setOnPreparedListener { mp ->
                                        if (holder.isReleased) {
                                            runCatching { mp.release() }
                                            return@setOnPreparedListener
                                        }
                                        holder.isPrepared = true
                                        isPrepared = true
                                        mp.isLooping = true
                                        val vw = mp.videoWidth
                                        val vh = mp.videoHeight
                                        if (vw > 0 && vh > 0) {
                                            videoWidth = vw
                                            videoHeight = vh
                                            updateTextureViewTransform(this@apply, vw, vh, centerCrop)
                                        }
                                        val vol = if (currentIsMuted) 0f else 1f
                                        runCatching { mp.setVolume(vol, vol) }
                                        if (!currentIsPaused) {
                                            runCatching { mp.start() }
                                        } else {
                                            runCatching { mp.seekTo(1) }
                                        }
                                        currentOnFirstFrame()
                                    }
                                    player.setOnErrorListener { _, _, _ ->
                                        holder.isPrepared = false
                                        isPrepared = false
                                        true
                                    }
                                    player.setDataSource(ctx, Uri.parse(playableUri))
                                    player.prepareAsync()
                                }.onFailure {
                                    holder.release()
                                    isPrepared = false
                                }
                            }

                            override fun onSurfaceTextureSizeChanged(
                                surfaceTexture: SurfaceTexture,
                                width: Int,
                                height: Int
                            ) {
                                if (videoWidth > 0 && videoHeight > 0) {
                                    updateTextureViewTransform(this@apply, videoWidth, videoHeight, centerCrop)
                                }
                            }

                            override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                                holder.release()
                                isPrepared = false
                                return true
                            }

                            override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
                        }
                    }
                },
                update = { textureView ->
                    if (videoWidth > 0 && videoHeight > 0) {
                        updateTextureViewTransform(textureView, videoWidth, videoHeight, centerCrop)
                    }
                    if (!isPrepared || holder.isReleased) return@AndroidView
                    val mp = holder.mediaPlayer ?: return@AndroidView
                    val vol = if (currentIsMuted) 0f else 1f
                    runCatching { mp.setVolume(vol, vol) }
                    val playing = runCatching { mp.isPlaying }.getOrDefault(false)
                    if (currentIsPaused && playing) {
                        runCatching { mp.pause() }
                    } else if (!currentIsPaused && !playing) {
                        runCatching { mp.start() }
                    }
                },
                modifier = modifier
            )
        }
    }
}

private fun updateTextureViewTransform(
    textureView: TextureView,
    videoWidth: Int,
    videoHeight: Int,
    centerCrop: Boolean
) {
    val viewWidth = textureView.width
    val viewHeight = textureView.height
    if (viewWidth <= 0 || viewHeight <= 0 || videoWidth <= 0 || videoHeight <= 0) return

    val viewRatio = viewWidth.toFloat() / viewHeight.toFloat()
    val videoRatio = videoWidth.toFloat() / videoHeight.toFloat()

    val scaleX: Float
    val scaleY: Float
    if (centerCrop) {
        if (videoRatio > viewRatio) {
            scaleX = videoRatio / viewRatio
            scaleY = 1f
        } else {
            scaleX = 1f
            scaleY = viewRatio / videoRatio
        }
    } else {
        if (videoRatio > viewRatio) {
            scaleX = 1f
            scaleY = viewRatio / videoRatio
        } else {
            scaleX = videoRatio / viewRatio
            scaleY = 1f
        }
    }

    val matrix = Matrix().apply {
        setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
    }
    textureView.setTransform(matrix)
}
