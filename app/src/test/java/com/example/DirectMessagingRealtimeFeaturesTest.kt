package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.LocalProfilePreferences
import com.example.core.UiState
import com.example.data.local.ChatRoomEntity
import com.example.data.local.EsosaDatabase
import com.example.data.local.RoomMessageEntity
import com.example.data.local.StringListJsonCodec
import com.example.data.model.ChatKind
import com.example.data.model.ChatRoom
import com.example.data.model.PublicUserProfile
import com.example.data.model.RoomMessage
import com.example.data.repository.ChatRepository
import com.example.ui.components.NewChatDialog
import com.example.ui.components.SuggestedContact
import com.example.ui.screens.ConversationScreen
import com.example.ui.theme.EsosaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class DirectMessagingRealtimeFeaturesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: EsosaDatabase
    private lateinit var repository: ChatRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, EsosaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ChatRepository(
            appContext = context,
            dao = database.esosaDao(),
            profilePreferences = LocalProfilePreferences(context)
        )
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun `migration 4 to 5 preserves existing chat rooms and room messages without data loss`() = runBlocking {
        val dbFile = File(context.cacheDir, "migration_test_${System.nanoTime()}.db")
        dbFile.delete()
        try {
            val v4Callback = object : SupportSQLiteOpenHelper.Callback(4) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `chat_rooms` (
                            `id` TEXT NOT NULL,
                            `title` TEXT NOT NULL,
                            `topic` TEXT NOT NULL,
                            `chatKind` TEXT NOT NULL,
                            `roomCode` TEXT NOT NULL,
                            `ownerId` TEXT NOT NULL,
                            `memberUidsJson` TEXT NOT NULL,
                            `memberCount` INTEGER NOT NULL,
                            `isPinned` INTEGER NOT NULL,
                            `unreadCount` INTEGER NOT NULL,
                            `lastMessageText` TEXT NOT NULL,
                            `lastMessageSenderName` TEXT NOT NULL,
                            `lastMessageIsMine` INTEGER NOT NULL,
                            `lastMessageAtMillis` INTEGER NOT NULL,
                            `createdAtMillis` INTEGER NOT NULL,
                            `updatedAtMillis` INTEGER NOT NULL,
                            `avatarKey` TEXT NOT NULL,
                            `handle` TEXT NOT NULL,
                            `isArchived` INTEGER NOT NULL,
                            `isMuted` INTEGER NOT NULL,
                            `isOnline` INTEGER NOT NULL,
                            `onlineStatusText` TEXT NOT NULL,
                            `disappearingSeconds` INTEGER NOT NULL,
                            `pinnedMessageId` TEXT,
                            `pinnedMessageText` TEXT,
                            `memberNamesJson` TEXT NOT NULL,
                            `adminNamesJson` TEXT NOT NULL,
                            `subscriberCount` INTEGER NOT NULL,
                            `isSubscribed` INTEGER NOT NULL,
                            `isPublic` INTEGER NOT NULL,
                            `isBlocked` INTEGER NOT NULL,
                            `wallpaperId` TEXT NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `room_messages` (
                            `id` TEXT NOT NULL,
                            `roomId` TEXT NOT NULL,
                            `senderId` TEXT NOT NULL,
                            `senderName` TEXT NOT NULL,
                            `text` TEXT NOT NULL,
                            `imageUrl` TEXT,
                            `storagePath` TEXT,
                            `messageType` TEXT NOT NULL,
                            `reactionsJson` TEXT NOT NULL,
                            `isRead` INTEGER NOT NULL,
                            `createdAtMillis` INTEGER NOT NULL,
                            `replyToMessageId` TEXT,
                            `replyToSenderName` TEXT,
                            `replyToPreviewText` TEXT,
                            `forwardedFromName` TEXT,
                            `isEdited` INTEGER NOT NULL,
                            `isPinned` INTEGER NOT NULL,
                            `voiceDurationSec` INTEGER NOT NULL,
                            `attachmentName` TEXT,
                            `attachmentSizeLabel` TEXT,
                            `scheduledForMillis` INTEGER,
                            `expiresAtMillis` INTEGER,
                            `viewCount` INTEGER NOT NULL,
                            `isSynced` INTEGER NOT NULL,
                            PRIMARY KEY(`id`),
                            FOREIGN KEY(`roomId`) REFERENCES `chat_rooms`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                        """.trimIndent()
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_room_messages_roomId_createdAtMillis` ON `room_messages` (`roomId`, `createdAtMillis`)")
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `stories` (
                            `id` TEXT NOT NULL, `authorName` TEXT NOT NULL, `authorHandle` TEXT NOT NULL,
                            `avatarKey` TEXT NOT NULL, `previewText` TEXT NOT NULL, `accentSeed` TEXT NOT NULL,
                            `isViewed` INTEGER NOT NULL, `isMine` INTEGER NOT NULL, `createdAtMillis` INTEGER NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `call_logs` (
                            `id` TEXT NOT NULL, `peerRoomId` TEXT NOT NULL, `peerName` TEXT NOT NULL,
                            `avatarKey` TEXT NOT NULL, `callType` TEXT NOT NULL, `direction` TEXT NOT NULL,
                            `durationSeconds` INTEGER NOT NULL, `createdAtMillis` INTEGER NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `channel_comments` (
                            `id` TEXT NOT NULL, `postId` TEXT NOT NULL, `roomId` TEXT NOT NULL,
                            `authorName` TEXT NOT NULL, `text` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent()
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_channel_comments_postId_createdAtMillis` ON `channel_comments` (`postId`, `createdAtMillis`)")
                    db.execSQL(
                        """
                        INSERT INTO chat_rooms VALUES (
                            'dm_legacy_1', 'Maya Lin', '@maya_lin', 'direct', 'ML42', 'uid_maya', '["uid_me","uid_maya"]',
                            2, 0, 1, 'Legacy DM message', 'Maya Lin', 0, 1700000001000, 1700000000000, 1700000001000,
                            '', 'maya_lin', 0, 0, 0, '', 0, NULL, NULL, '["You","Maya Lin"]', '[]', 0, 1, 0, 0, ''
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        INSERT INTO room_messages VALUES (
                            'msg_legacy_1', 'dm_legacy_1', 'uid_maya', 'Maya Lin', 'Preserved hello!', NULL, NULL,
                            'text', '{}', 0, 1700000001000, NULL, NULL, NULL, NULL, 0, 0, 0, NULL, NULL, NULL, NULL, 0, 1
                        )
                        """.trimIndent()
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }

            val helper = FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(dbFile.absolutePath)
                    .callback(v4Callback)
                    .build()
            )
            helper.writableDatabase.close()
            helper.close()

            val migratedDb = Room.databaseBuilder(context, EsosaDatabase::class.java, dbFile.absolutePath)
                .addMigrations(EsosaDatabase.MIGRATION_4_5)
                .allowMainThreadQueries()
                .build()
            try {
                val room = migratedDb.esosaDao().getRoomById("dm_legacy_1")!!
                assertEquals("Maya Lin", room.title)
                assertEquals("", room.photoUrl)
                assertEquals(1, room.unreadCount)

                val msgs = migratedDb.esosaDao().getMessagesForRoom("dm_legacy_1")
                assertEquals(1, msgs.size)
                assertEquals("Preserved hello!", msgs[0].text)
                assertNull(msgs[0].senderPhotoUrl)
                assertEquals("", msgs[0].status)
            } finally {
                migratedDb.close()
            }
        } finally {
            dbFile.delete()
        }
    }

    @Test
    fun `markMessagesSeen updates status to seen and markRoomRead clears unreadCount`() = runBlocking {
        val now = System.currentTimeMillis()
        database.esosaDao().upsertRoom(
            ChatRoomEntity(
                id = "dm_receipt_1",
                title = "Chloe Park",
                topic = "@chloe",
                chatKind = ChatKind.DIRECT.id,
                roomCode = "CP01",
                ownerId = "uid_chloe",
                memberUidsJson = StringListJsonCodec.encode(listOf("local_me", "uid_chloe")),
                memberCount = 2,
                isPinned = false,
                unreadCount = 3,
                lastMessageText = "Hey there!",
                lastMessageSenderName = "Chloe Park",
                lastMessageIsMine = false,
                lastMessageAtMillis = now,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
        database.esosaDao().upsertRoomMessage(
            RoomMessageEntity(
                id = "msg_in_1",
                roomId = "dm_receipt_1",
                senderId = "uid_chloe",
                senderName = "Chloe Park",
                text = "Hey there!",
                imageUrl = null,
                storagePath = null,
                messageType = "text",
                status = "sent",
                reactionsJson = "{}",
                isRead = false,
                createdAtMillis = now
            )
        )

        repository.markRoomRead("dm_receipt_1")
        repository.markMessagesSeen("dm_receipt_1", listOf("msg_in_1")).getOrThrow()

        val room = repository.observeRoom("dm_receipt_1").first()!!
        val msg = repository.observeMessages("dm_receipt_1").first().first()
        assertEquals(0, room.unreadCount)
        assertEquals("seen", msg.status)
        assertTrue(msg.isRead)
    }

    @Test
    fun `conversation screen displays Seen for seen status and Sent for unsent or sent status`() {
        val now = System.currentTimeMillis()
        val room = ChatRoom(
            id = "dm_status_ui",
            title = "Maya Lin",
            handle = "maya_lin",
            chatKind = ChatKind.DIRECT,
            roomCode = "ML02",
            memberCount = 2,
            isOnline = true,
            onlineStatusText = "Active now"
        )
        val messages = listOf(
            RoomMessage(
                id = "m_sent",
                roomId = room.id,
                senderId = "local_me",
                senderName = "You",
                text = "First outgoing text",
                status = "sent",
                createdAtMillis = now - 60_000L
            ),
            RoomMessage(
                id = "m_seen",
                roomId = room.id,
                senderId = "local_me",
                senderName = "You",
                text = "Latest seen text",
                status = "seen",
                createdAtMillis = now
            )
        )

        composeTestRule.setContent {
            EsosaTheme {
                ConversationScreen(
                    currentUserId = "local_me",
                    room = room,
                    messagesState = UiState.Success(messages),
                    typingUsers = emptyList(),
                    highlightedMessageId = null,
                    actionError = null,
                    isSendingMessage = false,
                    photoUploadProgress = null,
                    photoUploadPreviewUri = null,
                    onBack = {},
                    onClearHighlight = {},
                    onDraftChanged = { _, _ -> },
                    onSendMessage = {},
                    onSendCapturedPhoto = { _, _, cleanup -> cleanup() },
                    onReportError = {},
                    onToggleReaction = { _, _ -> },
                    onDeleteMessage = {},
                    onTogglePin = {},
                    onDeleteRoom = {},
                    onClearError = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("room_message_status_m_seen").assertIsDisplayed()
        composeTestRule.onNodeWithText("Seen").assertIsDisplayed()
        composeTestRule.onNodeWithText("Active now").assertIsDisplayed()
    }

    @Test
    fun `new chat dialog lists live publicProfiles excluding self and passes uid on select`() {
        val now = System.currentTimeMillis()
        var selectedContact: SuggestedContact? = null
        val profiles = listOf(
            PublicUserProfile(
                userId = "uid_me",
                displayName = "Current User",
                username = "current_user",
                isOnline = true,
                lastActiveAtMillis = now
            ),
            PublicUserProfile(
                userId = "uid_nina",
                displayName = "Nina Patel",
                username = "nina_p",
                bio = "Product designer",
                photoUrl = "https://example.com/nina.jpg",
                isOnline = true,
                lastActiveAtMillis = now - 10_000L
            )
        )

        composeTestRule.setContent {
            EsosaTheme {
                NewChatDialog(
                    isBusy = false,
                    onDismiss = {},
                    onConfirm = { _, _, _ -> },
                    onJoinByCode = {},
                    publicProfiles = profiles,
                    currentUserId = "uid_me",
                    onSelectDirectProfile = { selectedContact = it }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("new_message_user_item_current_user").assertDoesNotExist()
        composeTestRule.onNodeWithTag("new_message_user_item_nina_p").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("confirm_create_room_button").performClick()

        assertEquals("uid_nina", selectedContact?.uid)
        assertEquals("nina_p", selectedContact?.username)
        assertEquals("https://example.com/nina.jpg", selectedContact?.photoUrl)
        assertTrue(selectedContact?.isOnline == true)
    }
}
