package com.arshfaris.xflox.data

import android.content.Context
import android.util.Log
import com.arshfaris.xflox.config.AppConfig
import com.arshfaris.xflox.model.AdminBlockPair
import com.arshfaris.xflox.model.AdminDashboardSnapshot
import com.arshfaris.xflox.model.AdminUserActivity
import com.arshfaris.xflox.model.AppNotification
import com.arshfaris.xflox.model.ChatMessage
import com.arshfaris.xflox.model.FeedPost
import com.arshfaris.xflox.model.MyAppListing
import com.arshfaris.xflox.model.ReelItem
import com.arshfaris.xflox.model.StoryItem
import com.arshfaris.xflox.model.UserProfile
import com.arshfaris.xflox.model.UserReport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Supabase Realtime + PostgREST service for:
 * - Profiles & unique @usernames
 * - Real-time Followers / Following / Follow-Back & live counts
 * - Instagram-style Blocking (mutual restriction enforced in app & Postgres RLS)
 * - Real-time Chat messages (text, media URLs, replies, polls, reactions, pins)
 * - Real-time Follow / Social Notifications
 *
 * Audio/Video Call signaling & Live Rooms remain dedicated to Firebase RTDB.
 */
class SupabaseRealtimeService(private val context: Context) {

    companion object {
        private const val TAG = "SupabaseRealtime"
        private const val HEARTBEAT_INTERVAL_MS = 25_000L
        private const val RECONNECT_DELAY_MS = 4_000L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sessionStore = SupabaseSessionStore(context.applicationContext)
    private val authService = SupabaseAuthService()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build()

    private val refCounter = AtomicInteger(1)

    @Volatile
    private var currentUserId: String = ""

    @Volatile
    private var currentUserEmail: String = ""

    @Volatile
    private var currentAccessToken: String = ""

    @Volatile
    private var webSocket: WebSocket? = null

    @Volatile
    private var isStarted: Boolean = false

    @Volatile
    private var schemaAvailable: Boolean? = null

    private val _isRealtimeConnected = MutableStateFlow(false)
    val isRealtimeConnected: StateFlow<Boolean> = _isRealtimeConnected.asStateFlow()

    private val _profilesFlow = MutableStateFlow<List<UserProfile>>(emptyList())
    val profilesFlow: StateFlow<List<UserProfile>> = _profilesFlow.asStateFlow()

    private val _followersFlow = MutableStateFlow<Set<String>>(emptySet())
    val followersFlow: StateFlow<Set<String>> = _followersFlow.asStateFlow()

    private val _followingFlow = MutableStateFlow<Set<String>>(emptySet())
    val followingFlow: StateFlow<Set<String>> = _followingFlow.asStateFlow()

    private val _followerCountsMapFlow = MutableStateFlow<Map<String, Int>>(emptyMap())
    val followerCountsMapFlow: StateFlow<Map<String, Int>> = _followerCountsMapFlow.asStateFlow()

    private val _blockedByMeFlow = MutableStateFlow<Set<String>>(emptySet())
    val blockedByMeFlow: StateFlow<Set<String>> = _blockedByMeFlow.asStateFlow()

    private val _blockedMeFlow = MutableStateFlow<Set<String>>(emptySet())
    val blockedMeFlow: StateFlow<Set<String>> = _blockedMeFlow.asStateFlow()

    private val _notificationsFlow = MutableStateFlow<List<AppNotification>>(emptyList())
    val notificationsFlow: StateFlow<List<AppNotification>> = _notificationsFlow.asStateFlow()

    private val _adminSnapshotFlow = MutableStateFlow(AdminDashboardSnapshot())
    val adminSnapshotFlow: StateFlow<AdminDashboardSnapshot> = _adminSnapshotFlow.asStateFlow()

    private val _bannedLogoutEvent = MutableStateFlow<String?>(null)
    val bannedLogoutEvent: StateFlow<String?> = _bannedLogoutEvent.asStateFlow()

    private val _incomingMessageEvents = MutableSharedFlow<ChatMessage>(extraBufferCapacity = 32)
    val incomingMessageEvents: Flow<ChatMessage> = _incomingMessageEvents.asSharedFlow()

    private val _newNotificationEvents = MutableSharedFlow<AppNotification>(extraBufferCapacity = 16)
    val newNotificationEvents: Flow<AppNotification> = _newNotificationEvents.asSharedFlow()

    private val _reelsFlow = MutableStateFlow<List<ReelItem>>(emptyList())
    val reelsFlow: StateFlow<List<ReelItem>> = _reelsFlow.asStateFlow()

    private val _postsFlow = MutableStateFlow<List<FeedPost>>(emptyList())
    val postsFlow: StateFlow<List<FeedPost>> = _postsFlow.asStateFlow()

    private val _storiesFlow = MutableStateFlow<List<StoryItem>>(emptyList())
    val storiesFlow: StateFlow<List<StoryItem>> = _storiesFlow.asStateFlow()

    private val _myAppsFlow = MutableStateFlow<List<MyAppListing>>(emptyList())
    val myAppsFlow: StateFlow<List<MyAppListing>> = _myAppsFlow.asStateFlow()

    private val _chatMessageUpdates = MutableSharedFlow<String>(extraBufferCapacity = 32)

    private var heartbeatJob: kotlinx.coroutines.Job? = null
    private var reconnectJob: kotlinx.coroutines.Job? = null
    private var hasSyncedOnce = false

    @Volatile
    private var currentUserIsAdminFlag: Boolean = false

    fun setCurrentUserIsAdmin(isAdmin: Boolean) {
        currentUserIsAdminFlag = isAdmin
    }

    private fun isAdminSession(): Boolean =
        AppConfig.isStrictStoreAdmin(currentUserEmail)

    fun clearBannedLogoutEvent() {
        _bannedLogoutEvent.value = null
    }

    fun isConfigured(): Boolean = AppConfig.isSupabaseConfigured()

    fun isReady(): Boolean = isConfigured() && schemaAvailable == true && currentUserId.isNotBlank()

    private fun baseRestUrl(): String = "${AppConfig.SUPABASE_URL.trimEnd('/')}/rest/v1"

    private fun baseRealtimeWsUrl(): String {
        val httpUrl = AppConfig.SUPABASE_URL.trimEnd('/')
        val wsBase = when {
            httpUrl.startsWith("https://") -> "wss://" + httpUrl.removePrefix("https://")
            httpUrl.startsWith("http://") -> "ws://" + httpUrl.removePrefix("http://")
            else -> httpUrl
        }
        val apiKey = enc(AppConfig.SUPABASE_ANON_KEY)
        return "$wsBase/realtime/v1/websocket?apikey=$apiKey&vsn=1.0.0"
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    private suspend fun resolveBearerToken(): String {
        val cached = currentAccessToken
        val stored = runCatching { sessionStore.loadSession() }.getOrNull()
        if (stored != null && stored.accessToken.isNotBlank()) {
            if (stored.isExpiredOrNearExpiry() && stored.refreshToken.isNotBlank()) {
                val refreshed = authService.refreshSession(stored.refreshToken).getOrNull()
                if (refreshed != null && refreshed.accessToken.isNotBlank()) {
                    sessionStore.saveSession(refreshed)
                    currentAccessToken = refreshed.accessToken
                    return refreshed.accessToken
                }
            }
            currentAccessToken = stored.accessToken
            return stored.accessToken
        }
        return cached.ifBlank { AppConfig.SUPABASE_ANON_KEY }
    }

    private suspend fun buildRequest(
        pathAndQuery: String,
        method: String = "GET",
        bodyJson: String? = null,
        prefer: String? = null
    ): Request {
        val token = resolveBearerToken()
        val builder = Request.Builder()
            .url("${baseRestUrl()}/$pathAndQuery")
            .header("apikey", AppConfig.SUPABASE_ANON_KEY)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
        if (!prefer.isNullOrBlank()) {
            builder.header("Prefer", prefer)
        }
        val reqBody = bodyJson?.toRequestBody(jsonMediaType)
        when (method.uppercase()) {
            "POST" -> builder.post(reqBody ?: "{}".toRequestBody(jsonMediaType))
            "PATCH" -> builder.patch(reqBody ?: "{}".toRequestBody(jsonMediaType))
            "DELETE" -> builder.delete(reqBody)
            else -> builder.get()
        }
        return builder.build()
    }

    private suspend fun executeRest(
        pathAndQuery: String,
        method: String = "GET",
        bodyJson: String? = null,
        prefer: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(IllegalStateException("Supabase is not configured"))
        }
        try {
            val req = buildRequest(pathAndQuery, method, bodyJson, prefer)
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    schemaAvailable = true
                    Result.success(raw)
                } else {
                    if (resp.code == 404 || raw.contains("PGRST205") || raw.contains("relation") && raw.contains("does not exist")) {
                        schemaAvailable = false
                        Log.w(TAG, "Supabase table missing ($pathAndQuery): run supabase_chat_realtime.sql in Supabase SQL Editor.")
                    }
                    val friendly = parseSupabaseError(raw, resp.code)
                    Result.failure(IllegalStateException(friendly))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseSupabaseError(raw: String, code: Int): String {
        val msg = runCatching {
            val obj = JSONObject(raw)
            obj.optString("message").ifBlank { obj.optString("error_description") }
                .ifBlank { obj.optString("details") }
        }.getOrDefault("")
        if (msg.contains("violates row-level security", ignoreCase = true) || code == 403) {
            return "Action blocked by privacy rules"
        }
        if (msg.contains("duplicate key", ignoreCase = true) && msg.contains("username", ignoreCase = true)) {
            return "That username is already taken"
        }
        return msg.ifBlank { "Supabase error ($code)" }
    }

    fun start(
        userId: String,
        displayName: String = "",
        username: String = "",
        email: String = "",
        photoUrl: String = ""
    ) {
        val cleanUid = userId.trim()
        if (cleanUid.isBlank() || !isConfigured()) return
        currentUserId = cleanUid
        if (email.isNotBlank()) currentUserEmail = email.trim()
        if (isStarted) return
        isStarted = true

        scope.launch {
            resolveBearerToken()
            // Initial bootstrap + schema probe
            val profileRes = upsertOwnProfile(
                uid = cleanUid,
                displayName = displayName,
                username = username,
                email = email,
                photoUrl = photoUrl
            )
            if (profileRes.isSuccess || schemaAvailable != false) {
                refreshAllSocialState()
                connectWebSocket()
            }
        }
    }

    fun stop() {
        isStarted = false
        currentUserEmail = ""
        heartbeatJob?.cancel()
        reconnectJob?.cancel()
        runCatching { webSocket?.close(1000, "Stopped") }
        webSocket = null
        _isRealtimeConnected.value = false
        _followerCountsMapFlow.value = emptyMap()
        _adminSnapshotFlow.value = AdminDashboardSnapshot()
        _bannedLogoutEvent.value = null
    }

    suspend fun refreshAllSocialState() {
        val uid = currentUserId.ifBlank { return }
        fetchProfiles()
        fetchFollowers(uid)
        fetchFollowing(uid)
        fetchAllFollowCounts()
        fetchBlocks(uid)
        fetchNotifications(uid)
        fetchReels()
        fetchPosts()
        fetchStories()
        fetchMyApps()
        if (isAdminSession()) {
            fetchAdminDashboardStats()
        }
        hasSyncedOnce = true
    }

    // =========================================================================
    // REALTIME WEBSOCKET (Phoenix Protocol v1)
    // =========================================================================

    private fun connectWebSocket() {
        if (!isStarted || !isConfigured()) return
        runCatching { webSocket?.cancel() }

        val req = Request.Builder()
            .url(baseRealtimeWsUrl())
            .build()

        webSocket = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _isRealtimeConnected.value = true
                Log.d(TAG, "Supabase Realtime WebSocket connected")
                sendPhoenixJoin(webSocket)
                startHeartbeat(webSocket)
                scope.launch { refreshAllSocialState() }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleRealtimeMessage(text)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _isRealtimeConnected.value = false
                scheduleReconnect()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                _isRealtimeConnected.value = false
                Log.w(TAG, "Realtime WebSocket dropped: ${t.message}")
                scheduleReconnect()
            }
        })
    }

