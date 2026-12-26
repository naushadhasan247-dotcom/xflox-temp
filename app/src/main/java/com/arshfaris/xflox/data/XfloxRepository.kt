package com.arshfaris.xflox.data

import android.content.Context
import com.arshfaris.xflox.config.AppConfig
import com.arshfaris.xflox.model.AppUpdateConfig
import com.arshfaris.xflox.model.CallSession
import com.arshfaris.xflox.model.ChatMessage
import com.arshfaris.xflox.model.ChatSettings
import com.arshfaris.xflox.model.FeedPost
import com.arshfaris.xflox.model.MyAppListing
import com.arshfaris.xflox.model.ReelComment
import com.arshfaris.xflox.model.ReelItem
import com.arshfaris.xflox.model.SavedCollectionItem
import com.arshfaris.xflox.model.SecurityQuestionRecord
import com.arshfaris.xflox.model.StoryItem
import com.arshfaris.xflox.model.SupportChatMessage
import com.arshfaris.xflox.model.SupportThreadSummary
import com.arshfaris.xflox.model.SupportTicket
import com.arshfaris.xflox.model.UserProfile
import com.arshfaris.xflox.model.UsernameQuotaManager
import com.arshfaris.xflox.model.VaultRecoveryPayload
import com.arshfaris.xflox.model.computeChatId
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

