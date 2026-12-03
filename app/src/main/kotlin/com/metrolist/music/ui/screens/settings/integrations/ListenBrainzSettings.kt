/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.settings.integrations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavController
import com.metrolist.listenbrainz.ListenBrainz
import com.metrolist.music.LocalPlayerAwareWindowInsets
import com.metrolist.music.R
import com.metrolist.music.constants.EnableListenBrainzScrobblingKey
import com.metrolist.music.constants.ListenBrainzBaseUrlKey
import com.metrolist.music.constants.ListenBrainzTokenKey
import com.metrolist.music.constants.ListenBrainzUseNowPlayingKey
import com.metrolist.music.constants.ListenBrainzUsernameKey
import com.metrolist.music.ui.component.IconButton
import com.metrolist.music.ui.component.Material3SettingsGroup
import com.metrolist.music.ui.component.Material3SettingsItem
import com.metrolist.music.ui.utils.backToMain
import com.metrolist.music.utils.rememberPreference
import com.metrolist.music.utils.reportException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListenBrainzSettings(
    navController: NavController,
) {
    val coroutineScope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current

    var token by rememberPreference(ListenBrainzTokenKey, "")
    var username by rememberPreference(ListenBrainzUsernameKey, "")
    var baseUrl by rememberPreference(ListenBrainzBaseUrlKey, ListenBrainz.DEFAULT_BASE_URL)
    var scrobblingEnabled by rememberPreference(EnableListenBrainzScrobblingKey, false)
    var useNowPlaying by rememberPreference(ListenBrainzUseNowPlayingKey, false)

    val isLoggedIn = remember(token, username) { token.isNotBlank() && username.isNotBlank() }

    var showLoginDialog by rememberSaveable { mutableStateOf(false) }
    var isLoggingIn by rememberSaveable { mutableStateOf(false) }
    var loginError by rememberSaveable { mutableStateOf<String?>(null) }

    val tokenRequiredError = stringResource(R.string.listenbrainz_token_required)
    val invalidTokenError = stringResource(R.string.listenbrainz_invalid_token)

    if (showLoginDialog) {
        var tempToken by rememberSaveable(token) { mutableStateOf(token) }
        var tempBaseUrl by rememberSaveable(baseUrl) {
            mutableStateOf(baseUrl.ifBlank { ListenBrainz.DEFAULT_BASE_URL })
        }

        AlertDialog(
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = {
                if (!isLoggingIn) {
                    showLoginDialog = false
                    loginError = null
                }
            },
            title = { Text(stringResource(R.string.listenbrainz_integration)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.listenbrainz_token_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(
                        onClick = { uriHandler.openUri("https://listenbrainz.org/settings/") },
                        enabled = !isLoggingIn,
                    ) {
                        Text(stringResource(R.string.listenbrainz_get_token))
                    }
                    OutlinedTextField(
                        value = tempToken,
                        onValueChange = {
                            tempToken = it
                            loginError = null
                        },
                        label = { Text(stringResource(R.string.listenbrainz_token)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        enabled = !isLoggingIn,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = tempBaseUrl,
                        onValueChange = {
                            tempBaseUrl = it
                            loginError = null
                        },
                        label = { Text(stringResource(R.string.listenbrainz_instance_url)) },
                        singleLine = true,
                        enabled = !isLoggingIn,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    loginError?.let { error ->
                        Text(
                            text = error,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }

                    if (isLoggingIn) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = stringResource(R.string.logging_in),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmedToken = tempToken.trim()
                        if (trimmedToken.isEmpty()) {
                            loginError = tokenRequiredError
                            return@TextButton
                        }
                        val normalizedUrl = ListenBrainz.normalizeBaseUrl(tempBaseUrl)
                        isLoggingIn = true
                        loginError = null

                        coroutineScope.launch(Dispatchers.IO) {
                            ListenBrainz.validateToken(trimmedToken, normalizedUrl)
                                .onSuccess { result ->
                                    val resolvedUser = result.userName?.trim().orEmpty()
                                    if (!result.valid || resolvedUser.isEmpty()) {
                                        withContext(Dispatchers.Main) {
                                            isLoggingIn = false
                                            loginError = result.message.takeIf { it.isNotBlank() } ?: invalidTokenError
                                        }
                                        return@onSuccess
                                    }
                                    withContext(Dispatchers.Main) {
                                        token = trimmedToken
                                        username = resolvedUser
                                        baseUrl = normalizedUrl
                                        ListenBrainz.userToken = trimmedToken
                                        ListenBrainz.baseUrl = normalizedUrl
                                        scrobblingEnabled = true
                                        useNowPlaying = true
                                        isLoggingIn = false
                                        showLoginDialog = false
                                        loginError = null
                                    }
                                }
                                .onFailure { exception ->
                                    withContext(Dispatchers.Main) {
                                        isLoggingIn = false
                                        loginError = when (exception) {
                                            is ListenBrainz.ListenBrainzException -> exception.message
                                            else -> "Network error. Please check your connection."
                                        }
                                    }
                                    reportException(exception)
                                }
                        }
                    },
                    enabled = !isLoggingIn,
                ) {
                    Text(stringResource(R.string.login))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        if (!isLoggingIn) {
                            showLoginDialog = false
                            loginError = null
                        }
                    },
                    enabled = !isLoggingIn,
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    Column(
        modifier = Modifier
            .windowInsetsPadding(
                LocalPlayerAwareWindowInsets.current.only(
                    WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                ),
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Spacer(
            Modifier.windowInsetsPadding(
                LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top),
            ),
        )

        Material3SettingsGroup(
            title = stringResource(R.string.account),
            items = listOf(
                Material3SettingsItem(
                    title = {
                        Text(
                            text = if (isLoggedIn) "@$username" else stringResource(R.string.not_logged_in),
                            modifier = Modifier.alpha(if (isLoggedIn) 1f else 0.5f),
                        )
                    },
                    description = if (isLoggedIn) {
                        { Text(baseUrl.ifBlank { ListenBrainz.DEFAULT_BASE_URL }) }
                    } else {
                        { Text(stringResource(R.string.listenbrainz_connect_hint)) }
                    },
                    trailingContent = {
                        if (isLoggedIn) {
                            OutlinedButton(
                                onClick = {
                                    token = ""
                                    username = ""
                                    scrobblingEnabled = false
                                    useNowPlaying = false
                                    ListenBrainz.userToken = null
                                },
                            ) {
                                Text(stringResource(R.string.action_logout))
                            }
                        } else {
                            OutlinedButton(onClick = { showLoginDialog = true }) {
                                Text(stringResource(R.string.action_login))
                            }
                        }
                    },
                    icon = painterResource(R.drawable.listenbrainz),
                ),
            ),
        )

        Spacer(Modifier.height(8.dp))

        Material3SettingsGroup(
            title = stringResource(R.string.options),
            items = listOf(
                Material3SettingsItem(
                    title = { Text(stringResource(R.string.enable_scrobbling)) },
                    trailingContent = {
                        Switch(
                            checked = scrobblingEnabled,
                            onCheckedChange = { scrobblingEnabled = it },
                            enabled = isLoggedIn,
                        )
                    },
                    enabled = isLoggedIn,
                    icon = painterResource(R.drawable.queue_music),
                ),
                Material3SettingsItem(
                    title = { Text(stringResource(R.string.listenbrainz_now_playing)) },
                    trailingContent = {
                        Switch(
                            checked = useNowPlaying,
                            onCheckedChange = { useNowPlaying = it },
                            enabled = isLoggedIn && scrobblingEnabled,
                        )
                    },
                    enabled = isLoggedIn && scrobblingEnabled,
                    icon = painterResource(R.drawable.play),
                ),
            ),
        )

        Spacer(Modifier.height(8.dp))

        ScrobblingConfigurationSection()
    }

    TopAppBar(
        title = { Text(stringResource(R.string.listenbrainz_integration)) },
        navigationIcon = {
            IconButton(
                onClick = navController::navigateUp,
                onLongClick = navController::backToMain,
            ) {
                Icon(
                    painterResource(R.drawable.arrow_back),
                    contentDescription = null,
                )
            }
        },
    )
}
