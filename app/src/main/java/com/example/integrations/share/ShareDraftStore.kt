package com.example.integrations.share

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.File
import java.util.UUID

@Immutable
data class ShareTaskDraft(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val description: String = "",
    val imagePath: String? = null,
    val detectedUrl: String? = null,
    val isScreenshotOnly: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    fun hasContent(): Boolean =
        title.isNotBlank() || description.isNotBlank() || !imagePath.isNullOrBlank()
}

/**
 * Persists an incoming Share-Sheet "Relay This" draft safely across cold-start / Google Sign-In.
 * Shared content:// images are immediately copied into app-private cache (with MIME + size cap)
 * so temporary URI read permissions cannot expire before the user hits Send.
 */
object ShareDraftStore {
    private const val PREFS_NAME = "relaydo_share_draft_prefs"
    private const val KEY_DRAFT_JSON = "pending_share_draft"
    private const val DRAFT_DIR = "shared_drafts"
    private const val MAX_IMAGE_BYTES = 10L * 1024L * 1024L // 10 MB safety limit
    private const val STALE_DRAFT_MS = 24L * 60L * 60L * 1000L // 24 hours

    private val _pendingDraft = MutableStateFlow<ShareTaskDraft?>(null)
    val pendingDraft: StateFlow<ShareTaskDraft?> = _pendingDraft.asStateFlow()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun hydrate(context: Context): ShareTaskDraft? {
        cleanupStaleImages(context)
        val raw = prefs(context).getString(KEY_DRAFT_JSON, null) ?: run {
            _pendingDraft.value = null
            return null
        }
        val draft = runCatching {
            val obj = JSONObject(raw)
            val img = obj.optString("imagePath").takeIf { it.isNotBlank() && File(it).exists() }
            ShareTaskDraft(
                id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                title = obj.optString("title"),
                description = obj.optString("description"),
                imagePath = img,
                detectedUrl = obj.optString("detectedUrl").takeIf { it.isNotBlank() },
                isScreenshotOnly = obj.optBoolean("isScreenshotOnly", false),
                createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
            )
        }.getOrNull()

        val valid = draft?.takeIf {
            it.hasContent() && (System.currentTimeMillis() - it.createdAtMillis) < STALE_DRAFT_MS
        }
        if (valid == null) {
            clear(context)
            return null
        }
        _pendingDraft.value = valid
        return valid
    }

    @Synchronized
    fun save(context: Context, draft: ShareTaskDraft) {
        if (!draft.hasContent()) return
        val obj = JSONObject().apply {
            put("id", draft.id)
            put("title", draft.title)
            put("description", draft.description)
            put("imagePath", draft.imagePath.orEmpty())
            put("detectedUrl", draft.detectedUrl.orEmpty())
            put("isScreenshotOnly", draft.isScreenshotOnly)
            put("createdAtMillis", draft.createdAtMillis)
        }
        prefs(context).edit().putString(KEY_DRAFT_JSON, obj.toString()).apply()
        _pendingDraft.value = draft
    }

    @Synchronized
    fun clear(context: Context, deleteImageFile: Boolean = true) {
        val current = _pendingDraft.value
        if (deleteImageFile) {
            current?.imagePath?.let { path ->
                runCatching { File(path).delete() }
            }
        }
        prefs(context).edit().remove(KEY_DRAFT_JSON).apply()
        _pendingDraft.value = null
    }

    /**
     * Safely copies a shared image URI into app-private cacheDir/shared_drafts/.
     * Rejects non-image MIME types and files exceeding 10 MB.
     */
    fun copySharedImageToCache(context: Context, uri: Uri): String? {
        val resolver = context.applicationContext.contentResolver
        val mime = resolver.getType(uri)?.lowercase().orEmpty()
        if (mime.isNotBlank() && !mime.startsWith("image/")) return null

        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
            ?.takeIf { it.isNotBlank() } ?: "jpg"
        val dir = File(context.applicationContext.cacheDir, DRAFT_DIR).apply { mkdirs() }
        val target = File(dir, "relay_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.$ext")

        return runCatching {
            val input = resolver.openInputStream(uri) ?: return null
            input.use { stream ->
                target.outputStream().use { out ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val read = stream.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_IMAGE_BYTES) {
                            target.delete()
                            return null
                        }
                        out.write(buffer, 0, read)
                    }
                }
            }
            if (target.length() > 0L) target.absolutePath else {
                target.delete()
                null
            }
        }.getOrElse {
            runCatching { target.delete() }
            null
        }
    }

    private fun cleanupStaleImages(context: Context) {
        val dir = File(context.applicationContext.cacheDir, DRAFT_DIR)
        if (!dir.exists()) return
        val cutoff = System.currentTimeMillis() - STALE_DRAFT_MS
        dir.listFiles()?.forEach { file ->
            if (file.lastModified() < cutoff) {
                runCatching { file.delete() }
            }
        }
    }
}
