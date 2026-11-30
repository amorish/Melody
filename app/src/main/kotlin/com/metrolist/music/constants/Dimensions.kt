/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.constants

import androidx.compose.animation.core.Spring
import androidx.compose.ui.unit.Dp
import androidx.compose.animation.core.spring
import androidx.compose.ui.unit.dp

const val CONTENT_TYPE_HEADER = 0
const val CONTENT_TYPE_LIST = 1
const val CONTENT_TYPE_SONG = 2
const val CONTENT_TYPE_ARTIST = 3
const val CONTENT_TYPE_ALBUM = 4
const val CONTENT_TYPE_PLAYLIST = 5

val NavigationBarHeight = 64.dp
val SlimNavBarHeight = 56.dp
val MiniPlayerHeight = 56.dp
val MinMiniPlayerHeight = 16.dp
val MiniPlayerBottomSpacing = 6.dp // Space between MiniPlayer and NavigationBar
val QueuePeekHeight = 56.dp
val AppBarHeight = 56.dp

val ListItemHeight = 64.dp
val LibraryListItemHeight = 76.dp
val SuggestionItemHeight = 56.dp
val SearchFilterHeight = 48.dp
val ListThumbnailSize = 52.dp
val LibraryListThumbnailSize = 64.dp
val SmallGridThumbnailHeight = 112.dp
val GridThumbnailHeight = 152.dp
val AlbumThumbnailSize = 144.dp

val ThumbnailCornerRadius = 4.dp

val PlayerHorizontalPadding = 24.dp

val NavigationBarAnimationSpec = spring<Dp>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMediumLow
)

val BottomSheetAnimationSpec = spring<Dp>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMediumLow
)

val BottomSheetSoftAnimationSpec = spring<Dp>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessLow
)
