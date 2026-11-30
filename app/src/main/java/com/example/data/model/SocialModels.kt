package com.example.data.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class SocialMediaType(val id: String) {
    PHOTO("photo"),
    REEL("reel");

    companion object {
        fun fromId(raw: String?): SocialMediaType = entries.firstOrNull { it.id == raw } ?: PHOTO
    }
}

enum class CreateFormat(val label: String) {
    POST("Post"),
    REEL("Reel"),
    STORY("Story")
}

data class SocialPost(
    val id: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorDisplayName: String = "",
    val authorPhotoUrl: String = "",
    val mediaType: SocialMediaType = SocialMediaType.PHOTO,
    val imageUrl: String = "",
    val imageUrls: List<String> = emptyList(),
    val videoUrl: String = "",
    val storagePath: String? = null,
    val storagePaths: List<String> = emptyList(),
    val caption: String = "",
    val location: String = "",
    val audioLabel: String = "",
    val taggedUsernames: List<String> = emptyList(),
    val aspectRatio: Float = 1f,
    val likedByUids: List<String> = emptyList(),
    val commentCount: Int = 0,
    val createdAtMillis: Long = 0L
) {
    fun isLikedBy(uid: String): Boolean = uid.isNotBlank() && likedByUids.contains(uid)

    val hasVideo: Boolean
        get() = videoUrl.isNotBlank() ||
            imageUrl.contains(".mp4", ignoreCase = true) ||
            imageUrl.contains(".mov", ignoreCase = true) ||
            imageUrl.contains(".webm", ignoreCase = true) ||
            imageUrl.contains(".m3u8", ignoreCase = true)

    val displayImageUrls: List<String>
        get() {
            val cleaned = imageUrls.filter { it.isNotBlank() }
            if (cleaned.isNotEmpty()) return cleaned
            return listOfNotNull(imageUrl.takeIf { it.isNotBlank() })
        }

    val isCarousel: Boolean
        get() = !hasVideo && displayImageUrls.size > 1
}

data class MediaCropSpec(
    val targetAspectRatio: Float = 1f,
    val scale: Float = 1f,
    val offsetXFraction: Float = 0f,
    val offsetYFraction: Float = 0f
)

