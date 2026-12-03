/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.settings

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.metrolist.music.R
import com.metrolist.music.BuildConfig
import com.metrolist.music.ui.theme.SpotifyColors
import com.metrolist.music.utils.ReleaseInfo
import com.metrolist.music.utils.Updater

private val markdownImageRegex = Regex("!\\[([^\\]]*)\\]\\(([^)\\s]+)\\)")
private val markdownInlineTokenRegex = Regex(
    """\[([^\]]+)\]\((https?://[^)\s]+)\)|`([^`]+)`|\*\*([^*]+)\*\*|__([^_]+)__|(?<!\*)\*([^*]+)\*(?!\*)|(?<![\w])(@[a-zA-Z0-9_-]+)|(https?://[^\s)>]+)"""
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChangelogScreen(
    onDismiss: () -> Unit
) {
    var releases by remember { mutableStateOf<List<ReleaseInfo>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    val uriHandler = LocalUriHandler.current

    LaunchedEffect(Unit) {
        Updater.getAllReleases().onSuccess { allReleases ->
            releases = allReleases.filter { release ->
                Updater.compareVersions(BuildConfig.BASE_VERSION_NAME, release.tagName) >= 0
            }
            isLoading = false
        }.onFailure {
            isLoading = false
        }
    }

    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)

    val showFab by remember {
        derivedStateOf { sheetState.targetValue != SheetValue.Hidden }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SpotifyColors.SurfaceCard,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = SpotifyColors.Outline) }
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                item {
                    Text(
                        text = stringResource(R.string.changelog),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
                }

                item {
                    HorizontalDivider(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        color = SpotifyColors.Divider,
                    )
                }

                if (isLoading) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                } else if (releases.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                            Text(text = stringResource(R.string.changelog_empty))
                        }
                    }
                } else {
                    items(releases) { release ->
                        ReleaseItem(release)
                    }
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = showFab,
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
            ) {
                val githubReleasesUrl = "https://github.com/amorish/Melody/releases"
                ExtendedFloatingActionButton(
                    onClick = { uriHandler.openUri(githubReleasesUrl) },
                    icon = { Icon(painterResource(R.drawable.github), contentDescription = null, modifier = Modifier.size(24.dp)) },
                    text = { Text(stringResource(R.string.view_on_github), fontWeight = FontWeight.Bold) },
                    shape = CircleShape,
                    containerColor = SpotifyColors.SurfaceCard,
                    contentColor = Color.White
                )
            }
        }
    }
}

