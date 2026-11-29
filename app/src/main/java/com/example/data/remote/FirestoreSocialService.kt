package com.example.data.remote

import com.example.data.model.PostComment
import com.example.data.model.PostReport
import com.example.data.model.PublicUserProfile
import com.example.data.model.SocialMediaType
import com.example.data.model.SocialPost
import com.example.data.model.SocialStory
import com.example.data.model.StoryHighlight
import com.example.data.model.StoryReactions
import com.example.data.model.StoryReply
import com.example.data.model.UserFollowEdge
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirestoreSocialService(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    fun observePosts(limitCount: Long = DEFAULT_POSTS_PAGE_SIZE): Flow<List<SocialPost>> = callbackFlow {
        val reg = db.collection(POSTS_COLLECTION)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limitCount)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    FirestoreErrorHandler.handleFirestoreError(err, OperationType.LIST, POSTS_COLLECTION, auth)
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull(::parsePost)
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeStories(limitCount: Long = 50L): Flow<List<SocialStory>> = callbackFlow {
        val reg = db.collection(STORIES_COLLECTION)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limitCount)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    FirestoreErrorHandler.handleFirestoreError(err, OperationType.LIST, STORIES_COLLECTION, auth)
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull(::parseStory)
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeUserStories(uid: String, limitCount: Long = 100L): Flow<List<SocialStory>> = callbackFlow {
        if (uid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = db.collection(STORIES_COLLECTION)
            .whereEqualTo("authorId", uid)
            .limit(limitCount)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    FirestoreErrorHandler.handleFirestoreError(err, OperationType.LIST, STORIES_COLLECTION, auth)
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty()
                    .mapNotNull(::parseStory)
                    .sortedByDescending { it.createdAtMillis }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeUserHighlights(uid: String, limitCount: Long = 100L): Flow<List<StoryHighlight>> = callbackFlow {
        if (uid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = db.collection(HIGHLIGHTS_COLLECTION)
            .whereEqualTo("authorId", uid)
            .limit(limitCount)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    FirestoreErrorHandler.handleFirestoreError(err, OperationType.LIST, HIGHLIGHTS_COLLECTION, auth)
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty()
                    .mapNotNull(::parseHighlight)
                    .sortedByDescending { it.createdAtMillis }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun createHighlight(highlight: StoryHighlight) {
        val payload = hashMapOf<String, Any>(
            "authorId" to highlight.authorId,
            "title" to highlight.title.take(60).ifBlank { "Highlight" },
            "storyIds" to highlight.storyIds.take(100),
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (highlight.coverUrl.isNotBlank()) {
            payload["coverUrl"] = highlight.coverUrl.take(2000)
        }
        val path = "$HIGHLIGHTS_COLLECTION/${highlight.id}"
        try {
            db.collection(HIGHLIGHTS_COLLECTION).document(highlight.id).set(payload).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path, auth)
            throw e
        }
    }

    suspend fun deleteHighlight(highlightId: String) {
        val path = "$HIGHLIGHTS_COLLECTION/$highlightId"
        try {
            db.collection(HIGHLIGHTS_COLLECTION).document(highlightId).delete().await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path, auth)
            throw e
        }
    }

    suspend fun fetchLatestPosts(limitCount: Long = DEFAULT_POSTS_PAGE_SIZE): List<SocialPost> {
        return try {
            val snap = db.collection(POSTS_COLLECTION)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limitCount)
                .get(Source.SERVER)
                .await()
            snap.documents.mapNotNull(::parsePost)
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, POSTS_COLLECTION, auth)
            throw e
        }
    }

    suspend fun fetchPostsAfter(
        beforeCreatedAtMillis: Long,
        limitCount: Long = DEFAULT_POSTS_PAGE_SIZE
    ): List<SocialPost> {
        if (beforeCreatedAtMillis <= 0L) return emptyList()
        return try {
            val safeSeconds = beforeCreatedAtMillis / 1000L
            val safeNanos = ((beforeCreatedAtMillis % 1000L).toInt().coerceAtLeast(0)) * 1_000_000
            val cursorTimestamp = Timestamp(safeSeconds, safeNanos)
            val snap = db.collection(POSTS_COLLECTION)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .startAfter(cursorTimestamp)
                .limit(limitCount)
                .get()
                .await()
            snap.documents.mapNotNull(::parsePost)
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, POSTS_COLLECTION, auth)
            throw e
        }
    }

    suspend fun fetchLatestStories(limitCount: Long = 50L): List<SocialStory> {
        return try {
            val snap = db.collection(STORIES_COLLECTION)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limitCount)
                .get(Source.SERVER)
                .await()
            snap.documents.mapNotNull(::parseStory)
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, STORIES_COLLECTION, auth)
            throw e
        }
    }

    fun observeComments(postId: String): Flow<List<PostComment>> = callbackFlow {
        val path = "$POSTS_COLLECTION/$postId/$COMMENTS_SUBCOLLECTION"
        val reg = db.collection(POSTS_COLLECTION)
            .document(postId)
            .collection(COMMENTS_SUBCOLLECTION)
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limit(100L)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    FirestoreErrorHandler.handleFirestoreError(err, OperationType.LIST, path, auth)
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull(::parseComment)
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeSavedPostIds(uid: String): Flow<Set<String>> = callbackFlow {
        if (uid.isBlank()) {
            trySend(emptySet())
            close()
            return@callbackFlow
        }
        val path = "$USERS_COLLECTION/$uid/$SAVED_POSTS_SUBCOLLECTION"
        val reg = db.collection(USERS_COLLECTION)
            .document(uid)
            .collection(SAVED_POSTS_SUBCOLLECTION)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    FirestoreErrorHandler.handleFirestoreError(err, OperationType.LIST, path, auth)
                    close(err)
                    return@addSnapshotListener
                }
                val ids = snap?.documents.orEmpty().mapNotNull { it.getString("postId") ?: it.id }.toSet()
                trySend(ids)
            }
        awaitClose { reg.remove() }
    }

    fun observeFollows(): Flow<List<UserFollowEdge>> = callbackFlow {
        val reg = db.collection(FOLLOWS_COLLECTION)
            .limit(500L)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    FirestoreErrorHandler.handleFirestoreError(err, OperationType.LIST, FOLLOWS_COLLECTION, auth)
                    close(err)
                    return@addSnapshotListener
                }
                val edges = snap?.documents.orEmpty().mapNotNull(::parseFollowEdge)
                trySend(edges)
            }
        awaitClose { reg.remove() }
    }

    fun observePublicUserProfile(
        handleOrName: String,
        knownUid: String? = null
    ): Flow<PublicUserProfile?> = callbackFlow {
        val cleanInput = handleOrName.trim().removePrefix("@")
        val normalizedHandle = cleanInput.replace(" ", "_").lowercase()
        val validKnownUid = knownUid?.trim()?.takeIf {
            it.isNotBlank() && it != "local_me" && !it.startsWith("user_")
        }

        var registration: ListenerRegistration? = null
        try {
            var resolvedUid = validKnownUid
            var claimFallback: PublicUserProfile? = null

            if (normalizedHandle.isNotBlank() && USERNAME_KEY_REGEX.matches(normalizedHandle)) {
                val claimSnap = runCatching {
                    db.collection(USERNAMES_COLLECTION).document(normalizedHandle).get().await()
                }.getOrNull()
                if (claimSnap != null && claimSnap.exists()) {
                    val claimUid = claimSnap.getString("uid").orEmpty()
                    if (claimUid.isNotBlank()) {
                        if (resolvedUid.isNullOrBlank()) resolvedUid = claimUid
                        claimFallback = PublicUserProfile(
                            userId = claimUid,
                            displayName = claimSnap.getString("displayName").orEmpty(),
                            username = claimSnap.getString("username").orEmpty(),
                            bio = claimSnap.getString("bio").orEmpty(),
                            photoUrl = claimSnap.getString("photoUrl").orEmpty()
                        )
                    }
                }
            }

            if (resolvedUid.isNullOrBlank() && normalizedHandle.isNotBlank()) {
                val byLower = runCatching {
                    db.collection(PUBLIC_PROFILES_COLLECTION)
                        .whereEqualTo("usernameLower", normalizedHandle)
                        .limit(1)
                        .get()
                        .await()
                }.getOrNull()
                resolvedUid = byLower?.documents?.firstOrNull()?.let { doc ->
                    doc.getString("userId")?.takeIf { it.isNotBlank() } ?: doc.id
                }
            }

            if (resolvedUid.isNullOrBlank() && cleanInput.isNotBlank()) {
                val byDisplayName = runCatching {
                    db.collection(PUBLIC_PROFILES_COLLECTION)
                        .whereEqualTo("displayName", cleanInput)
                        .limit(1)
                        .get()
                        .await()
                }.getOrNull()
                resolvedUid = byDisplayName?.documents?.firstOrNull()?.let { doc ->
                    doc.getString("userId")?.takeIf { it.isNotBlank() } ?: doc.id
                }
            }

            if (!resolvedUid.isNullOrBlank()) {
                val targetUid = resolvedUid
                registration = db.collection(PUBLIC_PROFILES_COLLECTION)
                    .document(targetUid)
                    .addSnapshotListener { snap, err ->
                        if (err != null) {
                            FirestoreErrorHandler.handleFirestoreError(
                                err,
                                OperationType.GET,
                                "$PUBLIC_PROFILES_COLLECTION/$targetUid",
                                auth
                            )
                            return@addSnapshotListener
                        }
                        val parsed = snap?.let(FirestoreSnapshotMappers::parsePublicProfile)
                        trySend(parsed ?: claimFallback)
                    }
            } else {
                trySend(claimFallback)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            trySend(null)
        }

        awaitClose { registration?.remove() }
    }

    suspend fun createPost(
        postId: String,
        authorId: String,
        authorUsername: String,
        authorDisplayName: String,
        authorPhotoUrl: String,
        mediaType: SocialMediaType,
        imageUrl: String,
        imageUrls: List<String> = emptyList(),
        videoUrl: String = "",
        storagePath: String?,
        storagePaths: List<String> = emptyList(),
        caption: String,
        location: String,
        audioLabel: String,
        taggedUsernames: List<String> = emptyList(),
        aspectRatio: Float
    ) {
        val cleanImageUrls = imageUrls
            .map { it.trim().take(2000) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(10)
        val cleanStoragePaths = storagePaths
            .map { it.trim().take(500) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(10)
        val primaryImageUrl = imageUrl.ifBlank { cleanImageUrls.firstOrNull().orEmpty() }
        val payload = hashMapOf<String, Any>(
            "authorId" to authorId,
            "authorUsername" to authorUsername.take(40).ifBlank { "esosa_user" },
            "authorDisplayName" to authorDisplayName.take(80).ifBlank { "Esosa Creator" },
            "mediaType" to mediaType.id,
            "imageUrl" to primaryImageUrl,
            "caption" to caption.take(2200),
            "aspectRatio" to aspectRatio.coerceIn(0.5f, 2.0f),
            "likedByUids" to emptyList<String>(),
            "commentCount" to 0,
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (cleanImageUrls.isNotEmpty()) {
            payload["imageUrls"] = cleanImageUrls
        }
        if (videoUrl.isNotBlank()) {
            payload["videoUrl"] = videoUrl.take(2000)
        }
        if (authorPhotoUrl.isNotBlank()) {
            payload["authorPhotoUrl"] = authorPhotoUrl.take(2000)
        }
        val primaryStoragePath = storagePath?.takeIf { it.isNotBlank() } ?: cleanStoragePaths.firstOrNull()
        if (!primaryStoragePath.isNullOrBlank()) {
            payload["storagePath"] = primaryStoragePath.take(500)
        }
        if (cleanStoragePaths.isNotEmpty()) {
            payload["storagePaths"] = cleanStoragePaths
        }
        if (location.isNotBlank()) {
            payload["location"] = location.trim().take(120)
        }
        if (audioLabel.isNotBlank()) {
            payload["audioLabel"] = audioLabel.trim().take(120)
        }
        val cleanTags = taggedUsernames
            .map { it.trim().removePrefix("@").take(32) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(20)
        if (cleanTags.isNotEmpty()) {
            payload["taggedUsernames"] = cleanTags
        }
        val path = "$POSTS_COLLECTION/$postId"
        try {
            db.collection(POSTS_COLLECTION).document(postId).set(payload).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path, auth)
            throw e
        }
    }

    suspend fun createStory(
        storyId: String,
        authorId: String,
        authorUsername: String,
        authorPhotoUrl: String,
        imageUrl: String?,
        videoUrl: String? = null,
        storagePath: String?,
        caption: String
    ) {
        val payload = hashMapOf<String, Any>(
            "authorId" to authorId,
            "authorUsername" to authorUsername.take(40).ifBlank { "esosa_user" },
            "caption" to caption.take(300),
            "viewedByUids" to emptyList<String>(),
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (authorPhotoUrl.isNotBlank()) {
            payload["authorPhotoUrl"] = authorPhotoUrl.take(2000)
        }
        if (!imageUrl.isNullOrBlank()) {
            payload["imageUrl"] = imageUrl.take(2000)
        }
        if (!videoUrl.isNullOrBlank()) {
            payload["videoUrl"] = videoUrl.take(2000)
        }
        if (!storagePath.isNullOrBlank()) {
            payload["storagePath"] = storagePath.take(500)
        }
        val path = "$STORIES_COLLECTION/$storyId"
        try {
            db.collection(STORIES_COLLECTION).document(storyId).set(payload).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path, auth)
            throw e
        }
    }

    fun observeStoryReplies(story: SocialStory, currentUid: String): Flow<List<StoryReply>> = callbackFlow {
        if (story.id.isBlank() || currentUid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val path = "$STORIES_COLLECTION/${story.id}/$REPLIES_SUBCOLLECTION"
        val filterField = if (story.authorId == currentUid) "storyAuthorId" else "authorId"
        val reg = db.collection(STORIES_COLLECTION)
            .document(story.id)
            .collection(REPLIES_SUBCOLLECTION)
            .whereEqualTo(filterField, currentUid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    FirestoreErrorHandler.handleFirestoreError(err, OperationType.LIST, path, auth)
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty()
                    .mapNotNull(::parseStoryReply)
                    .sortedBy { it.createdAtMillis }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun addStoryReply(
        story: SocialStory,
        replyId: String,
        authorId: String,
        authorUsername: String,
        authorPhotoUrl: String,
        text: String
    ) {
        val cleanText = text.trim().take(500)
        if (cleanText.isBlank() || story.id.isBlank() || story.authorId.isBlank()) return
        val path = "$STORIES_COLLECTION/${story.id}/$REPLIES_SUBCOLLECTION/$replyId"
        val payload = hashMapOf<String, Any>(
            "storyId" to story.id,
            "storyAuthorId" to story.authorId,
            "authorId" to authorId,
            "authorUsername" to authorUsername.take(40).ifBlank { "esosa_user" },
            "text" to cleanText,
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (authorPhotoUrl.isNotBlank()) {
            payload["authorPhotoUrl"] = authorPhotoUrl.take(2000)
        }
        try {
            db.collection(STORIES_COLLECTION).document(story.id)
                .collection(REPLIES_SUBCOLLECTION).document(replyId)
                .set(payload)
                .await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path, auth)
            throw e
        }
    }

    suspend fun toggleLike(post: SocialPost, currentUid: String) {
        val currentLikes = post.likedByUids
        val updatedLikes = if (currentLikes.contains(currentUid)) {
            currentLikes.filterNot { it == currentUid }
        } else {
            (currentLikes + currentUid).distinct()
        }
        val path = "$POSTS_COLLECTION/${post.id}"
        try {
            db.collection(POSTS_COLLECTION).document(post.id)
                .update("likedByUids", updatedLikes)
                .await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path, auth)
            throw e
        }
    }

    suspend fun addComment(
        post: SocialPost,
        commentId: String,
        authorId: String,
        authorUsername: String,
        authorPhotoUrl: String,
        text: String
    ) {
        val cleanText = text.trim().take(1000)
        if (cleanText.isBlank()) return
        val commentPath = "$POSTS_COLLECTION/${post.id}/$COMMENTS_SUBCOLLECTION/$commentId"
        val postPath = "$POSTS_COLLECTION/${post.id}"
        val payload = hashMapOf<String, Any>(
            "postId" to post.id,
            "authorId" to authorId,
            "authorUsername" to authorUsername.take(40).ifBlank { "esosa_user" },
            "text" to cleanText,
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (authorPhotoUrl.isNotBlank()) {
            payload["authorPhotoUrl"] = authorPhotoUrl.take(2000)
        }
        try {
            db.collection(POSTS_COLLECTION).document(post.id)
                .collection(COMMENTS_SUBCOLLECTION).document(commentId)
                .set(payload)
                .await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, commentPath, auth)
            throw e
        }
        try {
            db.collection(POSTS_COLLECTION).document(post.id)
                .update("commentCount", post.commentCount + 1)
                .await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, postPath, auth)
            throw e
        }
    }

    suspend fun deleteComment(postId: String, commentId: String) {
        val path = "$POSTS_COLLECTION/$postId/$COMMENTS_SUBCOLLECTION/$commentId"
        try {
            db.collection(POSTS_COLLECTION).document(postId)
                .collection(COMMENTS_SUBCOLLECTION).document(commentId)
                .delete()
                .await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path, auth)
            throw e
        }
    }

    suspend fun setSavedPost(uid: String, postId: String, save: Boolean) {
        val ref = db.collection(USERS_COLLECTION).document(uid)
            .collection(SAVED_POSTS_SUBCOLLECTION).document(postId)
        val path = "$USERS_COLLECTION/$uid/$SAVED_POSTS_SUBCOLLECTION/$postId"
        try {
            if (save) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "postId" to postId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.delete().await()
            }
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(
                e,
                if (save) OperationType.CREATE else OperationType.DELETE,
                path,
                auth
            )
            throw e
        }
    }

    suspend fun setFollow(
        followerId: String,
        targetUid: String,
        targetUsername: String,
        follow: Boolean
    ) {
        if (followerId.isBlank() || targetUid.isBlank() || followerId == targetUid) return
        val followId = "${followerId}_$targetUid"
        val ref = db.collection(FOLLOWS_COLLECTION).document(followId)
        val path = "$FOLLOWS_COLLECTION/$followId"
        try {
            if (follow) {
                ref.set(
                    mapOf(
                        "followerId" to followerId,
                        "targetUid" to targetUid,
                        "targetUsername" to targetUsername.take(40).ifBlank { "esosa_creator" },
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.delete().await()
            }
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(
                e,
                if (follow) OperationType.CREATE else OperationType.DELETE,
                path,
                auth
            )
            throw e
        }
    }

    suspend fun markStoryViewed(story: SocialStory, currentUid: String) {
        if (currentUid.isBlank() || story.authorId == currentUid || story.viewedByUids.contains(currentUid)) {
            return
        }
        val updated = (story.viewedByUids + currentUid).distinct()
        val path = "$STORIES_COLLECTION/${story.id}"
        try {
            db.collection(STORIES_COLLECTION).document(story.id)
                .update("viewedByUids", updated)
                .await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path, auth)
        }
    }

    suspend fun toggleStoryReaction(
        story: SocialStory,
        currentUid: String,
        emoji: String
    ): Map<String, List<String>> {
        if (story.id.isBlank() || currentUid.isBlank()) return story.reactions
        val updated = StoryReactions.toggle(story.reactions, currentUid, emoji)
        val path = "$STORIES_COLLECTION/${story.id}"
        try {
            db.collection(STORIES_COLLECTION).document(story.id)
                .update("reactions", updated)
                .await()
            return updated
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path, auth)
            throw e
        }
    }

    suspend fun setStoryArchived(storyId: String, archived: Boolean) {
        if (storyId.isBlank()) return
        val path = "$STORIES_COLLECTION/$storyId"
        try {
            db.collection(STORIES_COLLECTION).document(storyId)
                .update("archived", archived)
                .await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path, auth)
            throw e
        }
    }

    suspend fun deletePost(postId: String) {
        val path = "$POSTS_COLLECTION/$postId"
        try {
            db.collection(POSTS_COLLECTION).document(postId).delete().await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path, auth)
            throw e
        }
    }

    suspend fun deleteStory(storyId: String) {
        val path = "$STORIES_COLLECTION/$storyId"
        try {
            db.collection(STORIES_COLLECTION).document(storyId).delete().await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path, auth)
            throw e
        }
    }

    suspend fun updateAuthorMetadataAcrossPostsAndStories(
        uid: String,
        authorUsername: String,
        authorDisplayName: String,
        authorPhotoUrl: String
    ) {
        if (uid.isBlank()) return
        val safeUsername = authorUsername.trim().removePrefix("@").take(40).ifBlank { "esosa_user" }
        val safeDisplayName = authorDisplayName.trim().take(80).ifBlank { safeUsername }
        val safePhotoUrl = authorPhotoUrl.trim().take(2000)

        val postsSnap = try {
            db.collection(POSTS_COLLECTION)
                .whereEqualTo("authorId", uid)
                .get()
                .await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, POSTS_COLLECTION, auth)
            throw e
        }

        val storiesSnap = try {
            db.collection(STORIES_COLLECTION)
                .whereEqualTo("authorId", uid)
                .get()
                .await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, STORIES_COLLECTION, auth)
            throw e
        }

        val pendingUpdates = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>()

        postsSnap.documents.forEach { doc ->
            val currentUsername = doc.getString("authorUsername").orEmpty()
            val currentDisplayName = doc.getString("authorDisplayName").orEmpty()
            val currentPhoto = doc.getString("authorPhotoUrl").orEmpty()
            val updates = linkedMapOf<String, Any>()
            if (currentUsername != safeUsername) {
                updates["authorUsername"] = safeUsername
            }
            if (currentDisplayName != safeDisplayName) {
                updates["authorDisplayName"] = safeDisplayName
            }
            if (safePhotoUrl.isNotBlank() && currentPhoto != safePhotoUrl) {
                updates["authorPhotoUrl"] = safePhotoUrl
            }
            if (updates.isNotEmpty()) {
                pendingUpdates += doc.reference to updates
            }
        }

        storiesSnap.documents.forEach { doc ->
            val currentUsername = doc.getString("authorUsername").orEmpty()
            val currentPhoto = doc.getString("authorPhotoUrl").orEmpty()
            val updates = linkedMapOf<String, Any>()
            if (currentUsername != safeUsername) {
                updates["authorUsername"] = safeUsername
            }
            if (safePhotoUrl.isNotBlank() && currentPhoto != safePhotoUrl) {
                updates["authorPhotoUrl"] = safePhotoUrl
            }
            if (updates.isNotEmpty()) {
                pendingUpdates += doc.reference to updates
            }
        }

        if (pendingUpdates.isEmpty()) return

        pendingUpdates.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { (ref, fields) ->
                batch.update(ref, fields)
            }
            try {
                batch.commit().await()
            } catch (e: Exception) {
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, POSTS_COLLECTION, auth)
                throw e
            }
        }
    }

    suspend fun submitPostReport(report: PostReport) {
        val path = "$POST_REPORTS_COLLECTION/${report.id}"
        val payload = hashMapOf<String, Any>(
            "postId" to report.postId,
            "postAuthorId" to report.postAuthorId.take(128).ifBlank { "unknown" },
            "postAuthorUsername" to report.postAuthorUsername.take(40).ifBlank { "esosa_user" },
            "postMediaType" to if (report.postMediaType == "reel") "reel" else "photo",
            "postCaption" to report.postCaption.take(2200),
            "reporterUid" to report.reporterUid.take(128),
            "reporterUsername" to report.reporterUsername.take(40).ifBlank { "esosa_user" },
            "reason" to report.reason.trim().take(80).ifBlank { "Other" },
            "status" to PostReport.STATUS_PENDING,
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (report.postImageUrl.isNotBlank()) {
            payload["postImageUrl"] = report.postImageUrl.take(2000)
        }
        val cleanDetails = report.details.trim().take(500)
        if (cleanDetails.isNotBlank()) {
            payload["details"] = cleanDetails
        }
        try {
            db.collection(POST_REPORTS_COLLECTION).document(report.id).set(payload).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path, auth)
            throw e
        }
    }

    fun observePostReports(limitCount: Long = 100L): Flow<List<PostReport>> = callbackFlow {
        val reg = db.collection(POST_REPORTS_COLLECTION)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limitCount)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    FirestoreErrorHandler.handleFirestoreError(err, OperationType.LIST, POST_REPORTS_COLLECTION, auth)
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull(::parsePostReport)
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun updatePostReportStatus(
        reportId: String,
        status: String,
        reviewedByUid: String
    ) {
        if (reportId.isBlank()) return
        val path = "$POST_REPORTS_COLLECTION/$reportId"
        val updates = hashMapOf<String, Any>(
            "status" to status,
            "reviewedByUid" to reviewedByUid.take(128)
        )
        try {
            db.collection(POST_REPORTS_COLLECTION).document(reportId).update(updates).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path, auth)
            throw e
        }
    }

    private fun parsePost(doc: DocumentSnapshot): SocialPost? {
        if (!doc.exists()) return null
        val authorId = doc.getString("authorId") ?: return null
        val videoUrl = doc.getString("videoUrl").orEmpty()
        val parsedImageUrls = parseStringList(doc.get("imageUrls"))
        val parsedStoragePaths = parseStringList(doc.get("storagePaths"))
        val imageUrl = doc.getString("imageUrl").orEmpty().ifBlank { parsedImageUrls.firstOrNull().orEmpty() }
        if (imageUrl.isBlank() && videoUrl.isBlank()) return null
        return SocialPost(
            id = doc.id,
            authorId = authorId,
            authorUsername = doc.getString("authorUsername").orEmpty().ifBlank { "esosa_user" },
            authorDisplayName = doc.getString("authorDisplayName").orEmpty().ifBlank { "Esosa Creator" },
            authorPhotoUrl = doc.getString("authorPhotoUrl").orEmpty(),
            mediaType = SocialMediaType.fromId(doc.getString("mediaType")),
            imageUrl = imageUrl.ifBlank { videoUrl },
            imageUrls = parsedImageUrls,
            videoUrl = videoUrl,
            storagePath = doc.getString("storagePath"),
            storagePaths = parsedStoragePaths,
            caption = doc.getString("caption").orEmpty(),
            location = doc.getString("location").orEmpty(),
            audioLabel = doc.getString("audioLabel").orEmpty(),
            taggedUsernames = parseStringList(doc.get("taggedUsernames")),
            aspectRatio = (doc.get("aspectRatio") as? Number)?.toFloat()?.coerceIn(0.5f, 2.0f) ?: 1f,
            likedByUids = parseStringList(doc.get("likedByUids")),
            commentCount = (doc.get("commentCount") as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
            createdAtMillis = FirestoreSnapshotMappers.timestampToMillis(doc.getTimestamp("createdAt", estimate))
        )
    }

    private fun parseComment(doc: DocumentSnapshot): PostComment? {
        if (!doc.exists()) return null
        val postId = doc.getString("postId") ?: return null
        val authorId = doc.getString("authorId") ?: return null
        val text = doc.getString("text") ?: return null
        return PostComment(
            id = doc.id,
            postId = postId,
            authorId = authorId,
            authorUsername = doc.getString("authorUsername").orEmpty().ifBlank { "esosa_user" },
            authorPhotoUrl = doc.getString("authorPhotoUrl").orEmpty(),
            text = text,
            createdAtMillis = FirestoreSnapshotMappers.timestampToMillis(doc.getTimestamp("createdAt", estimate))
        )
    }

    private fun parseStory(doc: DocumentSnapshot): SocialStory? {
        if (!doc.exists()) return null
        val authorId = doc.getString("authorId") ?: return null
        val videoUrl = doc.getString("videoUrl").orEmpty()
        val imageUrl = doc.getString("imageUrl").orEmpty().ifBlank { videoUrl }
        return SocialStory(
            id = doc.id,
            authorId = authorId,
            authorUsername = doc.getString("authorUsername").orEmpty().ifBlank { "esosa_user" },
            authorPhotoUrl = doc.getString("authorPhotoUrl").orEmpty(),
            imageUrl = imageUrl,
            videoUrl = videoUrl,
            storagePath = doc.getString("storagePath"),
            caption = doc.getString("caption").orEmpty(),
            viewedByUids = parseStringList(doc.get("viewedByUids")),
            reactions = parseReactionsMap(doc.get("reactions")),
            archived = doc.getBoolean("archived") ?: false,
            createdAtMillis = FirestoreSnapshotMappers.timestampToMillis(doc.getTimestamp("createdAt", estimate))
        )
    }

    private fun parseStoryReply(doc: DocumentSnapshot): StoryReply? {
        if (!doc.exists()) return null
        val storyId = doc.getString("storyId") ?: return null
        val storyAuthorId = doc.getString("storyAuthorId") ?: return null
        val authorId = doc.getString("authorId") ?: return null
        val text = doc.getString("text") ?: return null
        return StoryReply(
            id = doc.id,
            storyId = storyId,
            storyAuthorId = storyAuthorId,
            authorId = authorId,
            authorUsername = doc.getString("authorUsername").orEmpty().ifBlank { "esosa_user" },
            authorPhotoUrl = doc.getString("authorPhotoUrl").orEmpty(),
            text = text,
            createdAtMillis = FirestoreSnapshotMappers.timestampToMillis(doc.getTimestamp("createdAt", estimate))
        )
    }

    private fun parseFollowEdge(doc: DocumentSnapshot): UserFollowEdge? {
        if (!doc.exists()) return null
        val followerId = doc.getString("followerId") ?: return null
        val targetUid = doc.getString("targetUid") ?: return null
        return UserFollowEdge(
            id = doc.id,
            followerId = followerId,
            targetUid = targetUid,
            targetUsername = doc.getString("targetUsername").orEmpty(),
            createdAtMillis = FirestoreSnapshotMappers.timestampToMillis(doc.getTimestamp("createdAt", estimate))
        )
    }

    private fun parseStringList(raw: Any?): List<String> {
        val list = raw as? List<*> ?: return emptyList()
        return list.mapNotNull { (it as? String)?.takeIf { s -> s.isNotBlank() } }
    }

    private fun parseReactionsMap(raw: Any?): Map<String, List<String>> {
        val map = raw as? Map<*, *> ?: return emptyMap()
        val result = linkedMapOf<String, List<String>>()
        map.forEach { (key, value) ->
            val emoji = (key as? String)?.takeIf { it.isNotBlank() } ?: return@forEach
            val uids = parseStringList(value).distinct()
            if (uids.isNotEmpty()) {
                result[emoji] = uids
            }
        }
        return result
    }

    private fun parseHighlight(doc: DocumentSnapshot): StoryHighlight? {
        if (!doc.exists()) return null
        val authorId = doc.getString("authorId") ?: return null
        val title = doc.getString("title").orEmpty().ifBlank { "Highlight" }
        val coverUrl = doc.getString("coverUrl").orEmpty()
        val storyIds = parseStringList(doc.get("storyIds"))
        return StoryHighlight(
            id = doc.id,
            authorId = authorId,
            title = title,
            coverUrl = coverUrl,
            storyIds = storyIds,
            createdAtMillis = FirestoreSnapshotMappers.timestampToMillis(doc.getTimestamp("createdAt", estimate))
        )
    }

    private fun parsePostReport(doc: DocumentSnapshot): PostReport? {
        if (!doc.exists()) return null
        val postId = doc.getString("postId") ?: return null
        val reporterUid = doc.getString("reporterUid") ?: return null
        val reason = doc.getString("reason") ?: return null
        return PostReport(
            id = doc.id,
            postId = postId,
            postAuthorId = doc.getString("postAuthorId").orEmpty(),
            postAuthorUsername = doc.getString("postAuthorUsername").orEmpty().ifBlank { "esosa_user" },
            postMediaType = doc.getString("postMediaType").orEmpty().ifBlank { "photo" },
            postCaption = doc.getString("postCaption").orEmpty(),
            postImageUrl = doc.getString("postImageUrl").orEmpty(),
            reporterUid = reporterUid,
            reporterUsername = doc.getString("reporterUsername").orEmpty().ifBlank { "esosa_user" },
            reason = reason,
            details = doc.getString("details").orEmpty(),
            status = doc.getString("status").orEmpty().ifBlank { PostReport.STATUS_PENDING },
            createdAtMillis = FirestoreSnapshotMappers.timestampToMillis(doc.getTimestamp("createdAt", estimate)),
            reviewedByUid = doc.getString("reviewedByUid").orEmpty()
        )
    }

    companion object {
        const val DEFAULT_POSTS_PAGE_SIZE = 15L
        private const val POSTS_COLLECTION = "posts"
        private const val COMMENTS_SUBCOLLECTION = "comments"
        private const val STORIES_COLLECTION = "stories"
        private const val REPLIES_SUBCOLLECTION = "replies"
        private const val USERS_COLLECTION = "users"
        private const val SAVED_POSTS_SUBCOLLECTION = "saved_posts"
        private const val FOLLOWS_COLLECTION = "follows"
        private const val HIGHLIGHTS_COLLECTION = "highlights"
        private const val POST_REPORTS_COLLECTION = "post_reports"
        private const val PUBLIC_PROFILES_COLLECTION = "public_profiles"
        private const val USERNAMES_COLLECTION = "usernames"
        private val USERNAME_KEY_REGEX = Regex("^[a-z0-9._\\-]{2,32}$")
    }
}
