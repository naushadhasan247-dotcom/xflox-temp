package com.arshfaris.xflox.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.arshfaris.xflox.model.ScheduledMessageRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.scheduledMessagesDataStore by preferencesDataStore(name = "xflox_scheduled_messages")

class ScheduledMessagesStore(private val context: Context) {

    private fun keyFor(ownerUid: String) = stringPreferencesKey("scheduled_msgs_$ownerUid")

    fun observeScheduled(ownerUid: String): Flow<List<ScheduledMessageRecord>> =
        context.scheduledMessagesDataStore.data
            .catch { emit(emptyPreferences()) }
            .map { prefs -> parseJson(prefs[keyFor(ownerUid)]).sortedBy { it.scheduledAt } }

    suspend fun getAll(ownerUid: String): List<ScheduledMessageRecord> =
        observeScheduled(ownerUid).first()

    suspend fun addScheduled(ownerUid: String, record: ScheduledMessageRecord) {
        if (ownerUid.isBlank() || record.id.isBlank()) return
        context.scheduledMessagesDataStore.edit { prefs ->
            val current = parseJson(prefs[keyFor(ownerUid)]).toMutableList()
            current.removeAll { it.id == record.id }
            current.add(record)
            prefs[keyFor(ownerUid)] = toJson(current.sortedBy { it.scheduledAt })
        }
    }

    suspend fun removeScheduled(ownerUid: String, recordId: String) {
        if (ownerUid.isBlank() || recordId.isBlank()) return
        context.scheduledMessagesDataStore.edit { prefs ->
            val updated = parseJson(prefs[keyFor(ownerUid)]).filterNot { it.id == recordId }
            prefs[keyFor(ownerUid)] = toJson(updated)
        }
    }

    private fun parseJson(raw: String?): List<ScheduledMessageRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val peerUid = obj.optString("peerUid")
                    val text = obj.optString("text")
                    if (id.isNotBlank() && peerUid.isNotBlank() && text.isNotBlank()) {
                        add(
                            ScheduledMessageRecord(
                                id = id,
                                chatId = obj.optString("chatId"),
                                peerUid = peerUid,
                                text = text,
                                scheduledAt = obj.optLong("scheduledAt"),
                                createdAt = obj.optLong("createdAt"),
                                selfDestructSeconds = obj.optLong("selfDestructSeconds")
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun toJson(items: List<ScheduledMessageRecord>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("chatId", item.chatId)
                    put("peerUid", item.peerUid)
                    put("text", item.text)
                    put("scheduledAt", item.scheduledAt)
                    put("createdAt", item.createdAt)
                    put("selfDestructSeconds", item.selfDestructSeconds)
                }
            )
        }
        return arr.toString()
    }
}
