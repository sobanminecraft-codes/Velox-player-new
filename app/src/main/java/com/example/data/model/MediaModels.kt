package com.example.data.model

import com.example.ui.theme.ThemeMode

enum class SortOption(val label: String) {
    DATE_ADDED_DESC("Recently Added"),
    LAST_PLAYED_DESC("Recently Played"),
    TITLE_ASC("Title A–Z"),
    TITLE_DESC("Title Z–A"),
    DURATION_DESC("Longest First"),
    DURATION_ASC("Shortest First"),
    SIZE_DESC("Largest First"),
}

enum class LibraryFilter(val label: String) {
    ALL("All"),
    CONTINUE("In Progress"),
    UNWATCHED("Unwatched"),
    FAVORITES("Favorites"),
    HD_4K("HD & 4K"),
    HISTORY("History"),
}

enum class ViewMode { LIST, GRID }

enum class ResumeBehavior(val label: String) {
    ASK("Always Ask"),
    AUTO_RESUME("Auto Resume"),
    START_OVER("Start Over"),
}

enum class AspectRatioMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    ZOOM("Zoom"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3"),
}

enum class SubtitleSizeOption(val label: String, val scaleSp: Float) {
    SMALL("Small", 16f),
    MEDIUM("Medium", 20f),
    LARGE("Large", 25f),
    EXTRA_LARGE("XL", 30f),
}

enum class SubtitleBgOption(val label: String) {
    TRANSLUCENT("Soft Box"),
    SOLID("Solid Black"),
    OUTLINE("Outline Only"),
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val viewMode: ViewMode = ViewMode.LIST,
    val sortOption: SortOption = SortOption.DATE_ADDED_DESC,
    val defaultSpeed: Float = 1.0f,
    val doubleTapSeekSeconds: Int = 10,
    val resumeBehavior: ResumeBehavior = ResumeBehavior.ASK,
    val autoPlayNext: Boolean = true,
    val pipOnLeave: Boolean = true,
    val keepScreenOn: Boolean = true,
    val subtitleSize: SubtitleSizeOption = SubtitleSizeOption.MEDIUM,
    val subtitleBg: SubtitleBgOption = SubtitleBgOption.TRANSLUCENT,
)

data class PlaybackRequest(
    val videoUris: List<String>,
    val startIndex: Int = 0,
    val sourceLabel: String = "Library",
    val forceStartFromBeginning: Boolean = false,
)

val PLAYBACK_SPEED_PRESETS = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f)
val SEEK_DURATION_OPTIONS = listOf(5, 10, 15, 30)
val SLEEP_TIMER_MINUTES = listOf(0, 15, 30, 45, 60, -1) // -1 means end of current video
