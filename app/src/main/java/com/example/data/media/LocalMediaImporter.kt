package com.example.data.media

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.VideoEntity
import com.example.util.cleanDisplayName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale

class LocalMediaImporter(private val context: Context) {

    private val contentResolver = context.contentResolver
    private val thumbsDir: File by lazy {
        File(context.cacheDir, "thumbs").apply { if (!exists()) mkdirs() }
    }

    private val videoExtensions = setOf(
        "mp4", "mkv", "webm", "mov", "avi", "m4v", "flv", "wmv", "ts", "mts", "m2ts", "3gp", "ogv", "mpg", "mpeg",
    )

    fun tryTakePersistableReadPermission(uri: Uri) {
        try {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        } catch (_: SecurityException) {
            // Photo Picker or transient ACTION_VIEW URIs may not support persistable grants.
        } catch (_: IllegalArgumentException) {
            // Ignore URIs without persistable flags.
        }
    }

    suspend fun importDocumentUris(
        uris: List<Uri>,
        folderUri: String? = null,
        folderName: String = "Imported",
    ): List<VideoEntity> = withContext(Dispatchers.IO) {
        uris.mapNotNull { uri ->
            tryTakePersistableReadPermission(uri)
            buildVideoEntityFromUri(uri, folderUri = folderUri, folderName = folderName)
        }
    }

    suspend fun scanFolderTree(treeUri: Uri): Pair<String, List<VideoEntity>> = withContext(Dispatchers.IO) {
        tryTakePersistableReadPermission(treeUri)
        val root = DocumentFile.fromTreeUri(context, treeUri)
            ?: return@withContext ("Folder" to emptyList())
        val folderName = root.name?.takeIf { it.isNotBlank() } ?: "Local Folder"
        val results = mutableListOf<VideoEntity>()
        collectVideosRecursive(
            node = root,
            rootTreeUri = treeUri.toString(),
            folderLabel = folderName,
            depth = 0,
            maxDepth = 5,
            out = results,
        )
        folderName to results
    }

    private fun collectVideosRecursive(
        node: DocumentFile,
        rootTreeUri: String,
        folderLabel: String,
        depth: Int,
        maxDepth: Int,
        out: MutableList<VideoEntity>,
    ) {
        if (depth > maxDepth) return
        val children = runCatching { node.listFiles() }.getOrNull() ?: return
        for (child in children) {
            if (child.isDirectory) {
                val childName = child.name ?: continue
                if (childName.startsWith(".")) continue
                collectVideosRecursive(
                    node = child,
                    rootTreeUri = rootTreeUri,
                    folderLabel = "$folderLabel / $childName",
                    depth = depth + 1,
                    maxDepth = maxDepth,
                    out = out,
                )
            } else if (child.isFile && isVideoFile(child)) {
                val name = child.name ?: "Video"
                val size = child.length().coerceAtLeast(0L)
                val entity = buildVideoEntity(
                    uri = child.uri,
                    fileName = name,
                    sizeBytes = size,
                    mimeType = child.type,
                    folderUri = rootTreeUri,
                    folderName = folderLabel,
                )
                out.add(entity)
            }
        }
    }

    private fun isVideoFile(doc: DocumentFile): Boolean {
        val mime = doc.type?.lowercase(Locale.US)
        if (mime != null && mime.startsWith("video/")) return true
        val ext = doc.name?.substringAfterLast('.', "")?.lowercase(Locale.US).orEmpty()
        return ext in videoExtensions
    }

    fun buildVideoEntityFromUri(
        uri: Uri,
        folderUri: String? = null,
        folderName: String = "Imported",
    ): VideoEntity? {
        val queried = queryDisplayNameAndSize(uri)
        val rawName = queried.first ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Video"
        val sizeBytes = queried.second
        val mimeType = runCatching { contentResolver.getType(uri) }.getOrNull()
        return buildVideoEntity(
            uri = uri,
            fileName = rawName,
            sizeBytes = sizeBytes,
            mimeType = mimeType,
            folderUri = folderUri,
            folderName = folderName,
        )
    }

    private fun buildVideoEntity(
        uri: Uri,
        fileName: String,
        sizeBytes: Long,
        mimeType: String?,
        folderUri: String?,
        folderName: String,
    ): VideoEntity {
        val meta = extractMetadataAndThumbnail(uri)
        return VideoEntity(
            uri = uri.toString(),
            fileName = fileName,
            displayTitle = cleanDisplayName(fileName),
            folderUri = folderUri,
            folderName = folderName,
            mimeType = mimeType,
            sizeBytes = sizeBytes,
            durationMs = meta.durationMs,
            width = meta.width,
            height = meta.height,
            bitrateBps = meta.bitrateBps,
            frameRate = meta.frameRate,
            rotation = meta.rotation,
            thumbnailPath = meta.thumbnailPath,
            dateAddedMs = System.currentTimeMillis(),
        )
    }

