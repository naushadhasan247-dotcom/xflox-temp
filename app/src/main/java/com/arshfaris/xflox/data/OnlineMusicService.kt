package com.arshfaris.xflox.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.media3.common.MediaItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

data class MusicAttachment(
    val title: String,
    val artist: String,
    val audioUrlOrUri: String,
    val isLocalFile: Boolean,
    val artworkUrl: String = "",
    val durationLabel: String = "",
    val startMs: Long = 0L,
    val clipDurationMs: Long = 30_000L,
    val rawDurationMs: Long = 30_000L
)

data class ResolvedMusicAttachment(
    val title: String = "",
    val artist: String = "",
    val url: String = "",
    val startMs: Long = 0L,
    val durationMs: Long = 30_000L,
    val artworkUrl: String = ""
)

data class OnlineMusicTrack(
    val id: String,
    val title: String,
    val artist: String,
    val artworkUrl: String,
    val previewUrl: String,
    val durationLabel: String,
    val rawDurationMs: Long = 30_000L
) {
    fun toAttachment(startMs: Long = 0L, clipDurationMs: Long = 30_000L): MusicAttachment = MusicAttachment(
        title = title,
        artist = artist,
        audioUrlOrUri = previewUrl,
        isLocalFile = false,
        artworkUrl = artworkUrl,
        durationLabel = durationLabel,
        startMs = startMs.coerceAtLeast(0L),
        clipDurationMs = clipDurationMs.coerceIn(15_000L, 30_000L),
        rawDurationMs = rawDurationMs.coerceAtLeast(15_000L)
    )
}

