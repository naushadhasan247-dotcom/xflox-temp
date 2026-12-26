package com.arshfaris.xflox.data

import android.content.Context
import android.net.Uri
import com.arshfaris.xflox.config.AppConfig
import io.github.jan.supabase.SupabaseClient as JanSupabaseClient
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.Storage
import io.github.jan.supabase.storage.storage
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.http.ContentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Single Supabase SDK entry point for X Flox (runs alongside Firebase).
 *
 * Uses:
 * - io.github.jan-tennert.supabase:storage-kt  -> Public bucket "media" for images & videos
 * - io.github.jan-tennert.supabase:postgrest-kt -> Postgrest database access
 *
 * Configure real values via AI Studio Secrets / .env (SUPABASE_URL, SUPABASE_ANON_KEY).
 * Never hardcode production keys directly in source control.
 */
object SupabaseClient {

    // Clear placeholders (overridden automatically when SUPABASE_URL / SUPABASE_ANON_KEY are set in .env / Secrets)
    const val SUPABASE_URL_PLACEHOLDER = "YOUR_SUPABASE_URL"
    const val SUPABASE_ANON_KEY_PLACEHOLDER = "YOUR_SUPABASE_ANON_KEY"

    // Public Supabase Storage bucket for X Flox video & image uploads
    const val MEDIA_BUCKET = "media"

    // Guard against exhausting heap memory on low-RAM Android devices when reading video bytes
    private const val MAX_DIRECT_UPLOAD_BYTES = 100L * 1024L * 1024L // 100 MB

    val SUPABASE_URL: String
        get() = AppConfig.SUPABASE_URL
            .takeIf { it.isNotBlank() && !it.endsWith("_DEFAULT_VALUE", ignoreCase = true) }
            ?: SUPABASE_URL_PLACEHOLDER

    val SUPABASE_ANON_KEY: String
        get() = AppConfig.SUPABASE_ANON_KEY
            .takeIf { it.isNotBlank() && !it.endsWith("_DEFAULT_VALUE", ignoreCase = true) }
            ?: SUPABASE_ANON_KEY_PLACEHOLDER

    @Volatile
    private var cachedClient: JanSupabaseClient? = null

    @Volatile
    private var cachedKey: String = ""

    fun isConfigured(): Boolean {
        val url = SUPABASE_URL.trim()
        val key = SUPABASE_ANON_KEY.trim()
        return url != SUPABASE_URL_PLACEHOLDER &&
            key != SUPABASE_ANON_KEY_PLACEHOLDER &&
            url.startsWith("https://") &&
            !url.contains(' ') &&
            key.length >= 20 &&
            !key.contains(' ') &&
            !url.contains("your-project-ref", ignoreCase = true) &&
            !key.contains("your-supabase-anon-key", ignoreCase = true)
    }

    /**
     * Lazily initialized Supabase client with Storage and Postgrest plugins installed.
     * Throws a clear IllegalStateException only if called before credentials are configured.
     */
    val client: JanSupabaseClient
        get() {
            check(isConfigured()) {
                "Supabase is not configured yet. Set SUPABASE_URL and SUPABASE_ANON_KEY in AI Studio Secrets (.env)."
            }
            val url = SUPABASE_URL.trimEnd('/')
            val key = SUPABASE_ANON_KEY.trim()
            val fingerprint = "$url|$key"
            val existing = cachedClient
            if (existing != null && cachedKey == fingerprint) {
                return existing
            }
            return synchronized(this) {
                val doubleCheck = cachedClient
                if (doubleCheck != null && cachedKey == fingerprint) {
                    doubleCheck
                } else {
                    createSupabaseClient(
                        supabaseUrl = url,
                        supabaseKey = key
                    ) {
                        httpEngine = OkHttp.create()
                        install(Postgrest)
                        install(Storage)
                    }.also {
                        cachedClient = it
                        cachedKey = fingerprint
                    }
                }
            }
        }

    val storage: Storage
        get() = client.storage

    val postgrest: Postgrest
        get() = client.postgrest