    private fun sendPhoenixJoin(ws: WebSocket) {
        val token = currentAccessToken.ifBlank { AppConfig.SUPABASE_ANON_KEY }
        val changes = JSONArray().apply {
            listOf("profiles", "follows", "blocks", "messages", "notifications", "posts", "reels", "stories", "my_apps").forEach { table ->
                put(
                    JSONObject().apply {
                        put("event", "*")
                        put("schema", "public")
                        put("table", table)
                    }
                )
            }
        }
        val joinMsg = JSONObject().apply {
            put("topic", "realtime:xflox_public")
            put("event", "phx_join")
            put("ref", refCounter.getAndIncrement().toString())
            put(
                "payload",
                JSONObject().apply {
                    put("config", JSONObject().apply { put("postgres_changes", changes) })
                    put("access_token", token)
                }
            )
        }
        ws.send(joinMsg.toString())
    }

    private fun startHeartbeat(ws: WebSocket) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && isStarted) {
                delay(HEARTBEAT_INTERVAL_MS)
                val beat = JSONObject().apply {
                    put("topic", "phoenix")
                    put("event", "heartbeat")
                    put("payload", JSONObject())
                    put("ref", refCounter.getAndIncrement().toString())
                }
                if (!ws.send(beat.toString())) break
            }
        }
    }

    private fun scheduleReconnect() {
        if (!isStarted || schemaAvailable == false) return
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(RECONNECT_DELAY_MS)
            if (isStarted) connectWebSocket()
        }
    }

    private fun handleRealtimeMessage(raw: String) {
        runCatching {
            val root = JSONObject(raw)
            if (root.optString("event") != "postgres_changes") return
            val data = root.optJSONObject("payload")?.optJSONObject("data") ?: return
            val table = data.optString("table")
            val eventType = data.optString("type").uppercase()
            val record = data.optJSONObject("record")
            val oldRecord = data.optJSONObject("old_record")
            val myUid = currentUserId

            when (table) {
                "profiles" -> {
                    if (record != null) {
                        val recUid = record.optString("id")
                        if (recUid == myUid) {
                            val isBannedNow = record.optBoolean("is_banned", false) ||
                                record.optBoolean("is_suspended", false)
                            if (isBannedNow && !isAdminSession()) {
                                _bannedLogoutEvent.value = SupabaseAuthService.ACCOUNT_SUSPENDED_MESSAGE
                            }
                        }
                        if (recUid.isNotBlank() && (record.has("is_online") || record.has("last_seen"))) {
                            val onlineFlag = record.optBoolean("is_online", false)
                            val lastSeenMs = parseTimestampMillis(record.opt("last_seen"))
                            _profilesFlow.value = _profilesFlow.value.map { p ->
                                if (p.uid == recUid) p.copy(
                                    isOnline = if (record.has("is_online")) onlineFlag else p.isOnline,
                                    lastSeen = if (lastSeenMs > 0L) lastSeenMs else p.lastSeen
                                ) else p
                            }
                        }
                    }
                    scope.launch {
                        fetchProfiles()
                        if (isAdminSession()) fetchAdminDashboardStats()
                    }
                }

                "follows" -> {
                    val followerId = record?.optString("follower_id").orEmpty()
                        .ifBlank { oldRecord?.optString("follower_id").orEmpty() }
                    val followingId = record?.optString("following_id").orEmpty()
                        .ifBlank { oldRecord?.optString("following_id").orEmpty() }
                    scope.launch {
                        fetchAllFollowCounts()
                        if (followingId == myUid || followerId == myUid) {
                            fetchFollowers(myUid)
                            fetchFollowing(myUid)
                        }
                        if (isAdminSession()) {
                            fetchAdminDashboardStats()
                        }
                    }
                }

                "blocks" -> {
                    val blockerId = record?.optString("blocker_id").orEmpty()
                        .ifBlank { oldRecord?.optString("blocker_id").orEmpty() }
                    val blockedId = record?.optString("blocked_id").orEmpty()
                        .ifBlank { oldRecord?.optString("blocked_id").orEmpty() }
                    if (blockerId == myUid || blockedId == myUid) {
                        scope.launch {
                            fetchBlocks(myUid)
                            fetchFollowers(myUid)
                            fetchFollowing(myUid)
                        }
                    }
                    if (isAdminSession()) {
                        scope.launch { fetchAdminDashboardStats() }
                    }
                }

                "messages" -> {
                    val chatId = record?.optString("chat_id").orEmpty()
                        .ifBlank { oldRecord?.optString("chat_id").orEmpty() }
                    if (chatId.isNotBlank()) {
                        _chatMessageUpdates.tryEmit(chatId)
                    }
                    if (eventType == "INSERT" && record != null) {
                        val msg = parseMessage(record)
                        if (msg.id.isNotBlank() && (msg.receiverUid == myUid || msg.senderUid == myUid)) {
                            _incomingMessageEvents.tryEmit(msg)
                        }
                    }
                    if (isAdminSession()) {
                        scope.launch { fetchAdminDashboardStats() }
                    }
                }

                "notifications" -> {
                    val recipientId = record?.optString("recipient_id").orEmpty()
                        .ifBlank { oldRecord?.optString("recipient_id").orEmpty() }
                    if (recipientId == myUid) {
                        scope.launch { fetchNotifications(myUid) }
                        if (eventType == "INSERT" && record != null && hasSyncedOnce) {
                            val notif = parseNotification(record)
                            if (notif.id.isNotBlank()) {
                                _newNotificationEvents.tryEmit(notif)
                            }
                        }
                    }
                }

                "posts" -> scope.launch { fetchPosts() }
                "reels" -> scope.launch { fetchReels() }
                "stories" -> scope.launch { fetchStories() }
                "my_apps" -> scope.launch { fetchMyApps() }
            }
        }
    }

    // =========================================================================
    // PROFILES & UNIQUE @USERNAMES
    // =========================================================================

    private fun normalizeUsername(raw: String): String =
        raw.trim().removePrefix("@").lowercase().replace(Regex("[^a-z0-9._]"), "")

    private fun looksLikeEmail(value: String, email: String = ""): Boolean {
        val v = value.trim().removePrefix("@").lowercase()
        if (v.isBlank()) return false
        val fullEmail = email.trim().lowercase()
        return v.contains("@") || v.endsWith("gmail.com") || v.endsWith("gmailcom") ||
            (fullEmail.isNotBlank() && v == normalizeUsername(fullEmail))
    }

    // Android's optString returns the word "null" for empty database values.
    private fun JSONObject.text(key: String): String = if (isNull(key)) "" else optString(key)

    suspend fun upsertOwnProfile(
        uid: String,
        displayName: String = "",
        username: String = "",
        email: String = "",
        photoUrl: String = ""
    ): Result<Unit> {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank()) return Result.success(Unit)
        val now = System.currentTimeMillis()
        val safeName = displayName.trim()
            .takeUnless { looksLikeEmail(it, email) }.orEmpty()
            .take(80)
        val safeHandle = normalizeUsername(username)
            .takeIf { it.length >= 3 && !looksLikeEmail(username, email) }
            ?: ("user_" + UUID.randomUUID().toString().replace("-", "").take(8))
        val shortCode = "XF-${kotlin.math.abs(cleanUid.hashCode()) % 9000 + 1000}"

        val existing = executeRest("profiles?id=eq.${enc(cleanUid)}&select=id,username,display_name,photo_url,bio")
            .getOrNull()
        val exists = existing != null && runCatching { JSONArray(existing).length() > 0 }.getOrDefault(false)

        val row = if (exists) JSONArray(existing).optJSONObject(0) else null

        val body = JSONObject().apply {
            if (!exists) {
                put("id", cleanUid)
                put("display_name", safeName.ifBlank { "User" })
                put("username", safeHandle)
                put("email", email.trim())
                put("photo_url", photoUrl.trim())
                put("short_code", shortCode)
                put("created_at", now)
                put("updated_at", now)
            } else {
                // Fill only what is missing, so the user's own edits are not overwritten on app start.
                if (safeName.isNotBlank() && row?.text("display_name").isNullOrBlank()) put("display_name", safeName)
                if (email.isNotBlank()) put("email", email.trim())
                if (photoUrl.isNotBlank() && row?.text("photo_url").isNullOrBlank()) put("photo_url", photoUrl.trim())
                val oldHandle = row?.text("username").orEmpty()
                if (row != null && (oldHandle.isBlank() || looksLikeEmail(oldHandle, email))) put("username", safeHandle)
                put("updated_at", now)
            }
        }

        return if (!exists) {
            executeRest(
                pathAndQuery = "profiles",
                method = "POST",
                bodyJson = body.toString(),
                prefer = "resolution=ignore-duplicates,return=minimal"
            ).map { Unit }
        } else {
            executeRest(
                pathAndQuery = "profiles?id=eq.${enc(cleanUid)}",
                method = "PATCH",
                bodyJson = body.toString(),
                prefer = "return=minimal"
            ).map { Unit }
        }
    }

    suspend fun fetchProfiles(): Result<List<UserProfile>> {
        val res = executeRest("profiles?select=*&order=updated_at.desc&limit=1000")
        return res.mapCatching { raw ->
            val arr = JSONArray(raw)
            val list = buildList {
                for (i in 0 until arr.length()) {
                    add(parseProfile(arr.getJSONObject(i)))
                }
            }
            _profilesFlow.value = list
            val myProfile = list.firstOrNull { it.uid == currentUserId }
            if (myProfile?.isSuspended == true && !isAdminSession()) {
                _bannedLogoutEvent.value = SupabaseAuthService.ACCOUNT_SUSPENDED_MESSAGE
            }
            list
        }
    }

    suspend fun searchProfiles(query: String, limit: Int = 25): Result<List<UserProfile>> {
        val cleaned = query.trim().removePrefix("@")
        if (cleaned.isBlank()) return fetchProfiles()
        val pattern = "*${cleaned.replace("*", "").replace("%", "")}*"
        val safeEnc = enc(pattern)
        val res = executeRest(
            "profiles?select=*&or=(username.ilike.$safeEnc,display_name.ilike.$safeEnc,xf_id.ilike.$safeEnc,short_code.ilike.$safeEnc)&order=updated_at.desc&limit=$limit"
        )
        return res.mapCatching { raw ->
            val arr = JSONArray(raw)
            val matches = buildList {
                for (i in 0 until arr.length()) {
                    add(parseProfile(arr.getJSONObject(i)))
                }
            }
            if (matches.isNotEmpty()) {
                val byUid = linkedMapOf<String, UserProfile>()
                _profilesFlow.value.forEach { byUid[it.uid] = it }
                matches.forEach { byUid[it.uid] = it }
                _profilesFlow.value = byUid.values.sortedByDescending { it.updatedAt }
            }
            matches
        }
    }

    suspend fun checkUsernameAvailable(rawUsername: String, myUid: String): Result<Boolean> {
        val normalized = normalizeUsername(rawUsername)
        if (normalized.length < 3) {
            return Result.failure(IllegalArgumentException("Username must be at least 3 characters"))
        }
        return executeRest("profiles?username=ilike.${enc(normalized)}&select=id&limit=1").mapCatching { raw ->
            val arr = JSONArray(raw)
            if (arr.length() == 0) true
            else arr.getJSONObject(0).optString("id") == myUid
        }
    }

    suspend fun updateFullProfile(
        uid: String,
        displayName: String,
        rawUsername: String,
        bio: String,
        newPhotoUrl: String?
    ): Result<Unit> {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank()) {
            return Result.failure(IllegalStateException("Please sign in to update profile"))
        }
        val normalized = normalizeUsername(rawUsername)
        if (looksLikeEmail(rawUsername)) {
            return Result.failure(IllegalArgumentException("Username cannot be an email address"))
        }
        val cleanName = displayName.trim().take(60)
        val cleanBio = bio.trim().take(180)
        val now = System.currentTimeMillis()

        val availability = checkUsernameAvailable(normalized, cleanUid)
        if (availability.isFailure) {
            // Only abort immediately on explicit validation errors; transient network errors still try PATCH
            val err = availability.exceptionOrNull()
            if (err is IllegalArgumentException) {
                return Result.failure(err)
            }
        } else if (availability.getOrNull() == false) {
            return Result.failure(IllegalStateException("@$normalized is already taken"))
        }

        val body = JSONObject().apply {
            put("display_name", cleanName)
            put("username", normalized)
            put("bio", cleanBio)
            put("updated_at", now)
            if (!newPhotoUrl.isNullOrBlank()) {
                put("photo_url", newPhotoUrl.trim())
            }
        }
        val patchRes = executeRest(
            pathAndQuery = "profiles?id=eq.${enc(cleanUid)}",
            method = "PATCH",
            bodyJson = body.toString(),
            prefer = "return=representation"
        )
        if (patchRes.isFailure) {
            return Result.failure(patchRes.exceptionOrNull() ?: IllegalStateException("Failed to update profile"))
        }

        // If the row did not exist yet (PATCH updated 0 rows -> "[]"), insert it cleanly now
        val rawResp = patchRes.getOrNull().orEmpty()
        val updatedRows = runCatching { JSONArray(rawResp).length() }.getOrDefault(0)
        if (updatedRows == 0) {
            val insertBody = JSONObject().apply {
                put("id", cleanUid)
                put("display_name", cleanName)
                put("username", normalized)
                put("email", currentUserEmail)
                put("bio", cleanBio)
                put("photo_url", newPhotoUrl?.trim().orEmpty())
                put("short_code", "XF-${kotlin.math.abs(cleanUid.hashCode()) % 9000 + 1000}")
                put("created_at", now)
                put("updated_at", now)
            }
            val insertRes = executeRest(
                pathAndQuery = "profiles",
                method = "POST",
                bodyJson = insertBody.toString(),
                prefer = "resolution=merge-duplicates,return=minimal"
            )
            if (insertRes.isFailure) {
                return Result.failure(insertRes.exceptionOrNull() ?: IllegalStateException("Failed to create profile"))
            }
        }

        // Update local profiles cache immediately so UI reflects name, handle & avatar right away
        val existingList = _profilesFlow.value
        val existingIdx = existingList.indexOfFirst { it.uid == cleanUid }
        if (existingIdx >= 0) {
            val prev = existingList[existingIdx]
            val updated = prev.copy(
                displayName = cleanName,
                handle = "@$normalized",
                bio = cleanBio,
                photoUrl = newPhotoUrl?.trim()?.takeIf { it.isNotBlank() } ?: prev.photoUrl,
                updatedAt = now
            )
            _profilesFlow.value = existingList.toMutableList().apply { set(existingIdx, updated) }
        }
        runCatching { fetchProfiles() }
        return Result.success(Unit)
    }

    suspend fun saveFcmToken(uid: String, token: String): Result<Unit> {
        val body = JSONObject().apply {
            put("fcm_token", token)
            put("updated_at", System.currentTimeMillis())
        }
        return executeRest(
            pathAndQuery = "profiles?id=eq.${enc(uid)}",
            method = "PATCH",
            bodyJson = body.toString(),
            prefer = "return=minimal"
        ).map { Unit }
    }

    suspend fun markFaceVerified(uid: String, verified: Boolean = true): Result<Unit> {
        val body = JSONObject().apply {
            put("face_verified", verified)
            put("updated_at", System.currentTimeMillis())
        }
        return executeRest(
            pathAndQuery = "profiles?id=eq.${enc(uid)}",
            method = "PATCH",
            bodyJson = body.toString(),
            prefer = "return=minimal"
        ).map { Unit }
    }

    // =========================================================================
    // FOLLOWS (FOLLOW / FOLLOW BACK / LIVE COUNTS)
    // =========================================================================

    suspend fun fetchFollowers(uid: String): Result<Set<String>> =
        executeRest("follows?following_id=eq.${enc(uid)}&select=follower_id").mapCatching { raw ->
            val arr = JSONArray(raw)
            val set = buildSet {
                for (i in 0 until arr.length()) {
                    val id = arr.getJSONObject(i).optString("follower_id")
                    if (id.isNotBlank()) add(id)
                }
            }
            if (uid == currentUserId) _followersFlow.value = set
            set
        }

    suspend fun fetchFollowing(uid: String): Result<Set<String>> =
        executeRest("follows?follower_id=eq.${enc(uid)}&select=following_id").mapCatching { raw ->
            val arr = JSONArray(raw)
            val set = buildSet {
                for (i in 0 until arr.length()) {
                    val id = arr.getJSONObject(i).optString("following_id")
                    if (id.isNotBlank()) add(id)
                }
            }
            if (uid == currentUserId) _followingFlow.value = set
            set
        }

    suspend fun fetchAllFollowCounts(): Result<Map<String, Int>> =
        executeRest("follows?select=following_id&limit=10000").mapCatching { raw ->
            val arr = JSONArray(raw)
            val counts = mutableMapOf<String, Int>()
            for (i in 0 until arr.length()) {
                val targetId = arr.getJSONObject(i).optString("following_id")
                if (targetId.isNotBlank()) {
                    counts[targetId] = (counts[targetId] ?: 0) + 1
                }
            }
            _followerCountsMapFlow.value = counts
            counts
        }

    suspend fun toggleFollow(
        myUid: String,
        targetUid: String,
        currentlyFollowing: Boolean
    ): Result<Unit> {
        if (targetUid.isBlank() || targetUid == myUid) {
            return Result.failure(IllegalArgumentException("Invalid target user"))
        }
        return if (currentlyFollowing) {
            executeRest(
                pathAndQuery = "follows?follower_id=eq.${enc(myUid)}&following_id=eq.${enc(targetUid)}",
                method = "DELETE",
                prefer = "return=minimal"
            ).map {
                fetchFollowing(myUid)
                fetchAllFollowCounts()
            }
        } else {
            val body = JSONObject().apply {
                put("follower_id", myUid)
                put("following_id", targetUid)
                put("created_at", System.currentTimeMillis())
            }
            executeRest(
                pathAndQuery = "follows",
                method = "POST",
                bodyJson = body.toString(),
                prefer = "resolution=ignore-duplicates,return=minimal"
            ).map {
                fetchFollowing(myUid)
                fetchAllFollowCounts()
            }
        }
    }

    // =========================================================================
    // INSTAGRAM-STYLE BLOCKS
    // =========================================================================

    suspend fun fetchBlocks(myUid: String): Result<Pair<Set<String>, Set<String>>> =
        executeRest(
            "blocks?or=(blocker_id.eq.${enc(myUid)},blocked_id.eq.${enc(myUid)})&select=blocker_id,blocked_id"
        ).mapCatching { raw ->
            val arr = JSONArray(raw)
            val iBlocked = mutableSetOf<String>()
            val blockedMe = mutableSetOf<String>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val blocker = obj.optString("blocker_id")
                val blocked = obj.optString("blocked_id")
                if (blocker == myUid && blocked.isNotBlank()) iBlocked.add(blocked)
                if (blocked == myUid && blocker.isNotBlank()) blockedMe.add(blocker)
            }
            _blockedByMeFlow.value = iBlocked
            _blockedMeFlow.value = blockedMe
            iBlocked to blockedMe
        }

    suspend fun toggleBlockUser(
        myUid: String,
        peerUid: String,
        currentlyBlocked: Boolean
    ): Result<Unit> {
        return if (currentlyBlocked) {
            executeRest(
                pathAndQuery = "blocks?blocker_id=eq.${enc(myUid)}&blocked_id=eq.${enc(peerUid)}",
                method = "DELETE",
                prefer = "return=minimal"
            ).map { fetchBlocks(myUid) }
        } else {
            val body = JSONObject().apply {
                put("blocker_id", myUid)
                put("blocked_id", peerUid)
                put("created_at", System.currentTimeMillis())
            }
            executeRest(
                pathAndQuery = "blocks",
                method = "POST",
                bodyJson = body.toString(),
                prefer = "resolution=ignore-duplicates,return=minimal"
            ).map {
                // Trigger in Postgres removes mutual follows; refresh both sets immediately
                fetchBlocks(myUid)
                fetchFollowers(myUid)
                fetchFollowing(myUid)
            }
        }
    }

    // =========================================================================
    // REAL-TIME CHAT MESSAGES
    // =========================================================================

    fun observeMessages(chatId: String): Flow<List<ChatMessage>> = callbackFlow {
        val initial = fetchMessages(chatId).getOrDefault(emptyList())
        trySend(initial)

        val job = scope.launch {
            _chatMessageUpdates.collect { updatedChatId ->
                if (updatedChatId == chatId) {
                    val refreshed = fetchMessages(chatId).getOrNull()
                    if (refreshed != null) trySend(refreshed)
                }
            }
        }
        awaitClose { job.cancel() }
    }

    suspend fun fetchMessages(chatId: String): Result<List<ChatMessage>> =
        executeRest("messages?chat_id=eq.${enc(chatId)}&order=created_at.asc&limit=300").mapCatching { raw ->
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    add(parseMessage(arr.getJSONObject(i)))
                }
            }
        }

    suspend fun sendMessageWithId(
        chatId: String,
        senderUid: String,
        receiverUid: String,
        msgId: String = UUID.randomUUID().toString(),
        text: String,
        imageUrl: String = "",
        audioUrl: String = "",
        audioDurationSec: Int = 0,
        videoUrl: String = "",
        replyToId: String = "",
        replyToText: String = "",
        pollQuestion: String = "",
        pollOptions: List<String> = emptyList(),
        selfDestructSeconds: Long = 0L,
        createdAt: Long = System.currentTimeMillis()
    ): Result<Unit> {
        val expiresAt = if (selfDestructSeconds > 0L) createdAt + selfDestructSeconds * 1000L else 0L
        val body = JSONObject().apply {
            put("id", msgId)
            put("chat_id", chatId)
            put("sender_id", senderUid)
            put("receiver_id", receiverUid)
            put("text", text.trim())
            put("image_url", imageUrl)
            put("audio_url", audioUrl)
            put("audio_duration_sec", audioDurationSec)
            put("video_url", videoUrl)
            put("reply_to_id", replyToId)
            put("reply_to_text", replyToText.take(180))
            put("poll_question", pollQuestion)
            put("poll_options", JSONArray(pollOptions))
            put("poll_votes", JSONObject())
            put("reactions", JSONObject())
            put("pinned", false)
            put("created_at", createdAt)
            put("expires_at", expiresAt)
        }
        return executeRest(
            pathAndQuery = "messages",
            method = "POST",
            bodyJson = body.toString(),
            prefer = "resolution=ignore-duplicates,return=minimal"
        ).map {
            _chatMessageUpdates.tryEmit(chatId)
        }
    }

    suspend fun setMessageReaction(chatId: String, msgId: String, userId: String, emoji: String?): Result<Unit> {
        val current = executeRest("messages?id=eq.${enc(msgId)}&select=reactions").getOrNull() ?: return Result.failure(IllegalStateException("Message not found"))
        val reactionsObj = runCatching {
            JSONArray(current).optJSONObject(0)?.optJSONObject("reactions") ?: JSONObject()
        }.getOrDefault(JSONObject())
        if (emoji.isNullOrBlank()) reactionsObj.remove(userId) else reactionsObj.put(userId, emoji)
        return executeRest(
            pathAndQuery = "messages?id=eq.${enc(msgId)}",
            method = "PATCH",
            bodyJson = JSONObject().put("reactions", reactionsObj).toString(),
            prefer = "return=minimal"
        ).map { _chatMessageUpdates.tryEmit(chatId) }
    }

    suspend fun voteChatPoll(chatId: String, msgId: String, userId: String, optionIndex: Int): Result<Unit> {
        val current = executeRest("messages?id=eq.${enc(msgId)}&select=poll_votes").getOrNull() ?: return Result.failure(IllegalStateException("Poll not found"))
        val votesObj = runCatching {
            JSONArray(current).optJSONObject(0)?.optJSONObject("poll_votes") ?: JSONObject()
        }.getOrDefault(JSONObject())
        votesObj.put(userId, optionIndex)
        return executeRest(
            pathAndQuery = "messages?id=eq.${enc(msgId)}",
            method = "PATCH",
            bodyJson = JSONObject().put("poll_votes", votesObj).toString(),
            prefer = "return=minimal"
        ).map { _chatMessageUpdates.tryEmit(chatId) }
    }

    suspend fun setMessagePinned(chatId: String, msgId: String, pinned: Boolean): Result<Unit> =
        executeRest(
            pathAndQuery = "messages?id=eq.${enc(msgId)}",
            method = "PATCH",
            bodyJson = JSONObject().put("pinned", pinned).toString(),
            prefer = "return=minimal"
        ).map { _chatMessageUpdates.tryEmit(chatId) }

    suspend fun deleteMessage(chatId: String, msgId: String): Result<Unit> =
        executeRest(
            pathAndQuery = "messages?id=eq.${enc(msgId)}",
            method = "DELETE",
            prefer = "return=minimal"
        ).map { _chatMessageUpdates.tryEmit(chatId) }

    suspend fun clearChatHistory(chatId: String): Result<Unit> =
        executeRest(
            pathAndQuery = "messages?chat_id=eq.${enc(chatId)}",
            method = "DELETE",
            prefer = "return=minimal"
        ).map { _chatMessageUpdates.tryEmit(chatId) }

    // =========================================================================
    // REAL-TIME FOLLOW NOTIFICATIONS
    // =========================================================================

    suspend fun fetchNotifications(recipientUid: String): Result<List<AppNotification>> =
        executeRest(
            "notifications?recipient_id=eq.${enc(recipientUid)}&order=created_at.desc&limit=50"
        ).mapCatching { raw ->
            val arr = JSONArray(raw)
            val list = buildList {
                for (i in 0 until arr.length()) {
                    add(parseNotification(arr.getJSONObject(i)))
                }
            }
            if (recipientUid == currentUserId) _notificationsFlow.value = list
            list
        }

    suspend fun markAllNotificationsRead(recipientUid: String): Result<Unit> =
        executeRest(
            pathAndQuery = "notifications?recipient_id=eq.${enc(recipientUid)}&is_read=eq.false",
            method = "PATCH",
            bodyJson = JSONObject().put("is_read", true).toString(),
            prefer = "return=minimal"
        ).map {
            _notificationsFlow.value = _notificationsFlow.value.map { it.copy(isRead = true) }
        }

    // =========================================================================
    // ADMIN DASHBOARD (STRICTLY RESTRICTED TO arshfaris23@gmail.com)
    // =========================================================================

    suspend fun fetchAdminDashboardStats(): Result<AdminDashboardSnapshot> {
        if (!isAdminSession()) {
            return Result.failure(IllegalStateException("Admin access restricted"))
        }
        _adminSnapshotFlow.value = _adminSnapshotFlow.value.copy(isLoading = true, error = null)

        val profilesRes = executeRest("profiles?select=*&order=updated_at.desc&limit=1000")
        if (profilesRes.isFailure) {
            val errMsg = profilesRes.exceptionOrNull()?.localizedMessage ?: "Failed to load admin user directory"
            _adminSnapshotFlow.value = _adminSnapshotFlow.value.copy(isLoading = false, error = errMsg)
            return Result.failure(IllegalStateException(errMsg))
        }

        val profiles = runCatching {
            val arr = JSONArray(profilesRes.getOrThrow())
            buildList {
                for (i in 0 until arr.length()) add(parseProfile(arr.getJSONObject(i)))
            }
        }.getOrDefault(emptyList())
        if (profiles.isNotEmpty()) {
            _profilesFlow.value = profiles
        }

        val messagesRaw = executeRest("messages?select=id,sender_id,receiver_id,created_at&limit=5000").getOrNull()
        val followsRaw = executeRest("follows?select=follower_id,following_id&limit=5000").getOrNull()
        val blocksRaw = executeRest("blocks?select=blocker_id,blocked_id,created_at&order=created_at.desc&limit=2000").getOrNull()

        val sentCounts = mutableMapOf<String, Int>()
        val receivedCounts = mutableMapOf<String, Int>()
        val lastMsgTime = mutableMapOf<String, Long>()
        var totalMessages = 0

        if (!messagesRaw.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(messagesRaw)
                totalMessages = arr.length()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val sender = obj.optString("sender_id")
                    val receiver = obj.optString("receiver_id")
                    val createdAt = obj.optLong("created_at", 0L)
                    if (sender.isNotBlank()) {
                        sentCounts[sender] = (sentCounts[sender] ?: 0) + 1
                        val prev = lastMsgTime[sender] ?: 0L
                        if (createdAt > prev) lastMsgTime[sender] = createdAt
                    }
                    if (receiver.isNotBlank()) {
                        receivedCounts[receiver] = (receivedCounts[receiver] ?: 0) + 1
                    }
                }
            }
        }

        val followerCounts = mutableMapOf<String, Int>()
        val followingCounts = mutableMapOf<String, Int>()
        var totalFollows = 0

        if (!followsRaw.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(followsRaw)
                totalFollows = arr.length()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val follower = obj.optString("follower_id")
                    val following = obj.optString("following_id")
                    if (follower.isNotBlank()) {
                        followingCounts[follower] = (followingCounts[follower] ?: 0) + 1
                    }
                    if (following.isNotBlank()) {
                        followerCounts[following] = (followerCounts[following] ?: 0) + 1
                    }
                }
            }
        }
        _followerCountsMapFlow.value = followerCounts

        val blockerCounts = mutableMapOf<String, Int>()
        val blockedByCounts = mutableMapOf<String, Int>()
        val blockPairs = mutableListOf<AdminBlockPair>()

        if (!blocksRaw.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(blocksRaw)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val blocker = obj.optString("blocker_id")
                    val blocked = obj.optString("blocked_id")
                    val createdAt = obj.optLong("created_at", 0L)
                    if (blocker.isNotBlank() && blocked.isNotBlank()) {
                        blockerCounts[blocker] = (blockerCounts[blocker] ?: 0) + 1
                        blockedByCounts[blocked] = (blockedByCounts[blocked] ?: 0) + 1
                        blockPairs += AdminBlockPair(
                            blockerUid = blocker,
                            blockedUid = blocked,
                            createdAt = createdAt
                        )
                    }
                }
            }
        }

        val allUids = buildSet {
            profiles.forEach { add(it.uid) }
            addAll(sentCounts.keys)
            addAll(followerCounts.keys)
            addAll(followingCounts.keys)
            addAll(blockerCounts.keys)
            addAll(blockedByCounts.keys)
        }
        val activityMap = allUids.associateWith { uid ->
            AdminUserActivity(
                uid = uid,
                sentMessagesCount = sentCounts[uid] ?: 0,
                receivedMessagesCount = receivedCounts[uid] ?: 0,
                followersCount = followerCounts[uid] ?: 0,
                followingCount = followingCounts[uid] ?: 0,
                blockedUsersCount = blockerCounts[uid] ?: 0,
                blockedByCount = blockedByCounts[uid] ?: 0,
                lastMessageAt = lastMsgTime[uid] ?: 0L
            )
        }

        val nowMs = System.currentTimeMillis()
        val startOfUtcDayMs = java.time.Instant.ofEpochMilli(nowMs)
            .atZone(java.time.ZoneOffset.UTC)
            .toLocalDate()
            .atStartOfDay(java.time.ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val vipLogsRaw = executeRest("vip_ad_logs?select=id,created_at&created_at=gte.$startOfUtcDayMs&limit=5000").getOrNull()
        val vipAdsToday = if (!vipLogsRaw.isNullOrBlank()) {
            runCatching { JSONArray(vipLogsRaw).length() }.getOrDefault(0)
        } else {
            0
        }
        val activeVipUsers = profiles.count { it.vipUntil > nowMs }
        val reportsList = fetchUserReports().getOrDefault(emptyList())

        val bannedCount = profiles.count { it.isSuspended }
        val snapshot = AdminDashboardSnapshot(
            totalUsers = profiles.size,
            activeUsers = (profiles.size - bannedCount).coerceAtLeast(0),
            bannedUsers = bannedCount,
            totalMessages = totalMessages,
            totalFollows = totalFollows,
            totalBlocks = blockPairs.size,
            vipAdsToday = vipAdsToday,
            activeVipUsers = activeVipUsers,
            userActivity = activityMap,
            blockPairs = blockPairs.sortedByDescending { it.createdAt },
            reports = reportsList,
            isLoading = false,
            lastSyncedAt = nowMs,
            error = null
        )
        _adminSnapshotFlow.value = snapshot
        return Result.success(snapshot)
    }

    suspend fun setUserBanned(targetUid: String, banned: Boolean): Result<Unit> {
        if (!isAdminSession()) {
            return Result.failure(IllegalStateException("Only Admin (arshfaris23@gmail.com) can ban or unban users"))
        }
        val body = JSONObject().apply {
            put("is_banned", banned)
            put("is_suspended", banned)
            put("updated_at", System.currentTimeMillis())
        }
        return executeRest(
            pathAndQuery = "profiles?id=eq.${enc(targetUid)}",
            method = "PATCH",
            bodyJson = body.toString(),
            prefer = "return=minimal"
        ).map {
            fetchProfiles()
            fetchAdminDashboardStats()
        }
    }

    suspend fun setUserFollowersCount(targetUid: String, followersCount: Long): Result<Unit> {
        if (!isAdminSession()) {
            return Result.failure(IllegalStateException("Only Admin (arshfaris23@gmail.com) can edit follower counts"))
        }
        val safeCount = followersCount.coerceAtLeast(0L)
        val body = JSONObject().apply {
            put("followers_count", safeCount)
            put("updated_at", System.currentTimeMillis())
        }
        return executeRest(
            pathAndQuery = "profiles?id=eq.${enc(targetUid)}",
            method = "PATCH",
            bodyJson = body.toString(),
            prefer = "return=minimal"
        ).map {
            fetchProfiles()
            fetchAdminDashboardStats()
        }
    }

    // =========================================================================
    // JSON PARSERS
    // =========================================================================

    private fun parseProfile(obj: JSONObject): UserProfile {
        val rawHandle = obj.text("username").trim().removePrefix("@")
        val uid = obj.text("id")
        val resolvedName = obj.text("display_name")
            .ifBlank { obj.text("full_name") }
            .ifBlank { rawHandle.ifBlank { uid.take(8) } }
        val resolvedPhoto = obj.text("photo_url")
            .ifBlank { obj.text("avatar_url") }
        val isBanned = obj.optBoolean("is_banned", false) || obj.optBoolean("is_suspended", false)
        return UserProfile(
            uid = uid,
            displayName = resolvedName,
            handle = if (rawHandle.isNotBlank()) "@$rawHandle" else "",
            email = obj.text("email"),
            photoUrl = resolvedPhoto,
            bio = obj.text("bio"),
            shortCode = obj.text("xf_id").ifBlank { obj.text("short_code") }.ifBlank { "XF-${kotlin.math.abs(uid.hashCode()) % 9000 + 1000}" },
            accountType = obj.text("account_type").ifBlank { "Personal" },
            isSuspended = isBanned,
            followersCount = obj.optLong("followers_count", 0L).coerceAtLeast(0L),
            usernameChangeMonth = obj.text("username_change_month"),
            usernameChangeCountInMonth = obj.optInt("username_change_count", 0),
            extraUsernameCredits = obj.optInt("extra_username_credits", 0),
            supabaseUserId = uid,
            faceVerified = obj.optBoolean("face_verified", false),
            isOnline = obj.optBoolean("is_online", false),
            lastSeen = parseTimestampMillis(obj.opt("last_seen")),
            vipUntil = parseTimestampMillis(obj.opt("vip_until")),
            aiImagesUsed = obj.optInt("ai_images_used", 0).coerceAtLeast(0),
            createdAt = parseTimestampMillis(obj.opt("created_at")),
            updatedAt = parseTimestampMillis(obj.opt("updated_at"))
        )
    }

    private fun parseTimestampMillis(raw: Any?): Long {
        if (raw == null || raw == JSONObject.NULL) return 0L
        if (raw is Number) {
            val v = raw.toLong()
            return if (v in 1L..9_999_999_999L) v * 1000L else v.coerceAtLeast(0L)
        }
        val s = raw.toString().trim()
        if (s.isBlank() || s.equals("null", ignoreCase = true)) return 0L
        s.toLongOrNull()?.let { v ->
            return if (v in 1L..9_999_999_999L) v * 1000L else v.coerceAtLeast(0L)
        }
        return runCatching {
            java.time.OffsetDateTime.parse(s).toInstant().toEpochMilli()
        }.getOrElse {
            runCatching { java.time.Instant.parse(s).toEpochMilli() }.getOrDefault(0L)
        }
    }

    private fun parseMessage(obj: JSONObject): ChatMessage {
        val optionsArr = obj.optJSONArray("poll_options")
        val options = buildList {
            if (optionsArr != null) {
                for (i in 0 until optionsArr.length()) {
                    val v = optionsArr.optString(i)
                    if (v.isNotBlank()) add(v)
                }
            }
        }
        val votesObj = obj.optJSONObject("poll_votes")
        val votes = buildMap {
            if (votesObj != null) {
                votesObj.keys().forEach { k -> put(k, votesObj.optInt(k, 0)) }
            }
        }
        val reactObj = obj.optJSONObject("reactions")
        val reactions = buildMap {
            if (reactObj != null) {
                reactObj.keys().forEach { k -> put(k, reactObj.optString(k)) }
            }
        }
        return ChatMessage(
            id = obj.optString("id"),
            senderUid = obj.optString("sender_id"),
            receiverUid = obj.optString("receiver_id"),
            text = obj.optString("text"),
            imageUrl = obj.optString("image_url"),
            audioUrl = obj.optString("audio_url"),
            audioDurationSec = obj.optInt("audio_duration_sec", 0),
            videoUrl = obj.optString("video_url"),
            replyToId = obj.optString("reply_to_id"),
            replyToText = obj.optString("reply_to_text"),
            pollQuestion = obj.optString("poll_question"),
            pollOptions = options,
            pollVotes = votes,
            reactions = reactions,
            pinned = obj.optBoolean("pinned", false),
            createdAt = obj.optLong("created_at", 0L),
            expiresAt = obj.optLong("expires_at", 0L)
        )
    }

    private fun parseNotification(obj: JSONObject): AppNotification = AppNotification(
        id = obj.optString("id"),
        recipientUid = obj.optString("recipient_id"),
        actorUid = obj.optString("actor_id"),
        actorName = obj.optString("actor_name"),
        actorHandle = obj.optString("actor_handle"),
        actorPhotoUrl = obj.optString("actor_photo_url"),
        type = obj.optString("type", "follow"),
        title = obj.optString("title"),
        body = obj.optString("body"),
        isRead = obj.optBoolean("is_read", false),
        createdAt = obj.optLong("created_at", 0L)
    )

    // =========================================================================
    // SUPABASE REALTIME POSTS, REELS, STORIES & MY APPS STORE
    // =========================================================================

    suspend fun fetchPosts(): Result<List<FeedPost>> =
        executeRest("posts?select=*&order=created_at.desc&limit=200").mapCatching { raw ->
            val arr = JSONArray(raw)
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val p = parseFeedPost(arr.getJSONObject(i))
                    if (p.id.isNotBlank() && p.mediaUrl.isNotBlank()) add(p)
                }
            }
            _postsFlow.value = list
            list
        }

    suspend fun publishPost(post: FeedPost): Result<Unit> {
        val likesJson = JSONObject().apply {
            post.likes.forEach { (k, v) -> if (v) put(k, true) }
        }
        val body = JSONObject().apply {
            put("id", post.id)
            put("author_uid", post.authorUid)
            put("supabase_user_id", post.supabaseUserId.ifBlank { post.authorUid })
            put("author_name", post.authorName)
            put("author_handle", post.authorHandle)
            put("author_photo_url", post.authorPhotoUrl)
            put("media_url", post.mediaUrl)
            put("is_video", post.isVideo)
            put("caption", post.caption)
            put("filter_name", post.filterName)
            put("likes", likesJson)
            put("created_at", post.createdAt)
        }
        return executeRest(
            pathAndQuery = "posts",
            method = "POST",
            bodyJson = body.toString(),
            prefer = "resolution=merge-duplicates,return=minimal"
        ).map {
            fetchPosts()
        }
    }

    suspend fun toggleLikePost(postId: String, currentlyLiked: Boolean, likeUserId: String): Result<Unit> {
        val targetPost = _postsFlow.value.firstOrNull { it.id == postId } ?: return Result.success(Unit)
        val nextLikes = targetPost.likes.toMutableMap().apply {
            if (currentlyLiked) remove(likeUserId) else put(likeUserId, true)
        }
        val likesJson = JSONObject().apply {
            nextLikes.forEach { (k, v) -> if (v) put(k, true) }
        }
        return executeRest(
            pathAndQuery = "posts?id=eq.${enc(postId)}",
            method = "PATCH",
            bodyJson = JSONObject().put("likes", likesJson).toString(),
            prefer = "return=minimal"
        ).map {
            fetchPosts()
        }
    }

    suspend fun fetchReels(): Result<List<ReelItem>> =
        executeRest("reels?select=*&order=created_at.desc&limit=200").mapCatching { raw ->
            val arr = JSONArray(raw)
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val r = parseReelItem(arr.getJSONObject(i))
                    if (r.id.isNotBlank() && r.videoUrl.isNotBlank()) add(r)
                }
            }
            _reelsFlow.value = list
            list
        }

    suspend fun publishReel(reel: ReelItem): Result<Unit> {
        val likesJson = JSONObject().apply {
            reel.likes.forEach { (k, v) -> if (v) put(k, true) }
        }
        val body = JSONObject().apply {
            put("id", reel.id)
            put("author_uid", reel.authorUid)
            put("supabase_user_id", reel.supabaseUserId.ifBlank { reel.authorUid })
            put("author_name", reel.authorName)
            put("author_photo_url", reel.authorPhotoUrl)
            put("video_url", reel.videoUrl)
            put("caption", reel.caption)
            put("filter_name", reel.filterName)
            put("music_title", reel.musicTitle)
            put("music_artist", reel.musicArtist)
            put("music_url", reel.musicUrl)
            put("music_start_ms", reel.musicStartMs)
            put("music_duration_ms", reel.musicDurationMs)
            put("music_artwork_url", reel.musicArtworkUrl)
            put("likes", likesJson)
            put("created_at", reel.createdAt)
        }
        return executeRest(
            pathAndQuery = "reels",
            method = "POST",
            bodyJson = body.toString(),
            prefer = "resolution=merge-duplicates,return=minimal"
        ).map {
            fetchReels()
        }
    }

    suspend fun toggleLikeReel(reelId: String, currentlyLiked: Boolean, likeUserId: String): Result<Unit> {
        val targetReel = _reelsFlow.value.firstOrNull { it.id == reelId } ?: return Result.success(Unit)
        val nextLikes = targetReel.likes.toMutableMap().apply {
            if (currentlyLiked) remove(likeUserId) else put(likeUserId, true)
        }
        val likesJson = JSONObject().apply {
            nextLikes.forEach { (k, v) -> if (v) put(k, true) }
        }
        return executeRest(
            pathAndQuery = "reels?id=eq.${enc(reelId)}",
            method = "PATCH",
            bodyJson = JSONObject().put("likes", likesJson).toString(),
            prefer = "return=minimal"
        ).map {
            fetchReels()
        }
    }

    suspend fun fetchStories(): Result<List<StoryItem>> {
        val now = System.currentTimeMillis()
        return executeRest("stories?expires_at=gt.$now&select=*&order=created_at.desc&limit=200").mapCatching { raw ->
            val arr = JSONArray(raw)
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val s = parseStoryItem(arr.getJSONObject(i))
                    if (s.id.isNotBlank() && s.mediaUrl.isNotBlank()) add(s)
                }
            }
            _storiesFlow.value = list
            list
        }
    }

    suspend fun publishStory(story: StoryItem): Result<Unit> {
        val viewersJson = JSONObject().apply {
            story.viewers.forEach { (k, ts) -> if (ts > 0L) put(k, ts) }
        }
        val body = JSONObject().apply {
            put("id", story.id)
            put("author_uid", story.authorUid)
            put("author_name", story.authorName)
            put("author_handle", story.authorHandle)
            put("author_photo_url", story.authorPhotoUrl)
            put("media_url", story.mediaUrl)
            put("is_video", story.isVideo)
            put("caption", story.caption)
            put("filter_name", story.filterName)
            put("audience", story.audience)
            put("music_title", story.musicTitle)
            put("music_artist", story.musicArtist)
            put("music_url", story.musicUrl)
            put("music_start_ms", story.musicStartMs)
            put("music_duration_ms", story.musicDurationMs)
            put("music_artwork_url", story.musicArtworkUrl)
            put("viewers", viewersJson)
            put("created_at", story.createdAt)
            put("expires_at", story.expiresAt)
        }
        return executeRest(
            pathAndQuery = "stories",
            method = "POST",
            bodyJson = body.toString(),
            prefer = "resolution=merge-duplicates,return=minimal"
        ).map {
            fetchStories()
        }
    }

    suspend fun recordStoryView(storyId: String, viewerUid: String): Result<Unit> {
        val target = _storiesFlow.value.firstOrNull { it.id == storyId } ?: return Result.success(Unit)
        if (viewerUid in target.viewers) return Result.success(Unit)
        val nextViewers = target.viewers.toMutableMap().apply { put(viewerUid, System.currentTimeMillis()) }
        val viewersJson = JSONObject().apply {
            nextViewers.forEach { (k, ts) -> if (ts > 0L) put(k, ts) }
        }
        return executeRest(
            pathAndQuery = "stories?id=eq.${enc(storyId)}",
            method = "PATCH",
            bodyJson = JSONObject().put("viewers", viewersJson).toString(),
            prefer = "return=minimal"
        ).map {
            fetchStories()
        }
    }

    suspend fun fetchMyApps(): Result<List<MyAppListing>> =
        executeRest("my_apps?select=*&order=updated_at.desc&limit=100").mapCatching { raw ->
            val list = XfloxRepository.parseMyAppsJsonPayload(raw)
            _myAppsFlow.value = list
            list
        }

    suspend fun publishMyApp(
        app: MyAppListing,
        downloadUrl: String = app.apkUrl
    ): Result<Unit> {
        if (!com.arshfaris.xflox.config.AppConfig.isStrictStoreAdmin(currentUserEmail)) {
            return Result.failure(SecurityException("Only arshfaris23@gmail.com can publish apps."))
        }
        val resolvedId = app.id.trim().ifBlank {
            app.name.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
                .ifBlank { "app_${System.currentTimeMillis()}" }
        }
        val cleanApk = app.apkUrl.trim().ifBlank { downloadUrl.trim() }
        val cleanDownload = downloadUrl.trim().ifBlank { cleanApk }
        val body = JSONObject().apply {
            put("id", resolvedId)
            put("name", app.name.trim())
            put("tagline", app.tagline.trim())
            put("description", app.description.trim())
            put("version_name", app.versionName.trim().ifBlank { "1.0" })
            put("file_size", app.fileSizeLabel.trim())
            put("category", app.category.trim().ifBlank { "App" })
            put("rating_label", app.ratingLabel.trim().ifBlank { "5.0" })
            put("icon_url", app.iconUrl.trim())
            put("apk_url", cleanApk)
            put("download_url", cleanDownload)
            put("package_name", app.packageName.trim())
            put("updated_at", System.currentTimeMillis())
        }
        return executeRest(
            pathAndQuery = "my_apps",
            method = "POST",
            bodyJson = body.toString(),
            prefer = "resolution=merge-duplicates,return=minimal"
        ).map {
            fetchMyApps()
        }
    }

    suspend fun deleteMyApp(appId: String): Result<Unit> {
        if (!com.arshfaris.xflox.config.AppConfig.isStrictStoreAdmin(currentUserEmail)) {
            return Result.failure(SecurityException("Only arshfaris23@gmail.com can delete apps."))
        }
        if (appId.isBlank()) return Result.failure(IllegalArgumentException("Missing app ID"))
        return executeRest(
            pathAndQuery = "my_apps?id=eq.${enc(appId)}",
            method = "DELETE",
            prefer = "return=minimal"
        ).map {
            _myAppsFlow.value = _myAppsFlow.value.filterNot { it.id == appId }
        }
    }

    suspend fun updatePresence(uid: String, isOnline: Boolean): Result<Unit> {
        val targetUid = uid.trim().ifBlank { currentUserId }
        if (targetUid.isBlank()) return Result.success(Unit)
        val nowMs = System.currentTimeMillis()
        _profilesFlow.value = _profilesFlow.value.map { p ->
            if (p.uid == targetUid) p.copy(isOnline = isOnline, lastSeen = nowMs) else p
        }
        val body = JSONObject().apply {
            put("is_online", isOnline)
            put("last_seen", nowMs)
            put("updated_at", nowMs)
        }
        return executeRest(
            pathAndQuery = "profiles?id=eq.${enc(targetUid)}",
            method = "PATCH",
            bodyJson = body.toString(),
            prefer = "return=minimal"
        ).map { }
    }

    suspend fun fetchMonthlyCallUsedMinutes(monthKey: String): Result<Int> =
        executeRest("call_usage?select=used_minutes&month_key=eq.${enc(monthKey)}&limit=1").mapCatching { raw ->
            val arr = JSONArray(raw.trim().ifBlank { "[]" })
            if (arr.length() > 0) arr.optJSONObject(0)?.optInt("used_minutes", 0) ?: 0 else 0
        }

    suspend fun addCallMinutes(mins: Int): Result<Unit> {
        val safeMins = mins.coerceAtLeast(1)
        return executeRest(
            pathAndQuery = "rpc/add_call_minutes",
            method = "POST",
            bodyJson = JSONObject().put("mins", safeMins).toString(),
            prefer = "return=minimal"
        ).map { }
    }

    suspend fun logMissedCallMessage(
        callId: String,
        callerUid: String,
        calleeUid: String,
        isVideo: Boolean
    ): Result<Unit> {
        if (callerUid.isBlank() || calleeUid.isBlank() || callId.isBlank()) return Result.success(Unit)
        val msgId = "missed_call_$callId"
        val label = if (isVideo) "Missed video call" else "Missed voice call"
        val chatId = listOf(callerUid, calleeUid).sorted().joinToString("_")
        val body = JSONObject().apply {
            put("id", msgId)
            put("chat_id", chatId)
            put("sender_id", callerUid)
            put("receiver_id", calleeUid)
            put("body", label)
            put("encrypted_text", "")
            put("message_type", "MISSED_CALL")
            put("is_read", false)
            put("created_at", System.currentTimeMillis())
        }
        return executeRest(
            pathAndQuery = "messages",
            method = "POST",
            bodyJson = body.toString(),
            prefer = "resolution=ignore-duplicates,return=minimal"
        ).map { }
    }

    suspend fun grantVipTick(userId: String): Result<Long> {
        val targetUid = userId.trim().ifBlank { currentUserId }
        if (targetUid.isBlank()) return Result.failure(IllegalArgumentException("Missing user ID"))
        val payload = JSONObject().put("p_user_id", targetUid).toString()
        return executeRest(
            pathAndQuery = "rpc/grant_vip_tick",
            method = "POST",
            bodyJson = payload
        ).mapCatching { raw ->
            val trimmed = raw.trim()
            val newVipUntil = when {
                trimmed.startsWith("{") -> {
                    val obj = JSONObject(trimmed)
                    parseTimestampMillis(obj.opt("vip_until"))
                }
                else -> parseTimestampMillis(trimmed.removeSurrounding("\""))
            }
            if (newVipUntil > 0L) {
                _profilesFlow.value = _profilesFlow.value.map { p ->
                    if (p.uid == targetUid) p.copy(vipUntil = newVipUntil) else p
                }
            }
            newVipUntil
        }
    }

    suspend fun adminSetVip(targetUid: String, vipUntilMs: Long): Result<Unit> {
        if (!isAdminSession()) {
            return Result.failure(SecurityException("Only arshfaris23@gmail.com can manage VIP status."))
        }
        val body = JSONObject().apply {
            put("vip_until", vipUntilMs.coerceAtLeast(0L))
            put("updated_at", System.currentTimeMillis())
        }
        return executeRest(
            pathAndQuery = "profiles?id=eq.${enc(targetUid)}",
            method = "PATCH",
            bodyJson = body.toString(),
            prefer = "return=minimal"
        ).map {
            _profilesFlow.value = _profilesFlow.value.map { p ->
                if (p.uid == targetUid) p.copy(vipUntil = vipUntilMs.coerceAtLeast(0L)) else p
            }
        }
    }

    suspend fun incrementAiImagesUsed(userId: String, nextTotal: Int): Result<Unit> {
        val targetUid = userId.trim().ifBlank { currentUserId }
        if (targetUid.isBlank()) return Result.success(Unit)
        val safeTotal = nextTotal.coerceAtLeast(0)
        _profilesFlow.value = _profilesFlow.value.map { p ->
            if (p.uid == targetUid) p.copy(aiImagesUsed = safeTotal) else p
        }
        val body = JSONObject().apply {
            put("ai_images_used", safeTotal)
            put("updated_at", System.currentTimeMillis())
        }
        return executeRest(
            pathAndQuery = "profiles?id=eq.${enc(targetUid)}",
            method = "PATCH",
            bodyJson = body.toString(),
            prefer = "return=minimal"
        ).map { }
    }

    suspend fun submitUserReport(
        reporterUid: String,
        reportedUid: String,
        reason: String,
        details: String
    ): Result<Unit> {
        if (reportedUid.isBlank()) return Result.failure(IllegalArgumentException("Missing reported user"))
        val nowMs = System.currentTimeMillis()
        val id = "rep_${java.util.UUID.randomUUID().toString().take(12)}"
        val body = JSONObject().apply {
            put("id", id)
            put("reporter_uid", reporterUid.ifBlank { currentUserId })
            put("reported_uid", reportedUid)
            put("reason", reason.trim().ifBlank { "Abusive chat" })
            put("details", details.trim().take(600))
            put("created_at", nowMs)
        }
        return executeRest(
            pathAndQuery = "user_reports",
            method = "POST",
            bodyJson = body.toString(),
            prefer = "return=minimal"
        ).map { }
    }

    suspend fun fetchUserReports(): Result<List<UserReport>> {
        if (!isAdminSession()) return Result.success(emptyList())
        return executeRest("user_reports?select=*&order=created_at.desc&limit=200").mapCatching { raw ->
            val arr = JSONArray(raw.trim().ifBlank { "[]" })
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        UserReport(
                            id = obj.text("id"),
                            reporterUid = obj.text("reporter_uid"),
                            reportedUid = obj.text("reported_uid"),
                            reason = obj.text("reason").ifBlank { "Abusive chat" },
                            details = obj.text("details"),
                            createdAt = parseTimestampMillis(obj.opt("created_at"))
                        )
                    )
                }
            }
        }
    }

    suspend fun deleteAllDirtyChatsForUser(targetUid: String): Result<Unit> {
        if (!isAdminSession()) {
            return Result.failure(SecurityException("Only arshfaris23@gmail.com can delete user chats."))
        }
        if (targetUid.isBlank()) return Result.failure(IllegalArgumentException("Missing user ID"))
        val filter = "or=(sender_id.eq.${enc(targetUid)},receiver_id.eq.${enc(targetUid)})"
        return executeRest(
            pathAndQuery = "messages?$filter",
            method = "DELETE",
            prefer = "return=minimal"
        ).map { }
    }

    suspend fun dismissUserReport(reportId: String): Result<Unit> {
        if (!isAdminSession()) {
            return Result.failure(SecurityException("Only arshfaris23@gmail.com can dismiss reports."))
        }
        return executeRest(
            pathAndQuery = "user_reports?id=eq.${enc(reportId)}",
            method = "DELETE",
            prefer = "return=minimal"
        ).map {
            _adminSnapshotFlow.value = _adminSnapshotFlow.value.copy(
                reports = _adminSnapshotFlow.value.reports.filterNot { it.id == reportId }
            )
        }
    }

    private fun JSONObject.toBooleanMap(field: String): Map<String, Boolean> {
        val obj = optJSONObject(field) ?: return emptyMap()
        return buildMap {
            obj.keys().forEach { key ->
                if (obj.optBoolean(key, false)) put(key, true)
            }
        }
    }

    private fun parseFeedPost(obj: JSONObject): FeedPost = FeedPost(
        id = obj.text("id"),
        authorUid = obj.text("author_uid"),
        supabaseUserId = obj.text("supabase_user_id"),
        authorName = obj.text("author_name"),
        authorHandle = obj.text("author_handle"),
        authorPhotoUrl = obj.text("author_photo_url"),
        mediaUrl = obj.text("media_url"),
        isVideo = obj.optBoolean("is_video", false),
        caption = obj.text("caption"),
        filterName = obj.text("filter_name").ifBlank { "Original" },
        likes = obj.toBooleanMap("likes"),
        createdAt = obj.optLong("created_at", 0L)
    )

    private fun parseReelItem(obj: JSONObject): ReelItem = ReelItem(
        id = obj.text("id"),
        authorUid = obj.text("author_uid"),
        supabaseUserId = obj.text("supabase_user_id"),
        authorName = obj.text("author_name"),
        authorPhotoUrl = obj.text("author_photo_url"),
        videoUrl = obj.text("video_url"),
        caption = obj.text("caption"),
        filterName = obj.text("filter_name").ifBlank { "Original" },
        musicTitle = obj.text("music_title"),
        musicArtist = obj.text("music_artist"),
        musicUrl = obj.text("music_url"),
        musicStartMs = obj.optLong("music_start_ms", 0L),
        musicDurationMs = obj.optLong("music_duration_ms", 15_000L),
        musicArtworkUrl = obj.text("music_artwork_url"),
        likes = obj.toBooleanMap("likes"),
        createdAt = obj.optLong("created_at", 0L)
    )

    private fun JSONObject.toLongMap(field: String): Map<String, Long> {
        val obj = optJSONObject(field) ?: return emptyMap()
        return buildMap {
            obj.keys().forEach { key ->
                val rawVal = obj.optLong(key, -1L)
                when {
                    rawVal > 0L -> put(key, rawVal)
                    obj.optBoolean(key, false) -> put(key, System.currentTimeMillis())
                }
            }
        }
    }

    private fun parseStoryItem(obj: JSONObject): StoryItem = StoryItem(
        id = obj.text("id"),
        authorUid = obj.text("author_uid"),
        authorName = obj.text("author_name"),
        authorHandle = obj.text("author_handle"),
        authorPhotoUrl = obj.text("author_photo_url"),
        mediaUrl = obj.text("media_url"),
        isVideo = obj.optBoolean("is_video", false),
        caption = obj.text("caption"),
        filterName = obj.text("filter_name").ifBlank { "Original" },
        audience = obj.text("audience").ifBlank { "PUBLIC" },
        musicTitle = obj.text("music_title"),
        musicArtist = obj.text("music_artist"),
        musicUrl = obj.text("music_url"),
        musicStartMs = obj.optLong("music_start_ms", 0L),
        musicDurationMs = obj.optLong("music_duration_ms", 15_000L),
        musicArtworkUrl = obj.text("music_artwork_url"),
        viewers = obj.toLongMap("viewers"),
        createdAt = obj.optLong("created_at", 0L),
        expiresAt = obj.optLong("expires_at", 0L)
    )
}