object OnlineMusicService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    /**
     * Searches real online songs via the free public iTunes Search API with automatic
     * fallback to the free public Deezer Search API (zero API keys required).
     */
    suspend fun searchTracks(query: String): Result<List<OnlineMusicTrack>> =
        withContext(Dispatchers.IO) {
            try {
                val term = query.trim().ifBlank { "Bollywood trending hits" }
                val itunesResult = fetchFromItunes(term)
                if (itunesResult.isSuccess && !itunesResult.getOrNull().isNullOrEmpty()) {
                    return@withContext itunesResult
                }
                val deezerResult = fetchFromDeezer(term)
                if (deezerResult.isSuccess && !deezerResult.getOrNull().isNullOrEmpty()) {
                    return@withContext deezerResult
                }
                if (itunesResult.isFailure && deezerResult.isFailure) {
                    return@withContext Result.failure(
                        itunesResult.exceptionOrNull()
                            ?: deezerResult.exceptionOrNull()
                            ?: IllegalStateException("Unable to load online songs")
                    )
                }
                Result.success(emptyList())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    internal fun parseItunesTracks(rawJson: String): List<OnlineMusicTrack> {
        val root = JSONObject(rawJson)
        val results = root.optJSONArray("results") ?: return emptyList()
        return buildList {
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val previewUrl = obj.optString("previewUrl").trim()
                val title = obj.optString("trackName").trim()
                if (previewUrl.isBlank() || title.isBlank()) continue
                val artist = obj.optString("artistName").trim().ifBlank { "Unknown Artist" }
                val trackId = "it_${obj.optLong("trackId", i.toLong())}"
                val artwork = obj.optString("artworkUrl100").trim()
                // iTunes previews are ~30s high-quality AAC clips
                val previewDurMs = 30_000L
                add(
                    OnlineMusicTrack(
                        id = trackId,
                        title = title,
                        artist = artist,
                        artworkUrl = artwork,
                        previewUrl = previewUrl,
                        durationLabel = formatPreviewDuration(previewDurMs),
                        rawDurationMs = previewDurMs
                    )
                )
            }
        }
    }

    internal fun parseDeezerTracks(rawJson: String): List<OnlineMusicTrack> {
        val root = JSONObject(rawJson)
        val data = root.optJSONArray("data") ?: return emptyList()
        return buildList {
            for (i in 0 until data.length()) {
                val obj = data.optJSONObject(i) ?: continue
                val previewUrl = obj.optString("preview").trim()
                val title = obj.optString("title").trim()
                if (previewUrl.isBlank() || title.isBlank()) continue
                val artist = obj.optJSONObject("artist")?.optString("name")?.trim()
                    .orEmpty().ifBlank { "Unknown Artist" }
                val artwork = obj.optJSONObject("album")?.optString("cover_medium")?.trim().orEmpty()
                val trackId = "dz_${obj.optLong("id", i.toLong())}"
                val previewDurMs = 30_000L
                add(
                    OnlineMusicTrack(
                        id = trackId,
                        title = title,
                        artist = artist,
                        artworkUrl = artwork,
                        previewUrl = previewUrl,
                        durationLabel = formatPreviewDuration(previewDurMs),
                        rawDurationMs = previewDurMs
                    )
                )
            }
        }
    }

    private fun fetchFromItunes(term: String): Result<List<OnlineMusicTrack>> = runCatching {
        val encoded = URLEncoder.encode(term, "UTF-8")
        val url = "https://itunes.apple.com/search?media=music&entity=song&limit=20&term=$encoded"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("iTunes search failed (${response.code})")
            }
            parseItunesTracks(response.body?.string().orEmpty())
        }
    }

    private fun fetchFromDeezer(term: String): Result<List<OnlineMusicTrack>> = runCatching {
        val encoded = URLEncoder.encode(term, "UTF-8")
        val url = "https://api.deezer.com/search?limit=20&q=$encoded"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("Deezer search failed (${response.code})")
            }
            parseDeezerTracks(response.body?.string().orEmpty())
        }
    }

    fun resolveLocalAudioInfo(context: Context, uri: Uri): MusicAttachment {
        var displayName = ""
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            displayName = cursor.getString(idx).orEmpty()
                        }
                    }
                }
        }

        var metaTitle = ""
        var metaArtist = ""
        var durationStr = ""
        var rawDurMs = 30_000L
        val retriever = MediaMetadataRetriever()
        runCatching {
            retriever.setDataSource(context, uri)
            metaTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty().trim()
            metaArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty().trim()
            val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            if (durMs > 0L) {
                rawDurMs = durMs
                durationStr = formatPreviewDuration(durMs)
            }
        }
        runCatching { retriever.release() }

        val fallbackTitle = displayName.substringBeforeLast('.').ifBlank { "Device Audio" }
        return MusicAttachment(
            title = metaTitle.ifBlank { fallbackTitle }.take(70),
            artist = metaArtist.ifBlank { "My Audio Library" }.take(50),
            audioUrlOrUri = uri.toString(),
            isLocalFile = true,
            artworkUrl = "",
            durationLabel = durationStr,
            startMs = 0L,
            clipDurationMs = minOf(30_000L, rawDurMs.coerceAtLeast(15_000L)),
            rawDurationMs = rawDurMs.coerceAtLeast(15_000L)
        )
    }

    /**
     * Builds a Media3 [MediaItem] clipped to the user's trimmed [startMs]..[startMs + clipDurationMs] range
     * so Stories, Reels, and audition previews all loop in tight sync.
     */
    fun buildClippedMediaItem(
        url: String,
        startMs: Long = 0L,
        clipDurationMs: Long = 0L
    ): MediaItem {
        val builder = MediaItem.Builder().setUri(Uri.parse(url))
        val safeStart = startMs.coerceAtLeast(0L)
        if (clipDurationMs > 0L) {
            builder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(safeStart)
                    .setEndPositionMs(safeStart + clipDurationMs.coerceIn(5_000L, 30_000L))
                    .build()
            )
        } else if (safeStart > 0L) {
            builder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(safeStart)
                    .build()
            )
        }
        return builder.build()
    }

    /**
     * Computes valid trim window clamped inside [rawDurationMs].
     */
    fun clampTrimWindow(
        startMs: Long,
        clipDurationMs: Long,
        rawDurationMs: Long
    ): Pair<Long, Long> {
        val safeRaw = rawDurationMs.coerceAtLeast(15_000L)
        val safeClip = clipDurationMs.coerceIn(15_000L, 30_000L).coerceAtMost(safeRaw)
        val maxStart = (safeRaw - safeClip).coerceAtLeast(0L)
        val safeStart = startMs.coerceIn(0L, maxStart)
        return safeStart to safeClip
    }

    fun formatPreviewDuration(millis: Long): String {
        val totalSec = (millis / 1000L).toInt().coerceAtLeast(0)
        val mins = totalSec / 60
        val secs = totalSec % 60
        return String.format(Locale.US, "%d:%02d", mins, secs)
    }
}