@Composable
fun ReleaseItem(release: ReleaseInfo) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = SpotifyColors.SurfaceElevated,
                shape = CircleShape
            ) {
                Text(
                    text = release.tagName,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = SpotifyColors.Green
                )
            }

            Text(
                text = release.releaseDate.split("T").firstOrNull() ?: "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = SpotifyColors.SurfaceCard
            ),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                MarkdownText(release.description)
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
fun MarkdownText(text: String) {
    // Rejoin multi-line markdown image/link brackets such as `![Melody\nBanner](https://...)`
    val normalizedText = remember(text) {
        text.replace(Regex("(!\\[[^\\]]*)\\r?\\n([^\\]]*\\])")) { m ->
            "${m.groupValues[1]} ${m.groupValues[2]}"
        }
    }
    val lines = remember(normalizedText) { normalizedText.split("\n") }
    val uriHandler = LocalUriHandler.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        lines.filter { it.isNotBlank() }.forEach { line ->
            val trimmedLine = line.trim()

            when {
                trimmedLine == "---" || trimmedLine == "***" || trimmedLine == "___" -> {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }

                markdownImageRegex.matches(trimmedLine) -> {
                    val match = markdownImageRegex.matchEntire(trimmedLine)
                    val altText = match?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
                    val imageUrl = match?.groupValues?.getOrNull(2).orEmpty()
                    if (imageUrl.isNotBlank()) {
                        AsyncImage(
                            model = imageUrl,
                            contentDescription = altText,
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SpotifyColors.SurfaceElevated),
                        )
                    }
                }

                trimmedLine.startsWith("#") -> {
                    val level = trimmedLine.takeWhile { it == '#' }.length
                    val headerRaw = trimmedLine.substring(level).trim()
                    Text(
                        text = buildMarkdownAnnotatedString(headerRaw, linkColor = SpotifyColors.Green),
                        style = when (level) {
                            1 -> MaterialTheme.typography.headlineSmall
                            2 -> MaterialTheme.typography.titleLarge
                            else -> MaterialTheme.typography.titleMedium
                        },
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 2.dp),
                    )
                }

                else -> {
                    val isListItem = trimmedLine.startsWith("- ") || trimmedLine.startsWith("* ")
                    val contentText = if (isListItem) {
                        trimmedLine.substring(2).trim()
                    } else {
                        trimmedLine
                    }

                    // Render embedded images if mixed on the same line, then any remaining text
                    val imagesInLine = markdownImageRegex.findAll(contentText).toList()
                    val textWithoutImages = if (imagesInLine.isNotEmpty()) {
                        markdownImageRegex.replace(contentText, "").trim()
                    } else {
                        contentText
                    }

                    imagesInLine.forEach { imgMatch ->
                        val altText = imgMatch.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() }
                        val imageUrl = imgMatch.groupValues.getOrNull(2).orEmpty()
                        if (imageUrl.isNotBlank()) {
                            AsyncImage(
                                model = imageUrl,
                                contentDescription = altText,
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SpotifyColors.SurfaceElevated),
                            )
                        }
                    }

                    if (textWithoutImages.isNotEmpty()) {
                        val annotatedString = buildMarkdownAnnotatedString(
                            source = textWithoutImages,
                            linkColor = SpotifyColors.Green,
                        )
                        Row(modifier = Modifier.fillMaxWidth()) {
                            if (isListItem) {
                                Text(
                                    text = stringResource(R.string.list_bullet),
                                    modifier = Modifier.padding(end = 8.dp),
                                    color = Color.White.copy(alpha = 0.85f),
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            }
                            ClickableText(
                                text = annotatedString,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = Color.White.copy(alpha = 0.88f),
                                ),
                                onClick = { offset ->
                                    annotatedString.getStringAnnotations(tag = "URL", start = offset, end = offset)
                                        .firstOrNull()?.let { annotation ->
                                            uriHandler.openUri(annotation.item)
                                        }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun buildMarkdownAnnotatedString(
    source: String,
    linkColor: Color,
): AnnotatedString = buildAnnotatedString {
    var lastIndex = 0
    markdownInlineTokenRegex.findAll(source).forEach { result ->
        if (result.range.first > lastIndex) {
            append(source.substring(lastIndex, result.range.first))
        }
        val groups = result.groupValues
        when {
            // [label](url)
            groups[1].isNotEmpty() && groups[2].isNotEmpty() -> {
                pushStringAnnotation(tag = "URL", annotation = groups[2])
                withStyle(
                    SpanStyle(
                        color = linkColor,
                        fontWeight = FontWeight.Medium,
                        textDecoration = TextDecoration.Underline,
                    ),
                ) {
                    append(groups[1])
                }
                pop()
            }
            // `inline code`
            groups[3].isNotEmpty() -> {
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = SpotifyColors.SurfaceElevated,
                        color = Color.White,
                        fontWeight = FontWeight.Medium,
                    ),
                ) {
                    append(" ${groups[3]} ")
                }
            }
            // **bold** or __bold__
            groups[4].isNotEmpty() || groups[5].isNotEmpty() -> {
                val boldText = groups[4].ifEmpty { groups[5] }
                withStyle(
                    SpanStyle(
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    ),
                ) {
                    append(boldText)
                }
            }
            // *italic*
            groups[6].isNotEmpty() -> {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(groups[6])
                }
            }
            // @mention
            groups[7].isNotEmpty() -> {
                val handle = groups[7]
                pushStringAnnotation(tag = "URL", annotation = "https://github.com/${handle.substring(1)}")
                withStyle(
                    SpanStyle(
                        color = linkColor,
                        fontWeight = FontWeight.SemiBold,
                    ),
                ) {
                    append(handle)
                }
                pop()
            }
            // bare https:// URL
            groups[8].isNotEmpty() -> {
                val url = groups[8]
                pushStringAnnotation(tag = "URL", annotation = url)
                withStyle(
                    SpanStyle(
                        color = linkColor,
                        textDecoration = TextDecoration.Underline,
                    ),
                ) {
                    append(url)
                }
                pop()
            }
            else -> append(result.value)
        }
        lastIndex = result.range.last + 1
    }
    if (lastIndex < source.length) {
        append(source.substring(lastIndex))
    }
}
