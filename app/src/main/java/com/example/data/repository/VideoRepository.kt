package com.example.data.repository

import android.net.Uri
import com.example.data.local.BookmarkEntity
import com.example.data.local.FolderEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistVideoCrossRef
import com.example.data.local.PlaylistWithVideos
import com.example.data.local.VeloxDao
import com.example.data.local.VideoEntity
import com.example.data.media.LocalMediaImporter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class FolderSummary(
    val folder: FolderEntity,
    val videos: List<VideoEntity>,
) {
    val videoCount: Int get() = videos.size
    val totalDurationMs: Long get() = videos.sumOf { it.durationMs }
    val totalSizeBytes: Long get() = videos.sumOf { it.sizeBytes }
    val previewThumbPath: String? get() = videos.firstOrNull { !it.thumbnailPath.isNullOrBlank() }?.thumbnailPath
}

class VideoRepository(
    private val dao: VeloxDao,
    private val importer: LocalMediaImporter,
) {
    val allVideos: Flow<List<VideoEntity>> = dao.observeAllVideos()
    val allFolders: Flow<List<FolderEntity>> = dao.observeAllFolders()
    val allPlaylists: Flow<List<PlaylistEntity>> = dao.observeAllPlaylists()
    val playlistsWithVideos: Flow<List<PlaylistWithVideos>> = dao.observePlaylistsWithVideos()

    val folderSummaries: Flow<List<FolderSummary>> = combine(allFolders, allVideos) { folders, videos ->
        val grouped = videos.groupBy { it.folderUri }
        folders.map { folder ->
            FolderSummary(
                folder = folder,
                videos = grouped[folder.treeUri].orEmpty().sortedBy { it.displayTitle.lowercase() },
            )
        }
    }

    fun observeVideoByUri(uri: String): Flow<VideoEntity?> = dao.observeVideoByUri(uri)
    fun observeVideosInFolder(folderUri: String): Flow<List<VideoEntity>> = dao.observeVideosInFolder(folderUri)
    fun observeBookmarksForVideo(videoUri: String): Flow<List<BookmarkEntity>> = dao.observeBookmarksForVideo(videoUri)
    fun observePlaylistCrossRefs(playlistId: Long): Flow<List<PlaylistVideoCrossRef>> = dao.observePlaylistCrossRefs(playlistId)

    suspend fun getVideoByUri(uri: String): VideoEntity? = dao.getVideoByUri(uri)

    suspend fun importVideos(uris: List<Uri>, folderName: String = "Imported"): Int {
        if (uris.isEmpty()) return 0
        val entities = importer.importDocumentUris(uris, folderUri = null, folderName = folderName)
        if (entities.isNotEmpty()) {
            dao.insertVideosIgnore(entities)
        }
        return entities.size
    }

    suspend fun importSingleViewIntent(uri: Uri): VideoEntity? {
        importer.tryTakePersistableReadPermission(uri)
        val existing = dao.getVideoByUri(uri.toString())
        if (existing != null) return existing
        val created = importer.buildVideoEntityFromUri(uri, folderUri = null, folderName = "Opened")
            ?: return null
        dao.upsertVideo(created)
        return created
    }

    suspend fun linkAndScanFolder(treeUri: Uri): Int {
        val (folderName, videos) = importer.scanFolderTree(treeUri)
        dao.upsertFolder(
            FolderEntity(
                treeUri = treeUri.toString(),
                displayName = folderName,
                lastScannedMs = System.currentTimeMillis(),
            )
        )
        if (videos.isNotEmpty()) {
            dao.insertVideosIgnore(videos)
        }
        return videos.size
    }

    suspend fun rescanFolder(folder: FolderEntity): Int {
        val treeUri = Uri.parse(folder.treeUri)
        val (_, scanned) = importer.scanFolderTree(treeUri)
        val scannedUris = scanned.map { it.uri }.toSet()
        val existingUris = dao.getVideoUrisInFolder(folder.treeUri)
        existingUris.filter { it !in scannedUris }.forEach { staleUri ->
            dao.deleteVideoByUri(staleUri)
        }
        if (scanned.isNotEmpty()) {
            dao.insertVideosIgnore(scanned)
        }
        dao.updateFolderScannedAt(folder.treeUri, System.currentTimeMillis())
        return scanned.size
    }

    suspend fun unlinkFolder(treeUri: String, removeVideos: Boolean = true) {
        if (removeVideos) {
            dao.deleteVideosInFolder(treeUri)
        }
        dao.deleteFolder(treeUri)
    }

    suspend fun saveProgress(uri: String, positionMs: Long, durationMs: Long) {
        val watched = durationMs > 0L && (positionMs.toFloat() / durationMs.toFloat()) >= 0.94f
        val safePos = if (watched) 0L else positionMs.coerceAtLeast(0L)
        dao.updatePlaybackProgress(
            uri = uri,
            positionMs = safePos,
            playedAtMs = System.currentTimeMillis(),
            isWatched = watched,
        )
    }

    suspend fun toggleFavorite(video: VideoEntity) {
        dao.updateFavorite(video.uri, !video.isFavorite)
    }

    suspend fun renameVideo(uri: String, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isNotEmpty()) {
            dao.updateDisplayTitle(uri, trimmed)
        }
    }

    suspend fun setPreferredSpeed(uri: String, speed: Float?) {
        dao.updatePreferredSpeed(uri, speed)
    }

    suspend fun attachExternalSubtitle(videoUri: String, subtitleUri: Uri) {
        importer.tryTakePersistableReadPermission(subtitleUri)
        val name = importer.getFileDisplayName(subtitleUri)
        dao.updateExternalSubtitle(videoUri, subtitleUri.toString(), name)
    }

    suspend fun clearExternalSubtitle(videoUri: String) {
        dao.updateExternalSubtitle(videoUri, null, null)
    }

    suspend fun setSubtitleDelay(videoUri: String, delayMs: Long) {
        dao.updateSubtitleDelay(videoUri, delayMs)
    }

    suspend fun removeVideo(uri: String) {
        dao.deleteVideoByUri(uri)
    }

    suspend fun markWatched(uri: String, watched: Boolean) {
        dao.updatePlaybackProgress(
            uri = uri,
            positionMs = 0L,
            playedAtMs = if (watched) System.currentTimeMillis() else 0L,
            isWatched = watched,
        )
    }

    suspend fun clearWatchHistory() {
        dao.clearWatchHistory()
    }

    // Playlists
    suspend fun createPlaylist(name: String): Long {
        val clean = name.trim()
        if (clean.isEmpty()) return -1L
        val now = System.currentTimeMillis()
        return dao.insertPlaylist(PlaylistEntity(name = clean, createdAtMs = now, updatedAtMs = now))
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val clean = newName.trim()
        if (clean.isNotEmpty()) {
            dao.renamePlaylist(playlistId, clean, System.currentTimeMillis())
        }
    }

    suspend fun deletePlaylist(playlistId: Long) {
        dao.deletePlaylist(playlistId)
    }

    suspend fun addVideoToPlaylist(playlistId: Long, videoUri: String) {
        val nextOrder = (dao.getMaxSortOrder(playlistId) ?: -1) + 1
        dao.insertPlaylistCrossRef(
            PlaylistVideoCrossRef(playlistId = playlistId, videoUri = videoUri, sortOrder = nextOrder)
        )
        dao.touchPlaylist(playlistId, System.currentTimeMillis())
    }

    suspend fun removeVideoFromPlaylist(playlistId: Long, videoUri: String) {
        dao.removeVideoFromPlaylist(playlistId, videoUri)
        dao.touchPlaylist(playlistId, System.currentTimeMillis())
    }

    suspend fun swapPlaylistOrder(playlistId: Long, orderedUris: List<String>) {
        orderedUris.forEachIndexed { idx, uri ->
            dao.updatePlaylistItemOrder(playlistId, uri, idx)
        }
        dao.touchPlaylist(playlistId, System.currentTimeMillis())
    }

    // Bookmarks
    suspend fun addBookmark(videoUri: String, positionMs: Long, label: String): Long {
        val safeLabel = label.trim().ifEmpty { "Bookmark" }
        return dao.insertBookmark(
            BookmarkEntity(videoUri = videoUri, positionMs = positionMs.coerceAtLeast(0L), label = safeLabel)
        )
    }

    suspend fun deleteBookmark(bookmarkId: Long) {
        dao.deleteBookmark(bookmarkId)
    }

    fun clearThumbnailCache(): Long = importer.clearThumbnailCache()
    fun getThumbnailCacheSizeBytes(): Long = importer.getThumbnailCacheSizeBytes()
}
