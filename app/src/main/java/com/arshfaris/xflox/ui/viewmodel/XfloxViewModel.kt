package com.arshfaris.xflox.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arshfaris.xflox.ai.XaiSupportService
import com.arshfaris.xflox.ai.XfloxAiToolsService
import com.arshfaris.xflox.config.AppConfig
import com.arshfaris.xflox.data.MusicAttachment
import com.arshfaris.xflox.data.ResolvedMusicAttachment
import com.arshfaris.xflox.data.ScheduledMessagesStore
import com.arshfaris.xflox.data.SupabaseAuthService
import com.arshfaris.xflox.data.SupabaseRealtimeService
import com.arshfaris.xflox.data.SupabaseStorageService
import com.arshfaris.xflox.data.UserPreferencesStore
import com.arshfaris.xflox.data.XfloxRepository
import com.arshfaris.xflox.media.ImageCompressionUtils
import com.arshfaris.xflox.model.AdNetworkType
import com.arshfaris.xflox.model.AdminDashboardSnapshot
import com.arshfaris.xflox.model.AppNotification
import com.arshfaris.xflox.model.UsernameQuotaManager
import com.arshfaris.xflox.model.AppUpdateConfig
import com.arshfaris.xflox.model.CallSession
import com.arshfaris.xflox.model.ChatMessage
import com.arshfaris.xflox.model.ChatSettings
import com.arshfaris.xflox.model.ChatVaultState
import com.arshfaris.xflox.model.ContactEdgeColorPreset
import com.arshfaris.xflox.model.ContactVibrationPreset
import com.arshfaris.xflox.model.FeedPost
import com.arshfaris.xflox.model.FollowStatus
import com.arshfaris.xflox.model.IntruderEvent
import com.arshfaris.xflox.model.LiveRoom
import com.arshfaris.xflox.model.MyAppListing
import com.arshfaris.xflox.model.ReelComment
import com.arshfaris.xflox.model.ReelItem
import com.arshfaris.xflox.model.SavedCollectionItem
import com.arshfaris.xflox.model.ScheduledMessageRecord
import com.arshfaris.xflox.model.SecretMediaVaultState
import com.arshfaris.xflox.model.SecurityQuestionRecord
import com.arshfaris.xflox.model.StoryItem
import com.arshfaris.xflox.model.SupportChatMessage
import com.arshfaris.xflox.model.SupportThreadSummary
import com.arshfaris.xflox.model.SupportTicket
import com.arshfaris.xflox.model.UserAppPreferences
import com.arshfaris.xflox.model.UserProfile
import com.arshfaris.xflox.model.VaultRecoveryPayload
import com.arshfaris.xflox.model.XaiChatMessage
import com.arshfaris.xflox.model.XaiModelOption
import com.arshfaris.xflox.model.XaiUsageQuota
import com.arshfaris.xflox.model.computeChatId
import com.arshfaris.xflox.model.formatCompactCount
import com.arshfaris.xflox.notifications.CallRingtoneManager
import com.arshfaris.xflox.notifications.IncomingCallForegroundService
import com.arshfaris.xflox.notifications.NotificationHelper
import com.arshfaris.xflox.rtc.AgoraCallManager
import com.arshfaris.xflox.security.ChatVaultStore
import com.arshfaris.xflox.security.SecretMediaVaultStore
import com.arshfaris.xflox.security.VaultCryptoHelper
import com.arshfaris.xflox.sync.NetworkConnectivityMonitor
import com.arshfaris.xflox.sync.NetworkGenerationTier
import com.arshfaris.xflox.sync.OfflineSyncQueue
import com.arshfaris.xflox.sync.PendingOutboundMessage
import com.arshfaris.xflox.sync.StreamingProfile
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface UsernameCheckStatus {
    data object Idle : UsernameCheckStatus
    data object Checking : UsernameCheckStatus
    data object Available : UsernameCheckStatus
    data object Taken : UsernameCheckStatus
    data class Invalid(val reason: String) : UsernameCheckStatus
}

data class SecurityQuestionDraft(
    val id: String = UUID.randomUUID().toString(),
    val question: String,
    val plainAnswer: String
)

