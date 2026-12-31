package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface VeloxDao {

    // Videos
    @Query("SELECT * FROM videos ORDER BY dateAddedMs DESC")
    fun observeAllVideos(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE uri = :uri LIMIT 1")
    suspend fun getVideoByUri(uri: String): VideoEntity?

    @Query("SELECT * FROM videos WHERE uri = :uri LIMIT 1")
    fun observeVideoByUri(uri: String): Flow<VideoEntity?>

    @Query("SELECT * FROM videos WHERE folderUri = :folderUri ORDER BY displayTitle ASC")
    fun observeVideosInFolder(folderUri: String): Flow<List<VideoEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertVideosIgnore(videos: List<VideoEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideo(video: VideoEntity)

    @Query("UPDATE videos SET lastPositionMs = :positionMs, lastPlayedMs = :playedAtMs, isWatched = :isWatched WHERE uri = :uri")
    suspend fun updatePlaybackProgress(uri: String, positionMs: Long, playedAtMs: Long, isWatched: Boolean)

    @Query("UPDATE videos SET isFavorite = :isFavorite WHERE uri = :uri")
    suspend fun updateFavorite(uri: String, isFavorite: Boolean)

    @Query("UPDATE videos SET displayTitle = :newTitle WHERE uri = :uri")
    suspend fun updateDisplayTitle(uri: String, newTitle: String)

    @Query("UPDATE videos SET preferredSpeed = :speed WHERE uri = :uri")
    suspend fun updatePreferredSpeed(uri: String, speed: Float?)

    @Query("UPDATE videos SET externalSubtitleUri = :subUri, externalSubtitleName = :subName WHERE uri = :uri")
    suspend fun updateExternalSubtitle(uri: String, subUri: String?, subName: String?)

    @Query("UPDATE videos SET subtitleDelayMs = :delayMs WHERE uri = :uri")
    suspend fun updateSubtitleDelay(uri: String, delayMs: Long)

    @Query("UPDATE videos SET durationMs = :durationMs, width = :width, height = :height, bitrateBps = :bitrateBps, frameRate = :frameRate, rotation = :rotation, thumbnailPath = :thumbnailPath WHERE uri = :uri")
    suspend fun updateMetadata(
        uri: String,
        durationMs: Long,
        width: Int,
        height: Int,
        bitrateBps: Long,
        frameRate: Float,
        rotation: Int,
        thumbnailPath: String?,
    )

    @Query("UPDATE videos SET lastPositionMs = 0, lastPlayedMs = 0, isWatched = 0")
    suspend fun clearWatchHistory()

    @Query("DELETE FROM videos WHERE uri = :uri")
    suspend fun deleteVideoByUri(uri: String)

    @Query("DELETE FROM videos WHERE folderUri = :folderUri")
    suspend fun deleteVideosInFolder(folderUri: String)

    @Query("SELECT uri FROM videos WHERE folderUri = :folderUri")
    suspend fun getVideoUrisInFolder(folderUri: String): List<String>

    // Folders
    @Query("SELECT * FROM folders ORDER BY displayName ASC")
    fun observeAllFolders(): Flow<List<FolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: FolderEntity)

    @Query("UPDATE folders SET lastScannedMs = :scannedAtMs WHERE treeUri = :treeUri")
    suspend fun updateFolderScannedAt(treeUri: String, scannedAtMs: Long)

    @Query("DELETE FROM folders WHERE treeUri = :treeUri")
    suspend fun deleteFolder(treeUri: String)

    // Playlists
    @Query("SELECT * FROM playlists ORDER BY updatedAtMs DESC")
    fun observeAllPlaylists(): Flow<List<PlaylistEntity>>

    @Transaction
    @Query("SELECT * FROM playlists ORDER BY updatedAtMs DESC")
    fun observePlaylistsWithVideos(): Flow<List<PlaylistWithVideos>>

    @Query("SELECT * FROM playlist_videos WHERE playlistId = :playlistId ORDER BY sortOrder ASC, addedAtMs ASC")
    fun observePlaylistCrossRefs(playlistId: Long): Flow<List<PlaylistVideoCrossRef>>

    @Query("SELECT MAX(sortOrder) FROM playlist_videos WHERE playlistId = :playlistId")
    suspend fun getMaxSortOrder(playlistId: Long): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name, updatedAtMs = :updatedAtMs WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, name: String, updatedAtMs: Long)

    @Query("UPDATE playlists SET updatedAtMs = :updatedAtMs WHERE id = :playlistId")
    suspend fun touchPlaylist(playlistId: Long, updatedAtMs: Long)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistCrossRef(crossRef: PlaylistVideoCrossRef)

    @Query("DELETE FROM playlist_videos WHERE playlistId = :playlistId AND videoUri = :videoUri")
    suspend fun removeVideoFromPlaylist(playlistId: Long, videoUri: String)

    @Query("UPDATE playlist_videos SET sortOrder = :sortOrder WHERE playlistId = :playlistId AND videoUri = :videoUri")
    suspend fun updatePlaylistItemOrder(playlistId: Long, videoUri: String, sortOrder: Int)

    // Bookmarks
    @Query("SELECT * FROM bookmarks WHERE videoUri = :videoUri ORDER BY positionMs ASC")
    fun observeBookmarksForVideo(videoUri: String): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity): Long

    @Query("DELETE FROM bookmarks WHERE id = :bookmarkId")
    suspend fun deleteBookmark(bookmarkId: Long)
}
