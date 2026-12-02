/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.content.ContextCompat
import com.metrolist.music.playback.MusicService
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MusicWidgetReceiver : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        triggerRefresh(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        triggerRefresh(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)

        when (intent.action) {
            ACTION_PLAY_PAUSE, ACTION_NEXT, ACTION_PREVIOUS, ACTION_PLAY_TARGET -> {
                val serviceIntent = Intent(context, MusicService::class.java).apply {
                    action = intent.action
                    intent.extras?.let { putExtras(it) }
                }
                try {
                    ContextCompat.startForegroundService(context, serviceIntent)
                } catch (_: Exception) {
                    // Fallback gracefully if system restricts background service start
                }
            }
        }
    }

    private fun triggerRefresh(context: Context) {
        if (MusicService.isRunning) {
            val intent = Intent(context, MusicService::class.java).apply {
                action = ACTION_UPDATE_WIDGET
            }
            try {
                context.startService(intent)
                return
            } catch (_: Exception) {
                // Fall through to offline/idle widget render
            }
        }

        val pendingResult = goAsync()
        val widgetManager = runCatching {
            EntryPointAccessors.fromApplication(
                context.applicationContext,
                WidgetEntryPoint::class.java,
            ).widgetManager()
        }.getOrNull()

        if (widgetManager == null) {
            pendingResult.finish()
            return
        }

        receiverScope.launch {
            try {
                widgetManager.refreshWidgetsFromReceiver()
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        const val ACTION_PLAY_PAUSE = "com.metrolist.music.widget.PLAY_PAUSE"
        const val ACTION_NEXT = "com.metrolist.music.widget.NEXT"
        const val ACTION_PREVIOUS = "com.metrolist.music.widget.PREVIOUS"
        const val ACTION_UPDATE_WIDGET = "com.metrolist.music.widget.UPDATE_WIDGET"
        const val ACTION_PLAY_TARGET = "com.metrolist.music.widget.PLAY_TARGET"

        const val EXTRA_TARGET_TYPE = "extra_target_type"
        const val EXTRA_TARGET_ID = "extra_target_id"
        const val EXTRA_TARGET_TITLE = "extra_target_title"

        const val TARGET_TYPE_SPOTIFY_LIKED = "spotify_liked"
        const val TARGET_TYPE_SPOTIFY_PLAYLIST = "spotify_playlist"
        const val TARGET_TYPE_SPOTIFY_ALBUM = "spotify_album"
        const val TARGET_TYPE_LOCAL = "local"
        const val TARGET_TYPE_ONLINE = "online"
        const val TARGET_TYPE_LIKED = "liked"
        const val TARGET_TYPE_DOWNLOADED = "downloaded"
        const val TARGET_TYPE_TOP = "top"
        const val TARGET_TYPE_ALBUM = "album"
        const val TARGET_TYPE_ARTIST = "artist"
    }
}
