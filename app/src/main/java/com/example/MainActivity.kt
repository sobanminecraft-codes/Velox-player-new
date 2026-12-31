package com.example

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.VideoEntity
import com.example.data.model.ViewMode
import com.example.ui.VeloxViewModel
import com.example.ui.components.AddToPlaylistDialog
import com.example.ui.components.ImportMediaSheet
import com.example.ui.components.RenameDialog
import com.example.ui.components.VideoActionsSheet
import com.example.ui.components.VideoInfoDialog
import com.example.ui.player.PlayerScreen
import com.example.ui.screens.FoldersScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.VeloxPlayerTheme

private enum class AppTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    LIBRARY("library", R.string.nav_library, Icons.Filled.VideoLibrary, Icons.Outlined.VideoLibrary),
    FOLDERS("folders", R.string.nav_folders, Icons.Filled.Folder, Icons.Outlined.Folder),
    PLAYLISTS("playlists", R.string.nav_playlists, Icons.AutoMirrored.Filled.PlaylistPlay, Icons.AutoMirrored.Outlined.PlaylistPlay),
    SETTINGS("settings", R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings),
}

class MainActivity : ComponentActivity() {

    private val viewModel: VeloxViewModel by viewModels {
        val container = (application as VeloxApp).container
        VeloxViewModel.Factory(container.videoRepository, container.preferencesRepository)
    }

    private val isInPipState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)
        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            val activePlayback by viewModel.activePlayback.collectAsStateWithLifecycle()
            val inPip by isInPipState

            VeloxPlayerTheme(
                themeMode = prefs.themeMode,
                forceDark = activePlayback != null,
            ) {
                VeloxRootApp(
                    viewModel = viewModel,
                    isInPipMode = inPip,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipState.value = isInPictureInPictureMode
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val data: Uri? = intent.data
            if (data != null) {
                viewModel.openExternalVideoUri(data)
            }
        }
    }
}

