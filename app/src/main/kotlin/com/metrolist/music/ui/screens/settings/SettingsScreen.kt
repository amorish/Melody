/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.navigation.NavController
import com.metrolist.music.BuildConfig
import com.metrolist.music.LocalPlayerAwareWindowInsets
import com.metrolist.music.R
import com.metrolist.music.constants.HideListenTogetherKey
import com.metrolist.music.ui.component.IconButton
import com.metrolist.music.ui.component.Material3SettingsGroup
import com.metrolist.music.ui.component.Material3SettingsItem
import com.metrolist.music.ui.component.ReleaseNotesCard
import com.metrolist.music.ui.utils.backToMain
import com.metrolist.music.utils.Updater
import com.metrolist.music.utils.rememberPreference
import androidx.compose.runtime.remember

private data class SettingsSearchEntry(
    val title: String,
    val description: String,
    val route: String,
    val iconRes: Int,
    val keywords: String = "",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    navController: NavController,
    latestVersionName: String,
) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val isAndroid12OrLater = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val hasAndroidAuto = remember {
        try {
            context.packageManager.getPackageInfo(
                "com.google.android.projection.gearhead", 0
            )
            true
        } catch (e: Exception) {
            false
        }
    }

    var isSearching by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val searchFocusRequester = remember { FocusRequester() }

    LaunchedEffect(isSearching) {
        if (isSearching) {
            searchFocusRequester.requestFocus()
        }
    }

    BackHandler(enabled = isSearching) {
        isSearching = false
        searchQuery = ""
    }

    val appearanceLabel = stringResource(R.string.appearance)
    val playerLabel = stringResource(R.string.player_and_audio)
    val contentLabel = stringResource(R.string.content)
    val aiLabel = stringResource(R.string.ai_lyrics_translation)
    val privacyLabel = stringResource(R.string.privacy)
    val storageLabel = stringResource(R.string.storage)
    val backupLabel = stringResource(R.string.backup_restore)
    val updaterLabel = stringResource(R.string.updater)
    val aboutLabel = stringResource(R.string.about)
    val androidAutoLabel = stringResource(R.string.android_auto)
    val shuffleHomeLabel = stringResource(R.string.show_play_random_button)
    val shuffleHomeDesc = stringResource(R.string.show_play_random_button_desc)
    val autoDownloadLabel = stringResource(R.string.auto_download_on_like)
    val autoDownloadDesc = stringResource(R.string.auto_download_on_like_desc)
    val randomizeHomeLabel = stringResource(R.string.randomize_home_order)
    val integrationsLabel = stringResource(R.string.integrations)
    val spotifyLoginLabel = stringResource(R.string.spotify_login)
    val lyricsLabel = stringResource(R.string.lyrics)
    val audioQualityLabel = stringResource(R.string.audio_quality)
    val sponsorBlockLabel = stringResource(R.string.sponsorblock)
    val darkThemeLabel = stringResource(R.string.dark_theme)
    val pureBlackLabel = stringResource(R.string.pure_black)
    val removeListenTogetherLabel = stringResource(R.string.remove_listen_together)
    val removeListenTogetherDesc = stringResource(R.string.remove_listen_together_desc)
    val listenTogetherLabel = stringResource(R.string.listen_together)

    val (hideListenTogether, onHideListenTogetherChange) =
        rememberPreference(
            HideListenTogetherKey,
            defaultValue = false,
        )

    val searchableEntries = remember(
        appearanceLabel,
        playerLabel,
        contentLabel,
        aiLabel,
        privacyLabel,
        storageLabel,
        backupLabel,
        updaterLabel,
        aboutLabel,
        androidAutoLabel,
        shuffleHomeLabel,
        shuffleHomeDesc,
        autoDownloadLabel,
        autoDownloadDesc,
        randomizeHomeLabel,
        integrationsLabel,
        spotifyLoginLabel,
        lyricsLabel,
        audioQualityLabel,
        sponsorBlockLabel,
        darkThemeLabel,
        pureBlackLabel,
        removeListenTogetherLabel,
        removeListenTogetherDesc,
        listenTogetherLabel,
        hideListenTogether,
        hasAndroidAuto,
    ) {
        buildList {
            add(SettingsSearchEntry(appearanceLabel, "$darkThemeLabel • $pureBlackLabel • $lyricsLabel", "settings/appearance", R.drawable.palette, "appearance dark black navbar grid mini player lyrics"))
            add(SettingsSearchEntry(shuffleHomeLabel, shuffleHomeDesc, "settings/appearance", R.drawable.shuffle, "shuffle home random button"))
            add(SettingsSearchEntry(removeListenTogetherLabel, removeListenTogetherDesc, "settings/appearance", R.drawable.group_outlined, "listen together hide remove"))
            if (!hideListenTogether) {
                add(SettingsSearchEntry(listenTogetherLabel, integrationsLabel, "listen_together_from_topbar", R.drawable.group_outlined, "listen together room"))
            }
            add(SettingsSearchEntry(playerLabel, "$audioQualityLabel • $autoDownloadLabel", "settings/player", R.drawable.play, "audio quality crossfade equalizer volume sleep timer queue"))
            add(SettingsSearchEntry(autoDownloadLabel, autoDownloadDesc, "settings/player", R.drawable.download, "download liked songs favorite offline"))
            add(SettingsSearchEntry(sponsorBlockLabel, playerLabel, "settings/player/sponsorblock", R.drawable.fast_forward, "skip sponsor intro outro"))
            add(SettingsSearchEntry(contentLabel, randomizeHomeLabel, "settings/content", R.drawable.language, "language country proxy lyrics provider home order"))
            add(SettingsSearchEntry(aiLabel, contentLabel, "settings/ai", R.drawable.translate, "translate translation openrouter gemini"))
            if (hasAndroidAuto) {
                add(SettingsSearchEntry(androidAutoLabel, contentLabel, "settings/android_auto", R.drawable.ic_android_auto, "car auto"))
            }
            add(SettingsSearchEntry(privacyLabel, "listen history, search history, analytics", "settings/privacy", R.drawable.security, "history incognito screenshot"))
            add(SettingsSearchEntry(storageLabel, "cache, downloads, offline", "settings/storage", R.drawable.storage, "cache clear song image downloads"))
            add(SettingsSearchEntry(backupLabel, "backup, restore, export, import", "settings/backup_restore", R.drawable.restore, "backup restore database csv"))
            add(SettingsSearchEntry(integrationsLabel, "Discord, Last.fm, Spotify", "settings/integrations", R.drawable.integration, "discord lastfm scrobble spotify"))
            add(SettingsSearchEntry("Spotify", "home, search, sync likes, preload, qobuz", "settings/integrations/spotify", R.drawable.spotify, "spotify sync likes preload qobuz"))
            add(SettingsSearchEntry(spotifyLoginLabel, "Spotify", "settings/spotify/login", R.drawable.spotify, "spotify login account sign in"))
            if (BuildConfig.UPDATER_AVAILABLE) {
                add(SettingsSearchEntry(updaterLabel, "check updates", "settings/updater", R.drawable.update, "update version release"))
            }
            add(SettingsSearchEntry(aboutLabel, "version, contributors, licenses", "settings/about", R.drawable.about, "about version license developer"))
        }
    }

    val filteredEntries = remember(searchQuery, searchableEntries) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) emptyList()
        else searchableEntries.filter {
            it.title.lowercase().contains(q) ||
                it.description.lowercase().contains(q) ||
                it.keywords.lowercase().contains(q)
        }
    }

    Column(
        Modifier
            .windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(
            Modifier.windowInsetsPadding(
                LocalPlayerAwareWindowInsets.current.only(
                    WindowInsetsSides.Top
                )
            )
        )

        if (isSearching && searchQuery.isNotBlank()) {
            if (filteredEntries.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_settings_found),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp),
                )
            } else {
                Material3SettingsGroup(
                    items = filteredEntries.map { entry ->
                        Material3SettingsItem(
                            icon = painterResource(entry.iconRes),
                            title = { Text(entry.title) },
                            description = { Text(entry.description) },
                            onClick = { navController.navigate(entry.route) },
                        )
                    }
                )
            }
        } else {

        Material3SettingsGroup(
            items = buildList {
                add(
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.palette),
                        title = { Text(stringResource(R.string.appearance)) },
                        description = {
                            Text("${stringResource(R.string.dark_theme)} • ${stringResource(R.string.lyrics)}")
                        },
                        onClick = { navController.navigate("settings/appearance") }
                    )
                )
                add(
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.play),
                        title = { Text(stringResource(R.string.player_and_audio)) },
                        description = {
                            Text("${stringResource(R.string.audio_quality)} • ${stringResource(R.string.lyrics)}")
                        },
                        onClick = { navController.navigate("settings/player") }
                    )
                )
                add(
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.language),
                        title = { Text(stringResource(R.string.content)) },
                        description = {
                            Text("${stringResource(R.string.spotify_integration)} • ${stringResource(R.string.hide_explicit)}")
                        },
                        onClick = { navController.navigate("settings/content") }
                    )
                )
                add(
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.translate),
                        title = { Text(stringResource(R.string.ai_lyrics_translation)) },
                        description = { Text(stringResource(R.string.lyrics)) },
                        onClick = { navController.navigate("settings/ai") }
                    )
                )
                if (hasAndroidAuto) {
                    add(
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.ic_android_auto),
                            title = { Text(stringResource(R.string.android_auto)) },
                            onClick = { navController.navigate("settings/android_auto") }
                        )
                    )
                }
                add(
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.security),
                        title = { Text(stringResource(R.string.privacy)) },
                        description = {
                            Text("${stringResource(R.string.listen_history)} • ${stringResource(R.string.crash_reporting)}")
                        },
                        onClick = { navController.navigate("settings/privacy") }
                    )
                )
                add(
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.storage),
                        title = { Text(stringResource(R.string.storage)) },
                        description = {
                            Text("${stringResource(R.string.cache)} • ${stringResource(R.string.action_download)}")
                        },
                        onClick = { navController.navigate("settings/storage") }
                    )
                )
                add(
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.restore),
                        title = { Text(stringResource(R.string.backup_restore)) },
                        description = { Text(stringResource(R.string.restore)) },
                        onClick = { navController.navigate("settings/backup_restore") }
                    )
                )
                if (isAndroid12OrLater) {
                    add(
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.link),
                            title = { Text(stringResource(R.string.default_links)) },
                            onClick = {
                                try {
                                    val intent = Intent(
                                        Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS,
                                        "package:${context.packageName}".toUri()
                                    )
                                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    when (e) {
                                        is ActivityNotFoundException -> {
                                            Toast.makeText(
                                                context,
                                                R.string.open_app_settings_error,
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }

                                        is SecurityException -> {
                                            Toast.makeText(
                                                context,
                                                R.string.open_app_settings_error,
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }

                                        else -> {
                                            Toast.makeText(
                                                context,
                                                R.string.open_app_settings_error,
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    }
                                }
                            }
                        )
                    )
                }
                if (BuildConfig.UPDATER_AVAILABLE) {
                    add(
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.update),
                            title = { Text(stringResource(R.string.updater)) },
                            onClick = { navController.navigate("settings/updater") }
                        )
                    )
                }
                val showChangelog = com.metrolist.music.LocalChangelogState.current
                add(
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.newspaper),
                        title = { Text(stringResource(R.string.changelog)) },
                        description = { Text("v${BuildConfig.VERSION_NAME}") },
                        onClick = { showChangelog.value = true }
                    )
                )
                add(
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.about),
                        title = { Text(stringResource(R.string.about)) },
                        description = {
                            Text("v${BuildConfig.VERSION_NAME} • ${stringResource(R.string.credits_license_name)}")
                        },
                        onClick = { navController.navigate("settings/about") }
                    )
                )
                if (BuildConfig.UPDATER_AVAILABLE && latestVersionName != BuildConfig.BASE_VERSION_NAME) {
                    val releaseInfo = Updater.getCachedLatestRelease()
                    val downloadUrl = releaseInfo?.let { Updater.getDownloadUrlForCurrentVariant(it) }

                    if (downloadUrl != null) {
                        add(
                            Material3SettingsItem(
                                icon = painterResource(R.drawable.update),
                                title = { 
                                    Text(
                                        text = stringResource(R.string.new_version_available),
                                    )
                                },
                                description = {
                                    Text(
                                        text = latestVersionName,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                showBadge = true,
                                onClick = { uriHandler.openUri(downloadUrl) }
                            )
                        )
                    }
                }
            }
        )
        Spacer(modifier = Modifier.height(16.dp))
        Material3SettingsGroup(
            title = stringResource(R.string.integrations),
            items = buildList {
                add(
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.integration),
                        title = { Text(stringResource(R.string.integrations)) },
                        description = { Text("Discord, Last.fm, Spotify") },
                        onClick = { navController.navigate("settings/integrations") },
                    )
                )
                if (!hideListenTogether) {
                    add(
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.group_outlined),
                            title = { Text(stringResource(R.string.listen_together)) },
                            description = { Text(stringResource(R.string.listen_together_settings_desc)) },
                            onClick = { navController.navigate("listen_together_from_topbar") },
                        )
                    )
                }
                add(
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.group_outlined),
                        title = { Text(stringResource(R.string.remove_listen_together)) },
                        description = { Text(stringResource(R.string.remove_listen_together_desc)) },
                        trailingContent = {
                            Switch(
                                checked = hideListenTogether,
                                onCheckedChange = onHideListenTogetherChange,
                                thumbContent = {
                                    Icon(
                                        painter = painterResource(
                                            id = if (hideListenTogether) R.drawable.check else R.drawable.close,
                                        ),
                                        contentDescription = null,
                                        modifier = Modifier.size(SwitchDefaults.IconSize),
                                    )
                                },
                            )
                        },
                        onClick = { onHideListenTogetherChange(!hideListenTogether) },
                    )
                )
            }
        )
        if (BuildConfig.UPDATER_AVAILABLE && latestVersionName != BuildConfig.BASE_VERSION_NAME) {
            Spacer(modifier = Modifier.height(16.dp))
            ReleaseNotesCard()
        }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    TopAppBar(
        title = {
            if (isSearching) {
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(searchFocusRequester),
                    decorationBox = { innerTextField ->
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_settings),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        innerTextField()
                    },
                )
            } else {
                Text(stringResource(R.string.settings))
            }
        },
        navigationIcon = {
            IconButton(
                onClick = {
                    if (isSearching) {
                        isSearching = false
                        searchQuery = ""
                    } else {
                        navController.navigateUp()
                    }
                },
                onLongClick = navController::backToMain
            ) {
                Icon(
                    painterResource(R.drawable.arrow_back),
                    contentDescription = null
                )
            }
        },
        actions = {
            if (isSearching) {
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { searchQuery = "" },
                        onLongClick = {},
                    ) {
                        Icon(
                            painterResource(R.drawable.close),
                            contentDescription = null,
                        )
                    }
                }
            } else {
                IconButton(
                    onClick = { isSearching = true },
                    onLongClick = {},
                ) {
                    Icon(
                        painterResource(R.drawable.search),
                        contentDescription = stringResource(R.string.search_settings),
                    )
                }
            }
        },
    )
}
