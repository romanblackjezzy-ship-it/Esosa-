package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.LocalProfilePreferences
import com.example.core.UiState
import com.example.data.model.MediaCropSpec
import com.example.data.model.PostComment
import com.example.data.model.PostFilter
import com.example.data.model.PostReport
import com.example.data.model.PublicUserProfile
import com.example.data.model.SocialMediaType
import com.example.data.model.SocialPost
import com.example.data.model.SocialStory
import com.example.data.model.StoryHighlight
import com.example.data.model.StoryReactions
import com.example.data.model.StoryReply
import com.example.data.model.UserFollowEdge
import com.example.data.model.UserProfile
import com.example.data.remote.FirestoreSocialService
import com.example.data.repository.SocialRepository
import com.example.notifications.EsosaNotificationManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class SocialViewModel(
    private val repository: SocialRepository,
    private val notificationManager: EsosaNotificationManager? = null,
    private val profilePreferences: LocalProfilePreferences? = null
) : ViewModel() {

    val currentUserId: String
        get() = repository.currentUserId

    private val _manualPostsFlow = MutableSharedFlow<List<SocialPost>>(extraBufferCapacity = 1)
    private val _manualStoriesFlow = MutableSharedFlow<List<SocialStory>>(extraBufferCapacity = 1)
    private val _optimisticStoryReactions = MutableStateFlow<Map<String, Map<String, List<String>>>>(emptyMap())
    private val _optimisticArchivedStates = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val autoSyncedArchiveIds = ConcurrentHashMap.newKeySet<String>()
    private val _pagedOlderPosts = MutableStateFlow<List<SocialPost>>(emptyList())
    private val _deletedPostIds = MutableStateFlow<Set<String>>(emptySet())

    private val _isLoadingMorePosts = MutableStateFlow(false)
    val isLoadingMorePosts: StateFlow<Boolean> = _isLoadingMorePosts.asStateFlow()

    private val _hasMorePosts = MutableStateFlow(true)
    val hasMorePosts: StateFlow<Boolean> = _hasMorePosts.asStateFlow()

    private val profileStateFlow: StateFlow<UserProfile> =
        profilePreferences?.profileFlow ?: MutableStateFlow(UserProfile())

    private val _isModeratorAccess = MutableStateFlow(false)

    @OptIn(ExperimentalCoroutinesApi::class)
    val postReports: StateFlow<List<PostReport>> = _isModeratorAccess
        .flatMapLatest { isModerator ->
            if (isModerator) {
                repository.observePostReports().catch { emit(emptyList()) }
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private var hasInitializedLikeBaseline = false
    private val knownLikesByMyPost = mutableMapOf<String, Set<String>>()

    val postsState: StateFlow<UiState<List<SocialPost>>> =
        combine(
            merge(repository.observePosts(), _manualPostsFlow)
                .onEach { headPosts ->
                    if (_pagedOlderPosts.value.isEmpty() &&
                        headPosts.size < FirestoreSocialService.DEFAULT_POSTS_PAGE_SIZE.toInt()
                    ) {
                        _hasMorePosts.value = false
                    } else if (headPosts.size >= FirestoreSocialService.DEFAULT_POSTS_PAGE_SIZE.toInt()) {
                        _hasMorePosts.value = true
                    }
                },
            _pagedOlderPosts,
            _deletedPostIds,
            profileStateFlow
        ) { headPosts, olderPosts, deletedIds, profile ->
            val combined = LinkedHashMap<String, SocialPost>(headPosts.size + olderPosts.size)
            headPosts.forEach { post ->
                if (post.id !in deletedIds) {
                    combined[post.id] = applyCurrentProfileOverlay(post, profile)
                }
            }
            olderPosts.forEach { post ->
                if (post.id !in deletedIds && !combined.containsKey(post.id)) {
                    combined[post.id] = applyCurrentProfileOverlay(post, profile)
                }
            }
            combined.values.sortedByDescending { it.createdAtMillis }
        }
            .onEach { posts ->
                prefetchPreviewComments(posts)
                val uid = currentUserId
                val myPosts = posts.filter { it.authorId == uid }
                if (!hasInitializedLikeBaseline) {
                    hasInitializedLikeBaseline = true
                    myPosts.forEach { post ->
                        knownLikesByMyPost[post.id] = post.likedByUids.toSet()
                    }
                } else {
                    val notificationsEnabled = profilePreferences?.getProfile()?.notificationsEnabled ?: true
                    myPosts.forEach { post ->
                        val previous = knownLikesByMyPost[post.id] ?: emptySet()
                        val currentSet = post.likedByUids.toSet()
                        val newLikers = currentSet - previous - uid
                        knownLikesByMyPost[post.id] = currentSet
                        if (newLikers.isNotEmpty() && notificationsEnabled) {
                            val label = if (newLikers.size == 1) "Someone" else "${newLikers.size} people"
                            notificationManager?.showPostLikeNotification(
                                postId = post.id,
                                likerUsername = label,
                                postPreview = post.caption
                            )
                            showStatusBanner("$label liked your post")
                        }
                    }
                }
            }
            .map<List<SocialPost>, UiState<List<SocialPost>>> { UiState.Success(it) }
            .catch { err -> emit(UiState.Error(err.localizedMessage ?: "Failed to load feed")) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val stories: StateFlow<List<SocialStory>> =
        combine(
            merge(repository.observeStories(), _manualStoriesFlow),
            _optimisticStoryReactions,
            _optimisticArchivedStates,
            profileStateFlow
        ) { liveStories, optimisticReactions, optimisticArchived, profile ->
            liveStories.map { rawStory ->
                val reactionOverride = optimisticReactions[rawStory.id]
                val archivedOverride = optimisticArchived[rawStory.id]
                val withOverrides = if (reactionOverride != null || archivedOverride != null) {
                    rawStory.copy(
                        reactions = reactionOverride ?: rawStory.reactions,
                        archived = archivedOverride ?: rawStory.archived
                    )
                } else {
                    rawStory
                }
                applyCurrentProfileOverlay(withOverrides, profile)
            }
        }
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList()
            )

    val activeStories: StateFlow<List<SocialStory>> =
        stories
            .map { list -> list.filter { it.isActiveStory() } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList()
            )

    val archivedStories: StateFlow<List<SocialStory>> =
        combine(
            repository.observeUserStories().catch { emit(emptyList()) },
            stories,
            _optimisticStoryReactions,
            _optimisticArchivedStates,
            profileStateFlow
        ) { userStories, liveStories, optimisticReactions, optimisticArchived, profile ->
            val uid = currentUserId
            if (uid.isBlank()) return@combine emptyList()

            val merged = LinkedHashMap<String, SocialStory>(userStories.size + liveStories.size)
            userStories.forEach { story ->
                if (story.authorId == uid) merged[story.id] = story
            }
            liveStories.forEach { story ->
                if (story.authorId == uid && !merged.containsKey(story.id)) {
                    merged[story.id] = story
                }
            }

            val withOverrides = merged.values.map { story ->
                val reactionOverride = optimisticReactions[story.id]
                val archivedOverride = optimisticArchived[story.id]
                val updated = story.copy(
                    reactions = reactionOverride ?: story.reactions,
                    archived = archivedOverride ?: story.archived
                )
                applyCurrentProfileOverlay(updated, profile)
            }

            withOverrides.forEach { story ->
                if (story.id.isNotBlank() &&
                    story.isExpired() &&
                    !story.archived &&
                    autoSyncedArchiveIds.add(story.id)
                ) {
                    viewModelScope.launch {
                        runCatching { repository.setStoryArchived(story.id, true) }
                            .onFailure { autoSyncedArchiveIds.remove(story.id) }
                    }
                }
            }

            withOverrides
                .filter { it.isArchivedStory() }
                .sortedByDescending { it.createdAtMillis }
        }
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList()
            )

    val savedPostIds: StateFlow<Set<String>> = repository.observeSavedPostIds(repository.currentUserId)
        .catch { emit(emptySet()) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptySet()
        )

    val followEdges: StateFlow<List<UserFollowEdge>> = repository.observeFollows()
        .catch { emit(emptyList()) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private val _manualHighlightsFlow = MutableSharedFlow<List<StoryHighlight>>(extraBufferCapacity = 1)
    private val _optimisticHighlights = MutableStateFlow<List<StoryHighlight>>(emptyList())
    private val _deletedHighlightIds = MutableStateFlow<Set<String>>(emptySet())

    val userHighlights: StateFlow<List<StoryHighlight>> =
        combine(
            merge(repository.observeUserHighlights(), _manualHighlightsFlow).catch { emit(emptyList()) },
            _optimisticHighlights,
            _deletedHighlightIds
        ) { remoteList, localList, deletedIds ->
            val map = LinkedHashMap<String, StoryHighlight>(remoteList.size + localList.size)
            localList.forEach { if (it.id !in deletedIds) map[it.id] = it }
            remoteList.forEach { if (it.id !in deletedIds && !map.containsKey(it.id)) map[it.id] = it }
            map.values.sortedByDescending { it.createdAtMillis }
        }
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList()
            )

    private val _commentsByPost = MutableStateFlow<Map<String, List<PostComment>>>(emptyMap())
    val commentsByPost: StateFlow<Map<String, List<PostComment>>> =
        combine(_commentsByPost, profileStateFlow) { map, profile ->
            val activeUid = profile.userId.ifBlank { currentUserId }
            if (activeUid.isBlank() || activeUid == LocalProfilePreferences.LOCAL_USER_ID) {
                map
            } else {
                val resolvedHandle = SocialRepository.resolveUsername(
                    preferredUsername = profile.username,
                    displayName = profile.displayName,
                    email = profile.phoneOrEmail.takeIf { it.contains("@") },
                    uid = activeUid
                )
                val resolvedPhoto = profile.photoUrl.trim()
                map.mapValues { (_, list) ->
                    list.map { comment ->
                        if (comment.authorId == activeUid) {
                            comment.copy(
                                authorUsername = resolvedHandle,
                                authorPhotoUrl = resolvedPhoto.ifBlank { comment.authorPhotoUrl }
                            )
                        } else {
                            comment
                        }
                    }
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyMap()
        )
    private val commentObserverJobs = mutableMapOf<String, Job>()

    private val _repliesByStory = MutableStateFlow<Map<String, List<StoryReply>>>(emptyMap())
    val repliesByStory: StateFlow<Map<String, List<StoryReply>>> = _repliesByStory.asStateFlow()
    private val storyReplyObserverJobs = mutableMapOf<String, Job>()

    private val _isPublishing = MutableStateFlow(false)
    val isPublishing: StateFlow<Boolean> = _isPublishing.asStateFlow()

    private val _uploadProgress = MutableStateFlow<Float?>(null)
    val uploadProgress: StateFlow<Float?> = _uploadProgress.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _isRefreshingFeed = MutableStateFlow(false)
    val isRefreshingFeed: StateFlow<Boolean> = _isRefreshingFeed.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _viewedPublicProfile = MutableStateFlow<PublicUserProfile?>(null)
    val viewedPublicProfile: StateFlow<PublicUserProfile?> = _viewedPublicProfile.asStateFlow()
    private var viewedProfileJob: Job? = null
    private var observedProfileKey: Pair<String, String?>? = null

    fun observeProfileForUser(handleOrName: String?, knownUid: String?) {
        val cleanHandle = handleOrName?.trim()?.removePrefix("@").orEmpty()
        val cleanUid = knownUid?.trim()?.takeIf {
            it.isNotBlank() && it != LocalProfilePreferences.LOCAL_USER_ID && !it.startsWith("user_")
        }
        if (cleanHandle.isBlank() && cleanUid.isNullOrBlank()) {
            viewedProfileJob?.cancel()
            viewedProfileJob = null
            observedProfileKey = null
            _viewedPublicProfile.value = null
            return
        }
        val key = cleanHandle.lowercase() to cleanUid
        if (observedProfileKey == key && viewedProfileJob?.isActive == true) {
            return
        }
        observedProfileKey = key
        viewedProfileJob?.cancel()
        _viewedPublicProfile.value = null
        viewedProfileJob = viewModelScope.launch {
            repository.observePublicUserProfile(cleanHandle, cleanUid)
                .catch { emit(null) }
                .collect { profile ->
                    _viewedPublicProfile.value = profile
                }
        }
    }

    fun refreshFeed() {
        if (_isRefreshingFeed.value) return
        viewModelScope.launch {
            _isRefreshingFeed.value = true
            try {
                coroutineScope {
                    val postsDeferred = async { repository.fetchLatestPosts() }
                    val storiesDeferred = async {
                        runCatching { repository.fetchLatestStories() }.getOrNull()
                    }
                    val latestPosts = postsDeferred.await()
                    val latestStories = storiesDeferred.await()
                    _pagedOlderPosts.value = emptyList()
                    _deletedPostIds.value = emptySet()
                    _hasMorePosts.value = latestPosts.size >= FirestoreSocialService.DEFAULT_POSTS_PAGE_SIZE.toInt()
                    _manualPostsFlow.tryEmit(latestPosts)
                    if (latestStories != null) {
                        _manualStoriesFlow.tryEmit(latestStories)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showStatusBanner(e.localizedMessage ?: "Could not refresh feed from Firestore.")
            } finally {
                _isRefreshingFeed.value = false
            }
        }
    }

    fun loadMorePosts() {
        if (_isLoadingMorePosts.value || !_hasMorePosts.value) return
        val currentPosts = (postsState.value as? UiState.Success)?.data.orEmpty()
        val cursorMillis = currentPosts.minOfOrNull { it.createdAtMillis } ?: return
        if (cursorMillis <= 0L) {
            _hasMorePosts.value = false
            return
        }
        viewModelScope.launch {
            _isLoadingMorePosts.value = true
            try {
                val pageSize = FirestoreSocialService.DEFAULT_POSTS_PAGE_SIZE
                val fetched = repository.fetchPostsAfter(
                    beforeCreatedAtMillis = cursorMillis,
                    limitCount = pageSize
                )
                val existingIds = currentPosts.mapTo(HashSet()) { it.id }
                val newUnique = fetched.filter { it.id !in existingIds && it.id !in _deletedPostIds.value }
                if (newUnique.isNotEmpty()) {
                    _pagedOlderPosts.value = _pagedOlderPosts.value + newUnique
                }
                if (fetched.size < pageSize.toInt() || newUnique.isEmpty()) {
                    _hasMorePosts.value = false
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showStatusBanner(e.localizedMessage ?: "Could not load older posts.")
            } finally {
                _isLoadingMorePosts.value = false
            }
        }
    }

    private fun prefetchPreviewComments(posts: List<SocialPost>) {
        if (commentObserverJobs.size >= 24) return
        posts.asSequence()
            .filter { it.commentCount > 0 && commentObserverJobs[it.id]?.isActive != true }
            .take((24 - commentObserverJobs.size).coerceAtLeast(0))
            .forEach { post ->
                observeCommentsForPost(post.id)
            }
    }

    fun observeCommentsForPost(postId: String) {
        if (commentObserverJobs[postId]?.isActive == true) return
        commentObserverJobs[postId] = viewModelScope.launch {
            repository.observeComments(postId)
                .catch { /* keep existing cached list if offline */ }
                .collect { comments ->
                    _commentsByPost.value = _commentsByPost.value + (postId to comments)
                }
        }
    }

    fun publishPostOrReel(
        imageUri: Uri,
        mediaType: SocialMediaType,
        caption: String,
        location: String,
        audioLabel: String,
        aspectRatio: Float,
        isVideo: Boolean = false,
        cropSpec: MediaCropSpec = MediaCropSpec(targetAspectRatio = aspectRatio),
        filter: PostFilter = PostFilter.NORMAL,
        taggedUsernames: List<String> = emptyList(),
        onPublished: () -> Unit
    ) {
        publishPostOrReel(
            imageUris = listOf(imageUri),
            mediaType = mediaType,
            caption = caption,
            location = location,
            audioLabel = audioLabel,
            aspectRatio = aspectRatio,
            isVideo = isVideo,
            cropSpec = cropSpec,
            filter = filter,
            taggedUsernames = taggedUsernames,
            onPublished = onPublished
        )
    }

    fun publishPostOrReel(
        imageUris: List<Uri>,
        mediaType: SocialMediaType,
        caption: String,
        location: String,
        audioLabel: String,
        aspectRatio: Float,
        isVideo: Boolean = false,
        cropSpec: MediaCropSpec = MediaCropSpec(targetAspectRatio = aspectRatio),
        filter: PostFilter = PostFilter.NORMAL,
        taggedUsernames: List<String> = emptyList(),
        onPublished: () -> Unit
    ) {
        if (_isPublishing.value || imageUris.isEmpty()) return
        viewModelScope.launch {
            _isPublishing.value = true
            _uploadProgress.value = 0.05f
            _actionError.value = null
            runCatching {
                repository.publishPostOrReel(
                    imageUris = imageUris,
                    mediaType = mediaType,
                    caption = caption,
                    location = location,
                    audioLabel = audioLabel,
                    aspectRatio = aspectRatio,
                    isVideo = isVideo,
                    cropSpec = cropSpec,
                    filter = filter,
                    taggedUsernames = taggedUsernames,
                    onProgress = { progress -> _uploadProgress.value = progress }
                )
            }.onSuccess {
                _isPublishing.value = false
                _uploadProgress.value = null
                showStatusBanner(
                    when {
                        mediaType == SocialMediaType.REEL -> "Reel shared to Esosa"
                        imageUris.size > 1 -> "Carousel post shared to Esosa"
                        else -> "Post shared to Esosa"
                    }
                )
                onPublished()
            }.onFailure { err ->
                _isPublishing.value = false
                _uploadProgress.value = null
                _actionError.value = err.localizedMessage ?: "Could not publish post."
            }
        }
    }

    fun publishStory(
        imageUri: Uri?,
        caption: String,
        isVideo: Boolean = false,
        cropSpec: MediaCropSpec = MediaCropSpec(targetAspectRatio = 0.75f),
        filter: PostFilter = PostFilter.NORMAL,
        onPublished: () -> Unit
    ) {
        if (_isPublishing.value) return
        viewModelScope.launch {
            _isPublishing.value = true
            _uploadProgress.value = if (imageUri != null) 0.05f else null
            _actionError.value = null
            runCatching {
                repository.publishStory(
                    imageUri = imageUri,
                    caption = caption,
                    isVideo = isVideo,
                    cropSpec = cropSpec,
                    filter = filter,
                    onProgress = { progress -> if (imageUri != null) _uploadProgress.value = progress }
                )
            }.onSuccess {
                _isPublishing.value = false
                _uploadProgress.value = null
                showStatusBanner("Added to Your Story")
                onPublished()
            }.onFailure { err ->
                _isPublishing.value = false
                _uploadProgress.value = null
                _actionError.value = err.localizedMessage ?: "Could not publish story."
            }
        }
    }

    fun toggleLike(post: SocialPost) {
        val uid = currentUserId
        if (uid.isNotBlank() && _pagedOlderPosts.value.any { it.id == post.id }) {
            val nextLikes = if (post.isLikedBy(uid)) {
                post.likedByUids.filterNot { it == uid }
            } else {
                (post.likedByUids + uid).distinct()
            }
            _pagedOlderPosts.value = _pagedOlderPosts.value.map {
                if (it.id == post.id) it.copy(likedByUids = nextLikes) else it
            }
        }
        viewModelScope.launch {
            runCatching { repository.toggleLike(post) }
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to update like." }
        }
    }

    fun likeOnly(post: SocialPost) {
        if (post.isLikedBy(currentUserId)) return
        toggleLike(post)
    }

    fun addComment(post: SocialPost, text: String) {
        if (text.isBlank()) return
        observeCommentsForPost(post.id)
        if (_pagedOlderPosts.value.any { it.id == post.id }) {
            _pagedOlderPosts.value = _pagedOlderPosts.value.map {
                if (it.id == post.id) it.copy(commentCount = it.commentCount + 1) else it
            }
        }
        viewModelScope.launch {
            runCatching { repository.addComment(post, text) }
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to post comment." }
        }
    }

    fun deleteComment(postId: String, commentId: String) {
        viewModelScope.launch {
            runCatching { repository.deleteComment(postId, commentId) }
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to delete comment." }
        }
    }

    fun toggleSave(postId: String) {
        val currentlySaved = savedPostIds.value.contains(postId)
        viewModelScope.launch {
            runCatching { repository.toggleSave(postId, currentlySaved) }
                .onSuccess {
                    showStatusBanner(if (currentlySaved) "Removed from Saved" else "Saved to your collection")
                }
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to update bookmark." }
        }
    }

    fun toggleFollow(targetUid: String, targetUsername: String) {
        if (targetUid.isBlank() || targetUid == currentUserId) return
        val currentlyFollowing = followEdges.value.any {
            it.followerId == currentUserId && it.targetUid == targetUid
        }
        viewModelScope.launch {
            runCatching {
                repository.toggleFollow(targetUid, targetUsername, currentlyFollowing)
            }.onFailure {
                _actionError.value = it.localizedMessage ?: "Failed to update follow status."
            }
        }
    }

    fun observeRepliesForStory(story: SocialStory) {
        if (story.id.isBlank() || storyReplyObserverJobs[story.id]?.isActive == true) return
        storyReplyObserverJobs[story.id] = viewModelScope.launch {
            repository.observeStoryReplies(story)
                .catch { /* keep cached replies */ }
                .collect { replies ->
                    _repliesByStory.value = _repliesByStory.value + (story.id to replies)
                }
        }
    }

    fun sendStoryReply(story: SocialStory, text: String, onSent: () -> Unit = {}) {
        val clean = text.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            runCatching { repository.sendStoryReply(story, clean) }
                .onSuccess {
                    showStatusBanner("Reply sent to @${story.authorUsername}")
                    onSent()
                }
                .onFailure {
                    _actionError.value = it.localizedMessage ?: "Failed to send story reply."
                }
        }
    }

    fun markStoryViewed(story: SocialStory) {
        viewModelScope.launch {
            runCatching { repository.markStoryViewed(story) }
        }
    }

    fun toggleStoryReaction(story: SocialStory, emoji: String) {
        val uid = currentUserId
        if (story.id.isBlank() || uid.isBlank()) return
        val wasSelected = story.hasReaction(uid, emoji)
        val optimisticNext = StoryReactions.toggle(story.reactions, uid, emoji)
        _optimisticStoryReactions.value = _optimisticStoryReactions.value + (story.id to optimisticNext)
        viewModelScope.launch {
            runCatching { repository.toggleStoryReaction(story, emoji) }
                .onSuccess {
                    if (!wasSelected) {
                        showStatusBanner("Reacted $emoji to @${story.authorUsername}'s story")
                    }
                    delay(400L)
                    _optimisticStoryReactions.value = _optimisticStoryReactions.value - story.id
                }
                .onFailure { err ->
                    _optimisticStoryReactions.value = _optimisticStoryReactions.value - story.id
                    _actionError.value = err.localizedMessage ?: "Failed to react to story."
                }
        }
    }

    fun deletePost(post: SocialPost) {
        viewModelScope.launch {
            runCatching { repository.deletePost(post) }
                .onSuccess {
                    _deletedPostIds.value = _deletedPostIds.value + post.id
                    _pagedOlderPosts.value = _pagedOlderPosts.value.filterNot { it.id == post.id }
                    showStatusBanner("Post deleted")
                }
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to delete post." }
        }
    }

    fun deleteStory(story: SocialStory) {
        viewModelScope.launch {
            runCatching { repository.deleteStory(story) }
                .onSuccess { showStatusBanner("Story deleted") }
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to delete story." }
        }
    }

    fun archiveStory(story: SocialStory) {
        if (story.id.isBlank() || story.authorId != currentUserId) return
        _optimisticArchivedStates.value = _optimisticArchivedStates.value + (story.id to true)
        viewModelScope.launch {
            runCatching { repository.setStoryArchived(story.id, true) }
                .onSuccess {
                    showStatusBanner("Story saved to Archive")
                    delay(400L)
                    _optimisticArchivedStates.value = _optimisticArchivedStates.value - story.id
                }
                .onFailure { err ->
                    _optimisticArchivedStates.value = _optimisticArchivedStates.value - story.id
                    _actionError.value = err.localizedMessage ?: "Failed to archive story."
                }
        }
    }

    fun unarchiveStory(story: SocialStory) {
        if (story.id.isBlank() || story.authorId != currentUserId) return
        if (story.isExpired()) {
            showStatusBanner("Stories older than 24 hours stay in Archive")
            return
        }
        _optimisticArchivedStates.value = _optimisticArchivedStates.value + (story.id to false)
        viewModelScope.launch {
            runCatching { repository.setStoryArchived(story.id, false) }
                .onSuccess {
                    showStatusBanner("Story restored to active stories")
                    delay(400L)
                    _optimisticArchivedStates.value = _optimisticArchivedStates.value - story.id
                }
                .onFailure { err ->
                    _optimisticArchivedStates.value = _optimisticArchivedStates.value - story.id
                    _actionError.value = err.localizedMessage ?: "Failed to restore story."
                }
        }
    }

    fun createHighlight(
        title: String,
        storyIds: List<String>,
        coverUrl: String? = null,
        onDone: () -> Unit = {}
    ) {
        if (storyIds.isEmpty()) return
        val cleanTitle = title.trim().ifBlank { "Highlight" }
        val resolvedCover = coverUrl?.trim().orEmpty()
        viewModelScope.launch {
            try {
                val created = repository.createHighlight(
                    title = cleanTitle,
                    coverUrl = resolvedCover,
                    storyIds = storyIds
                )
                _optimisticHighlights.value = (listOf(created) + _optimisticHighlights.value).distinctBy { it.id }
                showStatusBanner("Created highlight '$cleanTitle'")
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val fallbackId = "hl_${System.currentTimeMillis()}"
                val localHighlight = StoryHighlight(
                    id = fallbackId,
                    authorId = currentUserId,
                    title = cleanTitle,
                    coverUrl = resolvedCover,
                    storyIds = storyIds,
                    createdAtMillis = System.currentTimeMillis()
                )
                _optimisticHighlights.value = (listOf(localHighlight) + _optimisticHighlights.value).distinctBy { it.id }
                showStatusBanner("Created highlight '$cleanTitle'")
                onDone()
            }
        }
    }

    fun deleteHighlight(highlightId: String) {
        _deletedHighlightIds.value = _deletedHighlightIds.value + highlightId
        _optimisticHighlights.value = _optimisticHighlights.value.filterNot { it.id == highlightId }
        viewModelScope.launch {
            runCatching { repository.deleteHighlight(highlightId) }
                .onSuccess { showStatusBanner("Highlight deleted") }
        }
    }

    fun setModeratorAccess(isModerator: Boolean) {
        _isModeratorAccess.value = isModerator
    }

    fun syncAuthorProfileOnPosts(
        displayName: String,
        username: String,
        photoUrl: String
    ) {
        viewModelScope.launch {
            runCatching {
                repository.syncAuthorProfileAcrossContent(
                    displayName = displayName,
                    username = username,
                    photoUrl = photoUrl
                )
            }
        }
    }

    fun reportPost(
        post: SocialPost,
        reason: String,
        details: String,
        onSubmitted: () -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching {
                repository.submitPostReport(
                    post = post,
                    reason = reason,
                    details = details
                )
            }.onSuccess {
                showStatusBanner("Report sent to moderators. Thank you.")
                onSubmitted()
            }.onFailure { err ->
                _actionError.value = err.localizedMessage ?: "Failed to submit post report."
            }
        }
    }

    fun dismissPostReport(report: PostReport) {
        if (!_isModeratorAccess.value) return
        viewModelScope.launch {
            runCatching { repository.dismissPostReport(report.id) }
                .onSuccess { showStatusBanner("Report dismissed") }
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to dismiss report." }
        }
    }

    fun removeReportedPost(report: PostReport) {
        if (!_isModeratorAccess.value) return
        viewModelScope.launch {
            runCatching { repository.removeReportedPost(report) }
                .onSuccess {
                    _deletedPostIds.value = _deletedPostIds.value + report.postId
                    _pagedOlderPosts.value = _pagedOlderPosts.value.filterNot { it.id == report.postId }
                    showStatusBanner("Reported post removed")
                }
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to remove reported post." }
        }
    }

    private fun applyCurrentProfileOverlay(post: SocialPost, profile: UserProfile): SocialPost {
        val activeUid = profile.userId.ifBlank { currentUserId }
        if (activeUid.isBlank() || post.authorId != activeUid || activeUid == LocalProfilePreferences.LOCAL_USER_ID) {
            return post
        }
        val resolvedDisplayName = profile.displayName.trim().ifBlank { post.authorDisplayName }
        val resolvedHandle = SocialRepository.resolveUsername(
            preferredUsername = profile.username,
            displayName = resolvedDisplayName,
            email = profile.phoneOrEmail.takeIf { it.contains("@") },
            uid = activeUid
        )
        val resolvedPhotoUrl = profile.photoUrl.trim().ifBlank { post.authorPhotoUrl }
        return if (
            resolvedHandle == post.authorUsername &&
            resolvedDisplayName == post.authorDisplayName &&
            resolvedPhotoUrl == post.authorPhotoUrl
        ) {
            post
        } else {
            post.copy(
                authorUsername = resolvedHandle,
                authorDisplayName = resolvedDisplayName,
                authorPhotoUrl = resolvedPhotoUrl
            )
        }
    }

    private fun applyCurrentProfileOverlay(story: SocialStory, profile: UserProfile): SocialStory {
        val activeUid = profile.userId.ifBlank { currentUserId }
        if (activeUid.isBlank() || story.authorId != activeUid || activeUid == LocalProfilePreferences.LOCAL_USER_ID) {
            return story
        }
        val resolvedDisplayName = profile.displayName.trim()
        val resolvedHandle = SocialRepository.resolveUsername(
            preferredUsername = profile.username,
            displayName = resolvedDisplayName,
            email = profile.phoneOrEmail.takeIf { it.contains("@") },
            uid = activeUid
        )
        val resolvedPhotoUrl = profile.photoUrl.trim().ifBlank { story.authorPhotoUrl }
        return if (resolvedHandle == story.authorUsername && resolvedPhotoUrl == story.authorPhotoUrl) {
            story
        } else {
            story.copy(
                authorUsername = resolvedHandle,
                authorPhotoUrl = resolvedPhotoUrl
            )
        }
    }

    fun showStatusBanner(message: String) {
        _statusBanner.value = message
        viewModelScope.launch {
            delay(2600L)
            if (_statusBanner.value == message) {
                _statusBanner.value = null
            }
        }
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun clearError() {
        _actionError.value = null
    }
}