    data class ExtractedMetadata(
        val durationMs: Long = 0L,
        val width: Int = 0,
        val height: Int = 0,
        val bitrateBps: Long = 0L,
        val frameRate: Float = 0f,
        val rotation: Int = 0,
        val thumbnailPath: String? = null,
    )

    private fun extractMetadataAndThumbnail(uri: Uri): ExtractedMetadata {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
            val frameRate = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val frameCount = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toFloatOrNull()
                if (frameCount != null && durationMs > 0L) {
                    (frameCount / (durationMs / 1000f)).coerceIn(0f, 240f)
                } else 0f
            } else 0f

            val (displayW, displayH) = if (rotation == 90 || rotation == 270) rawH to rawW else rawW to rawH
            val thumbPath = saveThumbnail(retriever, uri.toString(), durationMs)

            ExtractedMetadata(
                durationMs = durationMs,
                width = displayW,
                height = displayH,
                bitrateBps = bitrate,
                frameRate = frameRate,
                rotation = rotation,
                thumbnailPath = thumbPath,
            )
        } catch (_: Throwable) {
            ExtractedMetadata()
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun saveThumbnail(
        retriever: MediaMetadataRetriever,
        uriString: String,
        durationMs: Long,
    ): String? {
        val hash = sha256Short(uriString)
        val outFile = File(thumbsDir, "$hash.jpg")
        if (outFile.exists() && outFile.length() > 1024L) {
            return outFile.absolutePath
        }
        val frameTimeUs = when {
            durationMs > 12_000L -> (durationMs * 0.12).toLong().coerceAtMost(30_000L) * 1000L
            durationMs > 2_000L -> 1_000_000L
            else -> 0L
        }
        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            runCatching {
                retriever.getScaledFrameAtTime(
                    frameTimeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    480,
                    270,
                )
            }.getOrNull()
        } else {
            runCatching {
                retriever.getFrameAtTime(frameTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }.getOrNull()
        } ?: runCatching { retriever.frameAtTime }.getOrNull() ?: return null

        return try {
            val scaled = if (bitmap.width > 560) {
                val ratio = 560f / bitmap.width.toFloat()
                Bitmap.createScaledBitmap(bitmap, 560, (bitmap.height * ratio).toInt().coerceAtLeast(1), true)
            } else {
                bitmap
            }
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, fos)
            }
            if (scaled !== bitmap) scaled.recycle()
            bitmap.recycle()
            outFile.absolutePath
        } catch (_: Throwable) {
            bitmap.recycle()
            null
        }
    }

    fun getFileDisplayName(uri: Uri): String {
        return queryDisplayNameAndSize(uri).first ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Subtitle"
    }

    private fun queryDisplayNameAndSize(uri: Uri): Pair<String?, Long> {
        var name: String? = null
        var size = 0L
        try {
            contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx != -1) name = cursor.getString(nameIdx)
                    if (sizeIdx != -1 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
                }
            }
        } catch (_: Throwable) {
            // Fall back gracefully
        }
        return name to size
    }

    fun clearThumbnailCache(): Long {
        var freed = 0L
        thumbsDir.listFiles()?.forEach { file ->
            freed += file.length()
            file.delete()
        }
        return freed
    }

    fun getThumbnailCacheSizeBytes(): Long {
        return thumbsDir.listFiles()?.sumOf { it.length() } ?: 0L
    }

    private fun sha256Short(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.take(12).joinToString("") { "%02x".format(it) }
    }

    companion object {
        fun resolveSubtitleMimeType(fileNameOrUri: String): String {
            val lower = fileNameOrUri.lowercase(Locale.US)
            return when {
                lower.endsWith(".vtt") -> androidx.media3.common.MimeTypes.TEXT_VTT
                lower.endsWith(".ass") || lower.endsWith(".ssa") -> androidx.media3.common.MimeTypes.TEXT_SSA
                lower.endsWith(".ttml") || lower.endsWith(".xml") -> androidx.media3.common.MimeTypes.APPLICATION_TTML
                else -> androidx.media3.common.MimeTypes.APPLICATION_SUBRIP
            }
        }
    }
}