@Composable
private fun VeloxRootApp(
    viewModel: VeloxViewModel,
    isInPipMode: Boolean,
) {
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val folderSummaries by viewModel.folderSummaries.collectAsStateWithLifecycle()
    val playlistsWithVideos by viewModel.playlistsWithVideos.collectAsStateWithLifecycle()
    val allPlaylists by viewModel.allPlaylists.collectAsStateWithLifecycle()
    val allVideos by viewModel.allVideos.collectAsStateWithLifecycle()
    val thumbnailCacheSize by viewModel.thumbnailCacheSize.collectAsStateWithLifecycle()
    val activePlayback by viewModel.activePlayback.collectAsStateWithLifecycle()
    val prefs = libraryState.preferences

    var currentTab by rememberSaveable { mutableStateOf(AppTab.LIBRARY) }
    var showImportSheet by remember { mutableStateOf(false) }
    var videoForActions by remember { mutableStateOf<VideoEntity?>(null) }
    var videoForRename by remember { mutableStateOf<VideoEntity?>(null) }
    var videoForPlaylist by remember { mutableStateOf<VideoEntity?>(null) }
    var videoForInfo by remember { mutableStateOf<VideoEntity?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Zero-permission Photo Picker (multiple videos)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importVideoUris(uris, folderName = "Gallery")
        }
    }

    // SAF Open Multiple Documents (supports MKV, AVI, WEBM, TS, etc.)
    val openFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importVideoUris(uris, folderName = "Files")
        }
    }

    // SAF Open Document Tree (recursive folder linking)
    val folderTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.linkFolder(treeUri)
        }
    }

    val launchPickVideos = {
        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
    }
    val launchOpenFiles = {
        openFilesLauncher.launch(arrayOf("video/*"))
    }
    val launchLinkFolder = {
        folderTreeLauncher.launch(null)
    }

    // Full-screen player overlay when a playback request is active
    val playbackRequest = activePlayback
    if (playbackRequest != null) {
        PlayerScreen(
            request = playbackRequest,
            allLibraryVideos = allVideos,
            repository = viewModel.repository,
            preferences = prefs,
            isInPipMode = isInPipMode,
            onSubtitleSizePrefChange = { viewModel.setSubtitleSize(it) },
            onSubtitleBgPrefChange = { viewModel.setSubtitleBg(it) },
            onNotify = { viewModel.emitMessage(it) },
            onClose = { viewModel.closePlayer() },
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            floatingActionButton = {
                if (currentTab == AppTab.LIBRARY || currentTab == AppTab.FOLDERS) {
                    FloatingActionButton(
                        onClick = { showImportSheet = true },
                        shape = RoundedCornerShape(16.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                        modifier = Modifier.testTag("fab_add_media"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.cd_add_media),
                        )
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes), style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag("nav_${tab.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.safeDrawing),
                    ) {
                        Spacer(Modifier.weight(1f))
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes), style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                                modifier = Modifier.testTag("rail_${tab.route}"),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }

                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 960.dp)

                    when (currentTab) {
                        AppTab.LIBRARY -> LibraryScreen(
                            state = libraryState,
                            onFilterChange = viewModel::setFilter,
                            onSearchQueryChange = viewModel::setSearchQuery,
                            onSearchToggle = viewModel::toggleSearch,
                            onSortSelect = viewModel::setSortOption,
                            onViewModeToggle = {
                                val next = if (prefs.viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST
                                viewModel.setViewMode(next)
                            },
                            onOpenImportSheet = { showImportSheet = true },
                            onLinkFolder = launchLinkFolder,
                            onPickVideos = launchPickVideos,
                            onPlayVideo = { queue, video ->
                                viewModel.playQueue(queue, video.uri, sourceLabel = "Library")
                            },
                            onVideoMoreClick = { videoForActions = it },
                            modifier = contentModifier,
                        )

                        AppTab.FOLDERS -> FoldersScreen(
                            folderSummaries = folderSummaries,
                            allVideos = allVideos,
                            onLinkFolder = launchLinkFolder,
                            onRescanAll = viewModel::rescanAllFolders,
                            onRescanFolder = viewModel::rescanFolder,
                            onUnlinkFolder = viewModel::unlinkFolder,
                            onPlayQueue = { queue, startUri, label ->
                                viewModel.playQueue(queue, startUri, sourceLabel = label)
                            },
                            onVideoMoreClick = { videoForActions = it },
                            modifier = contentModifier,
                        )

                        AppTab.PLAYLISTS -> PlaylistsScreen(
                            playlistsWithVideos = playlistsWithVideos,
                            observeCrossRefs = viewModel::observePlaylistCrossRefs,
                            onCreatePlaylist = { viewModel.createPlaylist(it) },
                            onRenamePlaylist = viewModel::renamePlaylist,
                            onDeletePlaylist = viewModel::deletePlaylist,
                            onRemoveVideoFromPlaylist = viewModel::removeVideoFromPlaylist,
                            onReorderPlaylist = viewModel::movePlaylistItem,
                            onPlayQueue = { queue, startUri, label ->
                                viewModel.playQueue(queue, startUri, sourceLabel = label)
                            },
                            modifier = contentModifier,
                        )

                        AppTab.SETTINGS -> SettingsScreen(
                            preferences = prefs,
                            thumbnailCacheSizeBytes = thumbnailCacheSize,
                            onThemeModeChange = viewModel::setThemeMode,
                            onDefaultSpeedChange = viewModel::setDefaultSpeed,
                            onDoubleTapSeekChange = viewModel::setDoubleTapSeek,
                            onResumeBehaviorChange = viewModel::setResumeBehavior,
                            onAutoPlayNextChange = viewModel::setAutoPlayNext,
                            onPipOnLeaveChange = viewModel::setPipOnLeave,
                            onKeepScreenOnChange = viewModel::setKeepScreenOn,
                            onSubtitleSizeChange = viewModel::setSubtitleSize,
                            onSubtitleBgChange = viewModel::setSubtitleBg,
                            onClearHistory = viewModel::clearWatchHistory,
                            onClearCache = viewModel::clearThumbnailCache,
                            modifier = contentModifier,
                        )
                    }
                }
            }
        }
    }

    // Shared Sheets & Dialogs
    if (showImportSheet) {
        ImportMediaSheet(
            onDismiss = { showImportSheet = false },
            onLinkFolder = launchLinkFolder,
            onPickVideos = launchPickVideos,
            onOpenFile = launchOpenFiles,
        )
    }

    videoForActions?.let { video ->
        VideoActionsSheet(
            video = video,
            onDismiss = { videoForActions = null },
            onPlay = { viewModel.playQueue(allVideos, video.uri, "Library") },
            onPlayFromStart = {
                viewModel.playQueue(allVideos, video.uri, "Library", forceStartFromBeginning = true)
            },
            onToggleFavorite = { viewModel.toggleFavorite(video) },
            onToggleWatched = { viewModel.markWatched(video, !video.isWatched) },
            onAddToPlaylist = { videoForPlaylist = video },
            onShowInfo = { videoForInfo = video },
            onRename = { videoForRename = video },
            onRemove = { viewModel.removeVideo(video) },
        )
    }

    videoForRename?.let { video ->
        RenameDialog(
            title = "Rename Video",
            initialValue = video.displayTitle,
            onDismiss = { videoForRename = null },
            onConfirm = { newTitle -> viewModel.renameVideo(video, newTitle) },
        )
    }

    videoForPlaylist?.let { video ->
        AddToPlaylistDialog(
            playlists = allPlaylists,
            onSelectPlaylist = { pl -> viewModel.addVideoToPlaylist(pl, video.uri) },
            onCreateAndAdd = { name -> viewModel.createPlaylist(name, addVideoUri = video.uri) },
            onDismiss = { videoForPlaylist = null },
        )
    }

    videoForInfo?.let { video ->
        VideoInfoDialog(
            video = video,
            onDismiss = { videoForInfo = null },
        )
    }
}
