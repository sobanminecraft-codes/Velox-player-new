package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.FolderEntity
import com.example.data.local.VideoEntity
import com.example.data.repository.FolderSummary
import com.example.ui.components.IllustratedEmptyState
import com.example.ui.components.VideoListRow
import com.example.util.formatDuration
import com.example.util.formatFileSize
import com.example.util.formatRelativeDate
import java.io.File

private sealed interface FolderDestination {
    data object Root : FolderDestination
    data class LinkedFolder(val treeUri: String, val title: String) : FolderDestination
    data class SmartCollection(val id: String, val title: String) : FolderDestination
}

@Composable
fun FoldersScreen(
    folderSummaries: List<FolderSummary>,
    allVideos: List<VideoEntity>,
    onLinkFolder: () -> Unit,
    onRescanAll: () -> Unit,
    onRescanFolder: (FolderEntity) -> Unit,
    onUnlinkFolder: (FolderEntity) -> Unit,
    onPlayQueue: (List<VideoEntity>, String, String) -> Unit,
    onVideoMoreClick: (VideoEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    var destination by remember { mutableStateOf<FolderDestination>(FolderDestination.Root) }
    var folderToUnlink by remember { mutableStateOf<FolderEntity?>(null) }

    BackHandler(enabled = destination != FolderDestination.Root) {
        destination = FolderDestination.Root
    }

    when (val dest = destination) {
        is FolderDestination.Root -> {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Folders",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "${folderSummaries.size} linked folder${if (folderSummaries.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row {
                        if (folderSummaries.isNotEmpty()) {
                            IconButton(
                                onClick = onRescanAll,
                                modifier = Modifier.testTag("folders_rescan_all"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = stringResource(R.string.cd_rescan_folders),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        IconButton(
                            onClick = onLinkFolder,
                            modifier = Modifier.testTag("folders_add_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CreateNewFolder,
                                contentDescription = stringResource(R.string.action_link_folder),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (allVideos.isNotEmpty()) {
                        item(key = "smart_section") {
                            Text(
                                text = "Smart Collections",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                SmartFolderTile(
                                    icon = Icons.Filled.Favorite,
                                    accent = MaterialTheme.colorScheme.primary,
                                    title = "Favorites",
                                    count = allVideos.count { it.isFavorite },
                                    modifier = Modifier.weight(1f),
                                    onClick = { destination = FolderDestination.SmartCollection("fav", "Favorites") },
                                )
                                SmartFolderTile(
                                    icon = Icons.Filled.History,
                                    accent = MaterialTheme.colorScheme.secondary,
                                    title = "History",
                                    count = allVideos.count { it.lastPlayedMs > 0L },
                                    modifier = Modifier.weight(1f),
                                    onClick = { destination = FolderDestination.SmartCollection("history", "Watch History") },
                                )
                                SmartFolderTile(
                                    icon = Icons.Filled.VideoLibrary,
                                    accent = MaterialTheme.colorScheme.tertiary,
                                    title = "Imported",
                                    count = allVideos.count { it.folderUri == null },
                                    modifier = Modifier.weight(1f),
                                    onClick = { destination = FolderDestination.SmartCollection("imported", "Imported Files") },
                                )
                            }
                        }
                    }

                    if (folderSummaries.isEmpty()) {
                        item(key = "folders_empty") {
                            IllustratedEmptyState(
                                imageRes = R.drawable.img_empty_folders,
                                title = stringResource(R.string.empty_folders_title),
                                subtitle = stringResource(R.string.empty_folders_subtitle),
                                primaryLabel = stringResource(R.string.action_link_folder),
                                primaryIcon = Icons.Filled.CreateNewFolder,
                                onPrimaryClick = onLinkFolder,
                            )
                        }
                    } else {
                        item(key = "linked_header") {
                            Text(
                                text = "Linked Local Folders",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                        items(folderSummaries, key = { it.folder.treeUri }) { summary ->
                            FolderSummaryCard(
                                summary = summary,
                                onClick = {
                                    destination = FolderDestination.LinkedFolder(
                                        treeUri = summary.folder.treeUri,
                                        title = summary.folder.displayName,
                                    )
                                },
                                onRescan = { onRescanFolder(summary.folder) },
                                onUnlink = { folderToUnlink = summary.folder },
                            )
                        }
                    }
                }
            }
        }

        is FolderDestination.LinkedFolder -> {
            val summary = folderSummaries.firstOrNull { it.folder.treeUri == dest.treeUri }
            val videos = summary?.videos.orEmpty()
            VideoCollectionDetailView(
                title = dest.title,
                subtitle = "${videos.size} video${if (videos.size == 1) "" else "s"}" +
                    if (summary != null && summary.totalDurationMs > 0) " • ${formatDuration(summary.totalDurationMs)}" else "",
                videos = videos,
                onBack = { destination = FolderDestination.Root },
                onPlayAll = {
                    if (videos.isNotEmpty()) onPlayQueue(videos, videos.first().uri, dest.title)
                },
                onShuffle = {
                    if (videos.isNotEmpty()) {
                        val shuffled = videos.shuffled()
                        onPlayQueue(shuffled, shuffled.first().uri, "${dest.title} (Shuffle)")
                    }
                },
                onVideoClick = { video -> onPlayQueue(videos, video.uri, dest.title) },
                onVideoMoreClick = onVideoMoreClick,
                modifier = modifier,
            )
        }

        is FolderDestination.SmartCollection -> {
            val videos = when (dest.id) {
                "fav" -> allVideos.filter { it.isFavorite }.sortedBy { it.displayTitle.lowercase() }
                "history" -> allVideos.filter { it.lastPlayedMs > 0L }.sortedByDescending { it.lastPlayedMs }
                else -> allVideos.filter { it.folderUri == null }.sortedByDescending { it.dateAddedMs }
            }
            VideoCollectionDetailView(
                title = dest.title,
                subtitle = "${videos.size} video${if (videos.size == 1) "" else "s"}",
                videos = videos,
                onBack = { destination = FolderDestination.Root },
                onPlayAll = {
                    if (videos.isNotEmpty()) onPlayQueue(videos, videos.first().uri, dest.title)
                },
                onShuffle = {
                    if (videos.isNotEmpty()) {
                        val shuffled = videos.shuffled()
                        onPlayQueue(shuffled, shuffled.first().uri, "${dest.title} (Shuffle)")
                    }
                },
                onVideoClick = { video -> onPlayQueue(videos, video.uri, dest.title) },
                onVideoMoreClick = onVideoMoreClick,
                modifier = modifier,
            )
        }
    }

    folderToUnlink?.let { target ->
        AlertDialog(
            onDismissRequest = { folderToUnlink = null },
            title = { Text("Unlink Folder?") },
            text = { Text("Remove \"${target.displayName}\" and its entries from your Velox library? Original video files on your device will NOT be deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUnlinkFolder(target)
                        folderToUnlink = null
                    },
                ) {
                    Text("Unlink", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { folderToUnlink = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SmartFolderTile(
    icon: ImageVector,
    accent: Color,
    title: String,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accent.copy(alpha = 0.16f),
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$count video${if (count == 1) "" else "s"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FolderSummaryCard(
    summary: FolderSummary,
    onClick: () -> Unit,
    onRescan: () -> Unit,
    onUnlink: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val previewModel: Any = summary.previewThumbPath?.takeIf { File(it).exists() }?.let { File(it) }
        ?: R.drawable.img_video_placeholder
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_video_placeholder) else null

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("folder_card"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(12.dp)),
            ) {
                AsyncImage(
                    model = previewModel,
                    contentDescription = summary.folder.displayName,
                    placeholder = previewPainter,
                    error = painterResource(R.drawable.img_video_placeholder),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.folder.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = listOfNotNull(
                        "${summary.videoCount} video${if (summary.videoCount == 1) "" else "s"}",
                        if (summary.totalDurationMs > 0) formatDuration(summary.totalDurationMs) else null,
                        if (summary.totalSizeBytes > 0) formatFileSize(summary.totalSizeBytes) else null,
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "Synced ${formatRelativeDate(summary.folder.lastScannedMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Folder options")
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Rescan Folder") },
                        leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                        onClick = { menuExpanded = false; onRescan() },
                    )
                    DropdownMenuItem(
                        text = { Text("Unlink Folder", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = { menuExpanded = false; onUnlink() },
                    )
                }
            }
        }
    }
}

@Composable
fun VideoCollectionDetailView(
    title: String,
    subtitle: String,
    videos: List<VideoEntity>,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onVideoClick: (VideoEntity) -> Unit,
    onVideoMoreClick: (VideoEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("collection_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
            }
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (videos.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onPlayAll,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Play All")
                }
                OutlinedButton(
                    onClick = onShuffle,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.Filled.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Shuffle")
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (videos.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No videos in this collection yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(videos, key = { it.uri }) { video ->
                    VideoListRow(
                        video = video,
                        onClick = { onVideoClick(video) },
                        onMoreClick = { onVideoMoreClick(video) },
                    )
                }
            }
        }
    }
}
