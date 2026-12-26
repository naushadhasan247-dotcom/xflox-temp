package com.arshfaris.xflox.sync

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.offlineQueueDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "xflox_offline_sync_queue"
)

data class PendingOutboundMessage(
    val id: String = UUID.randomUUID().toString(),
    val chatId: String,
    val peerUid: String,
    val text: String,
    val imageUrl: String = "",
    val selfDestructSeconds: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Persistent local outbound message queue backed by Jetpack DataStore Preferences.
 * Messages written while offline are retained across app restarts and flushed idempotently
 * with their deterministic message ID as soon as connectivity returns.
 */
class OfflineSyncQueue(private val context: Context) {

    private fun keyFor(ownerUid: String): Preferences.Key<String> =
        stringPreferencesKey("pending_messages_${ownerUid.replace(Regex("[^a-zA-Z0-9_-]"), "_")}")

    fun observeQueue(ownerUid: String): Flow<List<PendingOutboundMessage>> =
        context.offlineQueueDataStore.data.map { prefs ->
            decode(prefs[keyFor(ownerUid)].orEmpty())
        }

    suspend fun getAll(ownerUid: String): List<PendingOutboundMessage> =
        observeQueue(ownerUid).first()

    suspend fun enqueue(ownerUid: String, message: PendingOutboundMessage) {
        context.offlineQueueDataStore.edit { prefs ->
            val key = keyFor(ownerUid)
            val current = decode(prefs[key].orEmpty()).toMutableList()
            if (current.none { it.id == message.id }) {
                current.add(message)
            }
            prefs[key] = encode(current.sortedBy { it.createdAt })
        }
    }

    suspend fun remove(ownerUid: String, messageId: String) {
        context.offlineQueueDataStore.edit { prefs ->
            val key = keyFor(ownerUid)
            val filtered = decode(prefs[key].orEmpty()).filterNot { it.id == messageId }
            prefs[key] = encode(filtered)
        }
    }

    suspend fun clear(ownerUid: String) {
        context.offlineQueueDataStore.edit { prefs ->
            prefs.remove(keyFor(ownerUid))
        }
    }

    private fun encode(list: List<PendingOutboundMessage>): String {
        val array = JSONArray()
        for (item in list) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("chatId", item.chatId)
                put("peerUid", item.peerUid)
                put("text", item.text)
                put("imageUrl", item.imageUrl)
                put("selfDestructSeconds", item.selfDestructSeconds)
                put("createdAt", item.createdAt)
            }
            array.put(obj)
        }
        return array.toString()
    }

    private fun decode(raw: String): List<PendingOutboundMessage> {
        if (raw.isBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val chatId = obj.optString("chatId")
                    val peerUid = obj.optString("peerUid")
                    if (id.isBlank() || chatId.isBlank() || peerUid.isBlank()) continue
                    add(
                        PendingOutboundMessage(
                            id = id,
                            chatId = chatId,
                            peerUid = peerUid,
                            text = obj.optString("text"),
                            imageUrl = obj.optString("imageUrl"),
                            selfDestructSeconds = obj.optLong("selfDestructSeconds", 0L),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }
}
