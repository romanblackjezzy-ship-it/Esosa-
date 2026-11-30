package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import com.example.core.UiState
import com.example.data.media.CameraPhotoHelper
import com.example.data.model.CreateFormat
import com.example.data.model.HashtagHelper
import com.example.data.model.MediaCropSpec
import com.example.data.model.PostFilter
import com.example.data.model.SocialMediaType
import com.example.data.model.SocialPost
import com.example.data.model.UserProfile
import com.example.ui.components.InstagramPostCard
import com.example.ui.screens.InstagramCreateScreen
import com.example.ui.screens.InstagramProfileScreen
import com.example.ui.theme.EsosaTheme
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class InstagramCreateFlowTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `computeCropRect respects aspect ratios, zoom scale, and image bounds`() {
        val squareRect = CameraPhotoHelper.computeCropRect(
            srcWidth = 2000,
            srcHeight = 1000,
            cropSpec = MediaCropSpec(targetAspectRatio = 1f, scale = 1f)
        )
        assertEquals(1000, squareRect.width())
        assertEquals(1000, squareRect.height())
        assertEquals(500, squareRect.left)
        assertEquals(0, squareRect.top)

        val zoomedPanRect = CameraPhotoHelper.computeCropRect(
            srcWidth = 2000,
            srcHeight = 1000,
            cropSpec = MediaCropSpec(
                targetAspectRatio = 0.8f,
                scale = 2f,
                offsetXFraction = 1f,
                offsetYFraction = -1f
            )
        )
        assertTrue(zoomedPanRect.left >= 0)
        assertTrue(zoomedPanRect.top >= 0)
        assertTrue(zoomedPanRect.right <= 2000)
        assertTrue(zoomedPanRect.bottom <= 1000)
        assertEquals(400, zoomedPanRect.width())
        assertEquals(500, zoomedPanRect.height())
    }

    @Test
    fun `all post filters provide valid 20-element color matrix`() {
        PostFilter.entries.forEach { filter ->
            assertEquals(20, filter.colorMatrixValues().size)
        }
    }

    @Test
    fun `processImageToJpegBytesWithCropAndFilter and compressUriToJpegBytesWithSizeCap decode content and file URIs`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
        val photoFile = File(dir, "test_sample_${System.currentTimeMillis()}.png")
        val bitmap = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.RED)
        }
        FileOutputStream(photoFile).use { out ->
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out))
        }
        bitmap.recycle()

        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            photoFile
        )
        val processedBytes = CameraPhotoHelper.processImageToJpegBytesWithCropAndFilter(
            context = context,
            uri = contentUri,
            cropSpec = MediaCropSpec(targetAspectRatio = 1f, scale = 1f),
            filter = PostFilter.CLARENDON
        )
        assertTrue(processedBytes.isNotEmpty())
        val decodedProcessed = BitmapFactory.decodeByteArray(processedBytes, 0, processedBytes.size)
        assertTrue(decodedProcessed != null && decodedProcessed.width > 0 && decodedProcessed.height > 0)
        decodedProcessed?.recycle()

        val compressedBytes = CameraPhotoHelper.compressUriToJpegBytesWithSizeCap(
            context = context,
            uri = Uri.fromFile(photoFile)
        )
        assertTrue(compressedBytes.isNotEmpty())
        photoFile.delete()
    }

    @Test
    fun `processImageToJpegBytesWithCropAndFilter throws clear error for missing or empty URI`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val missingError = assertThrows(IllegalStateException::class.java) {
            CameraPhotoHelper.processImageToJpegBytesWithCropAndFilter(
                context = context,
                uri = Uri.parse("content://com.example.missing/image/1"),
                cropSpec = MediaCropSpec(),
                filter = PostFilter.NORMAL
            )
        }
        assertEquals("Could not open selected image.", missingError.message)

        val emptyFile = File(context.cacheDir, "empty_img_${System.currentTimeMillis()}.jpg").apply {
            writeBytes(ByteArray(0))
        }
        val emptyError = assertThrows(IllegalStateException::class.java) {
            CameraPhotoHelper.processImageToJpegBytesWithCropAndFilter(
                context = context,
                uri = Uri.fromFile(emptyFile),
                cropSpec = MediaCropSpec(),
                filter = PostFilter.NORMAL
            )
        }
        assertEquals("Selected image is empty or unreadable.", emptyError.message)
        emptyFile.delete()
    }

    @Test
    fun `create post 3-step flow applies crop ratio, filter, caption, tagged people, and location before sharing`() {
        val testUri = Uri.parse("content://media/external/images/media/42")
        var publishedUris = emptyList<Uri>()
        var publishedCaption = ""
        var publishedLocation = ""
        var publishedRatio = 0f
        var publishedIsVideo = true
        var publishedFilter = PostFilter.NORMAL
        var publishedTags = emptyList<String>()

        composeTestRule.setContent {
            EsosaTheme {
                InstagramCreateScreen(
                    initialFormat = CreateFormat.POST,
                    isPublishing = false,
                    uploadProgress = null,
                    actionError = null,
                    suggestedUsernames = listOf("maya.studio", "leo.motion"),
                    initialSelectedUri = testUri,
                    initialIsVideo = false,
                    onPublishPostOrReel = { uris, _, caption, location, _, ratio, isVid, _, filter, tags ->
                        publishedUris = uris
                        publishedCaption = caption
                        publishedLocation = location
                        publishedRatio = ratio
                        publishedIsVideo = isVid
                        publishedFilter = filter
                        publishedTags = tags
                    },
                    onPublishStory = { _, _, _, _, _ -> },
                    onClearError = {},
                    onCancel = {}
                )
            }
        }

        // Step 1: Picker buttons & preview -> Next
        composeTestRule.onNodeWithTag("create_pick_gallery_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("create_camera_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("create_record_video_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("create_picker_next_button").performClick()
        composeTestRule.waitForIdle()

        // Step 2: Crop & Filters -> select 4:5 aspect ratio and Clarendon filter -> Next
        composeTestRule.onNodeWithTag("create_crop_preview_frame").assertIsDisplayed()
        composeTestRule.onNodeWithTag("crop_ratio_4_5").performClick()
        composeTestRule.onNodeWithTag("create_filter_clarendon").performClick()
        composeTestRule.onNodeWithTag("create_edit_next_button").performClick()
        composeTestRule.waitForIdle()

        // Step 3: Caption, Tag People, Location, Share
        composeTestRule.onNodeWithTag("create_caption_input").performTextInput("Golden hour studio vibes")
        composeTestRule.onNodeWithTag("create_tag_people_row").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tag_people_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tag_people_input").performTextInput("dev.esosa")
        composeTestRule.onNodeWithTag("tag_people_add_button").performClick()
        composeTestRule.onNodeWithTag("tag_suggestion_maya.studio").performClick()
        composeTestRule.onNodeWithTag("tag_people_done_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tagged_chip_dev.esosa").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tagged_chip_maya.studio").assertIsDisplayed()

        composeTestRule.onNodeWithTag("create_location_row").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("location_suggestion_Lagos").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("create_share_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(listOf(testUri), publishedUris)
        assertEquals("Golden hour studio vibes", publishedCaption)
        assertEquals("Lagos", publishedLocation)
        assertEquals(0.8f, publishedRatio, 0.01f)
        assertEquals(false, publishedIsVideo)
        assertEquals(PostFilter.CLARENDON, publishedFilter)
        assertEquals(listOf("dev.esosa", "maya.studio"), publishedTags)
    }

    @Test
    fun `feed post card displays tagged people badge and reveals overlay on tap`() {
        val post = SocialPost(
            id = "tagged_1",
            authorId = "u_alex",
            authorUsername = "alex.creates",
            authorDisplayName = "Alex",
            mediaType = SocialMediaType.PHOTO,
            imageUrl = "https://example.com/photo.jpg",
            caption = "Studio session",
            taggedUsernames = listOf("maya.studio", "leo.motion")
        )

        composeTestRule.setContent {
            EsosaTheme {
                InstagramPostCard(
                    post = post,
                    currentUid = "me",
                    isSaved = false,
                    isFollowingAuthor = false,
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onOpenComments = {},
                    onToggleSave = {},
                    onToggleFollow = {},
                    onShareToDm = {},
                    onDeletePost = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("post_tagged_badge_tagged_1").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("post_tagged_overlay_tagged_1").assertIsDisplayed()
        composeTestRule.onNodeWithText("With @maya.studio, @leo.motion").assertIsDisplayed()
    }

    @Test
    fun `create post multi-photo flow displays thumbnail strip, supports removal, and publishes multiple URIs`() {
        val uri1 = Uri.parse("content://media/external/images/media/101")
        val uri2 = Uri.parse("content://media/external/images/media/102")
        val uri3 = Uri.parse("content://media/external/images/media/103")
        var publishedUris = emptyList<Uri>()

        composeTestRule.setContent {
            EsosaTheme {
                InstagramCreateScreen(
                    initialFormat = CreateFormat.POST,
                    isPublishing = false,
                    uploadProgress = null,
                    actionError = null,
                    initialSelectedUris = listOf(uri1, uri2, uri3),
                    onPublishPostOrReel = { uris, _, _, _, _, _, _, _, _, _ ->
                        publishedUris = uris
                    },
                    onPublishStory = { _, _, _, _, _ -> },
                    onClearError = {},
                    onCancel = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("create_picker_carousel_counter").assertIsDisplayed()
        composeTestRule.onNodeWithText("1/3").assertIsDisplayed()
        composeTestRule.onNodeWithText("Selected photos (3/10)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("create_selected_thumb_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("create_selected_thumb_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("create_selected_thumb_2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("create_add_more_photos_tile").assertIsDisplayed()

        // Remove second photo (index 1) -> updates to 2 photos
        composeTestRule.onNodeWithTag("create_remove_photo_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Selected photos (2/10)").assertIsDisplayed()
        composeTestRule.onNodeWithText("1/2").assertIsDisplayed()

        // Advance to Step 2 (Crop & Filters) and verify carousel counter & dots
        composeTestRule.onNodeWithTag("create_picker_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("create_edit_carousel_counter").assertIsDisplayed()
        composeTestRule.onNodeWithTag("create_edit_carousel_dots").assertIsDisplayed()

        // Advance to Step 3 (Details) and verify carousel badge on thumbnail -> Share
        composeTestRule.onNodeWithTag("create_edit_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("create_details_carousel_badge", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("create_share_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(listOf(uri1, uri3), publishedUris)
    }

    @Test
    fun `feed post card renders multi-photo carousel pager, counter pill, and pagination dots`() {
        val carouselPost = SocialPost(
            id = "carousel_1",
            authorId = "u_alex",
            authorUsername = "alex.creates",
            authorDisplayName = "Alex",
            mediaType = SocialMediaType.PHOTO,
            imageUrl = "https://example.com/1.jpg",
            imageUrls = listOf(
                "https://example.com/1.jpg",
                "https://example.com/2.jpg",
                "https://example.com/3.jpg"
            ),
            caption = "Weekend photo dump"
        )

        composeTestRule.setContent {
            EsosaTheme {
                InstagramPostCard(
                    post = carouselPost,
                    currentUid = "me",
                    isSaved = false,
                    isFollowingAuthor = false,
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onOpenComments = {},
                    onToggleSave = {},
                    onToggleFollow = {},
                    onShareToDm = {},
                    onDeletePost = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("post_carousel_pager_carousel_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("post_carousel_counter_carousel_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("post_carousel_dots_carousel_1").assertIsDisplayed()
        composeTestRule.onNodeWithText("1/3").assertIsDisplayed()

        composeTestRule.onNodeWithTag("post_carousel_pager_carousel_1").performTouchInput {
            swipeLeft()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("2/3").assertIsDisplayed()
    }

    @Test
    fun `profile grid displays carousel badge on multi-photo post`() {
        val myUid = "me_uid"
        val carouselPost = SocialPost(
            id = "p_carousel",
            authorId = myUid,
            authorUsername = "alex_mercer",
            authorDisplayName = "Alex Mercer",
            mediaType = SocialMediaType.PHOTO,
            imageUrl = "https://example.com/1.jpg",
            imageUrls = listOf("https://example.com/1.jpg", "https://example.com/2.jpg"),
            caption = "Carousel shot"
        )

        composeTestRule.setContent {
            EsosaTheme {
                InstagramProfileScreen(
                    currentUid = myUid,
                    userProfile = UserProfile(
                        id = myUid,
                        displayName = "Alex Mercer",
                        username = "alex_mercer"
                    ),
                    postsState = UiState.Success(listOf(carouselPost)),
                    savedPostIds = emptySet(),
                    followEdges = emptyList(),
                    onOpenCreate = {},
                    onSelectPost = {},
                    onOpenMessages = {},
                    onOpenCalls = {},
                    onOpenSettings = {},
                    onUpdateLocalProfile = { _, _, _ -> },
                    onUpdateProfilePhoto = { _, _ -> },
                    onSignOut = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_grid_tile_p_carousel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_grid_carousel_badge_p_carousel", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `hashtag helper extracts, deduplicates, adds, and removes hashtags cleanly`() {
        assertEquals("goldenHour", HashtagHelper.sanitizeTag(" #golden-Hour! "))
        assertEquals(listOf("travel", "Lagos"), HashtagHelper.extractHashtags("Trip #travel in #Lagos #TRAVEL"))

        val addedFirst = HashtagHelper.addHashtagToCaption("Sunset walk", "photography")
        assertEquals("Sunset walk #photography", addedFirst)

        // Duplicate differing only by case should not be added twice
        val deduped = HashtagHelper.addHashtagToCaption(addedFirst, "Photography")
        assertEquals(addedFirst, deduped)

        val addedSecond = HashtagHelper.addHashtagToCaption(addedFirst, "#sunset_vibes")
        assertEquals("Sunset walk #photography #sunset_vibes", addedSecond)

        val removed = HashtagHelper.removeHashtagFromCaption(addedSecond, "photography")
        assertEquals("Sunset walk #sunset_vibes", removed)
    }

    @Test
    fun `create post hashtag composer adds custom and suggested hashtags, removes chip, and includes them in caption`() {
        val testUri = Uri.parse("content://media/external/images/media/77")
        var publishedCaption = ""

        composeTestRule.setContent {
            EsosaTheme {
                InstagramCreateScreen(
                    initialFormat = CreateFormat.POST,
                    isPublishing = false,
                    uploadProgress = null,
                    actionError = null,
                    initialSelectedUri = testUri,
                    onPublishPostOrReel = { _, _, caption, _, _, _, _, _, _, _ ->
                        publishedCaption = caption
                    },
                    onPublishStory = { _, _, _, _, _ -> },
                    onClearError = {},
                    onCancel = {}
                )
            }
        }

        // Advance Step 1 -> Step 2 -> Step 3
        composeTestRule.onNodeWithTag("create_picker_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("create_edit_next_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("create_caption_input").performTextInput("Evening gallery walk")
        composeTestRule.onNodeWithTag("create_hashtags_row").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("create_hashtag_input").performScrollTo().performTextInput("streetart")
        composeTestRule.onNodeWithTag("create_hashtag_add_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("hashtag_chip_streetart").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hashtag_suggestion_photography").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hashtag_chip_photography").assertIsDisplayed()

        // Remove custom tag chip and verify suggestion tag remains in caption
        composeTestRule.onNodeWithTag("hashtag_chip_streetart").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("create_share_button").performClick()
        composeTestRule.waitForIdle()

        assertTrue(publishedCaption.contains("Evening gallery walk"))
        assertTrue(publishedCaption.contains("#photography"))
        assertFalse(publishedCaption.contains("#streetart"))
    }

    @Test
    fun `create post preview dialog shows caption, location, and tags and publishes cleanly`() {
        val testUri = Uri.parse("content://media/external/images/media/88")
        var publishedCaption = ""
        var publishedLocation = ""
        var publishedFilter = PostFilter.NORMAL

        composeTestRule.setContent {
            EsosaTheme {
                InstagramCreateScreen(
                    initialFormat = CreateFormat.POST,
                    isPublishing = false,
                    uploadProgress = null,
                    actionError = null,
                    authorUsername = "esosa.creator",
                    authorDisplayName = "Esosa Creator",
                    initialSelectedUri = testUri,
                    onPublishPostOrReel = { _, _, caption, location, _, _, _, _, filter, _ ->
                        publishedCaption = caption
                        publishedLocation = location
                        publishedFilter = filter
                    },
                    onPublishStory = { _, _, _, _, _ -> },
                    onClearError = {},
                    onCancel = {}
                )
            }
        }

        // Advance to Step 2 and apply Vivid filter
        composeTestRule.onNodeWithTag("create_picker_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("create_filter_strip")
            .performScrollTo()
            .performScrollToNode(hasTestTag("create_filter_vivid"))
        composeTestRule.onNodeWithTag("create_filter_vivid").performClick()
        composeTestRule.onNodeWithTag("create_edit_next_button").performClick()
        composeTestRule.waitForIdle()

        // Fill caption + location in Step 3
        composeTestRule.onNodeWithTag("create_caption_input").performScrollTo().performTextInput("Preview test #vivid")
        composeTestRule.onNodeWithTag("create_location_row").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("location_suggestion_Tokyo").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Open Preview Post dialog and publish from dialog
        composeTestRule.onNodeWithTag("create_preview_post_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("create_post_preview_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("esosa.creator").assertIsDisplayed()
        composeTestRule.onNodeWithTag("preview_location_text").assertIsDisplayed()
        composeTestRule.onNodeWithTag("preview_dialog_publish_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals("Preview test #vivid", publishedCaption)
        assertEquals("Tokyo", publishedLocation)
        assertEquals(PostFilter.VIVID, publishedFilter)
    }

    @Test
    fun `create video post renders video preview controls and publishes with isVideo true`() {
        val videoUri = Uri.parse("content://media/external/video/media/99")
        var publishedUris = emptyList<Uri>()
        var publishedIsVideo = false
        var publishedAudio = ""
        var publishedFilter = PostFilter.NORMAL

        composeTestRule.setContent {
            EsosaTheme {
                InstagramCreateScreen(
                    initialFormat = CreateFormat.POST,
                    isPublishing = false,
                    uploadProgress = null,
                    actionError = null,
                    initialSelectedUri = videoUri,
                    initialIsVideo = true,
                    onPublishPostOrReel = { uris, _, _, _, audio, _, isVid, _, filter, _ ->
                        publishedUris = uris
                        publishedIsVideo = isVid
                        publishedAudio = audio
                        publishedFilter = filter
                    },
                    onPublishStory = { _, _, _, _, _ -> },
                    onClearError = {},
                    onCancel = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("create_video_preview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("create_picker_next_button").performClick()
        composeTestRule.waitForIdle()

        // Apply Noir cover filter on Step 2 -> Step 3
        composeTestRule.onNodeWithTag("create_filter_strip")
            .performScrollTo()
            .performScrollToNode(hasTestTag("create_filter_noir"))
        composeTestRule.onNodeWithTag("create_filter_noir").performClick()
        composeTestRule.onNodeWithTag("create_edit_next_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("create_audio_input").performScrollTo().performTextInput("Studio synth")
        composeTestRule.onNodeWithTag("create_share_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(listOf(videoUri), publishedUris)
        assertTrue(publishedIsVideo)
        assertEquals("Studio synth", publishedAudio)
        assertEquals(PostFilter.NOIR, publishedFilter)
    }
}
