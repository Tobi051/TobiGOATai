package com.tobigoatai.ui.music

import android.content.Context
import android.content.Intent
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

object PlayerHolder {
    @Volatile var player: ExoPlayer? = null
}

class MusicService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        PlayerHolder.player?.let { session = MediaSession.Builder(this, it).build() }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = PlayerHolder.player
        if (p == null || !p.playWhenReady) stopSelf()
    }

    override fun onDestroy() {
        session?.release()
        session = null
        super.onDestroy()
    }

    companion object {
        fun start(context: Context) {
            try { context.startService(Intent(context, MusicService::class.java)) }
            catch (e: Exception) { android.util.Log.w("MusicService", "start failed", e) }
        }
        fun stop(context: Context) {
            context.stopService(Intent(context, MusicService::class.java))
        }
    }
}
