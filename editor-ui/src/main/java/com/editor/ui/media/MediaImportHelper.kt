package com.editor.ui.media

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import java.util.concurrent.ConcurrentHashMap

data class ImportedMediaMetadata(
    val uriString: String,
    val displayName: String,
    val durationMs: Long,
    val mimeType: String?,
    val isPhoto: Boolean
)

/**
 * Helper for inspecting SAF / Photo Picker URIs and caching lightweight thumbnails
 * for real imported videos & photos in [PreviewViewport] and [MultiTrackTimeline].
 */
object MediaImportHelper {

    private val thumbnailCache = ConcurrentHashMap<String, Bitmap>()

    fun takePersistableReadPermission(context: Context, uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    fun inspectMedia(context: Context, uri: Uri, forceAudio: Boolean = false): ImportedMediaMetadata {
        val resolver = context.contentResolver
        val mime = runCatching { resolver.getType(uri) }.getOrNull()
        val displayName = resolveDisplayName(context, uri) ?: uri.lastPathSegment ?: "Imported Media"
        val isPhoto = !forceAudio && (mime?.startsWith("image/") == true)

        var durationMs = if (isPhoto) 3_000L else 5_000L
        if (!isPhoto) {
            val retriever = MediaMetadataRetriever()
            runCatching {
                retriever.setDataSource(context, uri)
                val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                durationMs = durStr?.toLongOrNull()?.coerceAtLeast(500L) ?: durationMs
            }
            runCatching { retriever.release() }
        }

        return ImportedMediaMetadata(
            uriString = uri.toString(),
            displayName = displayName.substringBeforeLast('.').take(28).ifBlank { displayName },
            durationMs = durationMs,
            mimeType = mime,
            isPhoto = isPhoto
        )
    }

    fun loadThumbnail(context: Context, uriString: String, isPhoto: Boolean): Bitmap? {
        if (!uriString.startsWith("content://") && !uriString.startsWith("file://")) return null
        thumbnailCache[uriString]?.let { return it }

        val uri = Uri.parse(uriString)
        val bitmap = if (isPhoto) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }.getOrNull()
        } else {
            val retriever = MediaMetadataRetriever()
            val frame = runCatching {
                retriever.setDataSource(context, uri)
                retriever.getFrameAtTime(200_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }.getOrNull()
            runCatching { retriever.release() }
            frame
        }

        if (bitmap != null) {
            if (thumbnailCache.size > 16) {
                thumbnailCache.keys.firstOrNull()?.let { thumbnailCache.remove(it) }
            }
            thumbnailCache[uriString] = bitmap
        }
        return bitmap
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
}