class XfloxRepository(
    private val database: FirebaseDatabase,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        AppConfig.firebaseDatabase(context.applicationContext)
    )

    @Volatile
    private var activeUserId: String = ""

    @Volatile
    private var activeUserEmail: String = ""

    @Volatile
    private var activeUserIsAdmin: Boolean = false

    fun setActiveSession(userId: String, email: String = "") {
        activeUserId = userId.trim()
        if (email.isNotBlank()) activeUserEmail = email.trim()
    }

    fun setActiveUserIsAdmin(isAdmin: Boolean) {
        activeUserIsAdmin = isAdmin
    }

    private fun requireUid(): String {
        val resolved = activeUserId.ifBlank { auth.currentUser?.uid.orEmpty() }.trim()
        if (resolved.isNotBlank()) return resolved
        throw IllegalStateException("Please sign in to continue.")
    }

    private fun shortCodeFor(uid: String): String {
        val hash = kotlin.math.abs(uid.hashCode()) % 9000 + 1000
        return "XF-$hash"
    }

    // Never let an email address become a public name or username.
    private fun looksLikeEmail(value: String, email: String = ""): Boolean {
        val v = value.trim().removePrefix("@").lowercase()
        if (v.isBlank()) return false
        val fullEmail = email.trim().lowercase()
        return v.contains("@") || v.endsWith("gmail.com") || v.endsWith("gmailcom") ||
            (fullEmail.isNotBlank() && v == normalizeUsername(fullEmail))
    }

    private fun defaultUsername(): String =
        "user_" + UUID.randomUUID().toString().replace("-", "").take(8)

    // Firebase keys cannot contain ".", so the username index stores "," instead.
    private fun usernameKey(username: String): String = username.replace('.', ',')

    /** Fixes an existing profile: replaces an email-based username and adds a missing XF ID. */
    private suspend fun repairPublicIdentity(
        snapshot: DataSnapshot,
        uid: String,
        preferredUsername: String,
        email: String
    ) {
        val updates = mutableMapOf<String, Any?>()
        if (snapshot.child("shortCode").getValue(String::class.java).isNullOrBlank()) {
            updates["users/$uid/shortCode"] = shortCodeFor(uid)
        }
        val handle = snapshot.child("handle").getValue(String::class.java).orEmpty()
        if (handle.isBlank() || looksLikeEmail(handle, email)) {
            var next = normalizeUsername(preferredUsername)
            if (next.length < 3 || looksLikeEmail(preferredUsername, email)) next = defaultUsername()
            val owner = database.getReference("usernames").child(usernameKey(next)).get().await()
                .getValue(String::class.java)
            if (owner != null && owner != uid) next = defaultUsername()
            updates["users/$uid/handle"] = "@$next"
            updates["usernames/${usernameKey(next)}"] = uid
        }
        if (updates.isNotEmpty()) database.reference.updateChildren(updates).await()
    }

    suspend fun ensureCurrentUserProfile(user: FirebaseUser): Result<Unit> = try {
        val ref = database.getReference("users").child(user.uid)
        val snapshot = ref.get().await()
        val now = System.currentTimeMillis()
        if (!snapshot.exists()) {
            val rawName = user.displayName
                ?.takeIf { it.isNotBlank() && !looksLikeEmail(it, user.email.orEmpty()) }
                ?: "User"
            val cleanNormalized = defaultUsername()
            val handle = "@$cleanNormalized"
            val profile = UserProfile(
                uid = user.uid,
                displayName = rawName,
                handle = handle,
                email = user.email.orEmpty(),
                photoUrl = user.photoUrl?.toString().orEmpty(),
                bio = "",
                shortCode = shortCodeFor(user.uid),
                createdAt = now,
                updatedAt = now
            )
            ref.setValue(profile).await()
            val usernameRef = database.getReference("usernames").child(cleanNormalized)
            if (!usernameRef.get().await().exists()) {
                usernameRef.setValue(user.uid).await()
            }
        } else {
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to now
            )
            if (user.photoUrl != null && snapshot.child("photoUrl").getValue(String::class.java).isNullOrBlank()) {
                updates["photoUrl"] = user.photoUrl.toString()
            }
            ref.updateChildren(updates).await()
            runCatching { repairPublicIdentity(snapshot, user.uid, "", user.email.orEmpty()) }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Ensures a Firebase Realtime Database profile exists for any logged-in Supabase user
     * without requiring Google Sign-In or Firebase Auth.
     */
    suspend fun ensureSupabaseUserProfile(
        supabaseUserId: String,
        displayName: String = "",
        username: String = "",
        email: String = "",
        photoUrl: String = ""
    ): Result<Unit> = try {
        val cleanUid = supabaseUserId.trim()
        if (cleanUid.isBlank()) return Result.success(Unit)
        setActiveSession(cleanUid, email)
        val ref = database.getReference("users").child(cleanUid)
        val snapshot = ref.get().await()
        val now = System.currentTimeMillis()
        val safeDisplayName = displayName.trim().takeUnless { looksLikeEmail(it, email) }.orEmpty()
        val rawName = safeDisplayName.ifBlank { "User" }
        val rawHandleBase = normalizeUsername(username)
            .takeIf { it.length >= 3 && !looksLikeEmail(username, email) }
            ?: defaultUsername()
        if (!snapshot.exists()) {
            val profile = UserProfile(
                uid = cleanUid,
                displayName = rawName.take(80),
                handle = "@$rawHandleBase",
                email = email.trim(),
                photoUrl = photoUrl.trim(),
                bio = "",
                shortCode = shortCodeFor(cleanUid),
                supabaseUserId = cleanUid,
                createdAt = now,
                updatedAt = now
            )
            ref.setValue(profile).await()
            val usernameRef = database.getReference("usernames").child(usernameKey(rawHandleBase))
            runCatching {
                if (!usernameRef.get().await().exists()) {
                    usernameRef.setValue(cleanUid).await()
                }
            }
        } else {
            val updates = mutableMapOf<String, Any>(
                "supabaseUserId" to cleanUid,
                "updatedAt" to now
            )
            if (safeDisplayName.isNotBlank() && snapshot.child("displayName").getValue(String::class.java).isNullOrBlank()) {
                updates["displayName"] = safeDisplayName.take(80)
            }
            if (email.isNotBlank()) updates["email"] = email.trim()
            if (photoUrl.isNotBlank() && snapshot.child("photoUrl").getValue(String::class.java).isNullOrBlank()) {
                updates["photoUrl"] = photoUrl.trim()
            }
            ref.updateChildren(updates).await()
            runCatching { repairPublicIdentity(snapshot, cleanUid, username, email) }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Records the logged-in Supabase User ID on the Firebase metadata profile so
     * reels, comments, likes, and posts stay linked cleanly to Supabase Auth identity.
     */
    suspend fun ensureSupabaseProfileLink(
        supabaseUserId: String,
        displayName: String = "",
        email: String = "",
        photoUrl: String = ""
    ): Result<Unit> = try {
        val cleanSbId = supabaseUserId.trim()
        if (cleanSbId.isBlank()) return Result.success(Unit)
        val myUid = activeUserId.ifBlank { auth.currentUser?.uid.orEmpty() }.ifBlank { cleanSbId }
        val ref = database.getReference("users").child(myUid)
        val updates = mutableMapOf<String, Any>(
            "supabaseUserId" to cleanSbId,
            "updatedAt" to System.currentTimeMillis()
        )
        if (displayName.isNotBlank()) updates["displayName"] = displayName.trim().take(80)
        if (email.isNotBlank()) updates["email"] = email.trim()
        if (photoUrl.isNotBlank()) updates["photoUrl"] = photoUrl.trim()
        ref.updateChildren(updates).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun markUserFaceVerified(
        userId: String,
        verified: Boolean = true
    ): Result<Unit> = try {
        val cleanUid = userId.trim()
        if (cleanUid.isBlank()) return Result.success(Unit)
        val now = System.currentTimeMillis()
        database.getReference("users").child(cleanUid).updateChildren(
            mapOf(
                "faceVerified" to verified,
                "face_verified" to verified,
                "updatedAt" to now
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun checkUsernameAvailable(rawUsername: String, myUid: String): Result<Boolean> = try {
        val normalized = normalizeUsername(rawUsername)
        if (normalized.length < 3) {
            return Result.failure(IllegalArgumentException("Username must be at least 3 characters"))
        }
        val owner = database.getReference("usernames").child(usernameKey(normalized)).get().await()
            .getValue(String::class.java)
        Result.success(owner == null || owner == myUid)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    private fun normalizeUsername(raw: String): String =
        raw.trim().removePrefix("@").lowercase().replace(Regex("[^a-z0-9._]"), "")

    suspend fun updateFullProfile(
        displayName: String,
        rawUsername: String,
        bio: String,
        newPhotoUrl: String?
    ): Result<Unit> = try {
        val uid = requireUid()
        val cleanName = displayName.trim().take(60)
        require(cleanName.isNotBlank()) { "Display name cannot be blank" }
        val cleanBio = bio.trim().take(180)
        val newNormalized = normalizeUsername(rawUsername)
        require(newNormalized.length >= 3) { "Username must be at least 3 characters (letters, numbers, . or _)" }
        require(!looksLikeEmail(rawUsername)) { "Username cannot be an email address" }

        val userRef = database.getReference("users").child(uid)
        val currentProfile = userRef.get().await().getValue(UserProfile::class.java) ?: UserProfile(uid = uid)
        val oldNormalized = normalizeUsername(currentProfile.handle)
        val isUsernameChanged = oldNormalized.isNotBlank() && newNormalized != oldNormalized

        if (newNormalized != oldNormalized) {
            val owner = database.getReference("usernames").child(usernameKey(newNormalized)).get().await()
                .getValue(String::class.java)
            if (owner != null && owner != uid) {
                return Result.failure(IllegalStateException("@$newNormalized is already taken"))
            }
        }

        val updates = mutableMapOf<String, Any?>(
            "users/$uid/displayName" to cleanName,
            "users/$uid/handle" to "@$newNormalized",
            "users/$uid/bio" to cleanBio,
            "users/$uid/updatedAt" to System.currentTimeMillis(),
            "usernames/${usernameKey(newNormalized)}" to uid
        )
        if (isUsernameChanged) {
            val (nextMonth, nextCount, nextCredits) =
                UsernameQuotaManager.consumeQuotaOnUsernameChange(currentProfile)
            updates["users/$uid/usernameChangeMonth"] = nextMonth
            updates["users/$uid/usernameChangeCountInMonth"] = nextCount
            updates["users/$uid/extraUsernameCredits"] = nextCredits
        }
        if (!newPhotoUrl.isNullOrBlank()) {
            updates["users/$uid/photoUrl"] = newPhotoUrl
        }
        if (oldNormalized.isNotBlank() && oldNormalized != newNormalized) {
            updates["usernames/${usernameKey(oldNormalized)}"] = null
        }
        database.reference.updateChildren(updates).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun grantExtraUsernameCredit(): Result<Int> = try {
        val uid = requireUid()
        val userRef = database.getReference("users").child(uid)
        val current = userRef.get().await().getValue(UserProfile::class.java)
        val nextCredits = (current?.extraUsernameCredits ?: 0).coerceAtLeast(0) + 1
        userRef.child("extraUsernameCredits").setValue(nextCredits).await()
        Result.success(nextCredits)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateProfile(displayName: String, bio: String): Result<Unit> = try {
        val uid = requireUid()
        val cleanName = displayName.trim().take(60)
        require(cleanName.isNotBlank()) { "Display name cannot be blank" }
        val cleanBio = bio.trim().take(180)
        database.getReference("users").child(uid).updateChildren(
            mapOf(
                "displayName" to cleanName,
                "bio" to cleanBio,
                "updatedAt" to System.currentTimeMillis()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun observeUsers(): Flow<List<UserProfile>> = callbackFlow {
        val ref = database.getReference("users")
        ref.keepSynced(true)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { it.getValue(UserProfile::class.java) }
                    .sortedByDescending { it.updatedAt }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeFollowers(uid: String): Flow<Set<String>> = callbackFlow {
        val ref = database.getReference("followers").child(uid)
        ref.keepSynced(true)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val set = snapshot.children.mapNotNull { child ->
                    if (child.getValue(Boolean::class.java) == true) child.key else null
                }.toSet()
                trySend(set)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeFollowing(uid: String): Flow<Set<String>> = callbackFlow {
        val ref = database.getReference("following").child(uid)
        ref.keepSynced(true)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val set = snapshot.children.mapNotNull { child ->
                    if (child.getValue(Boolean::class.java) == true) child.key else null
                }.toSet()
                trySend(set)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun toggleFollow(targetUid: String, currentlyFollowing: Boolean): Result<Unit> = try {
        val myUid = requireUid()
        require(targetUid.isNotBlank() && targetUid != myUid)
        val value: Any? = if (currentlyFollowing) null else true
        val updates = mapOf(
            "following/$myUid/$targetUid" to value,
            "followers/$targetUid/$myUid" to value
        )
        database.reference.updateChildren(updates).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun observeBlockedUsers(myUid: String): Flow<Set<String>> = callbackFlow {
        val ref = database.getReference("blocks").child(myUid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val set = snapshot.children.mapNotNull { child ->
                    if (child.getValue(Boolean::class.java) == true) child.key else null
                }.toSet()
                trySend(set)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeBlockedByPeer(myUid: String, peerUid: String): Flow<Boolean> = callbackFlow {
        val ref = database.getReference("blocks").child(peerUid).child(myUid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot.getValue(Boolean::class.java) == true)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(false)
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun toggleBlockUser(peerUid: String, currentlyBlocked: Boolean): Result<Unit> = try {
        val myUid = requireUid()
        val ref = database.getReference("blocks").child(myUid).child(peerUid)
        if (currentlyBlocked) {
            ref.removeValue().await()
        } else {
            ref.setValue(true).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun observeChatSettings(chatId: String, uid: String): Flow<ChatSettings> = callbackFlow {
        val ref = database.getReference("chatSettings").child(chatId).child(uid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val settings = snapshot.getValue(ChatSettings::class.java) ?: ChatSettings(uid = uid)
                trySend(settings)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun updateChatWallpaper(chatId: String, wallpaperUrl: String): Result<Unit> = try {
        val myUid = requireUid()
        database.getReference("chatSettings").child(chatId).child(myUid).updateChildren(
            mapOf(
                "uid" to myUid,
                "wallpaperUrl" to wallpaperUrl,
                "updatedAt" to System.currentTimeMillis()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateSelfDestructTimer(chatId: String, seconds: Long): Result<Unit> = try {
        val myUid = requireUid()
        database.getReference("chatSettings").child(chatId).child(myUid).updateChildren(
            mapOf(
                "uid" to myUid,
                "selfDestructSeconds" to seconds,
                "updatedAt" to System.currentTimeMillis()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun toggleCallsLocked(chatId: String, locked: Boolean): Result<Unit> = try {
        val myUid = requireUid()
        database.getReference("chatSettings").child(chatId).child(myUid).updateChildren(
            mapOf(
                "uid" to myUid,
                "callsLocked" to locked,
                "updatedAt" to System.currentTimeMillis()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun toggleAntiScreenshot(chatId: String, enabled: Boolean): Result<Unit> = try {
        val myUid = requireUid()
        database.getReference("chatSettings").child(chatId).child(myUid).updateChildren(
            mapOf(
                "uid" to myUid,
                "antiScreenshot" to enabled,
                "updatedAt" to System.currentTimeMillis()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun observeMessages(chatId: String): Flow<List<ChatMessage>> = callbackFlow {
        val ref = database.getReference("messages").child(chatId)
        ref.keepSynced(true)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { it.getValue(ChatMessage::class.java) }
                    .sortedBy { it.createdAt }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeLatestMessageForChat(chatId: String): Flow<ChatMessage?> = callbackFlow {
        val ref = database.getReference("messages").child(chatId).limitToLast(1)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val latest = snapshot.children.mapNotNull { it.getValue(ChatMessage::class.java) }
                    .maxByOrNull { it.createdAt }
                trySend(latest)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(null)
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun sendMessage(
        chatId: String,
        peerUid: String,
        text: String,
        imageUrl: String = "",
        audioUrl: String = "",
        audioDurationSec: Int = 0,
        videoUrl: String = "",
        replyToId: String = "",
        replyToText: String = "",
        selfDestructSeconds: Long = 0L
    ): Result<Unit> {
        val ref = database.getReference("messages").child(chatId).push()
        val msgId = ref.key ?: UUID.randomUUID().toString()
        return sendMessageWithId(
            chatId = chatId,
            peerUid = peerUid,
            msgId = msgId,
            text = text,
            imageUrl = imageUrl,
            audioUrl = audioUrl,
            audioDurationSec = audioDurationSec,
            videoUrl = videoUrl,
            replyToId = replyToId,
            replyToText = replyToText,
            selfDestructSeconds = selfDestructSeconds,
            createdAt = System.currentTimeMillis()
        )
    }

    suspend fun sendMessageWithId(
        chatId: String,
        peerUid: String,
        msgId: String,
        text: String,
        imageUrl: String = "",
        audioUrl: String = "",
        audioDurationSec: Int = 0,
        videoUrl: String = "",
        replyToId: String = "",
        replyToText: String = "",
        selfDestructSeconds: Long = 0L,
        createdAt: Long = System.currentTimeMillis()
    ): Result<Unit> = try {
        val myUid = requireUid()
        val ref = database.getReference("messages").child(chatId).child(msgId)
        val expiresAt = if (selfDestructSeconds > 0L) createdAt + selfDestructSeconds * 1000L else 0L
        val msg = ChatMessage(
            id = msgId,
            senderUid = myUid,
            receiverUid = peerUid,
            text = text.trim(),
            imageUrl = imageUrl,
            audioUrl = audioUrl,
            audioDurationSec = audioDurationSec,
            videoUrl = videoUrl,
            replyToId = replyToId,
            replyToText = replyToText.take(180),
            createdAt = createdAt,
            expiresAt = expiresAt
        )
        ref.setValue(msg).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun exportAllUserChats(
        myUid: String,
        peerUids: List<String>
    ): Result<Map<String, List<ChatMessage>>> = try {
        val resultMap = linkedMapOf<String, List<ChatMessage>>()
        val candidateChatIds = (peerUids + myUid)
            .filter { it.isNotBlank() }
            .map { computeChatId(myUid, it) }
            .distinct()
        for (chatId in candidateChatIds) {
            val snapshot = database.getReference("messages").child(chatId).get().await()
            val msgs = snapshot.children.mapNotNull { it.getValue(ChatMessage::class.java) }
                .sortedBy { it.createdAt }
            if (msgs.isNotEmpty()) {
                resultMap[chatId] = msgs
            }
        }
        Result.success(resultMap)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun restoreChatMessages(
        myUid: String,
        chats: Map<String, List<ChatMessage>>
    ): Result<Int> = try {
        var restoredCount = 0
        val messagesRoot = database.getReference("messages")
        for ((chatId, list) in chats) {
            if (chatId.isBlank() || !chatId.contains(myUid)) continue
            val updates = mutableMapOf<String, Any>()
            for (msg in list) {
                if (msg.id.isBlank()) continue
                updates[msg.id] = msg
                restoredCount += 1
            }
            if (updates.isNotEmpty()) {
                messagesRoot.child(chatId).updateChildren(updates).await()
            }
        }
        Result.success(restoredCount)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun setMessageReaction(
        chatId: String,
        msgId: String,
        emoji: String?
    ): Result<Unit> = try {
        val myUid = requireUid()
        val ref = database.getReference("messages").child(chatId).child(msgId).child("reactions").child(myUid)
        if (emoji.isNullOrBlank()) {
            ref.removeValue().await()
        } else {
            ref.setValue(emoji).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun setMessagePinned(
        chatId: String,
        msgId: String,
        pinned: Boolean
    ): Result<Unit> = try {
        requireUid()
        database.getReference("messages").child(chatId).child(msgId).updateChildren(
            mapOf("pinned" to pinned)
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun sendPollMessage(
        chatId: String,
        peerUid: String,
        question: String,
        options: List<String>,
        selfDestructSeconds: Long = 0L
    ): Result<Unit> = try {
        val myUid = requireUid()
        val cleanQuestion = question.trim().take(160)
        val cleanOptions = options.map { it.trim().take(60) }.filter { it.isNotBlank() }.distinct().take(4)
        require(cleanQuestion.isNotBlank()) { "Poll question is required" }
        require(cleanOptions.size >= 2) { "Add at least 2 poll options" }

        val ref = database.getReference("messages").child(chatId).push()
        val msgId = ref.key ?: UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val expiresAt = if (selfDestructSeconds > 0L) now + selfDestructSeconds * 1000L else 0L
        val msg = ChatMessage(
            id = msgId,
            senderUid = myUid,
            receiverUid = peerUid,
            text = cleanQuestion,
            pollQuestion = cleanQuestion,
            pollOptions = cleanOptions,
            pollVotes = emptyMap(),
            createdAt = now,
            expiresAt = expiresAt
        )
        ref.setValue(msg).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun voteChatPoll(
        chatId: String,
        msgId: String,
        optionIndex: Int
    ): Result<Unit> = try {
        val myUid = requireUid()
        database.getReference("messages")
            .child(chatId)
            .child(msgId)
            .child("pollVotes")
            .child(myUid)
            .setValue(optionIndex)
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun saveFcmToken(uid: String, token: String): Result<Unit> = try {
        require(uid.isNotBlank() && token.isNotBlank())
        database.getReference("users").child(uid).updateChildren(
            mapOf(
                "fcmToken" to token,
                "updatedAt" to System.currentTimeMillis()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteMessage(chatId: String, msgId: String): Result<Unit> = try {
        requireUid()
        database.getReference("messages").child(chatId).child(msgId).removeValue().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun clearChatHistory(chatId: String): Result<Unit> = try {
        requireUid()
        database.getReference("messages").child(chatId).removeValue().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun observeReels(): Flow<List<ReelItem>> = callbackFlow {
        val ref = database.getReference("reels")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { it.getValue(ReelItem::class.java) }
                    .sortedByDescending { it.createdAt }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun publishReel(
        videoUrl: String,
        caption: String,
        author: UserProfile,
        filterName: String = "Original",
        musicTitle: String = "",
        musicArtist: String = "",
        musicUrl: String = "",
        musicStartMs: Long = 0L,
        musicDurationMs: Long = 15_000L,
        musicArtworkUrl: String = "",
        supabaseUserId: String = "",
        explicitId: String = ""
    ): Result<ReelItem> = try {
        val myUid = requireUid()
        val reelId = explicitId.trim().ifBlank {
            database.getReference("reels").push().key ?: UUID.randomUUID().toString()
        }
        val ref = database.getReference("reels").child(reelId)
        val canonicalSupabaseId = supabaseUserId.trim().ifBlank { author.supabaseUserId.ifBlank { myUid } }
        val reel = ReelItem(
            id = reelId,
            authorUid = myUid,
            supabaseUserId = canonicalSupabaseId,
            authorName = author.displayName.ifBlank { author.handle },
            authorPhotoUrl = author.photoUrl,
            videoUrl = videoUrl,
            caption = caption.trim(),
            filterName = filterName.ifBlank { "Original" },
            musicTitle = musicTitle.trim(),
            musicArtist = musicArtist.trim(),
            musicUrl = musicUrl.trim(),
            musicStartMs = musicStartMs.coerceAtLeast(0L),
            musicDurationMs = musicDurationMs.coerceIn(5_000L, 30_000L),
            musicArtworkUrl = musicArtworkUrl.trim(),
            likes = emptyMap(),
            createdAt = System.currentTimeMillis()
        )
        ref.setValue(reel).await()
        Result.success(reel)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun toggleLikeReel(
        reelId: String,
        currentlyLiked: Boolean,
        likeUserId: String = ""
    ): Result<Unit> = try {
        val myUid = requireUid()
        val targetLikeKey = likeUserId.trim().ifBlank { myUid }
        val ref = database.getReference("reels").child(reelId).child("likes").child(targetLikeKey)
        if (currentlyLiked) {
            ref.removeValue().await()
        } else {
            ref.setValue(true).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun observeReelComments(reelId: String): Flow<List<ReelComment>> = callbackFlow {
        val ref = database.getReference("reelComments").child(reelId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { it.getValue(ReelComment::class.java) }
                    .sortedBy { it.createdAt }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun addReelComment(
        reelId: String,
        text: String,
        author: UserProfile,
        supabaseUserId: String = ""
    ): Result<Unit> = try {
        val myUid = requireUid()
        val cleanText = text.trim()
        require(cleanText.isNotBlank()) { "Comment cannot be empty" }
        val ref = database.getReference("reelComments").child(reelId).push()
        val commentId = ref.key ?: UUID.randomUUID().toString()
        val canonicalSupabaseId = supabaseUserId.trim().ifBlank { author.supabaseUserId.ifBlank { myUid } }
        val comment = ReelComment(
            id = commentId,
            reelId = reelId,
            authorUid = myUid,
            supabaseUserId = canonicalSupabaseId,
            authorName = author.displayName.ifBlank { author.handle },
            authorPhotoUrl = author.photoUrl,
            text = cleanText.take(500),
            createdAt = System.currentTimeMillis()
        )
        ref.setValue(comment).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun observeFeedPosts(): Flow<List<FeedPost>> = callbackFlow {
        val ref = database.getReference("posts")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { it.getValue(FeedPost::class.java) }
                    .sortedByDescending { it.createdAt }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun publishFeedPost(
        mediaUrl: String,
        isVideo: Boolean,
        caption: String,
        author: UserProfile,
        filterName: String = "Original",
        supabaseUserId: String = "",
        explicitId: String = ""
    ): Result<FeedPost> = try {
        val myUid = requireUid()
        val postId = explicitId.trim().ifBlank {
            database.getReference("posts").push().key ?: UUID.randomUUID().toString()
        }
        val ref = database.getReference("posts").child(postId)
        val canonicalSupabaseId = supabaseUserId.trim().ifBlank { author.supabaseUserId.ifBlank { myUid } }
        val post = FeedPost(
            id = postId,
            authorUid = myUid,
            supabaseUserId = canonicalSupabaseId,
            authorName = author.displayName.ifBlank { author.handle },
            authorHandle = author.handle,
            authorPhotoUrl = author.photoUrl,
            mediaUrl = mediaUrl,
            isVideo = isVideo,
            caption = caption.trim(),
            filterName = filterName.ifBlank { "Original" },
            likes = emptyMap(),
            createdAt = System.currentTimeMillis()
        )
        ref.setValue(post).await()
        Result.success(post)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun toggleLikeFeedPost(
        postId: String,
        currentlyLiked: Boolean,
        likeUserId: String = ""
    ): Result<Unit> = try {
        val myUid = requireUid()
        val targetLikeKey = likeUserId.trim().ifBlank { myUid }
        val ref = database.getReference("posts").child(postId).child("likes").child(targetLikeKey)
        if (currentlyLiked) {
            ref.removeValue().await()
        } else {
            ref.setValue(true).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun observeIncomingCalls(myUid: String): Flow<CallSession?> = callbackFlow {
        val ref = database.getReference("userCalls").child(myUid)
        ref.keepSynced(true)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val ringing = snapshot.children
                    .mapNotNull { it.getValue(CallSession::class.java) }
                    .filter { it.status == "ringing" && it.calleeUid == myUid }
                    .maxByOrNull { it.createdAt }
                trySend(ringing)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(null)
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeMissedCalls(myUid: String): Flow<List<CallSession>> = callbackFlow {
        val ref = database.getReference("userCalls").child(myUid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val missed = snapshot.children
                    .mapNotNull { it.getValue(CallSession::class.java) }
                    .filter { it.status == "missed" && it.calleeUid == myUid }
                    .sortedByDescending { it.createdAt }
                trySend(missed)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(emptyList())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeCallSession(callId: String): Flow<CallSession?> = callbackFlow {
        val ref = database.getReference("calls").child(callId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot.getValue(CallSession::class.java))
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(null)
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun startCall(
        caller: UserProfile,
        callee: UserProfile,
        isVideo: Boolean,
        provider: String = "agora"
    ): Result<CallSession> = try {
        val myUid = requireUid()
        val callId = database.getReference("calls").push().key ?: UUID.randomUUID().toString()
        val chatId = computeChatId(myUid, callee.uid)
        val channelName = "xflox_${chatId.take(24)}_${callId.takeLast(6)}"
        val session = CallSession(
            callId = callId,
            chatId = chatId,
            channelName = channelName,
            callerUid = myUid,
            callerName = caller.displayName,
            callerPhotoUrl = caller.photoUrl,
            calleeUid = callee.uid,
            calleeName = callee.displayName,
            calleePhotoUrl = callee.photoUrl,
            videoCall = isVideo,
            status = "ringing",
            provider = provider,
            createdAt = System.currentTimeMillis()
        )
        val updates = mapOf(
            "calls/$callId" to session,
            "userCalls/${callee.uid}/$callId" to session,
            "userCalls/$myUid/$callId" to session
        )
        database.reference.updateChildren(updates).await()
        Result.success(session)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateCallStatus(
        callId: String,
        callerUid: String,
        calleeUid: String,
        status: String
    ): Result<Unit> = try {
        requireUid()
        val updates = mapOf(
            "calls/$callId/status" to status,
            "userCalls/$callerUid/$callId/status" to status,
            "userCalls/$calleeUid/$callId/status" to status
        )
        database.reference.updateChildren(updates).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun setAccountType(accountType: String): Result<Unit> = try {
        val uid = requireUid()
        database.getReference("users").child(uid).updateChildren(
            mapOf(
                "accountType" to accountType,
                "updatedAt" to System.currentTimeMillis()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun setUserSuspended(targetUid: String, suspended: Boolean): Result<Unit> = try {
        requireUid()
        database.getReference("users").child(targetUid).updateChildren(
            mapOf(
                "isSuspended" to suspended,
                "updatedAt" to System.currentTimeMillis()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun submitSupportTicket(
        category: String,
        subject: String,
        message: String,
        userProfile: UserProfile
    ): Result<Unit> = try {
        val myUid = requireUid()
        val ref = database.getReference("support_tickets").child(myUid).push()
        val ticketId = ref.key ?: UUID.randomUUID().toString()
        val ticket = SupportTicket(
            id = ticketId,
            uid = myUid,
            email = userProfile.email,
            displayName = userProfile.displayName,
            category = category.trim().ifBlank { "General" },
            subject = subject.trim(),
            message = message.trim(),
            status = "Open",
            createdAt = System.currentTimeMillis()
        )
        ref.setValue(ticket).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun observeUserSupportTickets(uid: String): Flow<List<SupportTicket>> = callbackFlow {
        val ref = database.getReference("support_tickets").child(uid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { it.getValue(SupportTicket::class.java) }
                    .sortedByDescending { it.createdAt }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeAllSupportTickets(): Flow<List<SupportTicket>> = callbackFlow {
        val ref = database.getReference("support_tickets")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.flatMap { userNode ->
                    userNode.children.mapNotNull { it.getValue(SupportTicket::class.java) }
                }.sortedByDescending { it.createdAt }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeSupportChat(userUid: String): Flow<List<SupportChatMessage>> = callbackFlow {
        val ref = database.getReference("support_chats").child(userUid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { it.getValue(SupportChatMessage::class.java) }
                    .sortedBy { it.createdAt }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeAllSupportChats(): Flow<Map<String, List<SupportChatMessage>>> = callbackFlow {
        val ref = database.getReference("support_chats")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val map = mutableMapOf<String, List<SupportChatMessage>>()
                snapshot.children.forEach { threadSnap ->
                    val uid = threadSnap.key ?: return@forEach
                    val msgs = threadSnap.children
                        .mapNotNull { it.getValue(SupportChatMessage::class.java) }
                        .sortedBy { it.createdAt }
                    if (msgs.isNotEmpty()) {
                        map[uid] = msgs
                    }
                }
                trySend(map)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun sendSupportChatMessage(
        threadUid: String,
        senderProfile: UserProfile,
        isAdmin: Boolean,
        text: String,
        attachmentUrl: String = ""
    ): Result<Unit> = try {
        val myUid = requireUid()
        val ref = database.getReference("support_chats").child(threadUid).push()
        val msgId = ref.key ?: UUID.randomUUID().toString()
        val msg = SupportChatMessage(
            id = msgId,
            senderUid = myUid,
            senderName = senderProfile.displayName,
            senderHandle = senderProfile.handle,
            senderEmail = senderProfile.email,
            isAdmin = isAdmin,
            text = text.trim(),
            attachmentUrl = attachmentUrl,
            createdAt = System.currentTimeMillis()
        )
        ref.setValue(msg).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun observeActiveStories(): Flow<List<StoryItem>> = callbackFlow {
        val ref = database.getReference("stories")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val now = System.currentTimeMillis()
                val list = snapshot.children
                    .mapNotNull { it.getValue(StoryItem::class.java) }
                    .filter { it.expiresAt > now }
                    .sortedByDescending { it.createdAt }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun publishStory(
        mediaUrl: String,
        isVideo: Boolean,
        caption: String,
        author: UserProfile,
        filterName: String = "Original",
        audience: String = "PUBLIC",
        musicTitle: String = "",
        musicArtist: String = "",
        musicUrl: String = "",
        musicStartMs: Long = 0L,
        musicDurationMs: Long = 15_000L,
        musicArtworkUrl: String = "",
        explicitId: String = ""
    ): Result<StoryItem> = try {
        val myUid = requireUid()
        val storyId = explicitId.trim().ifBlank {
            database.getReference("stories").push().key ?: UUID.randomUUID().toString()
        }
        val ref = database.getReference("stories").child(storyId)
        val now = System.currentTimeMillis()
        val cleanAudience = if (audience == "CLOSE_FRIENDS") "CLOSE_FRIENDS" else "PUBLIC"
        val story = StoryItem(
            id = storyId,
            authorUid = myUid,
            authorName = author.displayName.ifBlank { author.handle },
            authorHandle = author.handle,
            authorPhotoUrl = author.photoUrl,
            mediaUrl = mediaUrl,
            isVideo = isVideo,
            caption = caption.trim(),
            filterName = filterName.ifBlank { "Original" },
            audience = cleanAudience,
            musicTitle = musicTitle.trim(),
            musicArtist = musicArtist.trim(),
            musicUrl = musicUrl.trim(),
            musicStartMs = musicStartMs.coerceAtLeast(0L),
            musicDurationMs = musicDurationMs.coerceIn(5_000L, 30_000L),
            musicArtworkUrl = musicArtworkUrl.trim(),
            createdAt = now,
            expiresAt = now + 86_400_000L
        )
        ref.setValue(story).await()
        Result.success(story)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun recordStoryView(storyId: String): Result<Unit> = try {
        val myUid = requireUid()
        if (storyId.isBlank()) return Result.success(Unit)
        database.getReference("stories")
            .child(storyId)
            .child("viewers")
            .child(myUid)
            .setValue(System.currentTimeMillis())
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun observeCloseFriends(myUid: String): Flow<Set<String>> = callbackFlow {
        val ref = database.getReference("closeFriends").child(myUid)
        ref.keepSynced(true)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val set = snapshot.children.mapNotNull { child ->
                    if (child.getValue(Boolean::class.java) == true) child.key else null
                }.toSet()
                trySend(set)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(emptySet())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeCloseFriendAuthorsForMe(myUid: String): Flow<Set<String>> = callbackFlow {
        val ref = database.getReference("closeFriendsOf").child(myUid)
        ref.keepSynced(true)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val set = snapshot.children.mapNotNull { child ->
                    if (child.getValue(Boolean::class.java) == true) child.key else null
                }.toSet()
                trySend(set)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(emptySet())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun toggleCloseFriend(targetUid: String, currentlyCloseFriend: Boolean): Result<Unit> = try {
        val myUid = requireUid()
        require(targetUid.isNotBlank() && targetUid != myUid)
        val value: Any? = if (currentlyCloseFriend) null else true
        val updates = mapOf(
            "closeFriends/$myUid/$targetUid" to value,
            "closeFriendsOf/$targetUid/$myUid" to value
        )
        database.reference.updateChildren(updates).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun observeSavedItems(myUid: String): Flow<Map<String, SavedCollectionItem>> = callbackFlow {
        val ref = database.getReference("savedItems").child(myUid)
        ref.keepSynced(true)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val map = mutableMapOf<String, SavedCollectionItem>()
                snapshot.children.forEach { child ->
                    val item = child.getValue(SavedCollectionItem::class.java)
                    val id = child.key ?: item?.id.orEmpty()
                    if (item != null && id.isNotBlank()) {
                        map[id] = if (item.id.isBlank()) item.copy(id = id) else item
                    }
                }
                trySend(map)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(emptyMap())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun saveItemToCollection(
        itemId: String,
        isReel: Boolean,
        collectionName: String
    ): Result<Unit> = try {
        val myUid = requireUid()
        require(itemId.isNotBlank())
        val cleanCollection = collectionName.trim().take(28).ifBlank { "Favorites" }
        val payload = SavedCollectionItem(
            id = itemId,
            isReel = isReel,
            collectionName = cleanCollection,
            savedAt = System.currentTimeMillis()
        )
        database.getReference("savedItems")
            .child(myUid)
            .child(itemId)
            .setValue(payload)
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun removeSavedItem(itemId: String): Result<Unit> = try {
        val myUid = requireUid()
        database.getReference("savedItems")
            .child(myUid)
            .child(itemId)
            .removeValue()
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun saveVaultRecovery(questions: List<SecurityQuestionRecord>): Result<Unit> = try {
        val myUid = requireUid()
        val payload = VaultRecoveryPayload(
            questions = questions,
            updatedAt = System.currentTimeMillis()
        )
        database.getReference("users")
            .child(myUid)
            .child("vaultRecovery")
            .setValue(payload)
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun observeVaultRecovery(uid: String): Flow<VaultRecoveryPayload> = callbackFlow {
        val ref = database.getReference("users").child(uid).child("vaultRecovery")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val payload = snapshot.getValue(VaultRecoveryPayload::class.java)
                    ?: VaultRecoveryPayload()
                trySend(payload)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(VaultRecoveryPayload())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeAppUpdateConfig(): Flow<AppUpdateConfig> = callbackFlow {
        val ref = database.getReference("app_config").child("update_policy")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val config = snapshot.getValue(AppUpdateConfig::class.java) ?: AppUpdateConfig()
                trySend(config)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(AppUpdateConfig())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun publishAppUpdateConfig(config: AppUpdateConfig): Result<Unit> = try {
        val email = activeUserEmail.ifBlank { auth.currentUser?.email.orEmpty() }
        require(activeUserIsAdmin || AppConfig.isAdminEmail(email)) { "Only admin can publish app updates" }
        val payload = config.copy(updatedAt = System.currentTimeMillis())
        database.getReference("app_config").child("update_policy").setValue(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- Group Audio / Video Live Rooms ---

    fun observeLiveRooms(): Flow<List<com.arshfaris.xflox.model.LiveRoom>> = callbackFlow {
        val ref = database.getReference("liveRooms")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val cutoff = System.currentTimeMillis() - 6 * 3_600_000L
                val rooms = snapshot.children.mapNotNull { snap ->
                    snap.getValue(com.arshfaris.xflox.model.LiveRoom::class.java)
                }.filter { room ->
                    room.id.isNotBlank() && room.participants.isNotEmpty() && room.createdAt >= cutoff
                }.sortedByDescending { it.createdAt }
                trySend(rooms)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(emptyList())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeLiveRoom(roomId: String): Flow<com.arshfaris.xflox.model.LiveRoom?> = callbackFlow {
        val ref = database.getReference("liveRooms").child(roomId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val room = snapshot.getValue(com.arshfaris.xflox.model.LiveRoom::class.java)
                trySend(room?.takeIf { it.id.isNotBlank() })
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(null)
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun createLiveRoom(
        title: String,
        host: UserProfile,
        videoRoom: Boolean
    ): Result<com.arshfaris.xflox.model.LiveRoom> = try {
        val myUid = requireUid()
        val ref = database.getReference("liveRooms").push()
        val roomId = ref.key ?: UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val hostName = host.displayName.ifBlank { host.handle }.ifBlank { "Host" }
        val hostParticipant = com.arshfaris.xflox.model.LiveRoomParticipant(
            uid = myUid,
            displayName = hostName,
            photoUrl = host.photoUrl,
            isMuted = false,
            isVideoOn = videoRoom,
            joinedAt = now
        )
        val room = com.arshfaris.xflox.model.LiveRoom(
            id = roomId,
            title = title.trim().ifBlank { "$hostName's Lounge" }.take(44),
            hostUid = myUid,
            hostName = hostName,
            hostPhotoUrl = host.photoUrl,
            channelName = "xflox_room_${roomId.takeLast(12)}",
            videoRoom = videoRoom,
            createdAt = now,
            participants = mapOf(myUid to hostParticipant)
        )
        ref.setValue(room).await()
        Result.success(room)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun joinLiveRoom(
        roomId: String,
        me: UserProfile,
        videoOn: Boolean
    ): Result<Unit> = try {
        val myUid = requireUid()
        val participant = com.arshfaris.xflox.model.LiveRoomParticipant(
            uid = myUid,
            displayName = me.displayName.ifBlank { me.handle }.ifBlank { "Guest" },
            photoUrl = me.photoUrl,
            isMuted = false,
            isVideoOn = videoOn,
            joinedAt = System.currentTimeMillis()
        )
        database.getReference("liveRooms")
            .child(roomId)
            .child("participants")
            .child(myUid)
            .setValue(participant)
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateLiveRoomParticipantState(
        roomId: String,
        isMuted: Boolean,
        isVideoOn: Boolean
    ): Result<Unit> = try {
        val myUid = requireUid()
        database.getReference("liveRooms")
            .child(roomId)
            .child("participants")
            .child(myUid)
            .updateChildren(
                mapOf(
                    "isMuted" to isMuted,
                    "isVideoOn" to isVideoOn
                )
            )
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun sendLiveRoomReaction(roomId: String, emoji: String): Result<Unit> = try {
        requireUid()
        database.getReference("liveRooms")
            .child(roomId)
            .updateChildren(mapOf("lastReaction" to emoji))
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun leaveLiveRoom(roomId: String, isHost: Boolean): Result<Unit> = try {
        val myUid = requireUid()
        val roomRef = database.getReference("liveRooms").child(roomId)
        if (isHost) {
            roomRef.removeValue().await()
        } else {
            roomRef.child("participants").child(myUid).removeValue().await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- Real-Time "My Apps" Store ---

    fun observeMyApps(): Flow<List<MyAppListing>> = callbackFlow {
        val ref = database.getReference("app_config").child("my_apps")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { child ->
                    val parsed = runCatching { child.getValue(MyAppListing::class.java) }.getOrNull()
                        ?: return@mapNotNull null
                    if (parsed.name.isBlank()) null
                    else if (parsed.id.isBlank()) parsed.copy(id = child.key.orEmpty()) else parsed
                }.sortedByDescending { it.updatedAt }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(emptyList())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeMyAppsFeedUrl(): Flow<String> = callbackFlow {
        val ref = database.getReference("app_config").child("my_apps_feed_url")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val url = snapshot.getValue(String::class.java)?.trim().orEmpty()
                trySend(url)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend("")
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun fetchMyAppsFromJsonUrl(url: String): List<MyAppListing> = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("https://", ignoreCase = true)) return@withContext emptyList()
        runCatching {
            val client = OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build()
            val req = Request.Builder().url(cleanUrl).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val raw = resp.body?.string().orEmpty().trim()
                if (raw.isBlank()) return@use emptyList()
                parseMyAppsJsonPayload(raw)
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        fun parseMyAppsJsonPayload(rawJson: String): List<MyAppListing> {
            val trimmed = rawJson.trim()
            if (trimmed.isBlank()) return emptyList()
            val arr = runCatching {
                when {
                    trimmed.startsWith("[") -> JSONArray(trimmed)
                    trimmed.startsWith("{") -> {
                        val obj = JSONObject(trimmed)
                        obj.optJSONArray("apps") ?: obj.optJSONArray("items") ?: JSONArray()
                    }
                    else -> JSONArray()
                }
            }.getOrNull() ?: return emptyList()
            return buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val screenshots = mutableListOf<String>()
                    val sArr = obj.optJSONArray("screenshot_urls") ?: obj.optJSONArray("screenshotUrls")
                    if (sArr != null) {
                        for (j in 0 until sArr.length()) {
                            val u = sArr.optString(j).trim()
                            if (u.isNotBlank() && !u.equals("null", ignoreCase = true)) screenshots += u
                        }
                    }
                    val item = MyAppListing(
                        id = obj.optString("id").ifBlank { obj.optString("package_name").ifBlank { obj.optString("name") } },
                        name = obj.optString("name").ifBlank { obj.optString("title") },
                        tagline = obj.optString("tagline").ifBlank { obj.optString("subtitle") },
                        description = obj.optString("description"),
                        versionName = obj.optString("version_name").ifBlank { obj.optString("version").ifBlank { "1.0" } },
                        fileSizeLabel = obj.optString("file_size").ifBlank { obj.optString("fileSizeLabel") },
                        category = obj.optString("category", "App").ifBlank { "App" },
                        ratingLabel = obj.optString("rating_label").ifBlank { obj.optString("rating", "5.0") }.ifBlank { "5.0" },
                        iconUrl = obj.optString("icon_url").ifBlank { obj.optString("iconUrl") },
                        screenshotUrls = screenshots,
                        apkUrl = obj.optString("apk_url").ifBlank { obj.optString("apkUrl").ifBlank { obj.optString("download_url") } },
                        packageName = obj.optString("package_name").ifBlank { obj.optString("packageName") },
                        updatedAt = obj.optLong("updated_at", obj.optLong("updatedAt", 0L))
                    )
                    if (item.name.isNotBlank() && (item.apkUrl.isNotBlank() || item.packageName.isNotBlank())) {
                        add(item)
                    }
                }
            }
        }
    }
}