    fun warmUpSafely() {
        try {
            if (isConfigured()) {
                client
            }
        } catch (_: Throwable) {
        }
    }

    /**
     * Uploads an image or video [Uri] into the public Supabase bucket named "media"
     * and returns its permanent public URL.
     */
    suspend fun uploadMedia(
        context: Context,
        uri: Uri,
        folder: String = "uploads",
        fallbackMimeType: String = "image/jpeg",
        extension: String = "jpg"
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (!isConfigured()) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Supabase is not configured yet. Set SUPABASE_URL and SUPABASE_ANON_KEY in AI Studio Secrets (.env)."
                    )
                )
            }

            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri) ?: fallbackMimeType
            val fileSize = resolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: -1L
            if (fileSize > MAX_DIRECT_UPLOAD_BYTES) {
                return@withContext Result.failure(
                    IllegalStateException("File exceeds 100 MB limit for direct Supabase upload.")
                )
            }

            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(
                    IllegalStateException("Unable to read selected media file.")
                )

            val safeFolder = folder.trim('/').replace(Regex("[^a-zA-Z0-9/_-]"), "_")
                .ifBlank { "uploads" }
            val safeExt = extension.trim('.').lowercase().ifBlank {
                if (mimeType.startsWith("video/")) "mp4" else "jpg"
            }
            val objectPath = "$safeFolder/${UUID.randomUUID()}.$safeExt"

            uploadBytes(
                bytes = bytes,
                objectPath = objectPath,
                mimeType = mimeType
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Uploads raw image or video bytes into the public Supabase bucket named "media"
     * and returns the public URL.
     */
    suspend fun uploadBytes(
        bytes: ByteArray,
        objectPath: String,
        mimeType: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (!isConfigured()) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Supabase is not configured yet. Set SUPABASE_URL and SUPABASE_ANON_KEY in AI Studio Secrets (.env)."
                    )
                )
            }

            val normalizedPath = objectPath.trimStart('/')
            val bucket = storage.from(MEDIA_BUCKET)
            val parsedContentType = runCatching { ContentType.parse(mimeType) }
                .getOrDefault(ContentType.Application.OctetStream)

            bucket.upload(path = normalizedPath, data = bytes) {
                upsert = true
                contentType = parsedContentType
            }

            Result.success(bucket.publicUrl(normalizedPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Uploads an app icon or APK [Uri] into the public Supabase bucket named "store_assets"
     * and returns its permanent public URL.
     */
    suspend fun uploadStoreAsset(
        context: Context,
        uri: Uri,
        folder: String = "apps",
        fallbackMimeType: String = "application/octet-stream",
        extension: String = "apk"
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (!isConfigured()) {
                return@withContext Result.failure(
                    IllegalStateException("Supabase is not configured yet.")
                )
            }
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri) ?: fallbackMimeType
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(
                    IllegalStateException("Unable to read selected file.")
                )
            val safeFolder = folder.trim('/').replace(Regex("[^a-zA-Z0-9/_-]"), "_").ifBlank { "apps" }
            val safeExt = extension.trim('.').lowercase().ifBlank { "apk" }
            val objectPath = "$safeFolder/${UUID.randomUUID()}.$safeExt"
            val bucket = storage.from("store_assets")
            val parsedContentType = runCatching { ContentType.parse(mimeType) }
                .getOrDefault(ContentType.Application.OctetStream)
            bucket.upload(path = objectPath, data = bytes) {
                upsert = true
                contentType = parsedContentType
            }
            Result.success(bucket.publicUrl(objectPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Resolves the public URL for an object stored in the public Supabase "media" bucket.
     */
    fun getPublicUrl(objectPath: String): String {
        val normalizedPath = objectPath.trimStart('/')
        return if (isConfigured()) {
            storage.from(MEDIA_BUCKET).publicUrl(normalizedPath)
        } else {
            "${SUPABASE_URL.trimEnd('/')}/storage/v1/object/public/$MEDIA_BUCKET/$normalizedPath"
        }
    }
}
