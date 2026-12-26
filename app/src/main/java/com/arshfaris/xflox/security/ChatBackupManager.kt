package com.arshfaris.xflox.security

import android.util.Base64
import com.arshfaris.xflox.model.ChatMessage
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class ChatBackupPayload(
    val version: Int = BACKUP_SCHEMA_VERSION,
    val exportedAt: Long,
    val ownerUid: String,
    val chats: Map<String, List<ChatMessage>>
) {
    val totalMessages: Int
        get() = chats.values.sumOf { it.size }

    companion object {
        const val BACKUP_SCHEMA_VERSION = 1
    }
}

/**
 * Encrypts and decrypts local chat backups using AES-256-GCM with a key derived
 * from the user's passphrase via PBKDF2-HMAC-SHA256 (no hardcoded keys).
 */
object ChatBackupManager {

    private const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val CIPHER_ALGORITHM = "AES/GCM/NoPadding"
    private const val ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    fun encryptBackup(payload: ChatBackupPayload, passphrase: String): Result<ByteArray> = runCatching {
        require(passphrase.length >= 4) { "Passphrase must be at least 4 characters" }
        val plainJson = serializePayload(payload).toByteArray(StandardCharsets.UTF_8)

        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)

        val secretKey = deriveKey(passphrase, salt, ITERATIONS)
        val cipher = Cipher.getInstance(CIPHER_ALGORITHM)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val cipherBytes = cipher.doFinal(plainJson)

        val envelope = JSONObject().apply {
            put("v", payload.version)
            put("kdf", "PBKDF2-SHA256")
            put("iter", ITERATIONS)
            put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            put("ct", Base64.encodeToString(cipherBytes, Base64.NO_WRAP))
        }
        envelope.toString().toByteArray(StandardCharsets.UTF_8)
    }

    fun decryptBackup(encryptedBytes: ByteArray, passphrase: String): Result<ChatBackupPayload> = runCatching {
        require(passphrase.length >= 4) { "Passphrase must be at least 4 characters" }
        require(encryptedBytes.isNotEmpty()) { "Backup file is empty" }

        val envelope = JSONObject(String(encryptedBytes, StandardCharsets.UTF_8))
        val iterations = envelope.optInt("iter", ITERATIONS).coerceIn(10_000, 500_000)
        val salt = Base64.decode(envelope.getString("salt"), Base64.NO_WRAP)
        val iv = Base64.decode(envelope.getString("iv"), Base64.NO_WRAP)
        val cipherBytes = Base64.decode(envelope.getString("ct"), Base64.NO_WRAP)

        val secretKey = deriveKey(passphrase, salt, iterations)
        val cipher = Cipher.getInstance(CIPHER_ALGORITHM)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plainJson = try {
            String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
        } catch (_: Exception) {
            throw IllegalArgumentException("Incorrect passphrase or corrupted backup file")
        }
        deserializePayload(plainJson)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        val keyBytes = SecretKeyFactory.getInstance(KDF_ALGORITHM).generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(keyBytes, "AES")
    }

    fun serializePayload(payload: ChatBackupPayload): String {
        val chatsObj = JSONObject()
        payload.chats.forEach { (chatId, messages) ->
            val arr = JSONArray()
            messages.forEach { msg ->
                val obj = JSONObject().apply {
                    put("id", msg.id)
                    put("senderUid", msg.senderUid)
                    put("receiverUid", msg.receiverUid)
                    put("text", msg.text)
                    put("imageUrl", msg.imageUrl)
                    put("audioUrl", msg.audioUrl)
                    put("audioDurationSec", msg.audioDurationSec)
                    put("videoUrl", msg.videoUrl)
                    put("replyToId", msg.replyToId)
                    put("replyToText", msg.replyToText)
                    put("pollQuestion", msg.pollQuestion)
                    put("pollOptions", JSONArray(msg.pollOptions))
                    put("pollVotes", JSONObject().apply {
                        msg.pollVotes.forEach { (k, v) -> put(k, v) }
                    })
                    put("reactions", JSONObject().apply {
                        msg.reactions.forEach { (k, v) -> put(k, v) }
                    })
                    put("pinned", msg.pinned)
                    put("createdAt", msg.createdAt)
                    put("expiresAt", msg.expiresAt)
                }
                arr.put(obj)
            }
            chatsObj.put(chatId, arr)
        }
        return JSONObject().apply {
            put("version", payload.version)
            put("exportedAt", payload.exportedAt)
            put("ownerUid", payload.ownerUid)
            put("chats", chatsObj)
        }.toString()
    }

    fun deserializePayload(json: String): ChatBackupPayload {
        val root = JSONObject(json)
        val version = root.optInt("version", ChatBackupPayload.BACKUP_SCHEMA_VERSION)
        val exportedAt = root.optLong("exportedAt", 0L)
        val ownerUid = root.optString("ownerUid", "")
        val chatsObj = root.optJSONObject("chats") ?: JSONObject()
        val chats = linkedMapOf<String, List<ChatMessage>>()

        val keys = chatsObj.keys()
        while (keys.hasNext()) {
            val chatId = keys.next()
            val arr = chatsObj.optJSONArray(chatId) ?: continue
            val messages = mutableListOf<ChatMessage>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val pollOptions = mutableListOf<String>()
                obj.optJSONArray("pollOptions")?.let { opts ->
                    for (j in 0 until opts.length()) {
                        pollOptions.add(opts.optString(j))
                    }
                }
                val pollVotes = linkedMapOf<String, Int>()
                obj.optJSONObject("pollVotes")?.let { votes ->
                    val vk = votes.keys()
                    while (vk.hasNext()) {
                        val k = vk.next()
                        pollVotes[k] = votes.optInt(k, 0)
                    }
                }
                val reactions = linkedMapOf<String, String>()
                obj.optJSONObject("reactions")?.let { rx ->
                    val rk = rx.keys()
                    while (rk.hasNext()) {
                        val k = rk.next()
                        reactions[k] = rx.optString(k, "")
                    }
                }
                messages.add(
                    ChatMessage(
                        id = obj.optString("id"),
                        senderUid = obj.optString("senderUid"),
                        receiverUid = obj.optString("receiverUid"),
                        text = obj.optString("text"),
                        imageUrl = obj.optString("imageUrl"),
                        audioUrl = obj.optString("audioUrl"),
                        audioDurationSec = obj.optInt("audioDurationSec", 0),
                        videoUrl = obj.optString("videoUrl"),
                        replyToId = obj.optString("replyToId"),
                        replyToText = obj.optString("replyToText"),
                        pollQuestion = obj.optString("pollQuestion"),
                        pollOptions = pollOptions,
                        pollVotes = pollVotes,
                        reactions = reactions,
                        pinned = obj.optBoolean("pinned", false),
                        createdAt = obj.optLong("createdAt", 0L),
                        expiresAt = obj.optLong("expiresAt", 0L)
                    )
                )
            }
            chats[chatId] = messages
        }
        return ChatBackupPayload(
            version = version,
            exportedAt = exportedAt,
            ownerUid = ownerUid,
            chats = chats
        )
    }
}