data class VaultUnlockOutcome(
    val success: Boolean,
    val failedAttempts: Int = 0,
    val shouldCaptureIntruderSelfie: Boolean = false,
    val isDecoy: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class XfloxViewModel(
    private val repository: XfloxRepository,
    private val storageService: SupabaseStorageService,
    private val preferencesStore: UserPreferencesStore,
    private val chatVaultStore: ChatVaultStore,
    private val xaiSupportService: XaiSupportService,
    val agoraCallManager: AgoraCallManager,
    val currentUserId: String,
    firebaseUser: FirebaseUser?,
    private val initialDisplayName: String = "",
    private val initialUsername: String = "",
    private val initialEmail: String = "",
    private val appContext: Context? = null,
    private val networkMonitor: NetworkConnectivityMonitor? = null,
    private val offlineSyncQueue: OfflineSyncQueue? = null,
    private val aiToolsService: XfloxAiToolsService = XfloxAiToolsService(),
    private val secretMediaVaultStore: SecretMediaVaultStore? = appContext?.let(::SecretMediaVaultStore),
    private val scheduledMessagesStore: ScheduledMessagesStore? = appContext?.let(::ScheduledMessagesStore),
    private val supabaseRealtime: SupabaseRealtimeService? = appContext?.let(::SupabaseRealtimeService)
) : ViewModel() {

    private val sessionEmail: String = firebaseUser?.email ?: initialEmail

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _selectedAdNetwork = MutableStateFlow(AdNetworkType.ADMOB)
    val selectedAdNetwork: StateFlow<AdNetworkType> = _selectedAdNetwork.asStateFlow()

    val isOnline: StateFlow<Boolean> = networkMonitor?.isOnline
        ?: MutableStateFlow(true).asStateFlow()

    val networkTier: StateFlow<NetworkGenerationTier> = networkMonitor?.networkTier
        ?: MutableStateFlow(NetworkGenerationTier.WIFI).asStateFlow()

    val streamingProfile: StateFlow<StreamingProfile> = networkMonitor?.streamingProfile
        ?: MutableStateFlow(StreamingProfile.forTier(NetworkGenerationTier.WIFI)).asStateFlow()

    val pendingQueueCount: StateFlow<Int> = offlineSyncQueue
        ?.observeQueue(currentUserId)
        ?.map { it.size }
        ?.catch { emit(0) }
        ?.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)
        ?: MutableStateFlow(0).asStateFlow()

    val missedCalls: StateFlow<List<CallSession>> =
        repository.observeMissedCalls(currentUserId).catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val seenMessageIds = mutableSetOf<String>()
    private val seenMissedCallIds = mutableSetOf<String>()
    private val seenNotificationIds = mutableSetOf<String>()
    private var initialFollowersSnapshotLoaded = false
    private var knownFollowerIds = mutableSetOf<String>()
    private var lastAlertedCallId: String? = null
    private var chatAlertJobs = mutableMapOf<String, Job>()
    private var sessionStartedAtMs: Long = System.currentTimeMillis()
    private var wasOffline = false

    val isSupabaseRealtimeConnected: StateFlow<Boolean> =
        supabaseRealtime?.isRealtimeConnected ?: MutableStateFlow(false).asStateFlow()

    val socialNotifications: StateFlow<List<AppNotification>> =
        supabaseRealtime?.notificationsFlow ?: MutableStateFlow(emptyList<AppNotification>()).asStateFlow()

    val adminSnapshot: StateFlow<AdminDashboardSnapshot> =
        supabaseRealtime?.adminSnapshotFlow ?: MutableStateFlow(AdminDashboardSnapshot()).asStateFlow()

    val bannedForceLogoutMessage: StateFlow<String?> =
        supabaseRealtime?.bannedLogoutEvent ?: MutableStateFlow<String?>(null).asStateFlow()

    private val _banUpdatingUids = MutableStateFlow<Set<String>>(emptySet())
    val banUpdatingUids: StateFlow<Set<String>> = _banUpdatingUids.asStateFlow()

    val userFollowerCounts: StateFlow<Map<String, Int>> =
        supabaseRealtime?.followerCountsMapFlow ?: MutableStateFlow(emptyMap<String, Int>()).asStateFlow()

    private val _followerCountUpdatingUids = MutableStateFlow<Set<String>>(emptySet())
    val followerCountUpdatingUids: StateFlow<Set<String>> = _followerCountUpdatingUids.asStateFlow()

    private val _activeChatPeerUid = MutableStateFlow<String?>(null)
    val activeChatPeerUid: StateFlow<String?> = _activeChatPeerUid.asStateFlow()

    private val _activeCallId = MutableStateFlow<String?>(null)
    private val _activeSupportThreadUid = MutableStateFlow(currentUserId)
    val activeSupportThreadUid: StateFlow<String> = _activeSupportThreadUid.asStateFlow()

    private val _usernameCheckStatus = MutableStateFlow<UsernameCheckStatus>(UsernameCheckStatus.Idle)
    val usernameCheckStatus: StateFlow<UsernameCheckStatus> = _usernameCheckStatus.asStateFlow()
    private var usernameCheckJob: Job? = null
    private var userSearchJob: Job? = null

    private val _xaiMessages = MutableStateFlow(
        listOf(
            XaiChatMessage(
                id = "xai_welcome",
                isFromUser = false,
                text = "Hi! I'm XAI, your X Flox AI Assistant. Ask any question, tap + to upload a photo or video to edit/analyze, or tap the Mic to speak! You get 5 free AI photo edits/generations & 2 free AI video edits/generations."
            )
        )
    )
    val xaiMessages: StateFlow<List<XaiChatMessage>> = _xaiMessages.asStateFlow()

    private val _xaiStreaming = MutableStateFlow(false)
    val xaiStreaming: StateFlow<Boolean> = _xaiStreaming.asStateFlow()

    private val _selectedXaiModel = MutableStateFlow(XaiModelOption.PRO_HELIUM)
    val selectedXaiModel: StateFlow<XaiModelOption> = _selectedXaiModel.asStateFlow()

    fun selectXaiModel(model: XaiModelOption) {
        _selectedXaiModel.value = model
    }

    val recentSearches: StateFlow<List<String>> =
        preferencesStore.recentSearches
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun saveRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        viewModelScope.launch {
            preferencesStore.saveRecentSearch(clean)
        }
    }

    fun removeRecentSearch(query: String) {
        viewModelScope.launch {
            preferencesStore.removeRecentSearch(query)
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            preferencesStore.clearRecentSearches()
        }
    }

    private val _xaiPendingAdGateForVideo = MutableStateFlow<Boolean?>(null)
    val xaiPendingAdGateForVideo: StateFlow<Boolean?> = _xaiPendingAdGateForVideo.asStateFlow()

    private val defaultSessionProfile = UserProfile(
        uid = currentUserId,
        displayName = firebaseUser?.displayName?.takeIf { it.isNotBlank() } ?: initialDisplayName,
        handle = initialUsername.trim().removePrefix("@"),
        email = sessionEmail,
        photoUrl = firebaseUser?.photoUrl?.toString().orEmpty(),
        shortCode = "XF-${kotlin.math.abs(currentUserId.hashCode()) % 9000 + 1000}"
    )

    val preferences: StateFlow<UserAppPreferences> = preferencesStore.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserAppPreferences())

    private val _isVaultUnlocked = MutableStateFlow(false)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked.asStateFlow()

    private val _isDecoyVaultMode = MutableStateFlow(false)
    val isDecoyVaultMode: StateFlow<Boolean> = _isDecoyVaultMode.asStateFlow()

    private val _ownerReverifyNonce = MutableStateFlow(0)
    val ownerReverifyNonce: StateFlow<Int> = _ownerReverifyNonce.asStateFlow()

    private val flushingScheduledIds = mutableSetOf<String>()

    val scheduledMessages: StateFlow<List<ScheduledMessageRecord>> =
        scheduledMessagesStore?.observeScheduled(currentUserId)
            ?.catch { emit(emptyList()) }
            ?.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
            ?: MutableStateFlow<List<ScheduledMessageRecord>>(emptyList()).asStateFlow()

    val liveRooms: StateFlow<List<LiveRoom>> =
        repository.observeLiveRooms().catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _activeLiveRoomId = MutableStateFlow<String?>(null)
    val activeLiveRoomId: StateFlow<String?> = _activeLiveRoomId.asStateFlow()

    val activeLiveRoom: StateFlow<LiveRoom?> =
        _activeLiveRoomId
            .flatMapLatest { roomId ->
                if (roomId.isNullOrBlank()) flowOf(null)
                else repository.observeLiveRoom(roomId).catch { emit(null) }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val vaultState: StateFlow<ChatVaultState> = combine(
        chatVaultStore.observeVault(currentUserId),
        repository.observeVaultRecovery(currentUserId).catch { emit(VaultRecoveryPayload()) }
    ) { local, remote ->
        val mergedQuestions = if (local.securityQuestions.isNotEmpty()) {
            local.securityQuestions
        } else {
            remote.questions
        }
        local.copy(
            securityQuestions = mergedQuestions,
            isConfigured = local.isConfigured || mergedQuestions.isNotEmpty()
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ChatVaultState())

    val secretMediaVaultState: StateFlow<SecretMediaVaultState> =
        secretMediaVaultStore?.observeVault(currentUserId)
            ?.catch { emit(SecretMediaVaultState()) }
            ?.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SecretMediaVaultState())
            ?: MutableStateFlow(SecretMediaVaultState()).asStateFlow()

    val appUpdateConfig: StateFlow<AppUpdateConfig> =
        repository.observeAppUpdateConfig().catch { emit(AppUpdateConfig()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppUpdateConfig())

    val users: StateFlow<List<UserProfile>> = combine(
        repository.observeUsers().catch { emit(emptyList()) },
        supabaseRealtime?.profilesFlow ?: flowOf(emptyList())
    ) { rtdbUsers, sbUsers ->
        val rawMerged = if (sbUsers.isEmpty()) {
            rtdbUsers
        } else {
            val merged = linkedMapOf<String, UserProfile>()
            rtdbUsers.forEach { merged[it.uid] = it }
            sbUsers.forEach { sb ->
                val prev = merged[sb.uid]
                merged[sb.uid] = if (prev == null) sb else sb.copy(
                    photoUrl = sb.photoUrl.ifBlank { prev.photoUrl },
                    bio = sb.bio.ifBlank { prev.bio },
                    email = sb.email.ifBlank { prev.email }
                )
            }
            merged.values.sortedByDescending { it.updatedAt }
        }
        // Strict Gmail privacy: strip email for every user except the signed-in owner.
        rawMerged.map { profile ->
            if (profile.uid == currentUserId) profile else profile.copy(email = "")
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val chatPeers: StateFlow<List<UserProfile>> = users

    private val _pendingFollowingOverrides = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val _pendingBlockOverrides = MutableStateFlow<Map<String, Boolean>>(emptyMap())

    val followers: StateFlow<Set<String>> = combine(
        repository.observeFollowers(currentUserId).catch { emit(emptySet()) },
        supabaseRealtime?.followersFlow ?: flowOf(emptySet())
    ) { rtdbFollowers, sbFollowers ->
        if (supabaseRealtime?.isReady() == true) sbFollowers else (rtdbFollowers + sbFollowers)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val following: StateFlow<Set<String>> = combine(
        repository.observeFollowing(currentUserId).catch { emit(emptySet()) },
        supabaseRealtime?.followingFlow ?: flowOf(emptySet()),
        _pendingFollowingOverrides
    ) { rtdbFollowing, sbFollowing, overrides ->
        val base = if (supabaseRealtime?.isReady() == true) sbFollowing else (rtdbFollowing + sbFollowing)
        val merged = base.toMutableSet()
        overrides.forEach { (uid, shouldFollow) ->
            if (shouldFollow) merged.add(uid) else merged.remove(uid)
        }
        merged.toSet()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val blockedUsers: StateFlow<Set<String>> = combine(
        repository.observeBlockedUsers(currentUserId).catch { emit(emptySet()) },
        supabaseRealtime?.blockedByMeFlow ?: flowOf(emptySet()),
        _pendingBlockOverrides
    ) { rtdbBlocked, sbBlocked, overrides ->
        val base = if (supabaseRealtime?.isReady() == true) sbBlocked else (rtdbBlocked + sbBlocked)
        val merged = base.toMutableSet()
        overrides.forEach { (uid, isBlocked) ->
            if (isBlocked) merged.add(uid) else merged.remove(uid)
        }
        merged.toSet()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val closeFriends: StateFlow<Set<String>> =
        repository.observeCloseFriends(currentUserId).catch { emit(emptySet()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val closeFriendAuthorsForMe: StateFlow<Set<String>> =
        repository.observeCloseFriendAuthorsForMe(currentUserId).catch { emit(emptySet()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val savedItems: StateFlow<Map<String, SavedCollectionItem>> =
        repository.observeSavedItems(currentUserId).catch { emit(emptyMap()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    private val _isGeneratingCaption = MutableStateFlow(false)
    val isGeneratingCaption: StateFlow<Boolean> = _isGeneratingCaption.asStateFlow()

    private val _messageTranslations = MutableStateFlow<Map<String, String>>(emptyMap())
    val messageTranslations: StateFlow<Map<String, String>> = _messageTranslations.asStateFlow()

    private val _translatingMessageId = MutableStateFlow<String?>(null)
    val translatingMessageId: StateFlow<String?> = _translatingMessageId.asStateFlow()

    private val _voiceTranscripts = MutableStateFlow<Map<String, String>>(emptyMap())
    val voiceTranscripts: StateFlow<Map<String, String>> = _voiceTranscripts.asStateFlow()

    private val _transcribingMessageId = MutableStateFlow<String?>(null)
    val transcribingMessageId: StateFlow<String?> = _transcribingMessageId.asStateFlow()

    private val _smartReplies = MutableStateFlow<List<String>>(emptyList())
    val smartReplies: StateFlow<List<String>> = _smartReplies.asStateFlow()

    private val _isLoadingSmartReplies = MutableStateFlow(false)
    val isLoadingSmartReplies: StateFlow<Boolean> = _isLoadingSmartReplies.asStateFlow()

    val reels: StateFlow<List<ReelItem>> = combine<List<ReelItem>, List<ReelItem>, List<ReelItem>>(
        repository.observeReels().catch { emit(emptyList()) },
        supabaseRealtime?.reelsFlow ?: flowOf<List<ReelItem>>(emptyList())
    ) { rtdbReels, sbReels ->
        val merged = linkedMapOf<String, ReelItem>()
        rtdbReels.forEach { merged[it.id] = it }
        sbReels.forEach { sb ->
            val prev = merged[sb.id]
            merged[sb.id] = if (prev == null) sb else sb.copy(likes = prev.likes + sb.likes)
        }
        merged.values.sortedByDescending { it.createdAt }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val feedPosts: StateFlow<List<FeedPost>> = combine<List<FeedPost>, List<FeedPost>, List<FeedPost>>(
        repository.observeFeedPosts().catch { emit(emptyList()) },
        supabaseRealtime?.postsFlow ?: flowOf<List<FeedPost>>(emptyList())
    ) { rtdbPosts, sbPosts ->
        val merged = linkedMapOf<String, FeedPost>()
        rtdbPosts.forEach { merged[it.id] = it }
        sbPosts.forEach { sb ->
            val prev = merged[sb.id]
            merged[sb.id] = if (prev == null) sb else sb.copy(likes = prev.likes + sb.likes)
        }
        merged.values.sortedByDescending { it.createdAt }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val stories: StateFlow<List<StoryItem>> =
        combine<List<StoryItem>, List<StoryItem>, Set<String>, List<StoryItem>>(
            repository.observeActiveStories().catch { emit(emptyList()) },
            supabaseRealtime?.storiesFlow ?: flowOf<List<StoryItem>>(emptyList()),
            closeFriendAuthorsForMe
        ) { rtdbStories, sbStories, allowedAuthors ->
            val now = System.currentTimeMillis()
            val merged = linkedMapOf<String, StoryItem>()
            rtdbStories.forEach { merged[it.id] = it }
            sbStories.forEach { sb ->
                val prev = merged[sb.id]
                merged[sb.id] = if (prev == null) sb else sb.copy(viewers = prev.viewers + sb.viewers)
            }
            merged.values.filter { story ->
                story.expiresAt > now &&
                    (story.audience != "CLOSE_FRIENDS" ||
                        story.authorUid == currentUserId ||
                        story.authorUid in allowedAuthors)
            }.sortedByDescending { it.createdAt }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _remoteFeedMyApps = MutableStateFlow<List<MyAppListing>>(emptyList())
    private val _latestMyAppsFeedUrl = MutableStateFlow("")
    private val _isRefreshingMyApps = MutableStateFlow(false)
    val isRefreshingMyApps: StateFlow<Boolean> = _isRefreshingMyApps.asStateFlow()

    val myApps: StateFlow<List<MyAppListing>> = combine<List<MyAppListing>, List<MyAppListing>, List<MyAppListing>, List<MyAppListing>>(
        repository.observeMyApps().catch { emit(emptyList()) },
        supabaseRealtime?.myAppsFlow ?: flowOf<List<MyAppListing>>(emptyList()),
        _remoteFeedMyApps
    ) { rtdbApps, sbApps, feedApps ->
        val merged = linkedMapOf<String, MyAppListing>()
        (rtdbApps + sbApps + feedApps).forEach { app ->
            val key = app.packageName.ifBlank { app.id.ifBlank { app.name } }
            val existing = merged[key]
            if (existing == null || app.updatedAt >= existing.updatedAt) {
                merged[key] = app
            }
        }
        merged.values.sortedByDescending { it.updatedAt }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val incomingCall: StateFlow<CallSession?> =
        repository.observeIncomingCalls(currentUserId).catch { emit(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val activeCall: StateFlow<CallSession?> =
        _activeCallId
            .flatMapLatest { callId ->
                if (callId.isNullOrBlank()) flowOf(null)
                else repository.observeCallSession(callId).catch { emit(null) }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val currentUserProfile: StateFlow<UserProfile> =
        combine(users) { array ->
            val list = array[0]
            list.firstOrNull { it.uid == currentUserId } ?: defaultSessionProfile
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), defaultSessionProfile)

    val xaiQuota: StateFlow<XaiUsageQuota> =
        combine(
            preferencesStore.observeXaiQuota(currentUserId),
            currentUserProfile
        ) { local, profile ->
            local.copy(
                freePhotosUsed = maxOf(local.freePhotosUsed, profile.aiImagesUsed),
                freePhotoLimit = 5
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), XaiUsageQuota())

    val isAdminUser: StateFlow<Boolean> =
        currentUserProfile
            .map { AppConfig.isStrictStoreAdmin(sessionEmail) }
            .distinctUntilChanged()
            .onEach { admin ->
                repository.setActiveUserIsAdmin(admin)
                supabaseRealtime?.setCurrentUserIsAdmin(admin)
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5000L),
                AppConfig.isStrictStoreAdmin(sessionEmail)
            )

    val supportTickets: StateFlow<List<SupportTicket>> =
        repository.observeUserSupportTickets(currentUserId).catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val supportChatMessages: StateFlow<List<SupportChatMessage>> =
        _activeSupportThreadUid
            .flatMapLatest { uid ->
                repository.observeSupportChat(uid).catch { emit(emptyList()) }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val allAdminTickets: StateFlow<List<SupportTicket>> =
        isAdminUser
            .flatMapLatest { admin ->
                if (admin) {
                    repository.observeAllSupportTickets().catch { emit(emptyList()) }
                } else {
                    flowOf(emptyList())
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val allSupportThreads: StateFlow<List<SupportThreadSummary>> =
        isAdminUser
            .flatMapLatest { admin ->
                if (admin) {
                    combine(
                        repository.observeAllSupportChats().catch { emit(emptyMap()) },
                        users
                    ) { chatMap, userList ->
                        val userByUid = userList.associateBy { it.uid }
                        chatMap.map { (uid, msgs) ->
                            val user = userByUid[uid]
                            val last = msgs.lastOrNull()
                            SupportThreadSummary(
                                userUid = uid,
                                displayName = user?.displayName?.ifBlank { last?.senderName }
                                    ?: last?.senderName?.ifBlank { uid.take(10) } ?: uid.take(10),
                                handle = (user?.handle ?: last?.senderHandle.orEmpty()).trim().removePrefix("@"),
                                email = "",
                                isSuspended = user?.isSuspended ?: false,
                                lastMessage = last?.text?.ifBlank { if (last.attachmentUrl.isNotBlank()) "Sent an image" else "" }
                                    .orEmpty(),
                                updatedAt = last?.createdAt ?: 0L,
                                messages = msgs
                            )
                        }.sortedByDescending { it.updatedAt }
                    }
                } else {
                    flowOf(emptyList())
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeMessages: StateFlow<List<ChatMessage>> =
        _activeChatPeerUid
            .flatMapLatest { peerUid ->
                if (peerUid.isNullOrBlank()) {
                    flowOf(emptyList())
                } else {
                    val chatId = computeChatId(currentUserId, peerUid)
                    val rtdbFlow = repository.observeMessages(chatId).catch { emit(emptyList()) }
                    val sbFlow = supabaseRealtime?.observeMessages(chatId)?.catch { emit(emptyList()) }
                        ?: flowOf(emptyList())
                    combine(rtdbFlow, sbFlow) { rtdbMsgs, sbMsgs ->
                        if (sbMsgs.isEmpty()) {
                            rtdbMsgs
                        } else if (supabaseRealtime?.isReady() == true) {
                            val byId = linkedMapOf<String, ChatMessage>()
                            rtdbMsgs.forEach { byId[it.id] = it }
                            sbMsgs.forEach { byId[it.id] = it }
                            byId.values.sortedBy { it.createdAt }
                        } else {
                            rtdbMsgs
                        }
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myActiveChatSettings: StateFlow<ChatSettings> =
        _activeChatPeerUid
            .flatMapLatest { peerUid ->
                if (peerUid.isNullOrBlank()) flowOf(ChatSettings(uid = currentUserId))
                else repository.observeChatSettings(computeChatId(currentUserId, peerUid), currentUserId)
                    .catch { emit(ChatSettings(uid = currentUserId)) }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ChatSettings(uid = currentUserId))

    val peerActiveChatSettings: StateFlow<ChatSettings> =
        _activeChatPeerUid
            .flatMapLatest { peerUid ->
                if (peerUid.isNullOrBlank()) flowOf(ChatSettings())
                else repository.observeChatSettings(computeChatId(currentUserId, peerUid), peerUid)
                    .catch { emit(ChatSettings(uid = peerUid)) }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ChatSettings())

    val blockedByActivePeer: StateFlow<Boolean> =
        _activeChatPeerUid
            .flatMapLatest { peerUid ->
                if (peerUid.isNullOrBlank()) {
                    flowOf(false)
                } else {
                    combine(
                        repository.observeBlockedByPeer(currentUserId, peerUid).catch { emit(false) },
                        supabaseRealtime?.blockedMeFlow ?: flowOf(emptySet())
                    ) { rtdbBlocked, sbBlockedMe ->
                        rtdbBlocked || peerUid in sbBlockedMe
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
    val nowMillis: StateFlow<Long> = _nowMillis.asStateFlow()

    init {
        repository.setActiveSession(currentUserId, sessionEmail)
        networkMonitor?.start()
        supabaseRealtime?.start(
            userId = currentUserId,
            displayName = initialDisplayName,
            username = initialUsername,
            email = sessionEmail,
            photoUrl = firebaseUser?.photoUrl?.toString().orEmpty()
        )
        supabaseRealtime?.let { sb ->
            com.arshfaris.xflox.data.AppPresenceTracker.bind(currentUserId) { uid, online ->
                sb.updatePresence(uid, online)
            }
        }
        viewModelScope.launch {
            if (firebaseUser != null) {
                repository.ensureCurrentUserProfile(firebaseUser)
            }
            repository.ensureSupabaseUserProfile(
                supabaseUserId = currentUserId,
                displayName = initialDisplayName,
                username = initialUsername,
                email = sessionEmail,
                photoUrl = firebaseUser?.photoUrl?.toString().orEmpty()
            )
            syncFcmToken()
        }
        viewModelScope.launch {
            repository.observeMyAppsFeedUrl()
                .catch { emit("") }
                .collect { url ->
                    _latestMyAppsFeedUrl.value = url
                    if (url.isNotBlank()) {
                        _remoteFeedMyApps.value = repository.fetchMyAppsFromJsonUrl(url)
                    }
                }
        }
        // Real-time Supabase follow/follow-back notifications -> Status Bar + In-App Alert
        supabaseRealtime?.let { sb ->
            viewModelScope.launch {
                sb.newNotificationEvents.collect { notif ->
                    if (!seenNotificationIds.add(notif.id)) return@collect
                    val ctx = appContext ?: return@collect
                    if (notif.type == "follow" || notif.type == "follow_back") {
                        NotificationHelper.showFollowNotification(
                            context = ctx,
                            actorUid = notif.actorUid,
                            actorName = notif.actorName.ifBlank { resolvePeerProfile(notif.actorUid).displayName },
                            actorHandle = notif.actorHandle.ifBlank { resolvePeerProfile(notif.actorUid).handle },
                            isFollowBack = notif.type == "follow_back"
                        )
                    }
                }
            }
            viewModelScope.launch {
                sb.incomingMessageEvents.collect { msg ->
                    if (msg.senderUid == currentUserId || msg.id.isBlank()) return@collect
                    if (!seenMessageIds.add(msg.id)) return@collect
                    val isFresh = msg.createdAt >= sessionStartedAtMs - 4_000L
                    val chatNotOpen = _activeChatPeerUid.value != msg.senderUid
                    if (isFresh && chatNotOpen) {
                        val ctx = appContext ?: return@collect
                        val senderName = resolvePeerProfile(msg.senderUid).displayName
                        NotificationHelper.showMessageNotification(
                            context = ctx,
                            peerUid = msg.senderUid,
                            senderName = senderName,
                            messageText = msg.text
                        )
                    }
                }
            }
        }
        // Fallback real-time follower diff -> guarantees status-bar follow alert even if trigger hasn't fired yet
        viewModelScope.launch {
            followers.collect { latestFollowers ->
                if (!initialFollowersSnapshotLoaded) {
                    knownFollowerIds.addAll(latestFollowers)
                    initialFollowersSnapshotLoaded = true
                    return@collect
                }
                val newlyAdded = latestFollowers - knownFollowerIds
                knownFollowerIds.clear()
                knownFollowerIds.addAll(latestFollowers)
                val ctx = appContext ?: return@collect
                newlyAdded.forEach { actorUid ->
                    if (actorUid == currentUserId || actorUid.isBlank()) return@forEach
                    val dedupKey = "follow_diff_$actorUid"
                    if (!seenNotificationIds.add(dedupKey)) return@forEach
                    val actorProfile = resolvePeerProfile(actorUid)
                    val isFollowBack = actorUid in following.value
                    NotificationHelper.showFollowNotification(
                        context = ctx,
                        actorUid = actorUid,
                        actorName = actorProfile.displayName,
                        actorHandle = actorProfile.handle,
                        isFollowBack = isFollowBack
                    )
                }
            }
        }
        // Auto-flush offline queue & re-sync FCM token immediately when internet returns
        viewModelScope.launch {
            isOnline.collect { online ->
                if (!online) {
                    wasOffline = true
                } else {
                    flushPendingOfflineMessages(showSyncBanner = wasOffline)
                    if (wasOffline) {
                        syncFcmToken()
                        supabaseRealtime?.refreshAllSocialState()
                    }
                    wasOffline = false
                }
            }
        }
        // Start/stop looping ringtone, vibration & lock-screen Full-Screen Intent on incoming calls
        viewModelScope.launch {
            incomingCall.collect { ringing ->
                val ctx = appContext ?: return@collect
                if (ringing != null && _activeCallId.value == null) {
                    if (lastAlertedCallId != ringing.callId) {
                        lastAlertedCallId = ringing.callId
                        IncomingCallForegroundService.startIncoming(
                            context = ctx,
                            callId = ringing.callId,
                            callerUid = ringing.callerUid,
                            calleeUid = ringing.calleeUid,
                            callerName = ringing.callerName,
                            callerPhotoUrl = ringing.callerPhotoUrl,
                            isVideo = ringing.videoCall
                        )
                    }
                } else if (lastAlertedCallId != null) {
                    lastAlertedCallId = null
                    IncomingCallForegroundService.stop(ctx)
                }
            }
        }
        // Notify user immediately about newly arrived missed calls & log them in chat history
        viewModelScope.launch {
            missedCalls.collect { list ->
                val ctx = appContext ?: return@collect
                for (missed in list) {
                    if (missed.createdAt >= sessionStartedAtMs - 86_400_000L && seenMissedCallIds.add(missed.callId)) {
                        runCatching {
                            supabaseRealtime?.logMissedCallMessage(
                                callId = missed.callId,
                                callerUid = missed.callerUid,
                                calleeUid = missed.calleeUid,
                                isVideo = missed.videoCall
                            )
                        }
                        if (missed.createdAt >= sessionStartedAtMs - 5_000L) {
                            NotificationHelper.showMissedCallNotification(
                                context = ctx,
                                callId = missed.callId,
                                callerUid = missed.callerUid,
                                callerName = missed.callerName,
                                isVideo = missed.videoCall
                            )
                        }
                    }
                }
            }
        }
        // Watch mutual follow chats for new incoming messages -> chime "ton-ton" + notification
        viewModelScope.launch {
            combine(followers, following) { fIn, fOut -> fIn intersect fOut }
                .collect { mutualPeers ->
                    val removed = chatAlertJobs.keys - mutualPeers
                    removed.forEach { peer ->
                        chatAlertJobs.remove(peer)?.cancel()
                    }
                    mutualPeers.forEach { peerUid ->
                        if (peerUid !in chatAlertJobs) {
                            val chatId = computeChatId(currentUserId, peerUid)
                            val job = viewModelScope.launch {
                                repository.observeLatestMessageForChat(chatId)
                                    .catch { }
                                    .collect { msg ->
                                        if (msg == null || msg.id.isBlank()) return@collect
                                        if (msg.imageUrl.isNotBlank() || msg.videoUrl.isNotBlank()) {
                                            mirrorChatMessageMedia(chatId, msg)
                                        }
                                        if (!seenMessageIds.add(msg.id)) return@collect
                                        val isIncoming = msg.senderUid != currentUserId
                                        val isFresh = msg.createdAt >= sessionStartedAtMs - 4_000L
                                        val chatNotOpen = _activeChatPeerUid.value != peerUid
                                        if (isIncoming && isFresh && chatNotOpen) {
                                            val ctx = appContext ?: return@collect
                                            val senderName = resolvePeerProfile(msg.senderUid).displayName
                                            val style = preferences.value.contactAlertStyles[msg.senderUid]
                                            NotificationHelper.showMessageNotification(
                                                context = ctx,
                                                peerUid = msg.senderUid,
                                                senderName = senderName,
                                                messageText = msg.text
                                            )
                                            CallRingtoneManager.playMessageChime(
                                                context = ctx,
                                                senderUid = msg.senderUid,
                                                styleOverride = style
                                            )
                                            com.arshfaris.xflox.notifications.FlashAlertManager.triggerMessageFlashBurst(
                                                context = ctx,
                                                peerUid = msg.senderUid,
                                                styleOverride = style
                                            )
                                        }
                                    }
                            }
                            chatAlertJobs[peerUid] = job
                        }
                    }
                }
        }
        // Automatically archive all chat photos & videos privately into in-app Secret Media Vault
        viewModelScope.launch {
            activeMessages.collect { messages ->
                val peerUid = _activeChatPeerUid.value ?: return@collect
                val chatId = computeChatId(currentUserId, peerUid)
                messages.forEach { msg ->
                    if (msg.imageUrl.isNotBlank() || msg.videoUrl.isNotBlank()) {
                        mirrorChatMessageMedia(chatId, msg)
                    }
                }
            }
        }
        viewModelScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                _nowMillis.value = now
                val peerUid = _activeChatPeerUid.value
                if (!peerUid.isNullOrBlank()) {
                    val chatId = computeChatId(currentUserId, peerUid)
                    val expired = activeMessages.value.filter { it.expiresAt in 1..now }
                    for (msg in expired) {
                        repository.deleteMessage(chatId, msg.id)
                    }
                }
                // Dispatch due scheduled messages automatically
                val dueScheduled = scheduledMessages.value.filter { it.scheduledAt in 1..now }
                for (item in dueScheduled) {
                    if (flushingScheduledIds.add(item.id)) {
                        viewModelScope.launch {
                            try {
                                deliverScheduledRecord(item)
                            } finally {
                                flushingScheduledIds.remove(item.id)
                            }
                        }
                    }
                }
                delay(1000L)
            }
        }
    }

    @Suppress("DEPRECATION") // Kept for backend fcmToken compatibility during FCM FID transition
    private fun syncFcmToken() {
        try {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                if (!token.isNullOrBlank()) {
                    viewModelScope.launch {
                        repository.saveFcmToken(currentUserId, token)
                        supabaseRealtime?.saveFcmToken(currentUserId, token)
                    }
                }
            }
        } catch (_: Throwable) {
        }
    }

    private suspend fun flushPendingOfflineMessages(showSyncBanner: Boolean) {
        val queue = offlineSyncQueue ?: return
        val pending = queue.getAll(currentUserId)
        if (pending.isEmpty()) return
        var deliveredCount = 0
        for (item in pending) {
            val result = repository.sendMessageWithId(
                chatId = item.chatId,
                peerUid = item.peerUid,
                msgId = item.id,
                text = item.text,
                imageUrl = item.imageUrl,
                selfDestructSeconds = item.selfDestructSeconds,
                createdAt = item.createdAt
            )
            if (result.isSuccess) {
                queue.remove(currentUserId, item.id)
                deliveredCount++
            }
        }
        if (deliveredCount > 0 && (showSyncBanner || deliveredCount > 0)) {
            _statusMessage.value = "Synced $deliveredCount pending message${if (deliveredCount > 1) "s" else ""}"
        }
    }

    fun resolvePeerProfile(peerUid: String): UserProfile =
        users.value.firstOrNull { it.uid == peerUid } ?: UserProfile(
            uid = peerUid,
            displayName = peerUid.take(8)
        )

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun postStatusMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun observeFollowersForUser(uid: String): kotlinx.coroutines.flow.Flow<Set<String>> {
        if (uid.isBlank()) return flowOf(emptySet())
        if (uid == currentUserId) return followers
        val sbFlow = kotlinx.coroutines.flow.flow {
            val sb = supabaseRealtime
            if (sb != null && sb.isConfigured()) {
                emit(sb.fetchFollowers(uid).getOrDefault(emptySet()))
            } else {
                emit(emptySet())
            }
        }
        return combine(
            repository.observeFollowers(uid).catch { emit(emptySet()) },
            sbFlow,
            _pendingFollowingOverrides
        ) { rtdbRemote, sbRemote, overrides ->
            val base = if (supabaseRealtime?.isReady() == true && sbRemote.isNotEmpty()) sbRemote else (rtdbRemote + sbRemote)
            val overrideForTarget = overrides[uid]
            if (overrideForTarget == null) {
                base
            } else {
                val merged = base.toMutableSet()
                if (overrideForTarget) merged.add(currentUserId) else merged.remove(currentUserId)
                merged.toSet()
            }
        }
    }

    fun observeFollowingForUser(uid: String): kotlinx.coroutines.flow.Flow<Set<String>> {
        if (uid.isBlank()) return flowOf(emptySet())
        if (uid == currentUserId) return following
        val sbFlow = kotlinx.coroutines.flow.flow {
            val sb = supabaseRealtime
            if (sb != null && sb.isConfigured()) {
                emit(sb.fetchFollowing(uid).getOrDefault(emptySet()))
            } else {
                emit(emptySet())
            }
        }
        return combine(
            repository.observeFollowing(uid).catch { emit(emptySet()) },
            sbFlow
        ) { rtdbRemote, sbRemote ->
            if (supabaseRealtime?.isReady() == true && sbRemote.isNotEmpty()) sbRemote else (rtdbRemote + sbRemote)
        }
    }

    fun totalFollowersFor(
        user: UserProfile,
        realFollowersOverride: Int? = null,
        followerCountsMap: Map<String, Int> = userFollowerCounts.value
    ): Long {
        val realCount = realFollowersOverride
            ?: followerCountsMap[user.uid]
            ?: if (user.uid == currentUserId) followers.value.size else 0
        return (user.followersCount + realCount.coerceAtLeast(0)).coerceAtLeast(0L)
    }

    fun followStatusFor(peerUid: String): FollowStatus {
        if (peerUid.isNotBlank() && peerUid == currentUserId) return FollowStatus.MUTUAL
        val iFollow = peerUid in following.value
        val followsMe = peerUid in followers.value
        return when {
            iFollow && followsMe -> FollowStatus.MUTUAL
            iFollow -> FollowStatus.FOLLOWING
            followsMe -> FollowStatus.FOLLOW_BACK
            else -> FollowStatus.NONE
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch {
            supabaseRealtime?.markAllNotificationsRead(currentUserId)
        }
    }

    fun toggleFollow(targetUid: String) {
        if (targetUid.isBlank() || targetUid == currentUserId) return
        if (targetUid in blockedUsers.value) {
            _statusMessage.value = "Unblock this user first to follow them"
            return
        }
        val currentlyFollowing = targetUid in following.value
        val nextFollowing = !currentlyFollowing
        _pendingFollowingOverrides.update { it + (targetUid to nextFollowing) }
        viewModelScope.launch {
            val sbResult = supabaseRealtime?.takeIf { it.isConfigured() }
                ?.toggleFollow(currentUserId, targetUid, currentlyFollowing)
            val rtdbResult = repository.toggleFollow(targetUid, currentlyFollowing)
            val succeeded = (sbResult?.isSuccess == true) || rtdbResult.isSuccess
            if (succeeded) {
                delay(350L)
                _pendingFollowingOverrides.update { it - targetUid }
            } else {
                _pendingFollowingOverrides.update { it - targetUid }
                val err = sbResult?.exceptionOrNull() ?: rtdbResult.exceptionOrNull()
                _statusMessage.value = err?.localizedMessage ?: "Follow update failed"
            }
        }
    }

    fun openChatWith(peerUid: String) {
        _activeChatPeerUid.value = peerUid
    }

    fun closeActiveChat() {
        _activeChatPeerUid.value = null
    }

    // --- Full Edit Profile + Live @username uniqueness validation ---

    fun resetUsernameCheck() {
        usernameCheckJob?.cancel()
        _usernameCheckStatus.value = UsernameCheckStatus.Idle
    }

    fun refreshUserSearch(query: String) {
        userSearchJob?.cancel()
        val cleaned = query.trim()
        userSearchJob = viewModelScope.launch {
            if (cleaned.isNotBlank()) delay(250L)
            val sb = supabaseRealtime?.takeIf { it.isReady() } ?: return@launch
            if (cleaned.isBlank()) {
                sb.fetchProfiles()
            } else {
                sb.searchProfiles(cleaned)
            }
        }
    }

    fun checkUsernameAvailability(rawUsername: String) {
        usernameCheckJob?.cancel()
        val normalized = SupabaseAuthService.sanitizeUsername(rawUsername)
        val currentNormalized = currentUserProfile.value.handle.trim().removePrefix("@").lowercase()
        if (normalized.length < 3) {
            _usernameCheckStatus.value = UsernameCheckStatus.Invalid("Min 3 characters (letters, numbers, . or _)")
            return
        }
        if (normalized == currentNormalized) {
            _usernameCheckStatus.value = UsernameCheckStatus.Available
            return
        }
        _usernameCheckStatus.value = UsernameCheckStatus.Checking
        usernameCheckJob = viewModelScope.launch {
            delay(300L)
            val sbCheck = supabaseRealtime?.takeIf { it.isReady() }
                ?.checkUsernameAvailable(normalized, currentUserId)
            val rtdbCheck = repository.checkUsernameAvailable(normalized, currentUserId)

            val sbTaken = sbCheck?.getOrNull() == false
            val rtdbTaken = rtdbCheck.getOrNull() == false
            when {
                sbTaken || rtdbTaken -> {
                    _usernameCheckStatus.value = UsernameCheckStatus.Taken
                }
                sbCheck?.isSuccess == true || rtdbCheck.isSuccess -> {
                    _usernameCheckStatus.value = UsernameCheckStatus.Available
                }
                else -> {
                    val err = sbCheck?.exceptionOrNull() ?: rtdbCheck.exceptionOrNull()
                    _usernameCheckStatus.value = UsernameCheckStatus.Invalid(
                        err?.localizedMessage ?: "Check failed"
                    )
                }
            }
        }
    }

    fun saveFullProfile(
        displayName: String,
        rawUsername: String,
        bio: String,
        newAvatarUri: Uri?,
        onComplete: () -> Unit = {},
        onError: (String) -> Unit = {},
        onFinally: () -> Unit = {}
    ) {
        val normalized = SupabaseAuthService.sanitizeUsername(rawUsername)
        if (displayName.isBlank()) {
            val msg = "Display name cannot be blank"
            _statusMessage.value = msg
            onError(msg)
            onFinally()
            return
        }
        if (normalized.length < 3) {
            val msg = "Username must be at least 3 characters"
            _statusMessage.value = msg
            onError(msg)
            onFinally()
            return
        }
        val oldNormalized = currentUserProfile.value.handle.trim().removePrefix("@").lowercase()
        val isUsernameChanged = oldNormalized.isNotBlank() && normalized != oldNormalized
        if (isUsernameChanged && !UsernameQuotaManager.computeQuota(currentUserProfile.value).canChangeUsername) {
            val msg = "Monthly limit (3/3) reached — watch an ad to unlock +1 username change"
            _statusMessage.value = msg
            onError(msg)
            onFinally()
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                // Compress selected profile photo client-side (max 250x250px) to a lightweight Base64 Data URI
                // stored directly in the user's database record — zero external storage bucket required.
                var compressedAvatarDataUri: String? = null
                if (newAvatarUri != null) {
                    val ctx = appContext ?: return@launch Unit.also {
                        val msg = "App context unavailable to process image"
                        _statusMessage.value = msg
                        onError(msg)
                    }
                    val compressRes = ImageCompressionUtils.compressAvatarToBase64DataUri(
                        context = ctx,
                        uri = newAvatarUri,
                        maxDimPx = 250
                    )
                    if (compressRes.isFailure) {
                        val msg = compressRes.exceptionOrNull()?.localizedMessage ?: "Failed to compress profile picture"
                        _statusMessage.value = msg
                        onError(msg)
                        return@launch
                    }
                    compressedAvatarDataUri = compressRes.getOrNull()
                }

                if (isUsernameChanged) {
                    val rtdbUnique = repository.checkUsernameAvailable(normalized, currentUserId)
                    if (rtdbUnique.getOrNull() == false) {
                        val msg = "$normalized is already taken"
                        _statusMessage.value = msg
                        onError(msg)
                        return@launch
                    }
                }

                val sbActive = supabaseRealtime?.takeIf { it.isConfigured() }
                val sbRes = sbActive?.updateFullProfile(
                    uid = currentUserId,
                    displayName = displayName,
                    rawUsername = normalized,
                    bio = bio,
                    newPhotoUrl = compressedAvatarDataUri
                )
                if (sbRes != null && sbRes.isFailure) {
                    val msg = sbRes.exceptionOrNull()?.localizedMessage.orEmpty()
                    if (msg.contains("taken", ignoreCase = true) || msg.contains("characters", ignoreCase = true)) {
                        _statusMessage.value = msg
                        onError(msg)
                        return@launch
                    }
                }

                val rtdbRes = repository.updateFullProfile(
                    displayName = displayName,
                    rawUsername = normalized,
                    bio = bio,
                    newPhotoUrl = compressedAvatarDataUri
                )
                if (rtdbRes.isSuccess || sbRes?.isSuccess == true) {
                    _statusMessage.value = "Profile & @$normalized saved"
                    onComplete()
                } else {
                    val errMsg = sbRes?.exceptionOrNull()?.localizedMessage
                        ?.takeIf { it.isNotBlank() }
                        ?: rtdbRes.exceptionOrNull()?.localizedMessage
                        ?: "Failed to update profile"
                    _statusMessage.value = errMsg
                    onError(errMsg)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                val errMsg = t.localizedMessage?.takeIf { it.isNotBlank() } ?: "Failed to save profile"
                _statusMessage.value = errMsg
                onError(errMsg)
            } finally {
                _isBusy.value = false
                onFinally()
            }
        }
    }

    fun grantExtraUsernameCredit() {
        viewModelScope.launch {
            repository.grantExtraUsernameCredit()
                .onSuccess { credits ->
                    _statusMessage.value = "+1 username change unlocked! ($credits bonus credit available)"
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not save username credit"
                }
        }
    }

    private suspend fun resolveMusicUpload(music: MusicAttachment?): Result<ResolvedMusicAttachment> {
        if (music == null || music.audioUrlOrUri.isBlank()) {
            return Result.success(ResolvedMusicAttachment())
        }
        val (safeStart, safeClip) = com.arshfaris.xflox.data.OnlineMusicService.clampTrimWindow(
            startMs = music.startMs,
            clipDurationMs = music.clipDurationMs,
            rawDurationMs = music.rawDurationMs
        )
        if (!music.isLocalFile) {
            return Result.success(
                ResolvedMusicAttachment(
                    title = music.title,
                    artist = music.artist,
                    url = music.audioUrlOrUri,
                    startMs = safeStart,
                    durationMs = safeClip,
                    artworkUrl = music.artworkUrl
                )
            )
        }
        return storageService.uploadMedia(
            uri = Uri.parse(music.audioUrlOrUri),
            folder = "music/$currentUserId",
            fallbackMimeType = "audio/mp4",
            extension = "m4a"
        ).map { remoteUrl ->
            ResolvedMusicAttachment(
                title = music.title,
                artist = music.artist,
                url = remoteUrl,
                startMs = safeStart,
                durationMs = safeClip,
                artworkUrl = music.artworkUrl
            )
        }
    }

    // --- 24-Hour Stories ---

    fun recordStoryView(story: StoryItem) {
        if (story.id.isBlank() || story.authorUid == currentUserId) return
        if (currentUserId in story.viewers) return
        viewModelScope.launch {
            repository.recordStoryView(story.id)
            supabaseRealtime?.recordStoryView(story.id, currentUserId)
        }
    }

    fun publishStory(
        mediaUri: Uri,
        isVideo: Boolean,
        caption: String,
        filterName: String = "Original",
        audience: String = "PUBLIC",
        music: MusicAttachment? = null,
        onComplete: () -> Unit = {}
    ) {
        val me = currentUserProfile.value
        viewModelScope.launch {
            _isBusy.value = true
            val musicResult = resolveMusicUpload(music)
            if (musicResult.isFailure) {
                _statusMessage.value = musicResult.exceptionOrNull()?.localizedMessage ?: "Music upload failed"
                _isBusy.value = false
                return@launch
            }
            val resolvedMusic = musicResult.getOrDefault(ResolvedMusicAttachment())
            storageService.uploadMedia(
                uri = mediaUri,
                folder = "stories/$currentUserId",
                fallbackMimeType = if (isVideo) "video/mp4" else "image/jpeg",
                extension = if (isVideo) "mp4" else "jpg"
            ).fold(
                onSuccess = { url ->
                    val sharedId = UUID.randomUUID().toString()
                    val rtdbRes = repository.publishStory(
                        mediaUrl = url,
                        isVideo = isVideo,
                        caption = caption,
                        author = me,
                        filterName = filterName,
                        audience = audience,
                        musicTitle = resolvedMusic.title,
                        musicArtist = resolvedMusic.artist,
                        musicUrl = resolvedMusic.url,
                        musicStartMs = resolvedMusic.startMs,
                        musicDurationMs = resolvedMusic.durationMs,
                        musicArtworkUrl = resolvedMusic.artworkUrl,
                        explicitId = sharedId
                    )
                    val storyObj = rtdbRes.getOrNull() ?: StoryItem(
                        id = sharedId,
                        authorUid = currentUserId,
                        authorName = me.displayName.ifBlank { me.handle },
                        authorHandle = me.handle,
                        authorPhotoUrl = me.photoUrl,
                        mediaUrl = url,
                        isVideo = isVideo,
                        caption = caption.trim(),
                        filterName = filterName.ifBlank { "Original" },
                        audience = if (audience == "CLOSE_FRIENDS") "CLOSE_FRIENDS" else "PUBLIC",
                        musicTitle = resolvedMusic.title.trim(),
                        musicArtist = resolvedMusic.artist.trim(),
                        musicUrl = resolvedMusic.url.trim(),
                        musicStartMs = resolvedMusic.startMs.coerceAtLeast(0L),
                        musicDurationMs = resolvedMusic.durationMs.coerceIn(5_000L, 30_000L),
                        musicArtworkUrl = resolvedMusic.artworkUrl.trim(),
                        createdAt = System.currentTimeMillis(),
                        expiresAt = System.currentTimeMillis() + 86_400_000L
                    )
                    val sbRes = supabaseRealtime?.publishStory(storyObj)
                    if (rtdbRes.isSuccess || sbRes?.isSuccess == true) {
                        _statusMessage.value = if (audience == "CLOSE_FRIENDS") {
                            "Close Friends Story is live!"
                        } else {
                            "Your 24h Story is live!"
                        }
                        onComplete()
                    } else {
                        _statusMessage.value = rtdbRes.exceptionOrNull()?.localizedMessage ?: "Failed to publish story"
                    }
                },
                onFailure = { err ->
                    _statusMessage.value = err.localizedMessage ?: "Story upload failed"
                }
            )
            _isBusy.value = false
        }
    }

    fun toggleCloseFriend(targetUid: String) {
        viewModelScope.launch {
            val isFriend = targetUid in closeFriends.value
            repository.toggleCloseFriend(targetUid, isFriend)
                .onSuccess {
                    _statusMessage.value = if (isFriend) {
                        "Removed from Close Friends"
                    } else {
                        "Added to Close Friends"
                    }
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Could not update Close Friends" }
        }
    }

    fun saveItemToCollection(itemId: String, isReel: Boolean, collectionName: String) {
        viewModelScope.launch {
            repository.saveItemToCollection(itemId, isReel, collectionName)
                .onSuccess { _statusMessage.value = "Saved to $collectionName" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Save failed" }
        }
    }

    fun removeSavedItem(itemId: String) {
        viewModelScope.launch {
            repository.removeSavedItem(itemId)
                .onSuccess { _statusMessage.value = "Removed from Saved" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Could not remove saved item" }
        }
    }

    fun generateAiCaption(
        mediaUri: Uri,
        isVideo: Boolean,
        destinationLabel: String,
        filterName: String,
        onGenerated: (String) -> Unit
    ) {
        val ctx = appContext ?: return
        if (_isGeneratingCaption.value) return
        viewModelScope.launch {
            _isGeneratingCaption.value = true
            aiToolsService.generateCaptionAndHashtags(
                context = ctx,
                mediaUri = mediaUri,
                isVideo = isVideo,
                destinationLabel = destinationLabel,
                filterName = filterName
            ).onSuccess { text ->
                onGenerated(text)
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "AI caption generation failed"
            }
            _isGeneratingCaption.value = false
        }
    }

    fun publishFeedPost(
        mediaUri: Uri,
        isVideo: Boolean,
        caption: String,
        filterName: String = "Original",
        onComplete: () -> Unit = {}
    ) {
        val me = currentUserProfile.value
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val primaryResult = storageService.uploadMedia(
                    uri = mediaUri,
                    folder = "posts/$currentUserId",
                    fallbackMimeType = if (isVideo) "video/mp4" else "image/jpeg",
                    extension = if (isVideo) "mp4" else "jpg"
                )
                val resolvedUrl = primaryResult.getOrNull()?.takeIf { it.isNotBlank() } ?: when {
                    isVideo -> storageService.uploadReelToFirebaseStorage(
                        uri = mediaUri,
                        userId = "posts_$currentUserId",
                        extension = "mp4"
                    ).getOrNull()
                    else -> appContext?.let {
                        ImageCompressionUtils.compressChatPhotoToBase64Fallback(it, mediaUri).getOrNull()
                    }
                }
                if (resolvedUrl.isNullOrBlank()) {
                    _statusMessage.value = primaryResult.exceptionOrNull()?.localizedMessage ?: "Post upload failed"
                    return@launch
                }

                val sharedId = UUID.randomUUID().toString()
                val rtdbRes = repository.publishFeedPost(
                    mediaUrl = resolvedUrl,
                    isVideo = isVideo,
                    caption = caption,
                    author = me,
                    filterName = filterName,
                    supabaseUserId = currentUserId,
                    explicitId = sharedId
                )
                val postObj = rtdbRes.getOrNull() ?: FeedPost(
                    id = sharedId,
                    authorUid = currentUserId,
                    supabaseUserId = me.supabaseUserId.ifBlank { currentUserId },
                    authorName = me.displayName.ifBlank { me.handle },
                    authorHandle = me.handle,
                    authorPhotoUrl = me.photoUrl,
                    mediaUrl = resolvedUrl,
                    isVideo = isVideo,
                    caption = caption.trim(),
                    filterName = filterName.ifBlank { "Original" },
                    likes = emptyMap(),
                    createdAt = System.currentTimeMillis()
                )
                val sbRes = supabaseRealtime?.publishPost(postObj)
                if (rtdbRes.isSuccess || sbRes?.isSuccess == true) {
                    _statusMessage.value = "Post published to Feed!"
                    onComplete()
                } else {
                    _statusMessage.value = rtdbRes.exceptionOrNull()?.localizedMessage ?: "Failed to publish post"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _statusMessage.value = t.localizedMessage ?: "Post upload failed"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun toggleLikeFeedPost(post: FeedPost) {
        viewModelScope.launch {
            val liked = currentUserId in post.likes
            repository.toggleLikeFeedPost(post.id, liked, likeUserId = currentUserId)
            supabaseRealtime?.toggleLikePost(post.id, liked, likeUserId = currentUserId)
        }
    }

    // --- Settings Preferences (DataStore + Firebase accountType) ---

    fun addHiddenWord(word: String) {
        viewModelScope.launch { preferencesStore.addHiddenWord(word) }
    }

    fun removeHiddenWord(word: String) {
        viewModelScope.launch { preferencesStore.removeHiddenWord(word) }
    }

    fun toggleFavoriteUser(uid: String) {
        viewModelScope.launch { preferencesStore.toggleFavorite(uid) }
    }

    fun toggleMutedUser(uid: String) {
        viewModelScope.launch { preferencesStore.toggleMuted(uid) }
    }

    fun setShowLikeShareCounts(show: Boolean) {
        viewModelScope.launch { preferencesStore.setShowLikeShareCounts(show) }
    }

    fun setDataSaver(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setDataSaver(enabled) }
    }

    fun setAllowDownloads(allowed: Boolean) {
        viewModelScope.launch { preferencesStore.setAllowDownloads(allowed) }
    }

    fun setHighContrastCaptions(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setHighContrastCaptions(enabled) }
    }

    fun setLanguageLabel(label: String) {
        viewModelScope.launch { preferencesStore.setLanguageLabel(label) }
    }

    fun setTeenSupervision(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setTeenSupervision(enabled) }
    }

    fun setContentPreferenceMode(mode: String) {
        viewModelScope.launch { preferencesStore.setContentPreferenceMode(mode) }
    }

    fun switchAccountType(type: String) {
        viewModelScope.launch {
            preferencesStore.setAccountType(type)
            repository.setAccountType(type)
            _statusMessage.value = "Switched to $type Account"
        }
    }

    fun setReelsVoiceControlEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setReelsVoiceControlEnabled(enabled)
        }
    }

    fun setReelsHandGestureEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setReelsHandGestureEnabled(enabled)
        }
    }

    fun setAppTheme(themeId: String) {
        viewModelScope.launch {
            preferencesStore.setAppThemeId(themeId)
            _statusMessage.value = "Theme updated"
        }
    }

    fun setCustomWallpaper(uri: Uri) {
        val ctx = appContext ?: return
        viewModelScope.launch {
            val savedPath = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val dir = java.io.File(ctx.filesDir, "wallpapers").apply { mkdirs() }
                    val oldPath = preferences.value.customWallpaperPath
                    val target = java.io.File(dir, "xflox_bg_${System.currentTimeMillis()}.jpg")
                    ctx.contentResolver.openInputStream(uri)?.use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    } ?: return@runCatching null
                    if (oldPath.isNotBlank() && oldPath != target.absolutePath) {
                        runCatching { java.io.File(oldPath).delete() }
                    }
                    target.absolutePath
                }.getOrNull()
            }
            if (!savedPath.isNullOrBlank()) {
                preferencesStore.setCustomWallpaperPath(savedPath)
                _statusMessage.value = "Custom wallpaper applied"
            } else {
                _statusMessage.value = "Could not load selected image"
            }
        }
    }

    fun clearCustomWallpaper() {
        val oldPath = preferences.value.customWallpaperPath
        viewModelScope.launch {
            if (oldPath.isNotBlank()) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching { java.io.File(oldPath).delete() }
                }
            }
            preferencesStore.setCustomWallpaperPath("")
            _statusMessage.value = "Default wallpaper restored"
        }
    }

    fun setWallpaperDimAlpha(alpha: Float) {
        viewModelScope.launch {
            preferencesStore.setWallpaperDimAlpha(alpha)
        }
    }

    fun setWallpaperBlurDp(blurDp: Float) {
        viewModelScope.launch {
            preferencesStore.setWallpaperBlurDp(blurDp)
        }
    }

    fun setTouchlessAirGesturesEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setTouchlessAirGesturesEnabled(enabled)
            _statusMessage.value = if (enabled) "Touchless Air Gestures enabled" else "Touchless Air Gestures off"
        }
    }

    fun setAirGesturePalmWaveEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setAirGesturePalmWaveEnabled(enabled)
        }
    }

    fun setAirGestureClosedFistEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setAirGestureClosedFistEnabled(enabled)
        }
    }

    fun setAirGestureThumbsUpEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setAirGestureThumbsUpEnabled(enabled)
        }
    }

    fun setCallVoiceChangerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setCallVoiceChangerEnabled(enabled)
            _statusMessage.value = if (enabled) "In-Call Voice Changer enabled" else "In-Call Voice Changer off"
        }
    }

    fun setCallWatchTogetherEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setCallWatchTogetherEnabled(enabled)
            _statusMessage.value = if (enabled) "Watch Together / Screen Share enabled" else "Watch Together / Screen Share off"
        }
    }

    fun setEmergencyShakeToHideEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setEmergencyShakeToHideEnabled(enabled)
            _statusMessage.value = if (enabled) "Emergency Shake-to-Hide enabled" else "Emergency Shake-to-Hide off"
        }
    }

    fun setAppDisguiseMode(mode: com.arshfaris.xflox.security.AppDisguiseMode) {
        val ctx = appContext ?: return
        viewModelScope.launch {
            com.arshfaris.xflox.security.AppDisguiseManager.applyDisguise(ctx, mode)
                .onSuccess {
                    preferencesStore.setAppDisguiseModeId(mode.id)
                    _statusMessage.value = "App icon & name set to ${mode.homeLabel}. Home screen updates shortly."
                }
                .onFailure {
                    _statusMessage.value = it.localizedMessage ?: "Unable to switch app disguise"
                }
        }
    }

    fun setSmartBatterySaverEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setSmartBatterySaverEnabled(enabled)
            _statusMessage.value = if (enabled) {
                "Smart Battery & Data Saver enabled (auto-triggers below 20%)"
            } else {
                "Smart Battery & Data Saver off"
            }
        }
    }

    fun setReelsEdgeGlowEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setReelsEdgeGlowEnabled(enabled)
            _statusMessage.value = if (enabled) "Reels Edge Glow enabled" else "Reels Edge Glow off"
        }
    }

    fun setCallFlashAlertEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setCallFlashAlertEnabled(enabled)
            if (!enabled) {
                appContext?.let { com.arshfaris.xflox.notifications.FlashAlertManager.stopIncomingCallFlash(it) }
            }
            _statusMessage.value = if (enabled) "Call Flash Alert enabled" else "Call Flash Alert off"
        }
    }

    fun setMessageFlashAlertEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setMessageFlashAlertEnabled(enabled)
            _statusMessage.value = if (enabled) "Message Flash Alert enabled" else "Message Flash Alert off"
        }
    }

    fun setBeatReactiveEdgeGlowEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setBeatReactiveEdgeGlowEnabled(enabled)
            _statusMessage.value = if (enabled) {
                "Beat-Reactive Music Edge Glow enabled"
            } else {
                "Beat-Reactive Edge Glow paused"
            }
        }
    }

    fun setContactAlertStyle(peerUid: String, edgeColorId: String, vibrationId: String) {
        viewModelScope.launch {
            preferencesStore.setContactAlertStyle(peerUid, edgeColorId, vibrationId)
            val colorLabel = ContactEdgeColorPreset.fromId(edgeColorId).label
            val vibLabel = ContactVibrationPreset.fromId(vibrationId).label
            _statusMessage.value = "VIP Alert saved ($colorLabel • $vibLabel)"
        }
    }

    fun clearContactAlertStyle(peerUid: String) {
        viewModelScope.launch {
            preferencesStore.clearContactAlertStyle(peerUid)
            _statusMessage.value = "Reset friend alert to default"
        }
    }

    suspend fun exportEncryptedChatBackup(passphrase: String): Result<Pair<ByteArray, Int>> {
        val myUid = currentUserId
        if (myUid.isBlank()) {
            return Result.failure(IllegalStateException("Sign in first to back up chats"))
        }
        val peerUids = (chatPeers.value.map { it.uid } + users.value.map { it.uid } + following.value + followers.value)
            .distinct()
        val exportResult = repository.exportAllUserChats(myUid, peerUids)
        return exportResult.fold(
            onSuccess = { chats ->
                val payload = com.arshfaris.xflox.security.ChatBackupPayload(
                    exportedAt = System.currentTimeMillis(),
                    ownerUid = myUid,
                    chats = chats
                )
                com.arshfaris.xflox.security.ChatBackupManager.encryptBackup(payload, passphrase)
                    .map { bytes ->
                        preferencesStore.recordBackupExport(payload.exportedAt, payload.totalMessages)
                        bytes to payload.totalMessages
                    }
            },
            onFailure = { Result.failure(it) }
        )
    }

    suspend fun restoreEncryptedChatBackup(encryptedBytes: ByteArray, passphrase: String): Result<Int> {
        val myUid = currentUserId
        if (myUid.isBlank()) {
            return Result.failure(IllegalStateException("Sign in first to restore chats"))
        }
        val decrypted = com.arshfaris.xflox.security.ChatBackupManager.decryptBackup(encryptedBytes, passphrase)
        return decrypted.fold(
            onSuccess = { payload ->
                repository.restoreChatMessages(myUid, payload.chats)
            },
            onFailure = { Result.failure(it) }
        )
    }

    fun setOwnerChatShieldEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setOwnerChatShieldEnabled(enabled)
            _statusMessage.value = if (enabled) "Owner-Only Chat Shield enabled" else "Owner-Only Chat Shield disabled"
        }
    }

    fun setOwnerAutoLockOnTouchAndNotification(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setOwnerAutoLockOnTouchAndNotification(enabled)
        }
    }

    fun requestOwnerFaceReverification() {
        _ownerReverifyNonce.value += 1
    }

    fun setAntiPeepCameraEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setAntiPeepCameraEnabled(enabled)
        }
    }

    fun setAntiPeepTiltEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setAntiPeepTiltEnabled(enabled)
        }
    }

    fun setAntiPeepAutoHideOnPause(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setAntiPeepAutoHideOnPause(enabled)
        }
    }

    fun setDarknessScreenFlashEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setDarknessScreenFlashEnabled(enabled)
        }
    }

    fun setSecretHeaderTripleTapEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setSecretHeaderTripleTapEnabled(enabled)
        }
    }

    fun setStealthPrivateChatsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setStealthPrivateChatsEnabled(enabled)
        }
    }

    fun setFlatTableAutoHideEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setFlatTableAutoHideEnabled(enabled)
        }
    }

    fun setWristFlickPrivateRevealEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setWristFlickPrivateRevealEnabled(enabled)
        }
    }

    // --- Secret Media Vault (Private in-app chat photo/video archive) ---

    private fun mirrorChatMessageMedia(chatId: String, msg: ChatMessage) {
        val store = secretMediaVaultStore ?: return
        if (msg.imageUrl.isBlank() && msg.videoUrl.isBlank()) return
        val senderName = if (msg.senderUid == currentUserId) {
            currentUserProfile.value.displayName.ifBlank { "You" }
        } else {
            resolvePeerProfile(msg.senderUid).displayName
        }
        viewModelScope.launch {
            store.mirrorChatMedia(
                uid = currentUserId,
                chatId = chatId,
                message = msg,
                senderName = senderName
            )
        }
    }

    fun setSecretMediaVaultAutoSave(enabled: Boolean) {
        val store = secretMediaVaultStore ?: return
        viewModelScope.launch {
            store.setAutoSaveEnabled(currentUserId, enabled)
        }
    }

    fun setSecretMediaVaultPassword(rawPassword: String) {
        val store = secretMediaVaultStore ?: return
        viewModelScope.launch {
            runCatching { store.setPassword(currentUserId, rawPassword) }
                .onSuccess { _statusMessage.value = "Secret Media Vault password saved" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Invalid password" }
        }
    }

    fun clearSecretMediaVaultPassword() {
        val store = secretMediaVaultStore ?: return
        viewModelScope.launch {
            store.clearPassword(currentUserId)
            _statusMessage.value = "Secret Media Vault password removed"
        }
    }

    fun verifySecretMediaVaultPassword(rawPassword: String): Boolean {
        val store = secretMediaVaultStore ?: return false
        return store.verifyPassword(rawPassword, secretMediaVaultState.value)
    }

    fun deleteSecretVaultMediaItem(itemId: String) {
        val store = secretMediaVaultStore ?: return
        viewModelScope.launch {
            store.deleteMediaItem(currentUserId, itemId)
            _statusMessage.value = "Deleted from Secret Media Vault"
        }
    }

    // --- XAI Support Assistant (GEMINI_API_KEY + Multimodal + 5 Photo / 2 Video Free Quotas + AdMob Rewarded Gate) ---

    fun dismissXaiAdGate() {
        _xaiPendingAdGateForVideo.value = null
    }

    fun grantXaiAdReward(isVideo: Boolean) {
        viewModelScope.launch {
            preferencesStore.grantXaiAdReward(currentUserId, isVideo)
            _xaiPendingAdGateForVideo.value = null
            _statusMessage.value = if (isVideo) {
                "+1 AI video credit unlocked!"
            } else {
                "+1 AI photo credit unlocked!"
            }
        }
    }

    fun sendXaiPrompt(
        rawPrompt: String,
        attachmentUri: Uri? = null,
        attachmentIsVideo: Boolean = false,
        explicitMediaType: com.arshfaris.xflox.ai.XaiMediaRequestType? = null
    ) {
        val prompt = rawPrompt.trim()
        if ((prompt.isBlank() && attachmentUri == null) || _xaiStreaming.value) return

        val detectedType = com.arshfaris.xflox.ai.XaiSupportService.detectRequestedMediaType(
            prompt = prompt,
            hasAttachment = attachmentUri != null,
            attachmentIsVideo = attachmentIsVideo,
            explicitMode = explicitMediaType
        )
        val quota = xaiQuota.value
        if (detectedType == com.arshfaris.xflox.ai.XaiMediaRequestType.PHOTO_GEN_OR_EDIT && !quota.canGeneratePhoto) {
            _xaiPendingAdGateForVideo.value = false
            return
        }
        if (detectedType == com.arshfaris.xflox.ai.XaiMediaRequestType.VIDEO_GEN_OR_EDIT && !quota.canGenerateVideo) {
            _xaiPendingAdGateForVideo.value = true
            return
        }

        val priorHistory = _xaiMessages.value
            .filter { !it.isError && it.id != "xai_welcome" }
            .map { it.isFromUser to it.text }

        val userMsg = XaiChatMessage(
            id = "u_${UUID.randomUUID()}",
            isFromUser = true,
            text = prompt.ifBlank {
                if (attachmentIsVideo) "Uploaded video" else "Uploaded photo"
            },
            attachmentUri = attachmentUri?.toString().orEmpty(),
            attachmentIsVideo = attachmentIsVideo
        )
        val assistantMsgId = "a_${UUID.randomUUID()}"
        val placeholderMsg = XaiChatMessage(id = assistantMsgId, isFromUser = false, text = "")
        _xaiMessages.update { it + userMsg + placeholderMsg }
        _xaiStreaming.value = true

        viewModelScope.launch {
            try {
                val chosenModelId = _selectedXaiModel.value.modelId
                if (attachmentUri == null && detectedType == com.arshfaris.xflox.ai.XaiMediaRequestType.CHAT_ONLY) {
                    xaiSupportService.streamReply(
                        historyPairs = priorHistory,
                        userMessage = prompt,
                        preferredModelId = chosenModelId
                    ).collect { partial ->
                        _xaiMessages.update { list ->
                            list.map { msg ->
                                if (msg.id == assistantMsgId) msg.copy(text = partial) else msg
                            }
                        }
                    }
                } else {
                    val ctx = appContext ?: error("Context unavailable for media processing")
                    val mediaReply = xaiSupportService.generateMultimodalOrMediaReply(
                        context = ctx,
                        historyPairs = priorHistory,
                        userMessage = prompt,
                        attachmentUri = attachmentUri,
                        attachmentIsVideo = attachmentIsVideo,
                        requestedType = detectedType,
                        preferredModelId = chosenModelId
                    )
                    if (mediaReply.mediaTypeConsumed == com.arshfaris.xflox.ai.XaiMediaRequestType.PHOTO_GEN_OR_EDIT) {
                        val nextTotal = maxOf(
                            xaiQuota.value.freePhotosUsed,
                            currentUserProfile.value.aiImagesUsed
                        ) + 1
                        preferencesStore.consumeXaiMediaUsage(currentUserId, isVideo = false)
                        supabaseRealtime?.incrementAiImagesUsed(currentUserId, nextTotal)
                    } else if (mediaReply.mediaTypeConsumed == com.arshfaris.xflox.ai.XaiMediaRequestType.VIDEO_GEN_OR_EDIT) {
                        preferencesStore.consumeXaiMediaUsage(currentUserId, isVideo = true)
                    }
                    _xaiMessages.update { list ->
                        list.map { msg ->
                            if (msg.id == assistantMsgId) {
                                msg.copy(
                                    text = mediaReply.text,
                                    generatedImagePath = mediaReply.generatedImagePath,
                                    generatedVideoPath = mediaReply.generatedVideoPath
                                )
                            } else {
                                msg
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errText = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Unable to reach XAI right now. Check GEMINI_API_KEY secret & network or tap 'Chat with X Flox Support Team' below."
                _xaiMessages.update { list ->
                    list.map { msg ->
                        if (msg.id == assistantMsgId) msg.copy(text = errText, isError = true) else msg
                    }
                }
            } finally {
                _xaiStreaming.value = false
            }
        }
    }

    // --- Help & Support Tickets + Live Support Chat + Admin Controls ---

    fun submitSupportTicket(category: String, subject: String, message: String, onComplete: () -> Unit = {}) {
        if (subject.isBlank() || message.isBlank()) {
            _statusMessage.value = "Subject and details are required"
            return
        }
        val me = currentUserProfile.value
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitSupportTicket(category, subject, message, me)
                .onSuccess {
                    _statusMessage.value = "Support ticket submitted to X Flox Team"
                    onComplete()
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to submit ticket" }
            _isBusy.value = false
        }
    }

    fun openSupportThread(threadUid: String = currentUserId) {
        _activeSupportThreadUid.value = threadUid
    }

    fun sendSupportChatMessage(
        threadUid: String,
        text: String,
        attachmentUri: Uri? = null
    ) {
        if (text.isBlank() && attachmentUri == null) return
        val me = currentUserProfile.value
        val actingAsAdmin = isAdminUser.value && threadUid != currentUserId
        viewModelScope.launch {
            var attachmentUrl = ""
            if (attachmentUri != null) {
                storageService.uploadMedia(
                    uri = attachmentUri,
                    folder = "support_attachments/$threadUid",
                    fallbackMimeType = "image/jpeg",
                    extension = "jpg"
                ).fold(
                    onSuccess = { attachmentUrl = it },
                    onFailure = { err ->
                        _statusMessage.value = err.localizedMessage ?: "Attachment upload failed"
                        return@launch
                    }
                )
            }
            repository.sendSupportChatMessage(
                threadUid = threadUid,
                senderProfile = me,
                isAdmin = actingAsAdmin,
                text = text,
                attachmentUrl = attachmentUrl
            ).onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to send support message"
            }
        }
    }

    fun refreshAdminDashboard() {
        if (!isAdminUser.value) return
        viewModelScope.launch {
            supabaseRealtime?.fetchAdminDashboardStats()
        }
    }

    fun consumeBannedLogoutMessage() {
        supabaseRealtime?.clearBannedLogoutEvent()
    }

    fun toggleUserSuspended(targetUid: String, suspend: Boolean) {
        if (!isAdminUser.value) return
        if (targetUid == currentUserId) {
            _statusMessage.value = "Admin account cannot be banned"
            return
        }
        viewModelScope.launch {
            _banUpdatingUids.update { it + targetUid }
            try {
                val sbResult = supabaseRealtime?.setUserBanned(targetUid, suspend)
                val rtdbResult = repository.setUserSuspended(targetUid, suspend)
                when {
                    sbResult == null || sbResult.isSuccess -> {
                        if (rtdbResult.isSuccess || sbResult?.isSuccess == true) {
                            _statusMessage.value = if (suspend) {
                                "User banned & logged out immediately"
                            } else {
                                "User unbanned & restored"
                            }
                        } else {
                            _statusMessage.value = rtdbResult.exceptionOrNull()?.localizedMessage
                                ?: "Failed to update account status"
                        }
                    }
                    else -> {
                        _statusMessage.value = sbResult.exceptionOrNull()?.localizedMessage
                            ?: "Only Admin can update ban status"
                    }
                }
            } finally {
                _banUpdatingUids.update { it - targetUid }
            }
        }
    }

    fun adminUpdateFollowersCount(targetUid: String, newCount: Long) {
        if (!isAdminUser.value) return
        val safeCount = newCount.coerceAtLeast(0L)
        viewModelScope.launch {
            _followerCountUpdatingUids.update { it + targetUid }
            try {
                val sbRes = supabaseRealtime?.setUserFollowersCount(targetUid, safeCount)
                if (sbRes == null || sbRes.isFailure) {
                    _statusMessage.value = sbRes?.exceptionOrNull()?.localizedMessage
                        ?: "Failed to update followers count"
                } else {
                    _statusMessage.value = "Updated followers count to ${formatCompactCount(safeCount)}"
                }
            } finally {
                _followerCountUpdatingUids.update { it - targetUid }
            }
        }
    }

    // --- Chat & Call Operations ---

    fun sendTextMessage(
        peerUid: String,
        text: String,
        replyToId: String = "",
        replyToText: String = ""
    ) {
        if (text.isBlank()) return
        if (peerUid in blockedUsers.value || (peerUid == _activeChatPeerUid.value && blockedByActivePeer.value)) {
            _statusMessage.value = "Messaging is unavailable while blocked"
            return
        }
        val status = followStatusFor(peerUid)
        if (status != FollowStatus.MUTUAL) {
            _statusMessage.value = "Mutual follow-back is required to send messages"
            return
        }
        val chatId = computeChatId(currentUserId, peerUid)
        val timer = myActiveChatSettings.value.selfDestructSeconds
        val messageId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val pendingItem = PendingOutboundMessage(
            id = messageId,
            chatId = chatId,
            peerUid = peerUid,
            text = text.trim(),
            selfDestructSeconds = timer,
            createdAt = now
        )
        viewModelScope.launch {
            if (!isOnline.value) {
                offlineSyncQueue?.enqueue(currentUserId, pendingItem)
                _statusMessage.value = "Offline • message queued and will send when online"
                return@launch
            }
            val sbResult = supabaseRealtime?.takeIf { it.isConfigured() }?.sendMessageWithId(
                chatId = chatId,
                senderUid = currentUserId,
                receiverUid = peerUid,
                msgId = messageId,
                text = text.trim(),
                replyToId = replyToId,
                replyToText = replyToText,
                selfDestructSeconds = timer,
                createdAt = now
            )
            if (sbResult?.isFailure == true &&
                sbResult.exceptionOrNull()?.message?.contains("privacy rules", ignoreCase = true) == true
            ) {
                _statusMessage.value = "You cannot send messages to this user"
                return@launch
            }
            val rtdbResult = repository.sendMessageWithId(
                chatId = chatId,
                peerUid = peerUid,
                msgId = messageId,
                text = text.trim(),
                replyToId = replyToId,
                replyToText = replyToText,
                selfDestructSeconds = timer,
                createdAt = now
            )
            if (sbResult?.isSuccess != true && rtdbResult.isFailure) {
                val err = sbResult?.exceptionOrNull() ?: rtdbResult.exceptionOrNull()
                offlineSyncQueue?.enqueue(currentUserId, pendingItem)
                val isNetworkError = !isOnline.value ||
                    err is java.net.UnknownHostException ||
                    err is java.net.ConnectException ||
                    err is java.net.SocketTimeoutException ||
                    err?.localizedMessage?.contains("network", ignoreCase = true) == true
                _statusMessage.value = if (isNetworkError) {
                    "Connection unstable • queued for instant retry"
                } else {
                    err?.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Could not send message • queued for retry"
                }
            }
        }
    }

    // --- Scheduled Messages ---

    fun scheduledMessagesForPeer(peerUid: String): List<ScheduledMessageRecord> =
        scheduledMessages.value.filter { it.peerUid == peerUid }.sortedBy { it.scheduledAt }

    fun scheduleTextMessage(
        peerUid: String,
        text: String,
        deliverAtMillis: Long
    ) {
        val cleanText = text.trim()
        if (cleanText.isBlank()) {
            _statusMessage.value = "Enter message text before scheduling"
            return
        }
        if (followStatusFor(peerUid) != FollowStatus.MUTUAL) {
            _statusMessage.value = "Mutual follow-back is required to schedule messages"
            return
        }
        val now = System.currentTimeMillis()
        if (deliverAtMillis <= now + 10_000L) {
            _statusMessage.value = "Choose a future time at least 1 minute ahead"
            return
        }
        val store = scheduledMessagesStore ?: return
        val record = ScheduledMessageRecord(
            id = UUID.randomUUID().toString(),
            chatId = computeChatId(currentUserId, peerUid),
            peerUid = peerUid,
            text = cleanText,
            scheduledAt = deliverAtMillis,
            createdAt = now,
            selfDestructSeconds = myActiveChatSettings.value.selfDestructSeconds
        )
        viewModelScope.launch {
            store.addScheduled(currentUserId, record)
            val timeStr = java.text.SimpleDateFormat("MMM d, h:mm a", java.util.Locale.getDefault())
                .format(java.util.Date(deliverAtMillis))
            _statusMessage.value = "Scheduled for $timeStr"
        }
    }

    fun cancelScheduledMessage(recordId: String) {
        val store = scheduledMessagesStore ?: return
        viewModelScope.launch {
            store.removeScheduled(currentUserId, recordId)
            _statusMessage.value = "Scheduled message canceled"
        }
    }

    fun sendScheduledMessageNow(record: ScheduledMessageRecord) {
        viewModelScope.launch {
            deliverScheduledRecord(record)
            _statusMessage.value = "Scheduled message sent now"
        }
    }

    private suspend fun deliverScheduledRecord(record: ScheduledMessageRecord) {
        val store = scheduledMessagesStore ?: return
        val sentAt = System.currentTimeMillis()
        val pendingItem = PendingOutboundMessage(
            id = record.id,
            chatId = record.chatId,
            peerUid = record.peerUid,
            text = record.text,
            selfDestructSeconds = record.selfDestructSeconds,
            createdAt = sentAt
        )
        if (!isOnline.value) {
            offlineSyncQueue?.enqueue(currentUserId, pendingItem)
            store.removeScheduled(currentUserId, record.id)
            return
        }
        val res = repository.sendMessageWithId(
            chatId = record.chatId,
            peerUid = record.peerUid,
            msgId = record.id,
            text = record.text,
            selfDestructSeconds = record.selfDestructSeconds,
            createdAt = sentAt
        )
        if (res.isFailure) {
            offlineSyncQueue?.enqueue(currentUserId, pendingItem)
        }
        store.removeScheduled(currentUserId, record.id)
    }

    fun toggleMessageReaction(peerUid: String, message: ChatMessage, emoji: String) {
        val chatId = computeChatId(currentUserId, peerUid)
        val currentEmoji = message.reactions[currentUserId]
        val nextEmoji = if (currentEmoji == emoji) null else emoji
        viewModelScope.launch {
            val sbRes = supabaseRealtime?.takeIf { it.isReady() }
                ?.setMessageReaction(chatId, message.id, currentUserId, nextEmoji)
            val rtdbRes = repository.setMessageReaction(chatId, message.id, nextEmoji)
            if (sbRes?.isSuccess != true && rtdbRes.isFailure) {
                _statusMessage.value = rtdbRes.exceptionOrNull()?.localizedMessage ?: "Reaction failed"
            }
        }
    }

    fun toggleMessagePinned(peerUid: String, message: ChatMessage) {
        val chatId = computeChatId(currentUserId, peerUid)
        val nextPinned = !message.pinned
        viewModelScope.launch {
            val sbRes = supabaseRealtime?.takeIf { it.isReady() }
                ?.setMessagePinned(chatId, message.id, nextPinned)
            val rtdbRes = repository.setMessagePinned(chatId, message.id, nextPinned)
            if (sbRes?.isSuccess == true || rtdbRes.isSuccess) {
                _statusMessage.value = if (nextPinned) "Message pinned" else "Message unpinned"
            } else {
                _statusMessage.value = rtdbRes.exceptionOrNull()?.localizedMessage ?: "Pin update failed"
            }
        }
    }

    fun unsendMessage(peerUid: String, msgId: String) {
        val chatId = computeChatId(currentUserId, peerUid)
        viewModelScope.launch {
            val sbRes = supabaseRealtime?.takeIf { it.isReady() }?.deleteMessage(chatId, msgId)
            val rtdbRes = repository.deleteMessage(chatId, msgId)
            if (sbRes?.isSuccess == true || rtdbRes.isSuccess) {
                _statusMessage.value = "Message unsent"
            } else {
                _statusMessage.value = rtdbRes.exceptionOrNull()?.localizedMessage ?: "Could not unsend message"
            }
        }
    }

    fun sendPollMessage(peerUid: String, question: String, options: List<String>) {
        if (peerUid in blockedUsers.value || (peerUid == _activeChatPeerUid.value && blockedByActivePeer.value)) {
            _statusMessage.value = "Messaging is unavailable while blocked"
            return
        }
        if (followStatusFor(peerUid) != FollowStatus.MUTUAL) {
            _statusMessage.value = "Mutual follow-back is required to send polls"
            return
        }
        val chatId = computeChatId(currentUserId, peerUid)
        val timer = myActiveChatSettings.value.selfDestructSeconds
        viewModelScope.launch {
            val sbRes = supabaseRealtime?.takeIf { it.isReady() }?.sendMessageWithId(
                chatId = chatId,
                senderUid = currentUserId,
                receiverUid = peerUid,
                text = question.trim(),
                pollQuestion = question.trim(),
                pollOptions = options.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(4),
                selfDestructSeconds = timer
            )
            val rtdbRes = repository.sendPollMessage(
                chatId = chatId,
                peerUid = peerUid,
                question = question,
                options = options,
                selfDestructSeconds = timer
            )
            if (sbRes?.isSuccess != true && rtdbRes.isFailure) {
                _statusMessage.value = rtdbRes.exceptionOrNull()?.localizedMessage ?: "Failed to create poll"
            }
        }
    }

    fun voteChatPoll(peerUid: String, msgId: String, optionIndex: Int) {
        val chatId = computeChatId(currentUserId, peerUid)
        viewModelScope.launch {
            val sbRes = supabaseRealtime?.takeIf { it.isReady() }
                ?.voteChatPoll(chatId, msgId, currentUserId, optionIndex)
            val rtdbRes = repository.voteChatPoll(chatId, msgId, optionIndex)
            if (sbRes?.isSuccess != true && rtdbRes.isFailure) {
                _statusMessage.value = rtdbRes.exceptionOrNull()?.localizedMessage ?: "Vote failed"
            }
        }
    }

    fun translateChatMessage(message: ChatMessage) {
        if (message.text.isBlank()) {
            _statusMessage.value = "Only text messages can be translated"
            return
        }
        if (_translatingMessageId.value == message.id) return
        viewModelScope.launch {
            _translatingMessageId.value = message.id
            aiToolsService.translateChatMessage(
                text = message.text,
                preferredLanguageLabel = preferences.value.languageLabel
            ).onSuccess { translated ->
                _messageTranslations.update { it + (message.id to translated) }
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Translation failed"
            }
            _translatingMessageId.value = null
        }
    }

    fun clearMessageTranslation(msgId: String) {
        _messageTranslations.update { it - msgId }
    }

    fun transcribeVoiceNote(message: ChatMessage) {
        if (message.audioUrl.isBlank()) return
        if (_transcribingMessageId.value == message.id) return
        viewModelScope.launch {
            _transcribingMessageId.value = message.id
            aiToolsService.transcribeVoiceNote(message.audioUrl)
                .onSuccess { transcript ->
                    _voiceTranscripts.update { it + (message.id to transcript) }
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Voice transcription failed"
                }
            _transcribingMessageId.value = null
        }
    }

    fun generateSmartReplies(recentMessages: List<ChatMessage>, peerName: String) {
        if (_isLoadingSmartReplies.value) return
        val textContext = recentMessages
            .filter { it.text.isNotBlank() }
            .takeLast(6)
            .map { (it.senderUid == currentUserId) to it.text }
        if (textContext.isEmpty()) {
            _statusMessage.value = "Need text messages in chat for AI Smart Replies"
            return
        }
        viewModelScope.launch {
            _isLoadingSmartReplies.value = true
            aiToolsService.suggestSmartReplies(textContext, peerName)
                .onSuccess { replies ->
                    _smartReplies.value = replies
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not generate smart replies"
                }
            _isLoadingSmartReplies.value = false
        }
    }

    fun clearSmartReplies() {
        _smartReplies.value = emptyList()
    }

    fun forwardMessage(targetPeerUid: String, message: ChatMessage) {
        val status = followStatusFor(targetPeerUid)
        if (status != FollowStatus.MUTUAL) {
            _statusMessage.value = "Mutual follow-back required to forward here"
            return
        }
        val chatId = computeChatId(currentUserId, targetPeerUid)
        val timer = myActiveChatSettings.value.selfDestructSeconds
        viewModelScope.launch {
            repository.sendMessage(
                chatId = chatId,
                peerUid = targetPeerUid,
                text = message.text,
                imageUrl = message.imageUrl,
                audioUrl = message.audioUrl,
                audioDurationSec = message.audioDurationSec,
                videoUrl = message.videoUrl,
                selfDestructSeconds = timer
            ).onSuccess {
                _statusMessage.value = "Message forwarded"
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Forward failed"
            }
        }
    }

    fun sendPhotoMessage(peerUid: String, imageUri: Uri) {
        if (peerUid in blockedUsers.value || (peerUid == _activeChatPeerUid.value && blockedByActivePeer.value)) {
            _statusMessage.value = "Messaging is unavailable while blocked"
            return
        }
        val status = followStatusFor(peerUid)
        if (status != FollowStatus.MUTUAL) {
            _statusMessage.value = "Mutual follow-back is required to send photos"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            var tempCompressedFile: java.io.File? = null
            try {
                val chatId = computeChatId(currentUserId, peerUid)
                val uploadUri = appContext?.let { ctx ->
                    ImageCompressionUtils.compressImageToTempJpegFile(
                        context = ctx,
                        uri = imageUri,
                        maxDimPx = 1280,
                        targetMaxBytes = 850 * 1024
                    ).getOrNull()?.also { compressedUri ->
                        compressedUri.path?.let { tempCompressedFile = java.io.File(it) }
                    }
                } ?: imageUri

                val uploadResult = storageService.uploadMedia(
                    uri = uploadUri,
                    folder = "chat_photos/$chatId",
                    fallbackMimeType = "image/jpeg",
                    extension = "jpg"
                )
                val resolvedUrl = uploadResult.getOrNull()?.trim()?.takeIf {
                    it.isNotBlank() && !it.equals("null", ignoreCase = true)
                } ?: appContext?.let {
                    ImageCompressionUtils.compressChatPhotoToBase64Fallback(it, imageUri).getOrNull()
                }
                if (resolvedUrl.isNullOrBlank()) {
                    _statusMessage.value = uploadResult.exceptionOrNull()?.localizedMessage ?: "Photo upload failed"
                    return@launch
                }

                val timer = myActiveChatSettings.value.selfDestructSeconds
                val msgId = UUID.randomUUID().toString()
                val now = System.currentTimeMillis()
                val sbRes = supabaseRealtime?.takeIf { it.isConfigured() }?.sendMessageWithId(
                    chatId = chatId,
                    senderUid = currentUserId,
                    receiverUid = peerUid,
                    msgId = msgId,
                    text = "",
                    imageUrl = resolvedUrl,
                    selfDestructSeconds = timer,
                    createdAt = now
                )
                val rtdbRes = repository.sendMessageWithId(
                    chatId = chatId,
                    peerUid = peerUid,
                    msgId = msgId,
                    text = "",
                    imageUrl = resolvedUrl,
                    selfDestructSeconds = timer,
                    createdAt = now
                )
                if (sbRes?.isSuccess != true && rtdbRes.isFailure) {
                    _statusMessage.value = rtdbRes.exceptionOrNull()?.localizedMessage ?: "Failed to send photo message"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _statusMessage.value = t.localizedMessage ?: "Failed to send photo message"
            } finally {
                runCatching { tempCompressedFile?.delete() }
                _isBusy.value = false
            }
        }
    }

    fun sendVoiceMessage(peerUid: String, audioUri: Uri, durationSec: Int) {
        if (peerUid in blockedUsers.value || (peerUid == _activeChatPeerUid.value && blockedByActivePeer.value)) {
            _statusMessage.value = "Messaging is unavailable while blocked"
            return
        }
        val status = followStatusFor(peerUid)
        if (status != FollowStatus.MUTUAL) {
            _statusMessage.value = "Mutual follow-back is required to send voice messages"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val chatId = computeChatId(currentUserId, peerUid)
                val uploadResult = storageService.uploadMedia(
                    uri = audioUri,
                    folder = "chat_voice/$chatId",
                    fallbackMimeType = "audio/mp4",
                    extension = "m4a"
                )
                uploadResult.fold(
                    onSuccess = { url ->
                        val timer = myActiveChatSettings.value.selfDestructSeconds
                        val msgId = UUID.randomUUID().toString()
                        val now = System.currentTimeMillis()
                        val sbRes = supabaseRealtime?.takeIf { it.isConfigured() }?.sendMessageWithId(
                            chatId = chatId,
                            senderUid = currentUserId,
                            receiverUid = peerUid,
                            msgId = msgId,
                            text = "",
                            audioUrl = url,
                            audioDurationSec = durationSec.coerceAtLeast(1),
                            selfDestructSeconds = timer,
                            createdAt = now
                        )
                        val rtdbRes = repository.sendMessageWithId(
                            chatId = chatId,
                            peerUid = peerUid,
                            msgId = msgId,
                            text = "",
                            audioUrl = url,
                            audioDurationSec = durationSec.coerceAtLeast(1),
                            selfDestructSeconds = timer,
                            createdAt = now
                        )
                        if (sbRes?.isSuccess != true && rtdbRes.isFailure) {
                            _statusMessage.value = rtdbRes.exceptionOrNull()?.localizedMessage ?: "Failed to send voice message"
                        }
                    },
                    onFailure = { err ->
                        _statusMessage.value = err.localizedMessage ?: "Voice upload failed. Please try again."
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _statusMessage.value = t.localizedMessage ?: "Voice upload failed"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun sendVideoMessage(peerUid: String, videoUri: Uri) {
        if (peerUid in blockedUsers.value || (peerUid == _activeChatPeerUid.value && blockedByActivePeer.value)) {
            _statusMessage.value = "Messaging is unavailable while blocked"
            return
        }
        val status = followStatusFor(peerUid)
        if (status != FollowStatus.MUTUAL) {
            _statusMessage.value = "Mutual follow-back is required to send videos"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val chatId = computeChatId(currentUserId, peerUid)
                val primaryResult = storageService.uploadMedia(
                    uri = videoUri,
                    folder = "chat_videos/$chatId",
                    fallbackMimeType = "video/mp4",
                    extension = "mp4"
                )
                val resolvedResult = if (primaryResult.isSuccess) {
                    primaryResult
                } else {
                    storageService.uploadReelToFirebaseStorage(
                        uri = videoUri,
                        userId = "chat_${chatId}_$currentUserId",
                        extension = "mp4"
                    )
                }
                resolvedResult.fold(
                    onSuccess = { url ->
                        val timer = myActiveChatSettings.value.selfDestructSeconds
                        val msgId = UUID.randomUUID().toString()
                        val now = System.currentTimeMillis()
                        val sbRes = supabaseRealtime?.takeIf { it.isConfigured() }?.sendMessageWithId(
                            chatId = chatId,
                            senderUid = currentUserId,
                            receiverUid = peerUid,
                            msgId = msgId,
                            text = "",
                            videoUrl = url,
                            selfDestructSeconds = timer,
                            createdAt = now
                        )
                        val rtdbRes = repository.sendMessageWithId(
                            chatId = chatId,
                            peerUid = peerUid,
                            msgId = msgId,
                            text = "",
                            videoUrl = url,
                            selfDestructSeconds = timer,
                            createdAt = now
                        )
                        if (sbRes?.isSuccess != true && rtdbRes.isFailure) {
                            _statusMessage.value = rtdbRes.exceptionOrNull()?.localizedMessage ?: "Failed to send video message"
                        }
                    },
                    onFailure = { err ->
                        _statusMessage.value = err.localizedMessage
                            ?: primaryResult.exceptionOrNull()?.localizedMessage
                            ?: "Video upload failed"
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _statusMessage.value = t.localizedMessage ?: "Video upload failed"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun setCustomWallpaper(peerUid: String, imageUri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val chatId = computeChatId(currentUserId, peerUid)
            storageService.uploadMedia(
                uri = imageUri,
                folder = "wallpapers/$chatId/$currentUserId",
                fallbackMimeType = "image/jpeg",
                extension = "jpg"
            ).fold(
                onSuccess = { url ->
                    repository.updateChatWallpaper(chatId, url)
                        .onSuccess { _statusMessage.value = "Custom chat wallpaper updated" }
                        .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to save wallpaper" }
                },
                onFailure = { err ->
                    _statusMessage.value = err.localizedMessage ?: "Wallpaper upload failed"
                }
            )
            _isBusy.value = false
        }
    }

    fun clearCustomWallpaper(peerUid: String) {
        viewModelScope.launch {
            val chatId = computeChatId(currentUserId, peerUid)
            repository.updateChatWallpaper(chatId, "")
                .onSuccess { _statusMessage.value = "Wallpaper reset to default" }
        }
    }

    fun updateSelfDestructTimer(peerUid: String, seconds: Long) {
        viewModelScope.launch {
            val chatId = computeChatId(currentUserId, peerUid)
            repository.updateSelfDestructTimer(chatId, seconds)
                .onSuccess {
                    val label = if (seconds <= 0L) "Off" else "${seconds}s"
                    _statusMessage.value = "Self-destruct timer: $label"
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to set timer" }
        }
    }

    fun toggleCallsLocked(peerUid: String) {
        viewModelScope.launch {
            val chatId = computeChatId(currentUserId, peerUid)
            val next = !myActiveChatSettings.value.callsLocked
            repository.toggleCallsLocked(chatId, next)
                .onSuccess {
                    _statusMessage.value = if (next) "Calls locked for this chat" else "Calls unlocked"
                }
        }
    }

    fun toggleAntiScreenshot(peerUid: String) {
        viewModelScope.launch {
            val chatId = computeChatId(currentUserId, peerUid)
            val next = !myActiveChatSettings.value.antiScreenshot
            repository.toggleAntiScreenshot(chatId, next)
                .onSuccess {
                    _statusMessage.value = if (next) "Anti-Screenshot Shield active" else "Anti-Screenshot Shield off"
                }
        }
    }

    fun toggleBlockPeer(peerUid: String) {
        viewModelScope.launch {
            val currentlyBlocked = peerUid in blockedUsers.value
            val nextBlocked = !currentlyBlocked
            _pendingBlockOverrides.update { it + (peerUid to nextBlocked) }
            val sbRes = supabaseRealtime?.takeIf { it.isConfigured() }
                ?.toggleBlockUser(currentUserId, peerUid, currentlyBlocked)
            val rtdbRes = repository.toggleBlockUser(peerUid, currentlyBlocked)
            if (nextBlocked) {
                // Instagram-style: remove follows in both directions when blocking
                runCatching { repository.toggleFollow(peerUid, true) }
            }
            if (sbRes?.isSuccess == true || rtdbRes.isSuccess) {
                delay(300L)
                _pendingBlockOverrides.update { it - peerUid }
                _statusMessage.value = if (currentlyBlocked) {
                    "User unblocked"
                } else {
                    "User blocked • they can no longer message or call you"
                }
            } else {
                _pendingBlockOverrides.update { it - peerUid }
                _statusMessage.value = rtdbRes.exceptionOrNull()?.localizedMessage ?: "Failed to update block state"
            }
        }
    }

    fun clearChatHistory(peerUid: String) {
        viewModelScope.launch {
            val chatId = computeChatId(currentUserId, peerUid)
            val sbRes = supabaseRealtime?.takeIf { it.isReady() }?.clearChatHistory(chatId)
            val rtdbRes = repository.clearChatHistory(chatId)
            if (sbRes?.isSuccess == true || rtdbRes.isSuccess) {
                _statusMessage.value = "Chat history cleared"
            } else {
                _statusMessage.value = rtdbRes.exceptionOrNull()?.localizedMessage ?: "Failed to clear chat"
            }
        }
    }

    fun uploadAndPublishReel(
        videoUri: Uri,
        caption: String,
        filterName: String = "Original",
        music: MusicAttachment? = null,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val musicResult = resolveMusicUpload(music)
            if (musicResult.isFailure) {
                _statusMessage.value = musicResult.exceptionOrNull()?.localizedMessage ?: "Music upload failed"
                _isBusy.value = false
                return@launch
            }
            val resolvedMusic = musicResult.getOrDefault(ResolvedMusicAttachment())
            storageService.uploadReelToFirebaseStorage(
                uri = videoUri,
                userId = currentUserId,
                extension = "mp4"
            ).fold(
                onSuccess = { videoUrl ->
                    val sharedId = UUID.randomUUID().toString()
                    val me = currentUserProfile.value
                    val rtdbRes = repository.publishReel(
                        videoUrl = videoUrl,
                        caption = caption,
                        author = me,
                        filterName = filterName,
                        musicTitle = resolvedMusic.title,
                        musicArtist = resolvedMusic.artist,
                        musicUrl = resolvedMusic.url,
                        musicStartMs = resolvedMusic.startMs,
                        musicDurationMs = resolvedMusic.durationMs,
                        musicArtworkUrl = resolvedMusic.artworkUrl,
                        supabaseUserId = currentUserId,
                        explicitId = sharedId
                    )
                    val reelObj = rtdbRes.getOrNull() ?: ReelItem(
                        id = sharedId,
                        authorUid = currentUserId,
                        supabaseUserId = me.supabaseUserId.ifBlank { currentUserId },
                        authorName = me.displayName.ifBlank { me.handle },
                        authorPhotoUrl = me.photoUrl,
                        videoUrl = videoUrl,
                        caption = caption.trim(),
                        filterName = filterName.ifBlank { "Original" },
                        musicTitle = resolvedMusic.title.trim(),
                        musicArtist = resolvedMusic.artist.trim(),
                        musicUrl = resolvedMusic.url.trim(),
                        musicStartMs = resolvedMusic.startMs.coerceAtLeast(0L),
                        musicDurationMs = resolvedMusic.durationMs.coerceIn(5_000L, 30_000L),
                        musicArtworkUrl = resolvedMusic.artworkUrl.trim(),
                        likes = emptyMap(),
                        createdAt = System.currentTimeMillis()
                    )
                    val sbRes = supabaseRealtime?.publishReel(reelObj)
                    if (rtdbRes.isSuccess || sbRes?.isSuccess == true) {
                        _statusMessage.value = "Reel uploaded & published!"
                        onComplete()
                    } else {
                        _statusMessage.value = rtdbRes.exceptionOrNull()?.localizedMessage ?: "Failed to index reel"
                    }
                },
                onFailure = { err ->
                    _statusMessage.value = err.localizedMessage ?: "Video upload failed"
                }
            )
            _isBusy.value = false
        }
    }

    fun toggleLikeReel(reel: ReelItem) {
        viewModelScope.launch {
            val liked = currentUserId in reel.likes
            repository.toggleLikeReel(reel.id, liked, likeUserId = currentUserId)
            supabaseRealtime?.toggleLikeReel(reel.id, liked, likeUserId = currentUserId)
        }
    }

    fun observeReelComments(reelId: String): Flow<List<ReelComment>> =
        if (reelId.isBlank()) flowOf(emptyList())
        else repository.observeReelComments(reelId).catch { emit(emptyList()) }

    fun addReelComment(reelId: String, text: String, onDone: () -> Unit = {}) {
        val clean = text.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            repository.addReelComment(
                reelId = reelId,
                text = clean,
                author = currentUserProfile.value,
                supabaseUserId = currentUserId
            ).onSuccess {
                onDone()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to post comment"
            }
        }
    }

    @Volatile
    private var activeCallStartedAtMs: Long = 0L

    private fun currentCallMonthKey(): String =
        java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US).format(java.util.Date())

    private suspend fun resolvePreferredCallProvider(): String {
        val usedMinutes = supabaseRealtime
            ?.fetchMonthlyCallUsedMinutes(currentCallMonthKey())
            ?.getOrDefault(0) ?: 0
        return if (usedMinutes >= 9800) "zego" else "agora"
    }

    fun startCall(peer: UserProfile, isVideo: Boolean) {
        if (followStatusFor(peer.uid) != FollowStatus.MUTUAL) {
            _statusMessage.value = "Mutual follow-back is required to start a call"
            return
        }
        if (peer.uid in blockedUsers.value || blockedByActivePeer.value) {
            _statusMessage.value = "Calls are unavailable while blocked"
            return
        }
        if (myActiveChatSettings.value.callsLocked || peerActiveChatSettings.value.callsLocked) {
            _statusMessage.value = "Calls are locked for this conversation"
            return
        }
        viewModelScope.launch {
            val provider = resolvePreferredCallProvider()
            repository.startCall(currentUserProfile.value, peer, isVideo, provider = provider)
                .onSuccess { session ->
                    activeCallStartedAtMs = System.currentTimeMillis()
                    _activeCallId.value = session.callId
                    agoraCallManager.joinCall(
                        channelName = session.channelName,
                        isVideo = isVideo,
                        localUidSeed = currentUserId,
                        preferredProvider = session.provider.ifBlank { provider }
                    )
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to initiate call" }
        }
    }

    fun acceptIncomingCall(call: CallSession) {
        appContext?.let { IncomingCallForegroundService.stop(it) }
        CallRingtoneManager.stopRinging(appContext)
        lastAlertedCallId = null
        viewModelScope.launch {
            val provider = call.provider.trim().lowercase().ifBlank { resolvePreferredCallProvider() }
            repository.updateCallStatus(call.callId, call.callerUid, call.calleeUid, "accepted")
            activeCallStartedAtMs = System.currentTimeMillis()
            _activeCallId.value = call.callId
            agoraCallManager.joinCall(
                channelName = call.channelName,
                isVideo = call.videoCall,
                localUidSeed = currentUserId,
                preferredProvider = provider
            )
        }
    }

    fun declineIncomingCall(call: CallSession) {
        appContext?.let { IncomingCallForegroundService.stop(it) }
        CallRingtoneManager.stopRinging(appContext)
        lastAlertedCallId = null
        viewModelScope.launch {
            repository.updateCallStatus(call.callId, call.callerUid, call.calleeUid, "declined")
            runCatching {
                supabaseRealtime?.logMissedCallMessage(
                    callId = call.callId,
                    callerUid = call.callerUid,
                    calleeUid = call.calleeUid,
                    isVideo = call.videoCall
                )
            }
        }
    }

    fun endActiveCall() {
        val call = activeCall.value
        val startedAt = activeCallStartedAtMs
        activeCallStartedAtMs = 0L
        appContext?.let { IncomingCallForegroundService.stop(it) }
        CallRingtoneManager.stopRinging(appContext)
        lastAlertedCallId = null
        agoraCallManager.leaveAndDestroy()
        _activeCallId.value = null
        if (call != null) {
            viewModelScope.launch {
                repository.updateCallStatus(call.callId, call.callerUid, call.calleeUid, "ended")
                if (startedAt > 0L) {
                    val elapsedMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1_000L)
                    val mins = kotlin.math.ceil(elapsedMs / 60_000.0).toInt().coerceAtLeast(1)
                    runCatching { supabaseRealtime?.addCallMinutes(mins) }
                }
            }
        }
    }

    // --- Group Audio / Video Live Rooms ---

    fun createAndJoinLiveRoom(title: String, videoRoom: Boolean) {
        if (_activeCallId.value != null) {
            _statusMessage.value = "End your active 1:1 call before starting a Live Room"
            return
        }
        viewModelScope.launch {
            repository.createLiveRoom(
                title = title,
                host = currentUserProfile.value,
                videoRoom = videoRoom
            ).onSuccess { room ->
                _activeLiveRoomId.value = room.id
                agoraCallManager.joinRoomChannel(room.channelName, videoRoom, currentUserId)
                _statusMessage.value = "Live Room started: ${room.title}"
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to create Live Room"
            }
        }
    }

    fun joinLiveRoom(room: LiveRoom, withVideo: Boolean = room.videoRoom) {
        if (_activeCallId.value != null) {
            _statusMessage.value = "End your active call before joining a Live Room"
            return
        }
        viewModelScope.launch {
            val useVideo = room.videoRoom && withVideo
            repository.joinLiveRoom(
                roomId = room.id,
                me = currentUserProfile.value,
                videoOn = useVideo
            ).onSuccess {
                _activeLiveRoomId.value = room.id
                agoraCallManager.joinRoomChannel(room.channelName, useVideo, currentUserId)
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not join Live Room"
            }
        }
    }

    fun toggleLiveRoomMute() {
        agoraCallManager.toggleMute()
        val roomId = _activeLiveRoomId.value ?: return
        val st = agoraCallManager.state.value
        viewModelScope.launch {
            repository.updateLiveRoomParticipantState(
                roomId = roomId,
                isMuted = st.isMuted,
                isVideoOn = !st.isCameraOff
            )
        }
    }

    fun toggleLiveRoomVideo() {
        agoraCallManager.toggleCamera()
        val roomId = _activeLiveRoomId.value ?: return
        val st = agoraCallManager.state.value
        viewModelScope.launch {
            repository.updateLiveRoomParticipantState(
                roomId = roomId,
                isMuted = st.isMuted,
                isVideoOn = !st.isCameraOff
            )
        }
    }

    fun sendLiveRoomReaction(emoji: String) {
        val roomId = _activeLiveRoomId.value ?: return
        viewModelScope.launch {
            repository.sendLiveRoomReaction(roomId, emoji)
        }
    }

    fun leaveActiveLiveRoom() {
        val roomId = _activeLiveRoomId.value ?: return
        val room = activeLiveRoom.value
        val isHost = room?.hostUid == currentUserId
        agoraCallManager.leaveAndDestroy()
        _activeLiveRoomId.value = null
        viewModelScope.launch {
            repository.leaveLiveRoom(roomId, isHost = isHost)
        }
    }

    // --- Chat Lock Vault Security (Biometric, Voice, Real & Decoy PIN, Intruder Selfie & Recovery) ---

    fun isChatLocked(peerUid: String): Boolean =
        peerUid in vaultState.value.lockedPeerUids

    fun lockVaultSession() {
        _isVaultUnlocked.value = false
        _isDecoyVaultMode.value = false
    }

    fun unlockWithBiometric() {
        _isDecoyVaultMode.value = false
        _isVaultUnlocked.value = true
        viewModelScope.launch {
            chatVaultStore.updateVault(currentUserId) { it.copy(failedAttempts = 0) }
        }
    }

    fun unlockVaultFromStealthOwnerCheck() {
        _isDecoyVaultMode.value = false
        _isVaultUnlocked.value = true
    }

    suspend fun attemptPinUnlock(rawPin: String): VaultUnlockOutcome {
        val current = vaultState.value
        val normalized = VaultCryptoHelper.normalizePin(rawPin)
        val realOk = current.pinHash.isNotBlank() &&
            VaultCryptoHelper.verifySecret(normalized, current.pinSalt, current.pinHash)
        if (realOk) {
            chatVaultStore.updateVault(currentUserId) { it.copy(failedAttempts = 0) }
            _isDecoyVaultMode.value = false
            _isVaultUnlocked.value = true
            return VaultUnlockOutcome(success = true, failedAttempts = 0, shouldCaptureIntruderSelfie = false, isDecoy = false)
        }
        val decoyOk = current.decoyPinHash.isNotBlank() &&
            VaultCryptoHelper.verifySecret(normalized, current.decoyPinSalt, current.decoyPinHash)
        if (decoyOk) {
            chatVaultStore.updateVault(currentUserId) { it.copy(failedAttempts = 0) }
            _isVaultUnlocked.value = false
            _isDecoyVaultMode.value = true
            return VaultUnlockOutcome(success = true, failedAttempts = 0, shouldCaptureIntruderSelfie = false, isDecoy = true)
        }
        var nextFailed = current.failedAttempts + 1
        chatVaultStore.updateVault(currentUserId) { state ->
            nextFailed = state.failedAttempts + 1
            state.copy(failedAttempts = nextFailed)
        }
        return VaultUnlockOutcome(
            success = false,
            failedAttempts = nextFailed,
            shouldCaptureIntruderSelfie = current.intruderSelfieEnabled && nextFailed >= 2
        )
    }

    suspend fun attemptVoiceUnlock(candidates: List<String>): VaultUnlockOutcome {
        val current = vaultState.value
        val matched = current.voicePassphraseHash.isNotBlank() && candidates.any { candidate ->
            val norm = VaultCryptoHelper.normalizeVoicePhrase(candidate)
            VaultCryptoHelper.verifySecret(norm, current.voicePassphraseSalt, current.voicePassphraseHash)
        }
        return if (matched) {
            chatVaultStore.updateVault(currentUserId) { it.copy(failedAttempts = 0) }
            _isVaultUnlocked.value = true
            VaultUnlockOutcome(success = true, failedAttempts = 0, shouldCaptureIntruderSelfie = false)
        } else {
            var nextFailed = current.failedAttempts + 1
            chatVaultStore.updateVault(currentUserId) { state ->
                nextFailed = state.failedAttempts + 1
                state.copy(failedAttempts = nextFailed)
            }
            VaultUnlockOutcome(
                success = false,
                failedAttempts = nextFailed,
                shouldCaptureIntruderSelfie = current.intruderSelfieEnabled && nextFailed >= 2
            )
        }
    }

    fun recordIntruderSelfie(
        savedUri: String,
        locationLabel: String,
        targetPeerUid: String,
        attemptCount: Int
    ) {
        viewModelScope.launch {
            val event = IntruderEvent(
                id = UUID.randomUUID().toString(),
                timestamp = System.currentTimeMillis(),
                attemptCount = attemptCount,
                savedUri = savedUri,
                savedLocationLabel = locationLabel,
                targetPeerUid = targetPeerUid
            )
            chatVaultStore.updateVault(currentUserId) { state ->
                state.copy(
                    intruderEvents = (state.intruderEvents + event).takeLast(15),
                    hasUnseenIntruderAlert = true
                )
            }
        }
    }

    fun dismissIntruderAlert() {
        viewModelScope.launch {
            chatVaultStore.updateVault(currentUserId) { it.copy(hasUnseenIntruderAlert = false) }
        }
    }

    fun clearIntruderEvents() {
        viewModelScope.launch {
            chatVaultStore.updateVault(currentUserId) {
                it.copy(intruderEvents = emptyList(), hasUnseenIntruderAlert = false)
            }
            _statusMessage.value = "Security alert log cleared"
        }
    }

    fun setChatLocked(peerUid: String, locked: Boolean) {
        viewModelScope.launch {
            chatVaultStore.updateVault(currentUserId) { state ->
                val updated = if (locked) state.lockedPeerUids + peerUid else state.lockedPeerUids - peerUid
                state.copy(lockedPeerUids = updated)
            }
            _statusMessage.value = if (locked) "Chat moved to Locked Chats Vault" else "Chat removed from Vault"
        }
    }

    fun saveVaultConfiguration(
        rawPin: String,
        rawVoicePhrase: String,
        keepExistingPinIfBlank: Boolean,
        keepExistingVoiceIfBlank: Boolean,
        biometricEnabled: Boolean,
        intruderSelfieEnabled: Boolean,
        retainedExistingQuestions: List<SecurityQuestionRecord>,
        newQuestionDrafts: List<SecurityQuestionDraft>,
        autoLockPeerUid: String? = null,
        rawDecoyPin: String = "",
        keepExistingDecoyIfBlank: Boolean = true,
        clearDecoyPin: Boolean = false,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val current = vaultState.value
        val normalizedPin = VaultCryptoHelper.normalizePin(rawPin)
        val hasExistingPin = current.pinHash.isNotBlank() && keepExistingPinIfBlank
        if (normalizedPin.isBlank() && !hasExistingPin) {
            onError("Enter a 4 to 6 digit backup PIN")
            return
        }
        if (normalizedPin.isNotBlank() && normalizedPin.length < 4) {
            onError("PIN must be at least 4 digits")
            return
        }

        val normalizedDecoyPin = VaultCryptoHelper.normalizePin(rawDecoyPin)
        if (!clearDecoyPin && normalizedDecoyPin.isNotBlank()) {
            if (normalizedDecoyPin.length < 4) {
                onError("Decoy PIN must be at least 4 digits")
                return
            }
            val matchesNewReal = normalizedPin.isNotBlank() && normalizedDecoyPin == normalizedPin
            val matchesOldReal = normalizedPin.isBlank() && current.pinHash.isNotBlank() &&
                VaultCryptoHelper.verifySecret(normalizedDecoyPin, current.pinSalt, current.pinHash)
            if (matchesNewReal || matchesOldReal) {
                onError("Decoy PIN must be different from your Real Vault PIN")
                return
            }
        }

        val validDrafts = newQuestionDrafts.filter {
            it.question.isNotBlank() && it.plainAnswer.isNotBlank()
        }
        if (retainedExistingQuestions.isEmpty() && validDrafts.isEmpty()) {
            onError("Add at least 1 security question & answer for lock recovery")
            return
        }

        val hashedDrafts = validDrafts.map { draft ->
            val normAnswer = VaultCryptoHelper.normalizeSecurityAnswer(draft.plainAnswer)
            val (salt, hash) = VaultCryptoHelper.hashSecret(normAnswer)
            SecurityQuestionRecord(
                id = draft.id,
                question = draft.question.trim(),
                salt = salt,
                answerHash = hash
            )
        }
        val finalQuestions = retainedExistingQuestions + hashedDrafts

        val (pinSalt, pinHash) = if (normalizedPin.isNotBlank()) {
            VaultCryptoHelper.hashSecret(normalizedPin)
        } else {
            current.pinSalt to current.pinHash
        }

        val (decoySalt, decoyHash) = when {
            clearDecoyPin -> "" to ""
            normalizedDecoyPin.isNotBlank() -> VaultCryptoHelper.hashSecret(normalizedDecoyPin)
            keepExistingDecoyIfBlank -> current.decoyPinSalt to current.decoyPinHash
            else -> "" to ""
        }

        val normalizedVoice = VaultCryptoHelper.normalizeVoicePhrase(rawVoicePhrase)
        val (voiceSalt, voiceHash) = when {
            normalizedVoice.isNotBlank() -> VaultCryptoHelper.hashSecret(normalizedVoice)
            keepExistingVoiceIfBlank -> current.voicePassphraseSalt to current.voicePassphraseHash
            else -> "" to ""
        }

        viewModelScope.launch {
            chatVaultStore.updateVault(currentUserId) { state ->
                val lockedSet = if (!autoLockPeerUid.isNullOrBlank()) {
                    state.lockedPeerUids + autoLockPeerUid
                } else {
                    state.lockedPeerUids
                }
                state.copy(
                    isConfigured = true,
                    pinSalt = pinSalt,
                    pinHash = pinHash,
                    decoyPinSalt = decoySalt,
                    decoyPinHash = decoyHash,
                    voicePassphraseSalt = voiceSalt,
                    voicePassphraseHash = voiceHash,
                    biometricEnabled = biometricEnabled,
                    intruderSelfieEnabled = intruderSelfieEnabled,
                    securityQuestions = finalQuestions,
                    lockedPeerUids = lockedSet,
                    failedAttempts = 0
                )
            }
            repository.saveVaultRecovery(finalQuestions)
            _statusMessage.value = if (!autoLockPeerUid.isNullOrBlank()) {
                "Vault security saved & chat locked"
            } else {
                "Chat Lock & Vault Security saved"
            }
            onSuccess()
        }
    }

    suspend fun verifySecurityAnswersAndReset(
        answersByQuestionId: Map<String, String>,
        newRawPin: String,
        newRawVoicePhrase: String
    ): Result<Unit> {
        val current = vaultState.value
        val questions = current.securityQuestions
        if (questions.isEmpty()) {
            return Result.failure(IllegalStateException("No security questions saved for this vault"))
        }
        val allMatched = questions.all { q ->
            val candidate = VaultCryptoHelper.normalizeSecurityAnswer(answersByQuestionId[q.id].orEmpty())
            VaultCryptoHelper.verifySecret(candidate, q.salt, q.answerHash)
        }
        if (!allMatched) {
            return Result.failure(IllegalArgumentException("One or more security answers do not match"))
        }

        val normPin = VaultCryptoHelper.normalizePin(newRawPin)
        if (normPin.length < 4) {
            return Result.failure(IllegalArgumentException("New PIN must be at least 4 digits"))
        }
        val (pinSalt, pinHash) = VaultCryptoHelper.hashSecret(normPin)
        val normVoice = VaultCryptoHelper.normalizeVoicePhrase(newRawVoicePhrase)
        val (voiceSalt, voiceHash) = if (normVoice.isNotBlank()) {
            VaultCryptoHelper.hashSecret(normVoice)
        } else {
            current.voicePassphraseSalt to current.voicePassphraseHash
        }

        chatVaultStore.updateVault(currentUserId) { state ->
            state.copy(
                isConfigured = true,
                pinSalt = pinSalt,
                pinHash = pinHash,
                voicePassphraseSalt = voiceSalt,
                voicePassphraseHash = voiceHash,
                failedAttempts = 0
            )
        }
        _isVaultUnlocked.value = true
        _statusMessage.value = "Vault PIN & lock reset successfully"
        return Result.success(Unit)
    }

    fun publishAppUpdateConfig(
        minRequiredVersionCode: Int,
        latestVersionCode: Int,
        latestVersionName: String,
        forceUpdate: Boolean,
        updateTitle: String,
        releaseNotes: String,
        updateUrl: String,
        apkDownloadUrl: String = "",
        githubRepo: String = "",
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val cleanUrl = updateUrl.trim()
            val cleanApkUrl = apkDownloadUrl.trim().ifBlank { cleanUrl }
            val config = AppUpdateConfig(
                minRequiredVersionCode = minRequiredVersionCode.coerceAtLeast(1),
                latestVersionCode = latestVersionCode.coerceAtLeast(minRequiredVersionCode.coerceAtLeast(1)),
                latestVersionName = latestVersionName.trim().ifBlank { "1.0" },
                forceUpdate = forceUpdate,
                updateTitle = updateTitle.trim().ifBlank { "New X Flox Update Available" },
                releaseNotes = releaseNotes.trim().ifBlank {
                    "Update X Flox to the newest version to continue."
                },
                updateUrl = cleanUrl,
                apkDownloadUrl = cleanApkUrl,
                githubRepo = githubRepo.trim(),
                source = "FIREBASE_RTDB"
            )
            repository.publishAppUpdateConfig(config).fold(
                onSuccess = {
                    _statusMessage.value = "Force update policy pushed (v${config.latestVersionName})"
                    onDone()
                },
                onFailure = { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to push update policy"
                }
            )
            _isBusy.value = false
        }
    }

    fun refreshMyApps() {
        viewModelScope.launch {
            _isRefreshingMyApps.value = true
            runCatching { supabaseRealtime?.fetchMyApps() }
            val feedUrl = _latestMyAppsFeedUrl.value
            if (feedUrl.isNotBlank()) {
                _remoteFeedMyApps.value = repository.fetchMyAppsFromJsonUrl(feedUrl)
            }
            _isRefreshingMyApps.value = false
        }
    }

    fun isStrictStoreAdmin(): Boolean =
        com.arshfaris.xflox.config.AppConfig.isStrictStoreAdmin(sessionEmail)

    suspend fun uploadStoreAssetToSupabase(
        uri: Uri,
        folder: String,
        mimeType: String,
        extension: String
    ): Result<String> {
        val ctx = appContext ?: return Result.failure(IllegalStateException("Context unavailable"))
        return com.arshfaris.xflox.data.SupabaseStorageService.uploadStoreAsset(
            context = ctx,
            uri = uri,
            folder = folder,
            mimeType = mimeType,
            extension = extension
        )
    }

    fun publishMyApp(
        app: MyAppListing,
        downloadUrl: String = app.apkUrl,
        onComplete: (Result<Unit>) -> Unit = {}
    ) {
        if (!isStrictStoreAdmin()) {
            val err = SecurityException("Only arshfaris23@gmail.com can publish apps.")
            _statusMessage.value = err.message
            onComplete(Result.failure(err))
            return
        }
        viewModelScope.launch {
            val sb = supabaseRealtime
            if (sb == null) {
                val err = IllegalStateException("Supabase is not connected")
                _statusMessage.value = err.message
                onComplete(Result.failure(err))
                return@launch
            }
            val res = sb.publishMyApp(app, downloadUrl)
            res.onSuccess {
                _statusMessage.value = "Published ${app.name}"
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to publish app"
            }
            onComplete(res)
        }
    }

    fun deleteMyApp(appId: String, onComplete: (Result<Unit>) -> Unit = {}) {
        if (!isStrictStoreAdmin()) {
            val err = SecurityException("Only arshfaris23@gmail.com can delete apps.")
            _statusMessage.value = err.message
            onComplete(Result.failure(err))
            return
        }
        viewModelScope.launch {
            val sb = supabaseRealtime ?: return@launch
            val res = sb.deleteMyApp(appId)
            res.onSuccess {
                _statusMessage.value = "App removed from Mini Store"
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to delete app"
            }
            onComplete(res)
        }
    }

    fun claimVipTickReward(onComplete: (Result<Long>) -> Unit = {}) {
        viewModelScope.launch {
            val sb = supabaseRealtime
            if (sb == null) {
                val err = IllegalStateException("Supabase is not connected")
                _statusMessage.value = err.message
                onComplete(Result.failure(err))
                return@launch
            }
            val res = sb.grantVipTick(currentUserId)
            res.onSuccess {
                _statusMessage.value = "VIP Yellow Tick activated!"
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to activate VIP Tick"
            }
            onComplete(res)
        }
    }

    fun adminGrantVip24h(targetUid: String) {
        if (!isStrictStoreAdmin()) return
        viewModelScope.launch {
            val existing = users.value.firstOrNull { it.uid == targetUid }?.vipUntil ?: 0L
            val base = maxOf(existing, System.currentTimeMillis())
            val next = base + 24L * 3600_000L
            supabaseRealtime?.adminSetVip(targetUid, next)
                ?.onSuccess {
                    _statusMessage.value = "Granted +24h VIP Yellow Tick"
                    supabaseRealtime?.fetchAdminDashboardStats()
                }
                ?.onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to grant VIP"
                }
        }
    }

    fun adminRevokeVip(targetUid: String) {
        if (!isStrictStoreAdmin()) return
        viewModelScope.launch {
            supabaseRealtime?.adminSetVip(targetUid, 0L)
                ?.onSuccess {
                    _statusMessage.value = "VIP Tick revoked"
                    supabaseRealtime?.fetchAdminDashboardStats()
                }
                ?.onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to revoke VIP"
                }
        }
    }

    fun reportUser(reportedUid: String, reason: String, details: String = "", onDone: (Boolean) -> Unit = {}) {
        if (reportedUid.isBlank()) {
            onDone(false)
            return
        }
        viewModelScope.launch {
            val res = supabaseRealtime?.submitUserReport(
                reporterUid = currentUserId,
                reportedUid = reportedUid,
                reason = reason,
                details = details
            )
            if (res?.isSuccess == true) {
                _statusMessage.value = "Report submitted to X Flox Admin"
                onDone(true)
            } else {
                _statusMessage.value = res?.exceptionOrNull()?.localizedMessage ?: "Failed to submit report"
                onDone(false)
            }
        }
    }

    fun adminDeleteAllDirtyChats(targetUid: String) {
        if (!isStrictStoreAdmin()) return
        viewModelScope.launch {
            supabaseRealtime?.deleteAllDirtyChatsForUser(targetUid)
                ?.onSuccess {
                    _statusMessage.value = "All messages for user deleted from Supabase"
                    supabaseRealtime?.fetchAdminDashboardStats()
                }
                ?.onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to delete user chats"
                }
        }
    }

    fun adminDismissReport(reportId: String) {
        if (!isStrictStoreAdmin()) return
        viewModelScope.launch {
            supabaseRealtime?.dismissUserReport(reportId)
                ?.onSuccess { _statusMessage.value = "Report dismissed" }
                ?.onFailure { err -> _statusMessage.value = err.localizedMessage ?: "Failed to dismiss report" }
        }
    }

    override fun onCleared() {
        super.onCleared()
        com.arshfaris.xflox.data.AppPresenceTracker.unbindAndGoOffline()
        networkMonitor?.stop()
        supabaseRealtime?.stop()
        chatAlertJobs.values.forEach { it.cancel() }
        chatAlertJobs.clear()
        CallRingtoneManager.stopRinging(appContext)
        agoraCallManager.leaveAndDestroy()
    }
}
