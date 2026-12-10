package app.reelvocab.feature.media

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken

@androidx.annotation.OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        player.pauseAtEndOfMediaItems = true
        player.addListener(object : Player.Listener {
            private var reverting = false
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (reverting) return
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                    player.repeatMode == Player.REPEAT_MODE_OFF
                ) {
                    val finished = player.previousMediaItemIndex
                    if (finished >= 0) {
                        reverting = true
                        player.pause()
                        player.seekTo(finished, 0L)
                        player.playWhenReady = false
                        reverting = false
                    }
                }
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                    player.repeatMode != Player.REPEAT_MODE_OFF &&
                    !PlayerPreferences.autoPlay(this@PlaybackService)
                ) {
                    player.pause()
                    player.playWhenReady = false
                }
            }
        })
        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(openAppIntent())
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    private fun openAppIntent(): PendingIntent {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
            ?: Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setPackage(packageName)
        return PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    companion object {
        fun sessionToken(context: Context): SessionToken = SessionToken(
            context,
            ComponentName(context, PlaybackService::class.java),
        )
    }
}
