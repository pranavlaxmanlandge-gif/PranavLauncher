package com.pranav.launcher.service

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import androidx.compose.ui.graphics.asImageBitmap
import com.pranav.launcher.data.MediaPlaybackState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tracks active media sessions via MediaSessionManager (authorized through Notification Access).
 * Displays the home screen mini-widget smoothly ONLY when media is actively playing.
 */
class MediaControllerMonitor(private val context: Context) {

    private val sessionManager =
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
    private val listenerComponent = ComponentName(context, PranavNotificationListenerService::class.java)

    private var activeController: MediaController? = null
    private var lastArtKey: String? = null
    private var cachedArtBitmap: androidx.compose.ui.graphics.ImageBitmap? = null

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        attachToBestController(controllers.orEmpty())
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            emitCurrentState()
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            emitCurrentState()
        }

        override fun onSessionDestroyed() {
            refreshSessions()
        }
    }

    fun start() {
        runCatching {
            sessionManager?.addOnActiveSessionsChangedListener(sessionsListener, listenerComponent)
            refreshSessions()
        }.onFailure {
            _playbackState.value = MediaPlaybackState(isPlaying = false)
        }
    }

    fun stop() {
        runCatching {
            sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener)
            activeController?.unregisterCallback(controllerCallback)
            activeController = null
        }
    }

    fun refreshSessions() {
        val controllers = runCatching {
            sessionManager?.getActiveSessions(listenerComponent)
        }.getOrNull().orEmpty()
        attachToBestController(controllers)
    }

    private fun attachToBestController(controllers: List<MediaController>) {
        val best = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_BUFFERING
        }

        if (best?.sessionToken != activeController?.sessionToken) {
            runCatching { activeController?.unregisterCallback(controllerCallback) }
            activeController = best
            runCatching { activeController?.registerCallback(controllerCallback) }
        }
        emitCurrentState()
    }

    private fun emitCurrentState() {
        val controller = activeController
        val state = controller?.playbackState?.state
        val isActivePlaying = state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
        if (controller == null || !isActivePlaying) {
            _playbackState.value = MediaPlaybackState(isPlaying = false)
            return
        }

        val metadata = controller.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: ""
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: ""
        val pkg = controller.packageName.orEmpty()
        val appLabel = runCatching {
            val ai = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getApplicationInfo(pkg, 0)
            }
            context.packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(pkg)

        val artKey = "$pkg|$title|$artist"
        if (artKey != lastArtKey) {
            lastArtKey = artKey
            val rawArt = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            cachedArtBitmap = rawArt?.let { bmp ->
                runCatching {
                    val scaled = Bitmap.createScaledBitmap(bmp, 96, 96, true)
                    scaled.asImageBitmap()
                }.getOrNull()
            }
        }

        _playbackState.value = MediaPlaybackState(
            isPlaying = true,
            packageName = pkg,
            appLabel = appLabel,
            title = title.ifBlank { "Playing" },
            artist = artist.ifBlank { appLabel },
            albumArt = cachedArtBitmap
        )
    }

    fun togglePlayPause() {
        val controller = activeController ?: return
        val state = controller.playbackState?.state
        runCatching {
            if (state == PlaybackState.STATE_PLAYING) {
                controller.transportControls.pause()
            } else {
                controller.transportControls.play()
            }
        }
    }

    fun skipNext() {
        runCatching { activeController?.transportControls?.skipToNext() }
    }

    fun skipPrevious() {
        runCatching { activeController?.transportControls?.skipToPrevious() }
    }

    fun openActivePlayer() {
        val controller = activeController ?: return
        val sessionActivity = controller.sessionActivity
        if (sessionActivity != null) {
            val sent = runCatching { sessionActivity.send(); true }.getOrDefault(false)
            if (sent) return
        }
        val pkg = controller.packageName ?: return
        runCatching {
            val launch = context.packageManager.getLaunchIntentForPackage(pkg) ?: return
            context.startActivity(launch)
        }
    }

    companion object {
        private val _playbackState = MutableStateFlow(MediaPlaybackState(isPlaying = false))
        val playbackState: StateFlow<MediaPlaybackState> = _playbackState.asStateFlow()

        @Volatile
        var activeInstance: MediaControllerMonitor? = null
    }
}
