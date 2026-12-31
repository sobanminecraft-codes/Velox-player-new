package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "videos")
data class VideoEntity(
    @PrimaryKey val uri: String,
    val fileName: String,
    val displayTitle: String,
    val folderUri: String? = null,
    val folderName: String = "Imported",
    val mimeType: String? = null,
    val sizeBytes: Long = 0L,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val bitrateBps: Long = 0L,
    val frameRate: Float = 0f,
    val rotation: Int = 0,
    val thumbnailPath: String? = null,
    val dateAddedMs: Long = System.currentTimeMillis(),
    val lastPlayedMs: Long = 0L,
    val lastPositionMs: Long = 0L,
    val isWatched: Boolean = false,
    val isFavorite: Boolean = false,
    val preferredSpeed: Float? = null,
    val externalSubtitleUri: String? = null,
    val externalSubtitleName: String? = null,
    val subtitleDelayMs: Long = 0L,
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val isInProgress: Boolean
        get() = durationMs > 0L && lastPositionMs > 3_000L && !isWatched && progressFraction < 0.94f
}

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val treeUri: String,
    val displayName: String,
    val dateLinkedMs: Long = System.currentTimeMillis(),
    val lastScannedMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "playlist_videos",
    primaryKeys = ["playlistId", "videoUri"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = VideoEntity::class,
            parentColumns = ["uri"],
            childColumns = ["videoUri"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("playlistId"), Index("videoUri")],
)
data class PlaylistVideoCrossRef(
    val playlistId: Long,
    val videoUri: String,
    val sortOrder: Int = 0,
    val addedAtMs: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = VideoEntity::class,
            parentColumns = ["uri"],
            childColumns = ["videoUri"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("videoUri")],
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val videoUri: String,
    val positionMs: Long,
    val label: String,
    val createdAtMs: Long = System.currentTimeMillis(),
)

data class PlaylistWithVideos(
    @Embedded val playlist: PlaylistEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "uri",
        associateBy = Junction(
            value = PlaylistVideoCrossRef::class,
            parentColumn = "playlistId",
            entityColumn = "videoUri",
        ),
    )
    val videos: List<VideoEntity>,
)
