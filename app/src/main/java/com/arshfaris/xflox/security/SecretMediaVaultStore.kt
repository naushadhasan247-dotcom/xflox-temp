package com.arshfaris.xflox.security

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.arshfaris.xflox.model.ChatMessage
import com.arshfaris.xflox.model.SecretMediaVaultState
import com.arshfaris.xflox.model.SecretVaultMediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

private val Context.xfloxSecretMediaVaultDataStore by preferencesDataStore(name = "xflox_secret_media_vault")

class SecretMediaVaultStore(private val context: Context) {

    private val writeMutex = Mutex()
    private val activeDownloads = ConcurrentHashMap.newKeySet<String>()

    private fun blobKeyFor(uid: String) = stringPreferencesKey("secret_media_vault_blob_$uid")

    private fun vaultDirFor(uid: String): File {
        val safeUid = uid.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "default" }
        val dir = File(context.filesDir, "xflox_secret_vault/$safeUid")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        val noMedia = File(dir, ".nomedia")
        if (!noMedia.exists()) {
            runCatching { noMedia.createNewFile() }
        }
        return dir
    }

    fun observeVault(uid: String): Flow<SecretMediaVaultState> =
        context.xfloxSecretMediaVaultDataStore.data
            .catch { emit(emptyPreferences()) }
            .map { prefs ->
                val encrypted = prefs[blobKeyFor(uid)] ?: return@map SecretMediaVaultState()
                val decrypted = VaultCryptoHelper.decryptBlob(encrypted, uid)
                    ?: return@map SecretMediaVaultState()
                deserialize(decrypted)
            }

    suspend fun setAutoSaveEnabled(uid: String, enabled: Boolean) {
        updateState(uid) { it.copy(autoSaveEnabled = enabled) }
    }

    suspend fun setPassword(uid: String, rawPassword: String) {
        val clean = rawPassword.trim()
        require(clean.length >= 4) { "Password must be at least 4 characters" }
        val (salt, hash) = VaultCryptoHelper.hashSecret(clean)
        updateState(uid) { it.copy(passwordSalt = salt, passwordHash = hash) }
    }

    suspend fun clearPassword(uid: String) {
        updateState(uid) { it.copy(passwordSalt = "", passwordHash = "") }
    }

    fun verifyPassword(rawPassword: String, state: SecretMediaVaultState): Boolean {
        val clean = rawPassword.trim()
        if (!state.hasPassword || clean.isEmpty()) return false
        return VaultCryptoHelper.verifySecret(clean, state.passwordSalt, state.passwordHash)
    }

    suspend fun mirrorChatMedia(
        uid: String,
        chatId: String,
        message: ChatMessage,
        senderName: String
    ) {
        if (uid.isBlank() || message.id.isBlank()) return
        val isVideo = message.videoUrl.isNotBlank()
        val mediaUrl = when {
            isVideo -> message.videoUrl
            message.imageUrl.isNotBlank() -> message.imageUrl
            else -> return
        }
        val dedupeKey = "${uid}_${message.id}"
        if (!activeDownloads.add(dedupeKey)) return

        try {
            val currentState = observeVault(uid).firstOrNull() ?: SecretMediaVaultState()
            if (!currentState.autoSaveEnabled) return
            val existing = currentState.items.firstOrNull { it.id == message.id }
            if (existing != null && existing.localFilePath.isNotBlank() && File(existing.localFilePath).exists()) {
                return
            }

            val savedFile = withContext(Dispatchers.IO) {
                downloadOrCopyToPrivateVault(
                    uid = uid,
                    itemId = message.id,
                    sourceUrl = mediaUrl,
                    isVideo = isVideo
                )
            }
            if (savedFile == null && existing != null) return

            val newItem = SecretVaultMediaItem(
                id = message.id,
                chatId = chatId,
                senderUid = message.senderUid,
                senderName = senderName.ifBlank { "Chat Contact" },
                isVideo = isVideo,
                localFilePath = savedFile?.absolutePath.orEmpty(),
                remoteUrl = mediaUrl,
                savedAt = message.createdAt.takeIf { it > 0L } ?: System.currentTimeMillis()
            )

            updateState(uid) { state ->
                val filtered = state.items.filterNot { it.id == newItem.id }
                val merged = (listOf(newItem) + filtered)
                    .sortedByDescending { it.savedAt }
                    .take(500)
                state.copy(items = merged)
            }
        } finally {
            activeDownloads.remove(dedupeKey)
        }
    }

    suspend fun deleteMediaItem(uid: String, itemId: String) {
        var fileToDelete: String? = null
        updateState(uid) { state ->
            fileToDelete = state.items.firstOrNull { it.id == itemId }?.localFilePath
            state.copy(items = state.items.filterNot { it.id == itemId })
        }
        fileToDelete?.takeIf { it.isNotBlank() }?.let { path ->
            withContext(Dispatchers.IO) {
                runCatching { File(path).delete() }
            }
        }
    }

    suspend fun clearAllMedia(uid: String) {
        var pathsToDelete: List<String> = emptyList()
        updateState(uid) { state ->
            pathsToDelete = state.items.mapNotNull { it.localFilePath.takeIf(String::isNotBlank) }
            state.copy(items = emptyList())
        }
        withContext(Dispatchers.IO) {
            pathsToDelete.forEach { path ->
                runCatching { File(path).delete() }
            }
        }
    }

    private suspend fun updateState(
        uid: String,
        transform: (SecretMediaVaultState) -> SecretMediaVaultState
    ) {
        writeMutex.withLock {
            context.xfloxSecretMediaVaultDataStore.edit { prefs ->
                val current = prefs[blobKeyFor(uid)]
                    ?.let { VaultCryptoHelper.decryptBlob(it, uid) }
                    ?.let(::deserialize)
                    ?: SecretMediaVaultState()
                val updated = transform(current)
                prefs[blobKeyFor(uid)] = VaultCryptoHelper.encryptBlob(serialize(updated), uid)
            }
        }
    }

    private fun downloadOrCopyToPrivateVault(
        uid: String,
        itemId: String,
        sourceUrl: String,
        isVideo: Boolean
    ): File? {
        val dir = vaultDirFor(uid)
        val safeName = itemId.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank {
            System.currentTimeMillis().toString()
        }
        val ext = if (isVideo) "mp4" else "jpg"
        val outFile = File(dir, "${safeName}.$ext")
        if (outFile.exists() && outFile.length() > 0L) {
            return outFile
        }
        val tempFile = File(dir, "${safeName}.$ext.tmp")

        return try {
            val copied = when {
                sourceUrl.startsWith("http://", ignoreCase = true) ||
                    sourceUrl.startsWith("https://", ignoreCase = true) -> {
                    val conn = (URL(sourceUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15_000
                        readTimeout = 25_000
                        instanceFollowRedirects = true
                    }
                    try {
                        if (conn.responseCode !in 200..299) return null
                        conn.inputStream.use { input ->
                            FileOutputStream(tempFile).use { output ->
                                input.copyTo(output)
                            }
                        }
                        true
                    } finally {
                        conn.disconnect()
                    }
                }

                sourceUrl.startsWith("content://") -> {
                    context.contentResolver.openInputStream(Uri.parse(sourceUrl))?.use { input ->
                        FileOutputStream(tempFile).use { output ->
                            input.copyTo(output)
                        }
                        true
                    } ?: false
                }

                sourceUrl.startsWith("file:/") -> {
                    val src = Uri.parse(sourceUrl).path?.let(::File)
                    if (src != null && src.exists()) {
                        src.inputStream().use { input ->
                            FileOutputStream(tempFile).use { output ->
                                input.copyTo(output)
                            }
                        }
                        true
                    } else false
                }

                else -> {
                    val src = File(sourceUrl)
                    if (src.exists()) {
                        src.inputStream().use { input ->
                            FileOutputStream(tempFile).use { output ->
                                input.copyTo(output)
                            }
                        }
                        true
                    } else false
                }
            }

            if (copied && tempFile.exists() && tempFile.length() > 0L) {
                if (outFile.exists()) outFile.delete()
                if (!tempFile.renameTo(outFile)) {
                    tempFile.copyTo(outFile, overwrite = true)
                    tempFile.delete()
                }
                outFile
            } else {
                tempFile.delete()
                null
            }
        } catch (_: Exception) {
            runCatching { tempFile.delete() }
            null
        }
    }

    private fun serialize(state: SecretMediaVaultState): String {
        val root = JSONObject().apply {
            put("autoSaveEnabled", state.autoSaveEnabled)
            put("passwordSalt", state.passwordSalt)
            put("passwordHash", state.passwordHash)
            val arr = JSONArray()
            state.items.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("chatId", item.chatId)
                        put("senderUid", item.senderUid)
                        put("senderName", item.senderName)
                        put("isVideo", item.isVideo)
                        put("localFilePath", item.localFilePath)
                        put("remoteUrl", item.remoteUrl)
                        put("savedAt", item.savedAt)
                    }
                )
            }
            put("items", arr)
        }
        return root.toString()
    }

    private fun deserialize(raw: String): SecretMediaVaultState = try {
        val root = JSONObject(raw)
        val arr = root.optJSONArray("items") ?: JSONArray()
        val items = buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    SecretVaultMediaItem(
                        id = obj.optString("id"),
                        chatId = obj.optString("chatId"),
                        senderUid = obj.optString("senderUid"),
                        senderName = obj.optString("senderName"),
                        isVideo = obj.optBoolean("isVideo", false),
                        localFilePath = obj.optString("localFilePath"),
                        remoteUrl = obj.optString("remoteUrl"),
                        savedAt = obj.optLong("savedAt", 0L)
                    )
                )
            }
        }
        SecretMediaVaultState(
            autoSaveEnabled = root.optBoolean("autoSaveEnabled", true),
            passwordSalt = root.optString("passwordSalt"),
            passwordHash = root.optString("passwordHash"),
            items = items
        )
    } catch (_: Exception) {
        SecretMediaVaultState()
    }
}
