package com.example.data.remote

import com.example.data.model.ChatKind
import com.example.data.model.ChatRoom
import com.example.data.model.PublicUserProfile
import com.example.data.model.RoomMessage
import com.example.data.model.RoomTypingStatus
import com.example.data.model.UserProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

interface RoomTypingSync {
    fun observeRoomTyping(roomId: String, uid: String): Flow<List<RoomTypingStatus>>
    suspend fun setTypingStatus(uid: String, room: ChatRoom, displayName: String, isTyping: Boolean)
}

open class FirestoreChatSyncService(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) : RoomTypingSync {
    open fun observeUserProfile(uid: String): Flow<FirestoreUserProfileDto?> = callbackFlow {
        val docRef = db.collection(USERS_COLLECTION).document(uid)
        val listener = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                FirestoreErrorHandler.handleFirestoreError(
                    error = error,
                    operationType = OperationType.GET,
                    path = "$USERS_COLLECTION/$uid",
                    auth = auth
                )
                return@addSnapshotListener
            }
            trySend(snapshot?.let { FirestoreSnapshotMappers.parseUserProfile(it) })
        }
        awaitClose { listener.remove() }
    }

    suspend fun ensureUserProfile(
        firebaseUser: FirebaseUser,
        localProfile: UserProfile
    ): Result<Unit> {
        val uid = firebaseUser.uid
        val path = "$USERS_COLLECTION/$uid"
        return try {
            val docRef = db.collection(USERS_COLLECTION).document(uid)
            val existing = docRef.get().await()
            val existingName = existing.getString("displayName")
            val realFirebaseName = (
                firebaseUser.displayName?.takeIf { it.isNotBlank() }
                    ?: localProfile.displayName.takeIf { it.isNotBlank() && it != "Esosa User" }
                    ?: firebaseUser.email?.substringBefore('@')?.takeIf { it.isNotBlank() }
                    ?: "Esosa User"
                ).take(80)
            val safeName = realFirebaseName
            val safeEmail = (
                firebaseUser.email?.takeIf { it.length >= 3 }
                    ?: localProfile.phoneOrEmail.takeIf { it.contains("@") && it.length >= 3 }
                    ?: "$uid@esosa.chat"
                ).take(150)
            val photoUrl = firebaseUser.photoUrl?.toString()?.take(2000)
                ?: localProfile.photoUrl.takeIf { it.isNotBlank() }?.take(2000)

            if (!existing.exists()) {
                val cleanUsername = localProfile.username.trim().removePrefix("@").take(32)
                val payload = hashMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "photoUrl" to photoUrl,
                    "username" to cleanUsername.takeIf { it.isNotBlank() },
                    "bio" to localProfile.bio.takeIf { it.isNotBlank() }?.take(200),
                    "avatarKey" to localProfile.avatarKey.takeIf { it.isNotBlank() }?.take(64),
                    "phoneNumber" to localProfile.phoneOrEmail.takeIf { it.isNotBlank() && !it.contains("@") }?.take(40),
                    "authMethod" to if (firebaseUser.providerData.any { it.providerId == "password" }) "email" else "google",
                    "themeMode" to localProfile.themeMode.id,
                    "language" to localProfile.language.take(40),
                    "notificationsEnabled" to localProfile.notificationsEnabled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
                val cleanBio = localProfile.bio.trim().take(200)
                if (cleanUsername.isNotBlank() && USERNAME_KEY_REGEX.matches(cleanUsername.lowercase())) {
                    runCatching {
                        val lower = cleanUsername.lowercase()
                        val claimRef = db.collection(USERNAMES_COLLECTION).document(lower)
                        val claimSnap = claimRef.get().await()
                        if (!claimSnap.exists() || claimSnap.getString("uid") == uid) {
                            val claimPayload = linkedMapOf<String, Any>(
                                "uid" to uid,
                                "username" to cleanUsername,
                                "displayName" to safeName,
                                "bio" to cleanBio,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            photoUrl?.takeIf { it.isNotBlank() }?.let { claimPayload["photoUrl"] = it }
                            claimRef.set(claimPayload).await()
                        }
                    }
                }
                runCatching {
                    syncPublicProfileSnapshot(
                        uid = uid,
                        displayName = safeName,
                        username = cleanUsername,
                        bio = cleanBio,
                        photoUrl = photoUrl
                    )
                }
            } else {
                val updates = linkedMapOf<String, Any>(
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (existing.getString("email").isNullOrBlank()) {
                    updates["email"] = safeEmail
                }
                if (existingName.isNullOrBlank() || (existingName == "Esosa User" && realFirebaseName != "Esosa User")) {
                    updates["displayName"] = safeName
                }
                if (photoUrl != null && existing.getString("photoUrl").isNullOrBlank()) {
                    updates["photoUrl"] = photoUrl
                }
                if (updates.size > 1) {
                    docRef.update(updates).await()
                }
                val resolvedDisplayName = (updates["displayName"] as? String)
                    ?: existingName?.takeIf { it.isNotBlank() }
                    ?: safeName
                val resolvedPhotoUrl = (updates["photoUrl"] as? String)
                    ?: existing.getString("photoUrl")?.takeIf { it.isNotBlank() }
                    ?: photoUrl
                val resolvedBio = (existing.getString("bio") ?: localProfile.bio).trim().take(200)
                val existingUsername = existing.getString("username").orEmpty().trim().removePrefix("@")
                if (existingUsername.isNotBlank() && USERNAME_KEY_REGEX.matches(existingUsername.lowercase())) {
                    runCatching {
                        val lower = existingUsername.lowercase()
                        val claimRef = db.collection(USERNAMES_COLLECTION).document(lower)
                        val claimSnap = claimRef.get().await()
                        if (!claimSnap.exists()) {
                            val claimPayload = linkedMapOf<String, Any>(
                                "uid" to uid,
                                "username" to existingUsername,
                                "displayName" to resolvedDisplayName,
                                "bio" to resolvedBio,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            resolvedPhotoUrl?.takeIf { it.isNotBlank() }?.let { claimPayload["photoUrl"] = it }
                            claimRef.set(claimPayload).await()
                        } else if (claimSnap.getString("uid") == uid) {
                            val needsClaimSync = claimSnap.getString("bio") != resolvedBio ||
                                (!resolvedPhotoUrl.isNullOrBlank() && claimSnap.getString("photoUrl").isNullOrBlank()) ||
                                claimSnap.getString("displayName") != resolvedDisplayName
                            if (needsClaimSync) {
                                val claimPayload = linkedMapOf<String, Any>(
                                    "uid" to uid,
                                    "username" to existingUsername,
                                    "displayName" to resolvedDisplayName,
                                    "bio" to resolvedBio,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                                resolvedPhotoUrl?.takeIf { it.isNotBlank() }?.let { claimPayload["photoUrl"] = it }
                                claimRef.set(claimPayload).await()
                            }
                        }
                    }
                }
                runCatching {
                    syncPublicProfileSnapshot(
                        uid = uid,
                        displayName = resolvedDisplayName,
                        username = existingUsername,
                        bio = resolvedBio,
                        photoUrl = resolvedPhotoUrl
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path, auth)
            Result.failure(e)
        }
    }

    suspend fun isUsernameAvailable(rawUsername: String, currentUid: String? = null): Result<Boolean> {
        val clean = rawUsername.trim().removePrefix("@").replace(" ", "_")
        val lower = clean.lowercase()
        if (!USERNAME_KEY_REGEX.matches(lower)) {
            return Result.failure(
                IllegalArgumentException("Username must be 2–32 characters using letters, numbers, '.' or '_'.")
            )
        }
        val path = "$USERNAMES_COLLECTION/$lower"
        return try {
            val snap = db.collection(USERNAMES_COLLECTION).document(lower).get().await()
            val ownerUid = snap.getString("uid").orEmpty()
            Result.success(!snap.exists() || (!currentUid.isNullOrBlank() && ownerUid == currentUid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, path, auth)
            Result.failure(e)
        }
    }

    suspend fun resolveUidByUsername(rawUsername: String): String? {
        val lower = rawUsername.trim().removePrefix("@").replace(" ", "_").lowercase()
        if (!USERNAME_KEY_REGEX.matches(lower)) return null
        return runCatching {
            db.collection(USERNAMES_COLLECTION).document(lower).get().await()
                .getString("uid")
                ?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    data class UsernameUpdateOutcome(
        val displayName: String,
        val username: String,
        val bio: String,
        val timestamps: List<Long>
    )

    suspend fun updateUserProfileTransactionally(
        uid: String,
        displayName: String,
        rawUsername: String,
        bio: String,
        fallbackDisplayName: String = "",
        fallbackEmail: String = "",
        avatarKey: String? = null,
        phoneNumber: String? = null
    ): Result<UsernameUpdateOutcome> {
        val path = "$USERS_COLLECTION/$uid"
        val cleanUsername = rawUsername.trim().removePrefix("@").replace(" ", "_").take(32)
        if (cleanUsername.isNotEmpty() && !USERNAME_KEY_REGEX.matches(cleanUsername.lowercase())) {
            return Result.failure(
                IllegalArgumentException("Username must be 2–32 characters using letters, numbers, '.' or '_'.")
            )
        }
        val cleanBio = bio.trim().take(200)
        return try {
            val outcome = db.runTransaction { tx ->
                val userRef = db.collection(USERS_COLLECTION).document(uid)
                val userSnap = tx.get(userRef)

                val existingDisplayName = userSnap.getString("displayName").orEmpty().trim()
                val resolvedDisplayName = displayName.trim()
                    .ifBlank { fallbackDisplayName.trim() }
                    .ifBlank { existingDisplayName }
                    .ifBlank { fallbackEmail.substringBefore('@').trim() }
                    .ifBlank { "Esosa User" }
                    .take(80)

                val oldUsername = userSnap.getString("username").orEmpty().trim().removePrefix("@")
                val oldLower = oldUsername.lowercase()
                val newLower = cleanUsername.lowercase()

                if (oldUsername.isNotBlank() && cleanUsername.isBlank()) {
                    throw IllegalArgumentException("Username must be 2–32 characters using letters, numbers, '.' or '_'.")
                }

                val publicProfileRef = db.collection(PUBLIC_PROFILES_COLLECTION).document(uid)
                val newClaimRef = if (newLower.isNotBlank()) {
                    db.collection(USERNAMES_COLLECTION).document(newLower)
                } else null
                val oldClaimRef = if (oldLower.isNotBlank() && oldLower != newLower) {
                    db.collection(USERNAMES_COLLECTION).document(oldLower)
                } else null

                val publicProfileSnap = tx.get(publicProfileRef)
                val newClaimSnap = newClaimRef?.let { tx.get(it) }
                val oldClaimSnap = oldClaimRef?.let { tx.get(it) }

                val resolvedPhotoUrl = userSnap.getString("photoUrl")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?.take(2000)
                    ?: auth.currentUser?.photoUrl?.toString()?.takeIf { it.isNotBlank() }?.take(2000)

                if (newClaimSnap != null && newClaimSnap.exists()) {
                    val ownerUid = newClaimSnap.getString("uid").orEmpty()
                    if (ownerUid.isNotBlank() && ownerUid != uid) {
                        throw IllegalStateException("Username @$cleanUsername is already taken.")
                    }
                }

                val oldTs = (userSnap.get("usernameChangeTimestamps") as? List<*>)
                    ?.mapNotNull { (it as? Number)?.toLong() }
                    .orEmpty()
                val now = maxOf(System.currentTimeMillis(), oldTs.lastOrNull() ?: 0L)

                val nextTs: List<Long> = when {
                    cleanUsername == oldUsername -> oldTs
                    oldUsername.isBlank() && cleanUsername.isNotBlank() -> oldTs
                    oldTs.size < UserProfile.MAX_USERNAME_CHANGES_PER_MONTH -> oldTs + now
                    else -> {
                        val cutoff = now - USERNAME_WINDOW_MS
                        if (oldTs[0] >= cutoff) {
                            val waitMs = (oldTs[0] + USERNAME_WINDOW_MS - now).coerceAtLeast(1L)
                            val dayMs = 24L * 60L * 60L * 1000L
                            val waitDays = ((waitMs + dayMs - 1L) / dayMs).toInt().coerceAtLeast(1)
                            throw IllegalStateException(
                                "You can only change your username 3 times in a month. Try again in $waitDays day(s)."
                            )
                        }
                        listOf(oldTs[1], oldTs[2], now)
                    }
                }

                if (!userSnap.exists()) {
                    val safeEmail = fallbackEmail.trim().takeIf { it.length >= 3 } ?: "$uid@esosa.chat"
                    val payload = hashMapOf<String, Any?>(
                        "userId" to uid,
                        "displayName" to resolvedDisplayName,
                        "email" to safeEmail.take(150),
                        "username" to cleanUsername.takeIf { it.isNotBlank() },
                        "bio" to cleanBio,
                        "avatarKey" to avatarKey?.takeIf { it.isNotBlank() }?.take(64),
                        "phoneNumber" to phoneNumber?.takeIf { it.isNotBlank() }?.take(40),
                        "notificationsEnabled" to true,
                        "usernameChangeTimestamps" to emptyList<Long>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    tx.set(userRef, payload)
                } else {
                    val updates = linkedMapOf<String, Any>(
                        "displayName" to resolvedDisplayName,
                        "bio" to cleanBio,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (cleanUsername.isNotBlank() || oldUsername.isNotBlank()) {
                        updates["username"] = cleanUsername
                    }
                    if (nextTs != oldTs) {
                        updates["usernameChangeTimestamps"] = nextTs
                    }
                    avatarKey?.takeIf { it.isNotBlank() }?.let { updates["avatarKey"] = it.take(64) }
                    phoneNumber?.takeIf { it.isNotBlank() }?.let { updates["phoneNumber"] = it.take(40) }
                    tx.update(userRef, updates)
                }

                if (newClaimRef != null && cleanUsername.isNotBlank()) {
                    val claimPayload = linkedMapOf<String, Any>(
                        "uid" to uid,
                        "username" to cleanUsername,
                        "displayName" to resolvedDisplayName,
                        "bio" to cleanBio,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (!resolvedPhotoUrl.isNullOrBlank()) {
                        claimPayload["photoUrl"] = resolvedPhotoUrl
                    }
                    tx.set(newClaimRef, claimPayload)
                }
                if (oldClaimRef != null && oldClaimSnap != null && oldClaimSnap.exists() && oldClaimSnap.getString("uid") == uid) {
                    tx.delete(oldClaimRef)
                }

                val effectivePublicUsername = cleanUsername.ifBlank { oldUsername }
                if (!publicProfileSnap.exists()) {
                    val pubPayload = linkedMapOf<String, Any>(
                        "userId" to uid,
                        "displayName" to resolvedDisplayName,
                        "bio" to cleanBio,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (effectivePublicUsername.isNotBlank()) {
                        pubPayload["username"] = effectivePublicUsername
                        pubPayload["usernameLower"] = effectivePublicUsername.lowercase()
                    }
                    if (!resolvedPhotoUrl.isNullOrBlank()) {
                        pubPayload["photoUrl"] = resolvedPhotoUrl
                    }
                    tx.set(publicProfileRef, pubPayload)
                } else {
                    val pubUpdates = linkedMapOf<String, Any>(
                        "displayName" to resolvedDisplayName,
                        "bio" to cleanBio,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (effectivePublicUsername.isNotBlank()) {
                        pubUpdates["username"] = effectivePublicUsername
                        pubUpdates["usernameLower"] = effectivePublicUsername.lowercase()
                    }
                    if (!resolvedPhotoUrl.isNullOrBlank()) {
                        pubUpdates["photoUrl"] = resolvedPhotoUrl
                    }
                    tx.update(publicProfileRef, pubUpdates)
                }

                UsernameUpdateOutcome(
                    displayName = resolvedDisplayName,
                    username = cleanUsername,
                    bio = cleanBio,
                    timestamps = nextTs
                )
            }.await()
            Result.success(outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path, auth)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfileFields(uid: String, fields: Map<String, Any?>): Result<Unit> {
        val path = "$USERS_COLLECTION/$uid"
        return try {
            val clean = fields.filterValues { it != null }.toMutableMap()
            clean["updatedAt"] = FieldValue.serverTimestamp()
            val userRef = db.collection(USERS_COLLECTION).document(uid)
            userRef.update(clean).await()

            val touchesPublicFields = clean.keys.any {
                it in setOf("displayName", "username", "bio", "photoUrl")
            }
            if (touchesPublicFields) {
                runCatching {
                    val userSnap = userRef.get().await()
                    val displayName = userSnap.getString("displayName")
                        ?: (clean["displayName"] as? String).orEmpty()
                    val username = userSnap.getString("username")
                        ?: (clean["username"] as? String).orEmpty()
                    val bio = userSnap.getString("bio")
                        ?: (clean["bio"] as? String).orEmpty()
                    val photoUrl = userSnap.getString("photoUrl")
                        ?: (clean["photoUrl"] as? String)
                    syncPublicProfileSnapshot(
                        uid = uid,
                        displayName = displayName,
                        username = username,
                        bio = bio,
                        photoUrl = photoUrl
                    )
                    val cleanUsername = username.trim().removePrefix("@")
                    if (cleanUsername.isNotBlank() && USERNAME_KEY_REGEX.matches(cleanUsername.lowercase())) {
                        val lower = cleanUsername.lowercase()
                        val claimRef = db.collection(USERNAMES_COLLECTION).document(lower)
                        val claimSnap = claimRef.get().await()
                        if (!claimSnap.exists() || claimSnap.getString("uid") == uid) {
                            val claimPayload = linkedMapOf<String, Any>(
                                "uid" to uid,
                                "username" to cleanUsername,
                                "displayName" to displayName.trim().ifBlank { "Esosa User" }.take(80),
                                "bio" to bio.trim().take(200),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            photoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(2000)?.let {
                                claimPayload["photoUrl"] = it
                            }
                            claimRef.set(claimPayload).await()
                        }
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path, auth)
            Result.failure(e)
        }
    }

    private suspend fun syncPublicProfileSnapshot(
        uid: String,
        displayName: String,
        username: String,
        bio: String,
        photoUrl: String?
    ) {
        val safeDisplayName = displayName.trim().ifBlank { "Esosa User" }.take(80)
        val cleanUsername = username.trim().removePrefix("@").take(32)
        val lower = cleanUsername.lowercase()
        val cleanBio = bio.trim().take(200)
        val cleanPhoto = photoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(2000)

        val pubRef = db.collection(PUBLIC_PROFILES_COLLECTION).document(uid)
        val existingPub = pubRef.get().await()
        if (!existingPub.exists()) {
            val payload = linkedMapOf<String, Any>(
                "userId" to uid,
                "displayName" to safeDisplayName,
                "bio" to cleanBio,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanUsername.isNotBlank()) {
                payload["username"] = cleanUsername
                payload["usernameLower"] = lower
            }
            if (cleanPhoto != null) {
                payload["photoUrl"] = cleanPhoto
            }
            pubRef.set(payload).await()
        } else {
            val updates = linkedMapOf<String, Any>(
                "displayName" to safeDisplayName,
                "bio" to cleanBio,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanUsername.isNotBlank()) {
                updates["username"] = cleanUsername
                updates["usernameLower"] = lower
            }
            if (cleanPhoto != null) {
                updates["photoUrl"] = cleanPhoto
            }
            pubRef.update(updates).await()
        }
    }

    open fun observePublicProfiles(limitCount: Long = 100L): Flow<List<PublicUserProfile>> = callbackFlow {
        val listener = db.collection(PUBLIC_PROFILES_COLLECTION)
            .limit(limitCount)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    FirestoreErrorHandler.handleFirestoreError(
                        error = error,
                        operationType = OperationType.LIST,
                        path = PUBLIC_PROFILES_COLLECTION,
                        auth = auth
                    )
                    return@addSnapshotListener
                }
                val profiles = snapshot?.documents.orEmpty()
                    .mapNotNull { FirestoreSnapshotMappers.parsePublicProfile(it) }
                trySend(profiles)
            }
        awaitClose { listener.remove() }
    }

    suspend fun updateOnlinePresence(
        uid: String,
        isOnline: Boolean,
        displayName: String,
        username: String,
        bio: String,
        photoUrl: String?
    ): Result<Unit> {
        val path = "$PUBLIC_PROFILES_COLLECTION/$uid"
        return try {
            val pubRef = db.collection(PUBLIC_PROFILES_COLLECTION).document(uid)
            val existingPub = pubRef.get().await()
            if (!existingPub.exists()) {
                val safeDisplayName = displayName.trim().ifBlank { "Esosa User" }.take(80)
                val cleanUsername = username.trim().removePrefix("@").take(32)
                val lower = cleanUsername.lowercase()
                val cleanBio = bio.trim().take(200)
                val cleanPhoto = photoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(2000)
                val payload = linkedMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeDisplayName,
                    "bio" to cleanBio,
                    "isOnline" to isOnline,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanUsername.isNotBlank()) {
                    payload["username"] = cleanUsername
                    payload["usernameLower"] = lower
                }
                if (cleanPhoto != null) {
                    payload["photoUrl"] = cleanPhoto
                }
                pubRef.set(payload).await()
            } else {
                pubRef.update(
                    mapOf(
                        "isOnline" to isOnline,
                        "lastActiveAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path, auth)
            Result.failure(e)
        }
    }

    open fun observeUserRooms(uid: String): Flow<List<FirestoreChatRoomDto>> = callbackFlow {
        val query = db.collection(ROOMS_COLLECTION)
            .whereArrayContains("memberUids", uid)
        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                FirestoreErrorHandler.handleFirestoreError(
                    error = error,
                    operationType = OperationType.LIST,
                    path = ROOMS_COLLECTION,
                    auth = auth
                )
                return@addSnapshotListener
            }
            val rooms = snapshot?.documents.orEmpty()
                .mapNotNull { FirestoreSnapshotMappers.parseChatRoom(it) }
            trySend(rooms)
        }
        awaitClose { listener.remove() }
    }

    suspend fun createRoomAndInvite(uid: String, room: ChatRoom): Result<Unit> {
        val roomPath = "$ROOMS_COLLECTION/${room.id}"
        return try {
            val cleanTitle = room.title.trim().take(80).ifBlank { "New Chat" }
            val cleanTopic = room.topic.trim().take(160)
            val cleanCode = room.roomCode.trim().take(16)
            val resolvedMembers = room.memberUids
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .ifEmpty { listOf(uid) }
                .let { if (uid in it) it else listOf(uid) + it }
                .distinct()
            val payload = hashMapOf<String, Any?>(
                "title" to cleanTitle,
                "topic" to cleanTopic,
                "chatKind" to room.chatKind.id,
                "handle" to room.handle.takeIf { it.isNotBlank() }?.take(120),
                "isPublic" to room.isPublic,
                "disappearingSeconds" to room.disappearingSeconds.coerceIn(0, 604800),
                "memberNames" to room.memberNames.take(25),
                "adminNames" to room.adminNames.take(25),
                "roomCode" to cleanCode,
                "ownerId" to uid,
                "memberUids" to resolvedMembers,
                "lastMessageText" to room.lastMessageText.take(500),
                "lastMessageSenderName" to room.lastMessageSenderName.take(80),
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            db.collection(ROOMS_COLLECTION).document(room.id).set(payload).await()

            if (cleanCode.length in 4..16 && ROOM_CODE_REGEX.matches(cleanCode)) {
                val invitePayload = hashMapOf<String, Any>(
                    "roomId" to room.id,
                    "roomTitle" to cleanTitle,
                    "ownerId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                db.collection(INVITES_COLLECTION).document(cleanCode).set(invitePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, roomPath, auth)
            Result.failure(e)
        }
    }

    suspend fun findOrCreateDirectRoom(
        uid: String,
        targetUid: String?,
        targetHandle: String,
        targetDisplayName: String,
        targetPhotoUrl: String = "",
        currentDisplayName: String,
        roomCode: String
    ): Result<ChatRoom> {
        val cleanHandle = targetHandle.trim().removePrefix("@").take(80)
        val candidateTargetUid = targetUid?.trim()?.takeIf {
            it.isNotBlank() && it != cleanHandle && it != "local_me"
        } ?: resolveUidByUsername(cleanHandle)

        if (candidateTargetUid == uid) {
            return Result.failure(IllegalArgumentException("You cannot send a direct message to yourself."))
        }

        val cleanTargetTitle = targetDisplayName.trim()
            .ifBlank { cleanHandle.ifBlank { "Direct Message" } }
            .take(80)

        val deterministicId = if (candidateTargetUid != null) {
            val first = minOf(uid, candidateTargetUid).replace(Regex("[^a-zA-Z0-9_-]"), "_").take(48)
            val second = maxOf(uid, candidateTargetUid).replace(Regex("[^a-zA-Z0-9_-]"), "_").take(48)
            "dm_${first}_${second}"
        } else {
            val safeUid = uid.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32)
            val safePeer = cleanHandle.lowercase().replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "peer" }.take(48)
            "dm_${safeUid}_${safePeer}"
        }

        return try {
            val peerPublicProfile = if (candidateTargetUid != null) {
                runCatching {
                    FirestoreSnapshotMappers.parsePublicProfile(
                        db.collection(PUBLIC_PROFILES_COLLECTION).document(candidateTargetUid).get().await()
                    )
                }.getOrNull()
            } else null

            val resolvedPeerName = peerPublicProfile?.displayName?.takeIf { it.isNotBlank() } ?: cleanTargetTitle
            val resolvedPeerPhoto = peerPublicProfile?.photoUrl?.takeIf { it.isNotBlank() } ?: targetPhotoUrl.trim()
            val resolvedPeerOnline = peerPublicProfile?.isOnline == true &&
                (System.currentTimeMillis() - peerPublicProfile.lastActiveAtMillis) <= PRESENCE_STALE_WINDOW_MS

            val existingSnap = db.collection(ROOMS_COLLECTION).document(deterministicId).get().await()
            if (existingSnap.exists()) {
                val dto = FirestoreSnapshotMappers.parseChatRoom(existingSnap)
                if (dto != null && uid in dto.memberUids) {
                    val created = FirestoreSnapshotMappers.timestampToMillis(dto.createdAt, System.currentTimeMillis())
                    val lastAt = FirestoreSnapshotMappers.timestampToMillis(dto.lastMessageAt, created)
                    val updated = FirestoreSnapshotMappers.timestampToMillis(dto.updatedAt, lastAt)
                    return Result.success(
                        ChatRoom(
                            id = dto.id,
                            title = dto.title,
                            topic = dto.topic,
                            chatKind = ChatKind.fromId(dto.chatKind),
                            roomCode = dto.roomCode,
                            ownerId = dto.ownerId,
                            memberUids = dto.memberUids,
                            memberCount = maxOf(dto.memberUids.size, dto.memberNames.size, 1),
                            lastMessageText = dto.lastMessageText,
                            lastMessageSenderName = dto.lastMessageSenderName,
                            lastMessageAtMillis = lastAt,
                            createdAtMillis = created,
                            updatedAtMillis = updated,
                            photoUrl = resolvedPeerPhoto,
                            handle = dto.handle,
                            isOnline = resolvedPeerOnline,
                            onlineStatusText = if (resolvedPeerOnline) "Active now" else "",
                            memberNames = dto.memberNames,
                            adminNames = dto.adminNames,
                            isPublic = dto.isPublic
                        )
                    )
                }
            }

            val now = System.currentTimeMillis()
            val membersUids = if (candidateTargetUid != null) {
                listOf(uid, candidateTargetUid)
            } else {
                listOf(uid)
            }
            val memberNames = listOf(
                currentDisplayName.trim().ifBlank { "You" }.take(40),
                resolvedPeerName.take(40)
            ).distinct()
            val handleLabel = if (cleanHandle.isNotBlank()) "@$cleanHandle" else resolvedPeerName
            val newRoom = ChatRoom(
                id = deterministicId,
                title = resolvedPeerName,
                topic = handleLabel.take(160),
                chatKind = ChatKind.DIRECT,
                roomCode = roomCode.take(16).ifBlank { "DMCHAT" },
                ownerId = uid,
                memberUids = membersUids,
                memberCount = maxOf(membersUids.size, memberNames.size),
                lastMessageText = "Direct chat started",
                lastMessageSenderName = "",
                lastMessageAtMillis = now,
                createdAtMillis = now,
                updatedAtMillis = now,
                photoUrl = resolvedPeerPhoto,
                handle = cleanHandle.ifBlank { resolvedPeerName }.take(120),
                isOnline = resolvedPeerOnline,
                onlineStatusText = if (resolvedPeerOnline) "Active now" else "",
                memberNames = memberNames,
                adminNames = emptyList(),
                isPublic = false
            )
            createRoomAndInvite(uid, newRoom).getOrThrow()
            Result.success(newRoom)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "$ROOMS_COLLECTION/$deterministicId", auth)
            Result.failure(e)
        }
    }

    suspend fun joinRoomByInviteCode(uid: String, rawCode: String): Result<String> {
        val code = rawCode.trim().uppercase()
        if (code.length !in 4..16 || !ROOM_CODE_REGEX.matches(code)) {
            return Result.failure(IllegalArgumentException("Enter a valid 4–16 character room code."))
        }
        return try {
            val inviteSnap = db.collection(INVITES_COLLECTION).document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("No room found for invite code $code."))
            }
            val roomId = inviteSnap.getString("roomId")
                ?: return Result.failure(IllegalStateException("Invite is missing target room."))
            val roomRef = db.collection(ROOMS_COLLECTION).document(roomId)
            val roomSnap = roomRef.get().await()
            if (!roomSnap.exists()) {
                return Result.failure(IllegalStateException("Target room no longer exists."))
            }
            val existingMembers = (roomSnap.get("memberUids") as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            if (uid !in existingMembers) {
                val nextMembers = (existingMembers + uid).distinct()
                roomRef.update(
                    mapOf(
                        "memberUids" to nextMembers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(roomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "$INVITES_COLLECTION/$code", auth)
            Result.failure(e)
        }
    }

    suspend fun updateRoomMetadata(roomId: String, fields: Map<String, Any?>): Result<Unit> {
        val path = "$ROOMS_COLLECTION/$roomId"
        return try {
            val clean = fields.filterValues { it != null }.toMutableMap()
            clean["updatedAt"] = FieldValue.serverTimestamp()
            db.collection(ROOMS_COLLECTION).document(roomId).update(clean).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path, auth)
            Result.failure(e)
        }
    }

    suspend fun deleteOrLeaveRoom(uid: String, room: ChatRoom): Result<Unit> {
        val roomRef = db.collection(ROOMS_COLLECTION).document(room.id)
        val path = "$ROOMS_COLLECTION/${room.id}"
        return try {
            val snap = roomRef.get().await()
            if (!snap.exists()) return Result.success(Unit)
            val ownerId = snap.getString("ownerId").orEmpty()
            val members = (snap.get("memberUids") as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            if (ownerId == uid) {
                val roomCode = snap.getString("roomCode").orEmpty()
                if (roomCode.isNotBlank()) {
                    runCatching { db.collection(INVITES_COLLECTION).document(roomCode).delete().await() }
                }
                roomRef.delete().await()
            } else if (uid in members) {
                val nextMembers = members.filterNot { it == uid }
                roomRef.update(
                    mapOf(
                        "memberUids" to nextMembers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path, auth)
            Result.failure(e)
        }
    }

    open fun observeRoomMessages(roomId: String, uid: String): Flow<List<FirestoreRoomMessageDto>> = callbackFlow {
        val query = db.collection(ROOMS_COLLECTION)
            .document(roomId)
            .collection(MESSAGES_COLLECTION)
            .whereArrayContains("memberUids", uid)
        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                FirestoreErrorHandler.handleFirestoreError(
                    error = error,
                    operationType = OperationType.LIST,
                    path = "$ROOMS_COLLECTION/$roomId/$MESSAGES_COLLECTION",
                    auth = auth
                )
                return@addSnapshotListener
            }
            val parsed = snapshot?.documents.orEmpty()
                .mapNotNull { FirestoreSnapshotMappers.parseRoomMessage(it) }
                .sortedWith(
                    compareBy<FirestoreRoomMessageDto> {
                        FirestoreSnapshotMappers.timestampToMillis(it.createdAt, 0L)
                    }.thenBy { it.id }
                )
            trySend(parsed)
        }
        awaitClose { listener.remove() }
    }

    suspend fun sendMessage(
        uid: String,
        room: ChatRoom,
        message: RoomMessage,
        senderPhotoUrl: String?,
        lastMessagePreview: String
    ): Result<Unit> {
        val msgPath = "$ROOMS_COLLECTION/${room.id}/$MESSAGES_COLLECTION/${message.id}"
        return try {
            val roomRef = db.collection(ROOMS_COLLECTION).document(room.id)
            val roomSnap = roomRef.get().await()
            if (!roomSnap.exists()) {
                return Result.failure(IllegalStateException("Chat room does not exist in cloud."))
            }
            val liveMembers = (roomSnap.get("memberUids") as? List<*>)
                ?.mapNotNull { it as? String }
                ?.takeIf { it.isNotEmpty() }
                ?: listOf(uid)
            if (uid !in liveMembers) {
                return Result.failure(SecurityException("You are no longer a member of this room."))
            }

            val httpsImageUrl = message.imageUrl?.takeIf {
                FirestoreMediaBlobService.isCloudMediaUrl(it)
            }?.take(2000)
            val safeText = message.text.trim().take(4000).ifBlank {
                if (httpsImageUrl == null) "📷 Photo" else ""
            }
            val msgPayload = hashMapOf<String, Any?>(
                "roomId" to room.id,
                "senderId" to uid,
                "senderName" to message.senderName.trim().take(80).ifBlank { "User" },
                "senderPhotoUrl" to senderPhotoUrl?.takeIf { it.isNotBlank() }?.take(500),
                "text" to safeText,
                "imageUrl" to httpsImageUrl,
                "storagePath" to if (httpsImageUrl != null) message.storagePath?.take(500) else null,
                "messageType" to message.messageType.takeIf { it in ALLOWED_MESSAGE_TYPES },
                "replyToMessageId" to message.replyToMessageId?.take(128),
                "replyToSenderName" to message.replyToSenderName?.take(80),
                "replyToPreviewText" to message.replyToPreviewText?.take(160),
                "forwardedFromName" to message.forwardedFromName?.take(80),
                "voiceDurationSec" to message.voiceDurationSec.takeIf { it > 0 }?.coerceAtMost(600),
                "attachmentName" to message.attachmentName?.take(120),
                "attachmentSizeLabel" to message.attachmentSizeLabel?.take(40),
                "memberUids" to liveMembers,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            roomRef.collection(MESSAGES_COLLECTION).document(message.id).set(msgPayload).await()

            val lastSender = if (room.chatKind == ChatKind.SAVED || room.chatKind == ChatKind.CHANNEL) {
                ""
            } else {
                message.senderName.trim().take(80)
            }
            roomRef.update(
                mapOf(
                    "lastMessageText" to lastMessagePreview.take(500),
                    "lastMessageSenderName" to lastSender,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, msgPath, auth)
            Result.failure(e)
        }
    }

    suspend fun editMessageText(roomId: String, messageId: String, newText: String): Result<Unit> {
        val msgPath = "$ROOMS_COLLECTION/$roomId/$MESSAGES_COLLECTION/$messageId"
        return try {
            db.collection(ROOMS_COLLECTION)
                .document(roomId)
                .collection(MESSAGES_COLLECTION)
                .document(messageId)
                .update(
                    mapOf(
                        "text" to newText.trim().take(4000),
                        "isEdited" to true
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, msgPath, auth)
            Result.failure(e)
        }
    }

    suspend fun updateMessageReactions(
        roomId: String,
        messageId: String,
        reactions: Map<String, List<String>>
    ): Result<Unit> {
        val msgPath = "$ROOMS_COLLECTION/$roomId/$MESSAGES_COLLECTION/$messageId"
        return try {
            db.collection(ROOMS_COLLECTION)
                .document(roomId)
                .collection(MESSAGES_COLLECTION)
                .document(messageId)
                .update(mapOf("reactions" to reactions))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, msgPath, auth)
            Result.failure(e)
        }
    }

    suspend fun markMessagesAsSeen(
        roomId: String,
        messageIds: List<String>
    ): Result<Unit> {
        val cleanIds = messageIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return Result.success(Unit)
        val colPath = "$ROOMS_COLLECTION/$roomId/$MESSAGES_COLLECTION"
        return try {
            val messagesRef = db.collection(ROOMS_COLLECTION)
                .document(roomId)
                .collection(MESSAGES_COLLECTION)
            cleanIds.chunked(200).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { messageId ->
                    batch.update(messagesRef.document(messageId), mapOf("status" to "seen"))
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, colPath, auth)
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(roomId: String, messageId: String): Result<Unit> {
        val msgPath = "$ROOMS_COLLECTION/$roomId/$MESSAGES_COLLECTION/$messageId"
        return try {
            db.collection(ROOMS_COLLECTION)
                .document(roomId)
                .collection(MESSAGES_COLLECTION)
                .document(messageId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, msgPath, auth)
            Result.failure(e)
        }
    }

    override fun observeRoomTyping(roomId: String, uid: String): Flow<List<RoomTypingStatus>> = callbackFlow {
        val query = db.collection(ROOMS_COLLECTION)
            .document(roomId)
            .collection(TYPING_COLLECTION)
            .whereArrayContains("memberUids", uid)
        var latestEntries: List<Pair<FirestoreRoomTypingDto, Long>> = emptyList()
        var lastEmitted: List<RoomTypingStatus>? = null

        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                FirestoreErrorHandler.handleFirestoreError(
                    error = error,
                    operationType = OperationType.LIST,
                    path = "$ROOMS_COLLECTION/$roomId/$TYPING_COLLECTION",
                    auth = auth
                )
                close(error)
                return@addSnapshotListener
            }
            val now = System.currentTimeMillis()
            val parsedEntries = snapshot?.documents.orEmpty()
                .mapNotNull { doc ->
                    FirestoreSnapshotMappers.parseRoomTyping(doc)?.let { it to now }
                }
            latestEntries = parsedEntries
            val activeTypers = filterActiveTypers(
                entries = parsedEntries,
                currentUid = uid,
                nowMillis = now
            )
            lastEmitted = activeTypers
            trySend(activeTypers)
        }

        val expiryJob = launch {
            while (isActive) {
                delay(TYPING_EXPIRY_POLL_MS)
                val snapshotEntries = latestEntries
                if (snapshotEntries.isNotEmpty() || !lastEmitted.isNullOrEmpty()) {
                    val filtered = filterActiveTypers(
                        entries = snapshotEntries,
                        currentUid = uid,
                        nowMillis = System.currentTimeMillis()
                    )
                    if (filtered != lastEmitted) {
                        lastEmitted = filtered
                        trySend(filtered)
                    }
                }
            }
        }

        awaitClose {
            expiryJob.cancel()
            listener.remove()
        }
    }.distinctUntilChanged()

    override suspend fun setTypingStatus(
        uid: String,
        room: ChatRoom,
        displayName: String,
        isTyping: Boolean
    ) {
        val path = "$ROOMS_COLLECTION/${room.id}/$TYPING_COLLECTION/$uid"
        try {
            val roomRef = db.collection(ROOMS_COLLECTION).document(room.id)
            val roomSnap = roomRef.get().await()
            if (!roomSnap.exists()) return
            val liveMembers = (roomSnap.get("memberUids") as? List<*>)
                ?.mapNotNull { (it as? String)?.takeIf { s -> s.isNotBlank() } }
                ?.takeIf { it.isNotEmpty() }
                ?: return
            if (uid !in liveMembers) return

            val typingRef = roomRef.collection(TYPING_COLLECTION).document(uid)
            val existing = typingRef.get().await()
            if (!existing.exists() && !isTyping) return

            val cleanName = displayName.trim().ifBlank { "Member" }.take(80)
            if (!existing.exists()) {
                val payload = hashMapOf<String, Any>(
                    "userId" to uid,
                    "roomId" to room.id,
                    "displayName" to cleanName,
                    "typing" to isTyping,
                    "memberUids" to liveMembers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                typingRef.set(payload).await()
            } else {
                typingRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "typing" to isTyping,
                        "memberUids" to liveMembers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path, auth)
        }
    }

    companion object {
        const val USERS_COLLECTION = "users"
        const val PUBLIC_PROFILES_COLLECTION = "public_profiles"
        const val USERNAMES_COLLECTION = "usernames"
        const val ROOMS_COLLECTION = "rooms"
        const val INVITES_COLLECTION = "invites"
        const val MESSAGES_COLLECTION = "messages"
        const val TYPING_COLLECTION = "typing"
        internal const val TYPING_STALE_WINDOW_MS = 20_000L
        internal const val PRESENCE_STALE_WINDOW_MS = 5 * 60_000L
        private const val TYPING_EXPIRY_POLL_MS = 2_500L
        private const val USERNAME_WINDOW_MS = UserProfile.USERNAME_CHANGE_WINDOW_MILLIS
        private val ROOM_CODE_REGEX = Regex("^[A-Za-z0-9_\\-]+$")
        private val USERNAME_KEY_REGEX = Regex("^[a-z0-9._\\-]{2,32}$")
        private val ALLOWED_MESSAGE_TYPES = setOf("text", "image", "voice", "document", "sticker", "gif")

        internal fun filterActiveTypers(
            entries: List<Pair<FirestoreRoomTypingDto, Long>>,
            currentUid: String,
            nowMillis: Long,
            staleWindowMs: Long = TYPING_STALE_WINDOW_MS
        ): List<RoomTypingStatus> {
            return entries
                .asSequence()
                .filter { (dto, receivedAtMillis) ->
                    val updatedMillis = FirestoreSnapshotMappers.timestampToMillis(dto.updatedAt, receivedAtMillis)
                    dto.typing &&
                        dto.userId.isNotBlank() &&
                        dto.userId != currentUid &&
                        (nowMillis - updatedMillis) <= staleWindowMs
                }
                .map { (dto, receivedAtMillis) ->
                    RoomTypingStatus(
                        id = dto.userId,
                        userId = dto.userId,
                        roomId = dto.roomId,
                        displayName = dto.displayName,
                        typing = true,
                        updatedAtMillis = FirestoreSnapshotMappers.timestampToMillis(dto.updatedAt, receivedAtMillis)
                    )
                }
                .sortedBy { it.displayName.lowercase() }
                .toList()
        }
    }
}