enum class PostFilter(
    val id: String,
    val label: String,
    private val matrixValues: FloatArray
) {
    NORMAL(
        id = "normal",
        label = "Normal",
        matrixValues = floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    CLARENDON(
        id = "clarendon",
        label = "Clarendon",
        matrixValues = floatArrayOf(
            1.15f, -0.05f, 0.0f, 0f, 4f,
            -0.02f, 1.18f, 0.04f, 0f, 6f,
            0.0f, 0.05f, 1.24f, 0f, 10f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    JUNO(
        id = "juno",
        label = "Juno",
        matrixValues = floatArrayOf(
            1.22f, 0.06f, -0.04f, 0f, 8f,
            0.03f, 1.12f, -0.02f, 0f, 4f,
            -0.05f, 0.0f, 1.02f, 0f, -6f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    LARK(
        id = "lark",
        label = "Lark",
        matrixValues = floatArrayOf(
            1.08f, 0.02f, 0.0f, 0f, 14f,
            0.0f, 1.14f, 0.02f, 0f, 14f,
            0.0f, 0.04f, 1.18f, 0f, 18f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    GINGHAM(
        id = "gingham",
        label = "Gingham",
        matrixValues = floatArrayOf(
            0.96f, 0.08f, 0.04f, 0f, 18f,
            0.04f, 0.94f, 0.04f, 0f, 16f,
            0.02f, 0.04f, 0.88f, 0f, 14f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    MOON(
        id = "moon",
        label = "Moon",
        matrixValues = floatArrayOf(
            0.35f, 0.68f, 0.13f, 0f, -12f,
            0.35f, 0.68f, 0.13f, 0f, -12f,
            0.35f, 0.68f, 0.13f, 0f, -12f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    VINTAGE(
        id = "vintage",
        label = "Vintage",
        matrixValues = floatArrayOf(
            0.88f, 0.24f, 0.08f, 0f, 12f,
            0.14f, 0.80f, 0.08f, 0f, 6f,
            0.06f, 0.14f, 0.66f, 0f, -4f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    VIVID(
        id = "vivid",
        label = "Vivid",
        matrixValues = floatArrayOf(
            1.30f, -0.10f, -0.06f, 0f, -6f,
            -0.08f, 1.28f, -0.06f, 0f, -6f,
            -0.06f, -0.08f, 1.32f, 0f, -6f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    NOIR(
        id = "noir",
        label = "Noir",
        matrixValues = floatArrayOf(
            0.42f, 0.82f, 0.14f, 0f, -34f,
            0.42f, 0.82f, 0.14f, 0f, -34f,
            0.42f, 0.82f, 0.14f, 0f, -34f,
            0f, 0f, 0f, 1f, 0f
        )
    );

    fun colorMatrixValues(): FloatArray = matrixValues.copyOf()
}

object HashtagHelper {
    private val HASHTAG_TOKEN_REGEX = Regex("#([A-Za-z0-9_]{1,40})")

    fun sanitizeTag(raw: String): String =
        raw.trim()
            .removePrefix("#")
            .replace(Regex("[^A-Za-z0-9_]"), "")
            .take(40)

    fun extractHashtags(caption: String): List<String> {
        if (caption.isBlank()) return emptyList()
        val seenLower = hashSetOf<String>()
        return buildList {
            for (match in HASHTAG_TOKEN_REGEX.findAll(caption)) {
                val tag = match.groupValues.getOrNull(1).orEmpty()
                if (tag.isNotBlank() && seenLower.add(tag.lowercase())) {
                    add(tag)
                }
            }
        }
    }

    fun addHashtagToCaption(caption: String, rawTag: String, maxLength: Int = 2200): String {
        val clean = sanitizeTag(rawTag)
        if (clean.isBlank()) return caption
        val existing = extractHashtags(caption)
        if (existing.any { it.equals(clean, ignoreCase = true) }) {
            return caption
        }
        val token = "#$clean"
        val updated = when {
            caption.isBlank() -> token
            caption.last().isWhitespace() -> "$caption$token"
            else -> "$caption $token"
        }
        return if (updated.length <= maxLength) updated else caption
    }

    fun removeHashtagFromCaption(caption: String, rawTag: String): String {
        val clean = sanitizeTag(rawTag)
        if (clean.isBlank() || caption.isBlank()) return caption
        val pattern = Regex("(?i)(^|\\s)#${Regex.escape(clean)}(?=\\s|$)")
        return caption.replace(pattern, "$1")
            .replace(Regex("[ \\t]{2,}"), " ")
            .replace(Regex(" *\n *"), "\n")
            .trim()
    }
}

data class PostComment(
    val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorPhotoUrl: String = "",
    val text: String = "",
    val createdAtMillis: Long = 0L
)

data class SocialStory(
    val id: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorPhotoUrl: String = "",
    val imageUrl: String = "",
    val videoUrl: String = "",
    val storagePath: String? = null,
    val caption: String = "",
    val viewedByUids: List<String> = emptyList(),
    val reactions: Map<String, List<String>> = emptyMap(),
    val archived: Boolean = false,
    val createdAtMillis: Long = 0L
) {
    companion object {
        const val STORY_LIFETIME_MILLIS = 24L * 60L * 60L * 1000L
    }

    fun isViewedBy(uid: String): Boolean = uid.isNotBlank() && (authorId == uid || viewedByUids.contains(uid))

    fun hasReaction(uid: String, emoji: String): Boolean =
        uid.isNotBlank() && reactions[emoji]?.contains(uid) == true

    fun totalReactionsCount(): Int = reactions.values.sumOf { it.size }

    fun isExpired(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (createdAtMillis <= 0L) return false
        return (nowMillis - createdAtMillis) >= STORY_LIFETIME_MILLIS
    }

    fun isArchivedStory(nowMillis: Long = System.currentTimeMillis()): Boolean =
        archived || isExpired(nowMillis)

    fun isActiveStory(nowMillis: Long = System.currentTimeMillis()): Boolean =
        !isArchivedStory(nowMillis)

    val hasVideo: Boolean
        get() = videoUrl.isNotBlank() ||
            imageUrl.contains(".mp4", ignoreCase = true) ||
            imageUrl.contains(".mov", ignoreCase = true) ||
            imageUrl.contains(".webm", ignoreCase = true) ||
            imageUrl.contains(".m3u8", ignoreCase = true)
}

object StoryReactions {
    val QUICK_EMOJIS = listOf("❤️", "🔥", "😂", "😮", "😢", "👏")
    val EXTENDED_EMOJIS = listOf("🙌", "🎉", "🤩", "💯", "🥳", "🫶")
    const val MAX_TYPES_PER_STORY = 16

    fun toggle(
        existing: Map<String, List<String>>,
        uid: String,
        rawEmoji: String
    ): Map<String, List<String>> {
        val emoji = rawEmoji.trim()
        if (uid.isBlank() || emoji.isBlank()) return existing
        val next = linkedMapOf<String, List<String>>()
        existing.forEach { (key, list) ->
            val cleanList = list.filter { it.isNotBlank() }.distinct()
            if (cleanList.isNotEmpty()) {
                next[key] = cleanList
            }
        }
        val currentUsers = next[emoji].orEmpty()
        if (uid in currentUsers) {
            val remaining = currentUsers.filterNot { it == uid }
            if (remaining.isEmpty()) {
                next.remove(emoji)
            } else {
                next[emoji] = remaining
            }
        } else {
            if (!next.containsKey(emoji) && next.size >= MAX_TYPES_PER_STORY) {
                return existing
            }
            next[emoji] = (currentUsers + uid).distinct()
        }
        return next
    }
}

data class StoryReply(
    val id: String = "",
    val storyId: String = "",
    val storyAuthorId: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorPhotoUrl: String = "",
    val text: String = "",
    val createdAtMillis: Long = 0L
)

data class UserFollowEdge(
    val id: String = "",
    val followerId: String = "",
    val targetUid: String = "",
    val targetUsername: String = "",
    val createdAtMillis: Long = 0L
)

data class StoryHighlight(
    val id: String = "",
    val authorId: String = "",
    val title: String = "",
    val coverUrl: String = "",
    val storyIds: List<String> = emptyList(),
    val createdAtMillis: Long = 0L
)

enum class PostReportReason(val id: String, val label: String) {
    SPAM("spam", "Spam or misleading"),
    HARASSMENT("harassment", "Harassment or bullying"),
    HATE_OR_ABUSE("hate_or_abuse", "Hate speech or abusive content"),
    INAPPROPRIATE("inappropriate", "Nudity or inappropriate content"),
    VIOLENCE("violence", "Violence or dangerous behavior"),
    MISINFORMATION("misinformation", "False information"),
    OTHER("other", "Other")
}

data class PostReport(
    val id: String = "",
    val postId: String = "",
    val postAuthorId: String = "",
    val postAuthorUsername: String = "",
    val postMediaType: String = "photo",
    val postCaption: String = "",
    val postImageUrl: String = "",
    val reporterUid: String = "",
    val reporterUsername: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = STATUS_PENDING,
    val createdAtMillis: Long = 0L,
    val reviewedByUid: String = ""
) {
    val isPending: Boolean
        get() = status == STATUS_PENDING

    companion object {
        const val STATUS_PENDING = "pending"
        const val STATUS_REMOVED = "removed"
        const val STATUS_DISMISSED = "dismissed"
    }
}

object SocialFormatters {
    fun formatCompactCount(count: Int): String {
        val safe = count.coerceAtLeast(0)
        return when {
            safe >= 1_000_000 -> String.format("%.1fM", safe / 1_000_000f).removeSuffix(".0")
            safe >= 10_000 -> "${safe / 1_000}K"
            safe >= 1_000 -> String.format("%.1fK", safe / 1_000f).removeSuffix(".0")
            else -> safe.toString()
        }
    }

    fun formatLikesLabel(count: Int): String = when (count.coerceAtLeast(0)) {
        0 -> "Be the first to like this"
        1 -> "1 like"
        else -> "${formatCompactCount(count)} likes"
    }

    fun formatTimeAgo(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (timestampMillis <= 0L) return "Just now"
        val diff = (nowMillis - timestampMillis).coerceAtLeast(0L)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(diff)
        val hours = TimeUnit.MILLISECONDS.toHours(diff)
        val days = TimeUnit.MILLISECONDS.toDays(diff)
        return when {
            minutes < 1 -> "Just now"
            minutes < 60 -> "${minutes}m ago"
            hours < 24 -> "${hours}h ago"
            days < 7 -> "${days}d ago"
            else -> "${days / 7}w ago"
        }
    }

    fun formatShortTime(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (timestampMillis <= 0L) return "now"
        val diff = (nowMillis - timestampMillis).coerceAtLeast(0L)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(diff)
        val hours = TimeUnit.MILLISECONDS.toHours(diff)
        val days = TimeUnit.MILLISECONDS.toDays(diff)
        return when {
            minutes < 1 -> "now"
            minutes < 60 -> "${minutes}m"
            hours < 24 -> "${hours}h"
            days < 7 -> "${days}d"
            else -> "${days / 7}w"
        }
    }

    fun formatArchiveDate(timestampMillis: Long): String {
        if (timestampMillis <= 0L) return "Recent"
        return SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(timestampMillis))
    }
}
