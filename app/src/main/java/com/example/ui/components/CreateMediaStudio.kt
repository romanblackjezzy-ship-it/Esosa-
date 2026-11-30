package com.example.ui.components

import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.data.model.CreateFormat
import com.example.data.model.MediaCropSpec
import com.example.data.model.PostFilter
import com.example.ui.theme.InstagramBlue
import com.example.ui.theme.InstagramHairline
import java.util.Locale

enum class CreateStep {
    PICKER,
    EDIT,
    DETAILS
}

private data class AspectOption(
    val label: String,
    val ratio: Float,
    val tagSuffix: String
)

private val CropAspectOptions = listOf(
    AspectOption("1:1", 1f, "1_1"),
    AspectOption("4:5", 0.8f, "4_5"),
    AspectOption("4:3", 1.33f, "4_3"),
    AspectOption("16:9", 1.77f, "16_9")
)

@Composable
fun CreateMediaPickerStep(
    format: CreateFormat,
    selectedUris: List<Uri>,
    activeIndex: Int,
    isVideo: Boolean,
    isPublishing: Boolean,
    cropSpec: MediaCropSpec,
    onSelectFormat: (CreateFormat) -> Unit,
    onActiveIndexChange: (Int) -> Unit,
    onOpenGallery: () -> Unit,
    onAddMorePhotos: () -> Unit,
    onTakePhoto: () -> Unit,
    onRecordVideo: () -> Unit,
    onRemoveMediaAt: (Int) -> Unit,
    onClearMedia: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safeIndex = activeIndex.coerceIn(0, (selectedUris.size - 1).coerceAtLeast(0))
    val primaryUri = selectedUris.getOrNull(safeIndex)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Segmented Format Switcher: Post | Reel | Story
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CreateFormat.entries.forEach { item ->
                val selected = format == item
                Surface(
                    color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    shadowElevation = if (selected) 1.dp else 0.dp,
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(enabled = !isPublishing) { onSelectFormat(item) }
                        .testTag("create_format_${item.name.lowercase()}")
                ) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) MaterialTheme.colorScheme.onBackground
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                }
            }
        }

        // Large Media Preview Canvas
        val previewRatio = when (format) {
            CreateFormat.REEL, CreateFormat.STORY -> 0.8f
            CreateFormat.POST -> cropSpec.targetAspectRatio.coerceIn(0.75f, 1.35f)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(previewRatio)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(0.75.dp, InstagramHairline, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (primaryUri != null) {
                if (isVideo) {
                    val pickerVideoThumb by rememberVideoThumbnailBitmap(primaryUri)
                    CreateVideoPreviewBox(
                        videoUri = primaryUri,
                        posterBitmap = pickerVideoThumb,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("create_video_preview")
                    )
                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Videocam,
                                contentDescription = "Video selected",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Video",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                        }
                    }
                } else if (selectedUris.size == 1) {
                    AsyncImage(
                        model = primaryUri,
                        contentDescription = "Selected photo preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("create_photo_preview")
                    )
                } else {
                    val pagerState = rememberPagerState(
                        initialPage = safeIndex,
                        pageCount = { selectedUris.size }
                    )
                    LaunchedEffect(safeIndex, selectedUris.size) {
                        if (pagerState.currentPage != safeIndex && safeIndex < selectedUris.size) {
                            pagerState.animateScrollToPage(safeIndex)
                        }
                    }
                    LaunchedEffect(pagerState.currentPage) {
                        if (pagerState.currentPage != safeIndex) {
                            onActiveIndexChange(pagerState.currentPage)
                        }
                    }

                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("create_photo_carousel_pager")
                    ) { page ->
                        AsyncImage(
                            model = selectedUris[page],
                            contentDescription = "Selected photo ${page + 1} of ${selectedUris.size}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("create_photo_preview_$page")
                        )
                    }

                    // Top-left carousel slide counter badge (1/N)
                    Surface(
                        color = Color.Black.copy(alpha = 0.68f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                            .testTag("create_picker_carousel_counter")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FilterNone,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "${pagerState.currentPage + 1}/${selectedUris.size}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                        }
                    }

                    // Bottom-center pagination dots
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.Black.copy(alpha = 0.42f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(selectedUris.size) { idx ->
                            val isCurrent = idx == pagerState.currentPage
                            Box(
                                modifier = Modifier
                                    .size(if (isCurrent) 7.dp else 5.dp)
                                    .clip(CircleShape)
                                    .background(if (isCurrent) Color.White else Color.White.copy(alpha = 0.45f))
                            )
                        }
                    }
                }

                IconButton(
                    onClick = {
                        if (selectedUris.size > 1 && !isVideo) {
                            onRemoveMediaAt(safeIndex)
                        } else {
                            onClearMedia()
                        }
                    },
                    enabled = !isPublishing,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("create_clear_media_button")
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = CircleShape,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = if (selectedUris.size > 1 && !isVideo) {
                                    "Remove current photo"
                                } else {
                                    "Remove selected media"
                                },
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Surface(
                        color = InstagramBlue.copy(alpha = 0.1f),
                        shape = CircleShape,
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.AddPhotoAlternate,
                                contentDescription = null,
                                tint = InstagramBlue,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                    Text(
                        text = when (format) {
                            CreateFormat.STORY -> "Pick a photo/video or write a text story"
                            CreateFormat.REEL -> "Choose a video or clip for your Reel"
                            CreateFormat.POST -> "Select photos (up to 10) or a video to share"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Swipe through multi-photo carousels, crop frames, apply filters, and tag friends.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Multi-photo Thumbnail Strip (Instagram carousel selector strip for Posts)
        if (format == CreateFormat.POST && !isVideo && selectedUris.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Selected photos (${selectedUris.size}/10)",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.testTag("create_selected_count_label")
                    )
                    if (selectedUris.size > 1) {
                        TextButton(
                            onClick = onClearMedia,
                            enabled = !isPublishing,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("create_clear_all_photos_button")
                        ) {
                            Text(
                                text = "Clear all",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_selected_thumbnails_row")
                ) {
                    itemsIndexed(selectedUris) { index, uri ->
                        val isActive = index == safeIndex
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (isActive) 2.dp else 0.75.dp,
                                    color = if (isActive) InstagramBlue else InstagramHairline,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable(enabled = !isPublishing) { onActiveIndexChange(index) }
                                .testTag("create_selected_thumb_$index")
                        ) {
                            AsyncImage(
                                model = uri,
                                contentDescription = "Photo ${index + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                color = if (isActive) InstagramBlue else Color.Black.copy(alpha = 0.65f),
                                shape = CircleShape,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(4.dp)
                                    .size(20.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${index + 1}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        ),
                                        color = Color.White
                                    )
                                }
                            }
                            Surface(
                                color = Color.Black.copy(alpha = 0.7f),
                                shape = CircleShape,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(3.dp)
                                    .size(22.dp)
                                    .clickable(enabled = !isPublishing) { onRemoveMediaAt(index) }
                                    .testTag("create_remove_photo_$index")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Remove photo ${index + 1}",
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (selectedUris.size < 10) {
                        item(key = "add_more_photos_tile") {
                            Box(
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                    .border(1.dp, InstagramHairline, RoundedCornerShape(10.dp))
                                    .clickable(enabled = !isPublishing, onClick = onAddMorePhotos)
                                    .testTag("create_add_more_photos_tile"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = "Add more photos",
                                        tint = InstagramBlue,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = "Add",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = InstagramBlue
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Gallery Picker (Multi-Photo or Video)
        val canAppendPhotos = format == CreateFormat.POST && !isVideo && selectedUris.isNotEmpty()
        Button(
            onClick = if (canAppendPhotos) onAddMorePhotos else onOpenGallery,
            enabled = !isPublishing && (!canAppendPhotos || selectedUris.size < 10),
            colors = ButtonDefaults.buttonColors(
                containerColor = InstagramBlue,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("create_pick_gallery_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.PhotoLibrary,
                contentDescription = null,
                modifier = Modifier.size(19.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = when {
                    canAppendPhotos && selectedUris.size >= 10 -> "Maximum 10 Photos Selected"
                    canAppendPhotos -> "Add More Photos (${selectedUris.size}/10)"
                    format == CreateFormat.POST -> "Choose Photos or Video from Gallery"
                    else -> "Choose Photo or Video from Gallery"
                },
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
            )
        }

        // Camera Photo + Camera Video side-by-side
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onTakePhoto,
                enabled = !isPublishing && !(format == CreateFormat.POST && !isVideo && selectedUris.size >= 10),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("create_camera_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.CameraAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Take Photo", color = MaterialTheme.colorScheme.onBackground)
            }

            OutlinedButton(
                onClick = onRecordVideo,
                enabled = !isPublishing,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("create_record_video_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Videocam,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Record Video", color = MaterialTheme.colorScheme.onBackground)
            }
        }

        if (selectedUris.isNotEmpty() || format == CreateFormat.STORY) {
            Button(
                onClick = onContinue,
                enabled = !isPublishing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.onBackground,
                    contentColor = MaterialTheme.colorScheme.background
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("create_picker_continue_button")
            ) {
                Text(
                    text = when {
                        selectedUris.size > 1 -> "Next: Crop & Filters (${selectedUris.size} photos)"
                        selectedUris.isNotEmpty() -> "Next: Crop & Filters"
                        else -> "Next: Write Text Story"
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
fun CreateCropAndFilterStep(
    mediaUris: List<Uri>,
    activeIndex: Int,
    onActiveIndexChange: (Int) -> Unit,
    isVideo: Boolean,
    cropSpec: MediaCropSpec,
    selectedFilter: PostFilter,
    onCropSpecChange: (MediaCropSpec) -> Unit,
    onSelectFilter: (PostFilter) -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safeIndex = activeIndex.coerceIn(0, (mediaUris.size - 1).coerceAtLeast(0))
    val activeUri = mediaUris.getOrNull(safeIndex) ?: return
    val isCarousel = !isVideo && mediaUris.size > 1
    val activeColorMatrix = remember(selectedFilter) {
        ColorMatrix(selectedFilter.colorMatrixValues())
    }
    val videoThumb by rememberVideoThumbnailBitmap(if (isVideo) activeUri else null)
    var previewFilteredCover by remember(activeUri) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Crop & Live Filter Studio Frame
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(cropSpec.targetAspectRatio.coerceIn(0.65f, 1.8f))
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black)
                    .clipToBounds()
                    .testTag("create_crop_preview_frame")
            ) {
                val frameWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val frameHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

                if (isVideo) {
                    if (previewFilteredCover && videoThumb != null) {
                        Image(
                            bitmap = videoThumb!!,
                            contentDescription = "Filtered video cover preview",
                            contentScale = ContentScale.Crop,
                            colorFilter = ColorFilter.colorMatrix(activeColorMatrix),
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        CreateVideoPreviewBox(
                            videoUri = activeUri,
                            posterBitmap = videoThumb,
                            colorFilter = ColorFilter.colorMatrix(activeColorMatrix),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .clickable(enabled = videoThumb != null) {
                                previewFilteredCover = !previewFilteredCover
                            }
                    ) {
                        Text(
                            text = if (previewFilteredCover) {
                                "Cover: ${selectedFilter.label} (Tap for video)"
                            } else {
                                "Cover filter: ${selectedFilter.label}"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                } else {
                    if (isCarousel) {
                        val pagerState = rememberPagerState(
                            initialPage = safeIndex,
                            pageCount = { mediaUris.size }
                        )
                        LaunchedEffect(safeIndex, mediaUris.size) {
                            if (pagerState.currentPage != safeIndex && safeIndex < mediaUris.size) {
                                pagerState.animateScrollToPage(safeIndex)
                            }
                        }
                        LaunchedEffect(pagerState.currentPage) {
                            if (pagerState.currentPage != safeIndex) {
                                onActiveIndexChange(pagerState.currentPage)
                            }
                        }

                        HorizontalPager(
                            state = pagerState,
                            userScrollEnabled = cropSpec.scale <= 1.01f,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("create_edit_carousel_pager")
                        ) { page ->
                            val transformModifier = if (cropSpec.scale > 1.01f) {
                                Modifier.pointerInput(cropSpec.targetAspectRatio, page) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        val newScale = (cropSpec.scale * zoom).coerceIn(1f, 3f)
                                        val maxOffsetX = (frameWidthPx * (newScale - 1f) / 2f).coerceAtLeast(frameWidthPx * 0.25f)
                                        val maxOffsetY = (frameHeightPx * (newScale - 1f) / 2f).coerceAtLeast(frameHeightPx * 0.25f)
                                        val deltaXFraction = pan.x / maxOffsetX
                                        val deltaYFraction = pan.y / maxOffsetY
                                        onCropSpecChange(
                                            cropSpec.copy(
                                                scale = newScale,
                                                offsetXFraction = (cropSpec.offsetXFraction + deltaXFraction).coerceIn(-1f, 1f),
                                                offsetYFraction = (cropSpec.offsetYFraction + deltaYFraction).coerceIn(-1f, 1f)
                                            )
                                        )
                                    }
                                }
                            } else {
                                Modifier
                            }

                            AsyncImage(
                                model = mediaUris[page],
                                contentDescription = "Crop and filter preview ${page + 1}",
                                contentScale = ContentScale.Crop,
                                colorFilter = ColorFilter.colorMatrix(activeColorMatrix),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(transformModifier)
                                    .graphicsLayer {
                                        val maxShiftX = (frameWidthPx * (cropSpec.scale - 1f) / 2f).coerceAtLeast(frameWidthPx * 0.12f)
                                        val maxShiftY = (frameHeightPx * (cropSpec.scale - 1f) / 2f).coerceAtLeast(frameHeightPx * 0.12f)
                                        scaleX = cropSpec.scale
                                        scaleY = cropSpec.scale
                                        translationX = cropSpec.offsetXFraction * maxShiftX
                                        translationY = cropSpec.offsetYFraction * maxShiftY
                                    }
                            )
                        }
                    } else {
                        AsyncImage(
                            model = activeUri,
                            contentDescription = "Crop and filter preview",
                            contentScale = ContentScale.Crop,
                            colorFilter = ColorFilter.colorMatrix(activeColorMatrix),
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(cropSpec.targetAspectRatio) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        val newScale = (cropSpec.scale * zoom).coerceIn(1f, 3f)
                                        val maxOffsetX = (frameWidthPx * (newScale - 1f) / 2f).coerceAtLeast(frameWidthPx * 0.25f)
                                        val maxOffsetY = (frameHeightPx * (newScale - 1f) / 2f).coerceAtLeast(frameHeightPx * 0.25f)
                                        val deltaXFraction = pan.x / maxOffsetX
                                        val deltaYFraction = pan.y / maxOffsetY
                                        onCropSpecChange(
                                            cropSpec.copy(
                                                scale = newScale,
                                                offsetXFraction = (cropSpec.offsetXFraction + deltaXFraction).coerceIn(-1f, 1f),
                                                offsetYFraction = (cropSpec.offsetYFraction + deltaYFraction).coerceIn(-1f, 1f)
                                            )
                                        )
                                    }
                                }
                                .graphicsLayer {
                                    val maxShiftX = (frameWidthPx * (cropSpec.scale - 1f) / 2f).coerceAtLeast(frameWidthPx * 0.12f)
                                    val maxShiftY = (frameHeightPx * (cropSpec.scale - 1f) / 2f).coerceAtLeast(frameHeightPx * 0.12f)
                                    scaleX = cropSpec.scale
                                    scaleY = cropSpec.scale
                                    translationX = cropSpec.offsetXFraction * maxShiftX
                                    translationY = cropSpec.offsetYFraction * maxShiftY
                                }
                        )
                    }

                    // 3x3 Rule-of-thirds crop grid overlay
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val lineColor = Color.White.copy(alpha = 0.36f)
                        val stroke = 1.dp.toPx()
                        for (i in 1..2) {
                            val x = size.width * (i / 3f)
                            drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), stroke)
                            val y = size.height * (i / 3f)
                            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), stroke)
                        }
                    }

                    // Crop controls badge row
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.62f),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Crop,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = String.format(Locale.US, "%.1fx", cropSpec.scale),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White
                                )
                            }
                        }
                        if (cropSpec.scale > 1.01f || cropSpec.offsetXFraction != 0f || cropSpec.offsetYFraction != 0f) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.62f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .clickable {
                                        onCropSpecChange(
                                            cropSpec.copy(scale = 1f, offsetXFraction = 0f, offsetYFraction = 0f)
                                        )
                                    }
                                    .testTag("create_reset_crop_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = "Reset crop",
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Reset",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }

                    if (isCarousel) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.68f),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .testTag("create_edit_carousel_counter")
                        ) {
                            Text(
                                text = "${safeIndex + 1}/${mediaUris.size}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        if (isCarousel) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_edit_carousel_dots"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(mediaUris.size) { idx ->
                    val isCurrent = idx == safeIndex
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .size(if (isCurrent) 7.dp else 5.dp)
                            .clip(CircleShape)
                            .background(
                                if (isCurrent) InstagramBlue
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            )
                    )
                }
            }
        }

        // Aspect Ratio Bar + Quick Zoom Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CropAspectOptions.forEach { option ->
                val isSelected = kotlin.math.abs(cropSpec.targetAspectRatio - option.ratio) < 0.04f
                Surface(
                    color = if (isSelected) MaterialTheme.colorScheme.onBackground
                    else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            onCropSpecChange(cropSpec.copy(targetAspectRatio = option.ratio))
                        }
                        .testTag("crop_ratio_${option.tagSuffix}")
                ) {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isSelected) MaterialTheme.colorScheme.background
                        else MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            if (!isVideo) {
                Spacer(Modifier.weight(1f))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            val nextZoom = if (cropSpec.scale >= 2f) 1f else (cropSpec.scale + 0.5f).coerceAtMost(2.5f)
                            onCropSpecChange(cropSpec.copy(scale = nextZoom))
                        }
                        .testTag("create_zoom_step_button")
                ) {
                    Text(
                        text = if (cropSpec.scale >= 2f) "1x" else "Zoom +",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // Basic Filters Strip
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = when {
                    isVideo -> "Cover Filters"
                    isCarousel -> "Filters (applies to all ${mediaUris.size} photos)"
                    else -> "Filters"
                },
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.testTag("create_filter_strip")
            ) {
                items(PostFilter.entries, key = { it.id }) { filter ->
                    val isSelected = selectedFilter == filter
                    val thumbMatrix = remember(filter) { ColorMatrix(filter.colorMatrixValues()) }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clickable { onSelectFilter(filter) }
                            .testTag("create_filter_${filter.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = if (isSelected) 2.5.dp else 0.75.dp,
                                    color = if (isSelected) InstagramBlue else InstagramHairline,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isVideo) {
                                val thumb = videoThumb
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb,
                                        contentDescription = filter.label,
                                        contentScale = ContentScale.Crop,
                                        colorFilter = ColorFilter.colorMatrix(thumbMatrix),
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(Color(0xFF405DE6), Color(0xFFE1306C), Color(0xFFFCAF45))
                                                )
                                            )
                                            .graphicsLayer { alpha = 0.85f },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = filter.label.take(2).uppercase(Locale.US),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White
                                        )
                                    }
                                }
                            } else {
                                AsyncImage(
                                    model = activeUri,
                                    contentDescription = filter.label,
                                    contentScale = ContentScale.Crop,
                                    colorFilter = ColorFilter.colorMatrix(thumbMatrix),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp
                            ),
                            color = if (isSelected) InstagramBlue else MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Button(
            onClick = onNext,
            colors = ButtonDefaults.buttonColors(
                containerColor = InstagramBlue,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(48.dp)
                .testTag("create_edit_continue_button")
        ) {
            Text(
                text = "Next: Caption & Tags",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}

@Composable
fun CreateVideoPreviewBox(
    videoUri: Uri,
    modifier: Modifier = Modifier,
    posterBitmap: ImageBitmap? = null,
    colorFilter: ColorFilter? = null
) {
    var isMuted by remember(videoUri) { mutableStateOf(true) }
    var isPaused by remember(videoUri) { mutableStateOf(false) }
    var isPrepared by remember(videoUri) { mutableStateOf(false) }

    Box(
        modifier = modifier
            .background(Color.Black)
            .clickable { isPaused = !isPaused },
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.runtime.key(videoUri) {
            var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
            var mediaPlayerRef by remember { mutableStateOf<android.media.MediaPlayer?>(null) }

            androidx.compose.runtime.DisposableEffect(videoUri) {
                onDispose {
                    runCatching { videoViewRef?.stopPlayback() }
                    mediaPlayerRef = null
                    videoViewRef = null
                    isPrepared = false
                }
            }

            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        videoViewRef = this
                        setOnPreparedListener { mp ->
                            mediaPlayerRef = mp
                            isPrepared = true
                            mp.isLooping = true
                            val vol = if (isMuted) 0f else 1f
                            runCatching { mp.setVolume(vol, vol) }
                            if (!isPaused) {
                                runCatching { start() }
                            }
                        }
                        setOnErrorListener { _, _, _ ->
                            isPrepared = false
                            true
                        }
                        runCatching { setVideoURI(videoUri) }
                    }
                },
                update = { view ->
                    mediaPlayerRef?.let { mp ->
                        val vol = if (isMuted) 0f else 1f
                        runCatching { mp.setVolume(vol, vol) }
                    }
                    if (isPrepared) {
                        val playing = runCatching { view.isPlaying }.getOrDefault(false)
                        if (isPaused && playing) {
                            runCatching { view.pause() }
                        } else if (!isPaused && !playing) {
                            runCatching { view.start() }
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        if (!isPrepared && posterBitmap != null) {
            Image(
                bitmap = posterBitmap,
                contentDescription = "Video preview frame",
                contentScale = ContentScale.Crop,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (isPaused || !isPrepared) {
            Surface(
                color = Color.Black.copy(alpha = 0.55f),
                shape = CircleShape,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("create_video_play_indicator")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = if (isPaused) "Play video preview" else "Playing video preview",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        IconButton(
            onClick = { isMuted = !isMuted },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(6.dp)
                .minimumInteractiveComponentSize()
                .testTag("create_video_mute_toggle")
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.6f),
                shape = CircleShape,
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (isMuted) "Unmute preview" else "Mute preview",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TagPeopleBottomSheet(
    selectedUsernames: List<String>,
    suggestedUsernames: List<String>,
    onToggleUsername: (String) -> Unit,
    onAddCustomUsername: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var usernameDraft by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("tag_people_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Tag people",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("tag_people_done_button")
                ) {
                    Text(
                        text = "Done",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = InstagramBlue
                    )
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = InstagramHairline)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = usernameDraft,
                    onValueChange = { if (it.length <= 32) usernameDraft = it },
                    label = { Text("Enter @username") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = InstagramBlue,
                        unfocusedBorderColor = InstagramHairline
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tag_people_input")
                )
                Button(
                    onClick = {
                        val clean = usernameDraft.trim().removePrefix("@")
                        if (clean.isNotBlank()) {
                            onAddCustomUsername(clean)
                            usernameDraft = ""
                        }
                    },
                    enabled = usernameDraft.trim().removePrefix("@").isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = InstagramBlue,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("tag_people_add_button")
                ) {
                    Text("Add")
                }
            }

            if (selectedUsernames.isNotEmpty()) {
                Text(
                    text = "Tagged (${selectedUsernames.size})",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    selectedUsernames.forEach { tag ->
                        FilterChip(
                            selected = true,
                            onClick = { onToggleUsername(tag) },
                            label = { Text("@$tag") },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Remove @$tag",
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = InstagramBlue.copy(alpha = 0.14f),
                                selectedLabelColor = InstagramBlue
                            )
                        )
                    }
                }
            }

            val draftQuery = usernameDraft.trim().removePrefix("@").lowercase()
            val suggestions = (suggestedUsernames + listOf("maya.studio", "leo.motion", "aria.travels", "dev.kofi"))
                .map { it.trim().removePrefix("@") }
                .filter { it.isNotBlank() }
                .distinct()
                .filter { draftQuery.isBlank() || it.lowercase().contains(draftQuery) }
                .take(10)

            if (suggestions.isNotEmpty()) {
                Text(
                    text = if (draftQuery.isBlank()) "Suggested people" else "Matching people",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 12.dp)
                ) {
                    suggestions.forEach { candidate ->
                        val isTagged = selectedUsernames.contains(candidate)
                        FilterChip(
                            selected = isTagged,
                            onClick = { onToggleUsername(candidate) },
                            label = { Text("@$candidate") },
                            leadingIcon = if (isTagged) {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else {
                                {
                                    Surface(
                                        color = InstagramBlue.copy(alpha = 0.14f),
                                        shape = CircleShape,
                                        modifier = Modifier.size(18.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = candidate.first().uppercaseChar().toString(),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp
                                                ),
                                                color = InstagramBlue
                                            )
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.testTag("tag_suggestion_$candidate")
                        )
                    }
                }
            }
        }
    }
}
