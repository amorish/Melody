/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.metrolist.music.BuildConfig
import com.metrolist.music.R
import com.metrolist.music.constants.EnableSpotifyKey
import com.metrolist.music.constants.SpotifyAccessTokenKey
import com.metrolist.music.constants.SpotifyAvatarUrlKey
import com.metrolist.music.constants.SpotifySpDcKey
import com.metrolist.music.constants.SpotifySpKeyKey
import com.metrolist.music.constants.SpotifyTokenExpiryKey
import com.metrolist.music.constants.SpotifyUserIdKey
import com.metrolist.music.constants.SpotifyUsernameKey
import com.metrolist.music.playback.SpotifyMetadataRegistry
import com.metrolist.music.playback.SpotifyProfileCache
import com.metrolist.music.ui.component.Material3SettingsGroup
import com.metrolist.music.ui.component.Material3SettingsItem
import com.metrolist.music.ui.screens.clearSpotifyCookies
import com.metrolist.music.ui.theme.SpotifyColors
import com.metrolist.music.utils.Updater
import com.metrolist.music.utils.rememberPreference
import com.metrolist.music.utils.safeDataStoreEdit
import com.metrolist.spotify.Spotify
import kotlinx.coroutines.launch

@Composable
fun AccountSettings(
    navController: NavController,
    onClose: () -> Unit,
    latestVersionName: String
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()

    val spotifyAccessToken by rememberPreference(SpotifyAccessTokenKey, "")
    val spotifySpDc by rememberPreference(SpotifySpDcKey, "")
    val spotifyUsername by rememberPreference(SpotifyUsernameKey, "")
    val spotifyUserId by rememberPreference(SpotifyUserIdKey, "")
    val spotifyAvatarUrl by rememberPreference(SpotifyAvatarUrlKey, "")

    val isSpotifyLoggedIn = remember(spotifyAccessToken, spotifySpDc) {
        spotifyAccessToken.isNotEmpty() && spotifySpDc.isNotEmpty()
    }

    Column(
        modifier = Modifier
            .background(SpotifyColors.SurfaceCard)
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(id = R.string.app_name),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(start = 4.dp)
            )
            Spacer(modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) {
                Icon(painterResource(R.drawable.close), contentDescription = null)
            }
        }

        Spacer(Modifier.height(12.dp))

        Material3SettingsGroup(
            items = listOf(
                Material3SettingsItem(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isSpotifyLoggedIn) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(SpotifyColors.SurfaceElevated),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (spotifyAvatarUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = spotifyAvatarUrl,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape),
                                        )
                                    } else {
                                        Icon(
                                            painter = painterResource(R.drawable.spotify),
                                            contentDescription = null,
                                            tint = SpotifyColors.Green,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                            }

                            Text(
                                text = if (isSpotifyLoggedIn) {
                                    spotifyUsername.ifBlank {
                                        spotifyUserId.ifBlank { stringResource(R.string.spotify_account) }
                                    }
                                } else {
                                    stringResource(R.string.spotify_login)
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    icon = if (!isSpotifyLoggedIn) painterResource(R.drawable.spotify) else null,
                    trailingContent = {
                        if (isSpotifyLoggedIn) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        context.safeDataStoreEdit { prefs ->
                                            prefs[SpotifyAccessTokenKey] = ""
                                            prefs[SpotifySpDcKey] = ""
                                            prefs[SpotifySpKeyKey] = ""
                                            prefs[SpotifyTokenExpiryKey] = 0L
                                            prefs[SpotifyUsernameKey] = ""
                                            prefs[SpotifyUserIdKey] = ""
                                            prefs[SpotifyAvatarUrlKey] = ""
                                            prefs[EnableSpotifyKey] = false
                                        }
                                        Spotify.accessToken = null
                                        clearSpotifyCookies()
                                        SpotifyMetadataRegistry.clearAll()
                                        SpotifyProfileCache.clearAllPersisted(context)
                                    }
                                },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = SpotifyColors.SurfaceElevated,
                                    contentColor = SpotifyColors.TextPrimary,
                                ),
                            ) {
                                Text(stringResource(R.string.action_logout))
                            }
                        }
                    },
                    onClick = {
                        onClose()
                        if (isSpotifyLoggedIn) {
                            navController.navigate("settings/integrations/spotify")
                        } else {
                            navController.navigate("settings/spotify/login")
                        }
                    },
                ),
            ),
            useLowContrast = true,
        )

        Spacer(Modifier.height(12.dp))

        Material3SettingsGroup(
            items = buildList {
                add(
                    Material3SettingsItem(
                        title = { Text(stringResource(R.string.integrations)) },
                        icon = painterResource(R.drawable.integration),
                        onClick = {
                            onClose()
                            navController.navigate("settings/integrations")
                        }
                    )
                )
                add(
                    Material3SettingsItem(
                        title = { Text(stringResource(R.string.settings)) },
                        icon = painterResource(R.drawable.settings),
                        showBadge = BuildConfig.UPDATER_AVAILABLE &&
                            latestVersionName != BuildConfig.BASE_VERSION_NAME,
                        onClick = {
                            onClose()
                            navController.navigate("settings")
                        }
                    )
                )

                if (BuildConfig.UPDATER_AVAILABLE && latestVersionName != BuildConfig.BASE_VERSION_NAME) {
                    val releaseInfo = Updater.getCachedLatestRelease()
                    val downloadUrl = releaseInfo?.let { Updater.getDownloadUrlForCurrentVariant(it) }
                    if (downloadUrl != null) {
                        add(
                            Material3SettingsItem(
                                title = { Text(stringResource(R.string.new_version_available)) },
                                description = { Text(latestVersionName) },
                                icon = painterResource(R.drawable.update),
                                showBadge = true,
                                onClick = { uriHandler.openUri(downloadUrl) }
                            )
                        )
                    }
                }
            },
            useLowContrast = true
        )
    }
}
