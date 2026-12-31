package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.BookmarkEntity
import com.example.data.local.FolderEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistVideoCrossRef
import com.example.data.local.PlaylistWithVideos
import com.example.data.local.PreferencesRepository
import com.example.data.local.VideoEntity
import com.example.data.model.LibraryFilter
import com.example.data.model.PlaybackRequest
import com.example.data.model.ResumeBehavior
import com.example.data.model.SortOption
import com.example.data.model.SubtitleBgOption
import com.example.data.model.SubtitleSizeOption
import com.example.data.model.UserPreferences
import com.example.data.model.ViewMode
import com.example.data.repository.FolderSummary
import com.example.data.repository.VideoRepository
import com.example.ui.theme.ThemeMode
import com.example.util.formatFileSize
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
    val allVideos: List<VideoEntity> = emptyList(),
    val filteredVideos: List<VideoEntity> = emptyList(),
    val continueWatching: List<VideoEntity> = emptyList(),
    val activeFilter: LibraryFilter = LibraryFilter.ALL,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val isImporting: Boolean = false,
    val importingMessage: String = "",
    val preferences: UserPreferences = UserPreferences(),
)

class VeloxViewModel(
    val repository: VideoRepository,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val _activeFilter = MutableStateFlow(LibraryFilter.ALL)
    private val _searchQuery = MutableStateFlow("")
    private val _isSearchActive = MutableStateFlow(false)
    private val _isImporting = MutableStateFlow(false)
    private val _importingMessage = MutableStateFlow("")
    private val _thumbnailCacheSize = MutableStateFlow(repository.getThumbnailCacheSizeBytes())
    val thumbnailCacheSize: StateFlow<Long> = _thumbnailCacheSize.asStateFlow()

    private val _activePlayback = MutableStateFlow<PlaybackRequest?>(null)
    val activePlayback: StateFlow<PlaybackRequest?> = _activePlayback.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val allVideos: StateFlow<List<VideoEntity>> = repository.allVideos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folderSummaries: StateFlow<List<FolderSummary>> = repository.folderSummaries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlistsWithVideos: StateFlow<List<PlaylistWithVideos>> = repository.playlistsWithVideos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPlaylists: StateFlow<List<PlaylistEntity>> = repository.allPlaylists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val filterInputs = combine(
        _activeFilter,
        _searchQuery,
        _isSearchActive,
    ) { filter, query, active -> Triple(filter, query, active) }

    private val importInputs = combine(
        _isImporting,
        _importingMessage,
    ) { importing, msg -> importing to msg }

    val libraryState: StateFlow<LibraryUiState> = combine(
        repository.allVideos,
        preferences,
        filterInputs,
        importInputs,
    ) { videos, prefs, filterTriple, importPair ->
        val (filter, query, searchOpen) = filterTriple
        val (importing, importMsg) = importPair
        val continueList = videos
            .filter { it.isInProgress }
            .sortedByDescending { it.lastPlayedMs }
            .take(12)

        val byFilter = when (filter) {
            LibraryFilter.ALL -> videos
            LibraryFilter.CONTINUE -> videos.filter { it.isInProgress }
            LibraryFilter.UNWATCHED -> videos.filter { !it.isWatched && it.lastPositionMs < 3_000L }
            LibraryFilter.FAVORITES -> videos.filter { it.isFavorite }
            LibraryFilter.HD_4K -> videos.filter { maxOf(it.width, it.height) >= 1260 || minOf(it.width, it.height) >= 700 }
            LibraryFilter.HISTORY -> videos.filter { it.lastPlayedMs > 0L }
        }

        val trimmedQuery = query.trim().lowercase()
        val searched = if (trimmedQuery.isEmpty()) {
            byFilter
        } else {
            byFilter.filter {
                it.displayTitle.lowercase().contains(trimmedQuery) ||
                    it.fileName.lowercase().contains(trimmedQuery) ||
                    it.folderName.lowercase().contains(trimmedQuery)
            }
        }

        val sorted = if (filter == LibraryFilter.HISTORY) {
            searched.sortedByDescending { it.lastPlayedMs }
        } else {
            applySort(searched, prefs.sortOption)
        }

        LibraryUiState(
            allVideos = videos,
            filteredVideos = sorted,
            continueWatching = continueList,
            activeFilter = filter,
            searchQuery = query,
            isSearchActive = searchOpen,
            isImporting = importing,
            importingMessage = importMsg,
            preferences = prefs,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibraryUiState())

    private fun applySort(videos: List<VideoEntity>, sort: SortOption): List<VideoEntity> = when (sort) {
        SortOption.DATE_ADDED_DESC -> videos.sortedByDescending { it.dateAddedMs }
        SortOption.LAST_PLAYED_DESC -> videos.sortedByDescending { it.lastPlayedMs }
        SortOption.TITLE_ASC -> videos.sortedBy { it.displayTitle.lowercase() }
        SortOption.TITLE_DESC -> videos.sortedByDescending { it.displayTitle.lowercase() }
        SortOption.DURATION_DESC -> videos.sortedByDescending { it.durationMs }
        SortOption.DURATION_ASC -> videos.sortedBy { it.durationMs }
        SortOption.SIZE_DESC -> videos.sortedByDescending { it.sizeBytes }
    }

    fun observeBookmarks(videoUri: String): Flow<List<BookmarkEntity>> =
        repository.observeBookmarksForVideo(videoUri)

    fun observePlaylistCrossRefs(playlistId: Long): Flow<List<PlaylistVideoCrossRef>> =
        repository.observePlaylistCrossRefs(playlistId)

    // Library controls
    fun setFilter(filter: LibraryFilter) { _activeFilter.value = filter }
    fun setSearchQuery(query: String) { _searchQuery.value = query }
    fun toggleSearch(active: Boolean) {
        _isSearchActive.value = active
        if (!active) _searchQuery.value = ""
    }

    // Media import actions
    fun importVideoUris(uris: List<Uri>, folderName: String = "Imported") {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isImporting.value = true
            _importingMessage.value = "Reading ${uris.size} video${if (uris.size == 1) "" else "s"}…"
            val count = runCatching { repository.importVideos(uris, folderName) }.getOrDefault(0)
            _isImporting.value = false
            _importingMessage.value = ""
            _thumbnailCacheSize.value = repository.getThumbnailCacheSizeBytes()
            emitMessage(if (count > 0) "Added $count video${if (count == 1) "" else "s"} to library" else "No readable videos found")
        }
    }

    fun linkFolder(treeUri: Uri) {
        viewModelScope.launch {
            _isImporting.value = true
            _importingMessage.value = "Scanning folder…"
            val count = runCatching { repository.linkAndScanFolder(treeUri) }.getOrDefault(-1)
            _isImporting.value = false
            _importingMessage.value = ""
            _thumbnailCacheSize.value = repository.getThumbnailCacheSizeBytes()
            emitMessage(
                when {
                    count < 0 -> "Could not access selected folder"
                    count == 0 -> "Folder linked (no videos found yet)"
                    else -> "Linked folder with $count video${if (count == 1) "" else "s"}"
                }
            )
        }
    }

    fun rescanFolder(folder: FolderEntity) {
        viewModelScope.launch {
            _isImporting.value = true
            _importingMessage.value = "Rescanning ${folder.displayName}…"
            val count = runCatching { repository.rescanFolder(folder) }.getOrDefault(-1)
            _isImporting.value = false
            _importingMessage.value = ""
            _thumbnailCacheSize.value = repository.getThumbnailCacheSizeBytes()
            emitMessage(if (count >= 0) "Synced $count video${if (count == 1) "" else "s"} in ${folder.displayName}" else "Unable to rescan folder")
        }
    }

    fun rescanAllFolders() {
        val folders = folderSummaries.value.map { it.folder }
        if (folders.isEmpty()) {
            emitMessage("Link a local folder first")
            return
        }
        viewModelScope.launch {
            _isImporting.value = true
            var total = 0
            folders.forEach { folder ->
                _importingMessage.value = "Scanning ${folder.displayName}…"
                total += runCatching { repository.rescanFolder(folder) }.getOrDefault(0)
            }
            _isImporting.value = false
            _importingMessage.value = ""
            _thumbnailCacheSize.value = repository.getThumbnailCacheSizeBytes()
            emitMessage("Synced $total video${if (total == 1) "" else "s"} across ${folders.size} folder${if (folders.size == 1) "" else "s"}")
        }
    }

    fun unlinkFolder(folder: FolderEntity) {
        viewModelScope.launch {
            repository.unlinkFolder(folder.treeUri, removeVideos = true)
            emitMessage("Unlinked ${folder.displayName}")
        }
    }

    fun openExternalVideoUri(uri: Uri) {
        viewModelScope.launch {
            val video = runCatching { repository.importSingleViewIntent(uri) }.getOrNull()
            if (video != null) {
                playSingle(video.uri, sourceLabel = "Opened")
            } else {
                playSingle(uri.toString(), sourceLabel = "Opened")
            }
        }
    }

    // Playback launching
    fun playQueue(
        videos: List<VideoEntity>,
        startVideoUri: String,
        sourceLabel: String = "Library",
        forceStartFromBeginning: Boolean = false,
    ) {
        val uris = videos.map { it.uri }
        val idx = uris.indexOf(startVideoUri).coerceAtLeast(0)
        _activePlayback.value = PlaybackRequest(
            videoUris = if (uris.isEmpty()) listOf(startVideoUri) else uris,
            startIndex = idx,
            sourceLabel = sourceLabel,
            forceStartFromBeginning = forceStartFromBeginning,
        )
    }

    fun playSingle(uri: String, sourceLabel: String = "Library", forceStartFromBeginning: Boolean = false) {
        _activePlayback.value = PlaybackRequest(
            videoUris = listOf(uri),
            startIndex = 0,
            sourceLabel = sourceLabel,
            forceStartFromBeginning = forceStartFromBeginning,
        )
    }

    fun closePlayer() {
        _activePlayback.value = null
    }

    // Video mutations
    fun toggleFavorite(video: VideoEntity) {
        viewModelScope.launch {
            repository.toggleFavorite(video)
            emitMessage(if (!video.isFavorite) "Added to Favorites" else "Removed from Favorites")
        }
    }

    fun renameVideo(video: VideoEntity, newTitle: String) {
        viewModelScope.launch {
            repository.renameVideo(video.uri, newTitle)
            emitMessage("Renamed video")
        }
    }

    fun markWatched(video: VideoEntity, watched: Boolean) {
        viewModelScope.launch {
            repository.markWatched(video.uri, watched)
            emitMessage(if (watched) "Marked as watched" else "Marked as unwatched")
        }
    }

    fun removeVideo(video: VideoEntity) {
        viewModelScope.launch {
            repository.removeVideo(video.uri)
            emitMessage("Removed from library")
        }
    }

    // Playlist mutations
    fun createPlaylist(name: String, addVideoUri: String? = null) {
        viewModelScope.launch {
            val id = repository.createPlaylist(name)
            if (id > 0L && addVideoUri != null) {
                repository.addVideoToPlaylist(id, addVideoUri)
                emitMessage("Created \"$name\" and added video")
            } else if (id > 0L) {
                emitMessage("Created playlist \"$name\"")
            }
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch {
            repository.renamePlaylist(playlistId, newName)
            emitMessage("Renamed playlist")
        }
    }

    fun deletePlaylist(playlist: PlaylistEntity) {
        viewModelScope.launch {
            repository.deletePlaylist(playlist.id)
            emitMessage("Deleted \"${playlist.name}\"")
        }
    }

    fun addVideoToPlaylist(playlist: PlaylistEntity, videoUri: String) {
        viewModelScope.launch {
            repository.addVideoToPlaylist(playlist.id, videoUri)
            emitMessage("Added to \"${playlist.name}\"")
        }
    }

    fun removeVideoFromPlaylist(playlistId: Long, videoUri: String) {
        viewModelScope.launch {
            repository.removeVideoFromPlaylist(playlistId, videoUri)
            emitMessage("Removed from playlist")
        }
    }

    fun movePlaylistItem(playlistId: Long, orderedUris: List<String>, fromIndex: Int, toIndex: Int) {
        if (toIndex !in orderedUris.indices || fromIndex !in orderedUris.indices) return
        val mutable = orderedUris.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        viewModelScope.launch {
            repository.swapPlaylistOrder(playlistId, mutable)
        }
    }

    // Settings mutations
    fun setThemeMode(mode: ThemeMode) { viewModelScope.launch { preferencesRepository.setThemeMode(mode) } }
    fun setViewMode(mode: ViewMode) { viewModelScope.launch { preferencesRepository.setViewMode(mode) } }
    fun setSortOption(option: SortOption) { viewModelScope.launch { preferencesRepository.setSortOption(option) } }
    fun setDefaultSpeed(speed: Float) { viewModelScope.launch { preferencesRepository.setDefaultSpeed(speed) } }
    fun setDoubleTapSeek(seconds: Int) { viewModelScope.launch { preferencesRepository.setDoubleTapSeekSeconds(seconds) } }
    fun setResumeBehavior(behavior: ResumeBehavior) { viewModelScope.launch { preferencesRepository.setResumeBehavior(behavior) } }
    fun setAutoPlayNext(enabled: Boolean) { viewModelScope.launch { preferencesRepository.setAutoPlayNext(enabled) } }
    fun setPipOnLeave(enabled: Boolean) { viewModelScope.launch { preferencesRepository.setPipOnLeave(enabled) } }
    fun setKeepScreenOn(enabled: Boolean) { viewModelScope.launch { preferencesRepository.setKeepScreenOn(enabled) } }
    fun setSubtitleSize(size: SubtitleSizeOption) { viewModelScope.launch { preferencesRepository.setSubtitleSize(size) } }
    fun setSubtitleBg(bg: SubtitleBgOption) { viewModelScope.launch { preferencesRepository.setSubtitleBg(bg) } }

    fun clearWatchHistory() {
        viewModelScope.launch {
            repository.clearWatchHistory()
            emitMessage("Watch history cleared")
        }
    }

    fun clearThumbnailCache() {
        viewModelScope.launch {
            val freed = repository.clearThumbnailCache()
            _thumbnailCacheSize.value = repository.getThumbnailCacheSizeBytes()
            emitMessage("Cleared ${formatFileSize(freed)} of cached thumbnails")
        }
    }

    fun emitMessage(msg: String) {
        _snackbarEvents.tryEmit(msg)
    }

    class Factory(
        private val repository: VideoRepository,
        private val preferencesRepository: PreferencesRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return VeloxViewModel(repository, preferencesRepository) as T
        }
    }
}
