package id.hpdealfinder.music

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Metadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.SilenceMediaSource
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.extractor.metadata.icy.IcyInfo
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import id.hpdealfinder.MainActivity
import id.hpdealfinder.R
import id.hpdealfinder.music.audio.MusicAudio
import id.hpdealfinder.music.audio.MusicRenderersFactory
import id.hpdealfinder.music.audio.SleepMode
import id.hpdealfinder.music.audio.SleepTimer
import id.hpdealfinder.music.audio.SoundProcessor
import id.hpdealfinder.music.audio.SoundSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Satu-satunya pemilik ExoPlayer untuk musik. UI hanya mengendalikannya lewat MediaController
 * ([MusicPlayer]), jadi scroll, pindah tab, recomposition, membuka aplikasi lain, atau mengunci layar
 * tidak menghentikan lagu. Kontrol otomatis muncul di notifikasi dan layar kunci (Media3).
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val sound = SoundProcessor()

    override fun onCreate() {
        super.onCreate()
        MusicAudio.load(this)
        val player = ExoPlayer.Builder(this, MusicRenderersFactory(this, sound, MusicAudio.tap), MusicMediaSourceFactory(this))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true
            )
            // Headset/Bluetooth dicabut → jeda otomatis.
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        val openApp = PendingIntent.getActivity(
            this,
            REQUEST_OPEN_APP,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        session = MediaSession.Builder(this, player)
            .setSessionActivity(openApp)
            .build()
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build().apply {
                setSmallIcon(R.drawable.ic_stat_mallhunt)
            }
        )

        player.addListener(object : Player.Listener {
            private var pausedAtMs = 0L
            private var reconnectedAtMs = 0L

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val streaming = kindOf(player).let { it == AudioKind.RADIO || it == AudioKind.STREAM }
                // Streaming dengan layar mati: Wi-Fi ikut dijaga tetap hidup.
                player.setWakeMode(if (streaming) C.WAKE_MODE_NETWORK else C.WAKE_MODE_LOCAL)
                applySound(player, MusicAudio.settings.value)
                updatePauseAtEnd(player)
            }

            override fun onMetadata(metadata: Metadata) = showStreamTitle(player, metadata)

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                val now = SystemClock.elapsedRealtime()
                val radio = kindOf(player) == AudioKind.RADIO
                if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) {
                    // Siaran tidak punya akhir: server radio memutus sambungan, jadi sambungkan lagi (tidak terus-menerus).
                    if (radio && now - reconnectedAtMs > 5_000L) {
                        reconnectedAtMs = now
                        player.seekToDefaultPosition()
                        player.play()
                    } else SleepTimer.cancel()
                } else if (radio && !playWhenReady) {
                    pausedAtMs = now
                } else if (radio && pausedAtMs > 0L) {
                    // Lanjut setelah dijeda: kembali ke siaran langsung, bukan sisa rekaman beberapa menit lalu.
                    if (now - pausedAtMs > 3_000L) player.seekToDefaultPosition()
                    pausedAtMs = 0L
                }
            }
        })
        scope.launch { MusicAudio.settings.collect { applySound(player, it) } }
        scope.launch { SleepTimer.mode.collectLatest { runSleepTimer(player, it) } }
    }

    private fun kindOf(player: Player): AudioKind? = player.currentMediaItem?.let { MusicPlayer.trackOf(it) }?.audioKind

    private fun applySound(player: ExoPlayer, s: SoundSettings) {
        val kind = kindOf(player)
        val endless = kind?.endless == true
        sound.eq = s.eq
        sound.ambient = if (kind == AudioKind.AMBIENT || s.ambientOverMusic) s.levels() else SoundProcessor.NO_AMBIENT
        // Siaran langsung tidak bisa dipercepat: datanya datang seketika.
        val tempo = if (endless) PlaybackParameters.DEFAULT else PlaybackParameters(s.speed, s.pitch)
        if (player.playbackParameters != tempo) player.playbackParameters = tempo
        val skip = s.skipSilence && !endless
        if (player.skipSilenceEnabled != skip) player.skipSilenceEnabled = skip
    }

    /** Radio mengirim judul lagu yang sedang disiarkan: tampilkan di notifikasi, layar kunci, dan pemutar. */
    private fun showStreamTitle(player: ExoPlayer, metadata: Metadata) {
        val item = player.currentMediaItem ?: return
        val station = MusicPlayer.trackOf(item)?.takeIf { it.audioKind == AudioKind.RADIO } ?: return
        val raw = (0 until metadata.length()).firstNotNullOfOrNull { (metadata.get(it) as? IcyInfo)?.title } ?: return
        val line = parseStreamTitle(raw, station.title)?.let { (artist, title) -> "$artist - $title" } ?: station.artist
        if (item.mediaMetadata.artist?.toString() == line) return
        player.replaceMediaItem(
            player.currentMediaItemIndex,
            item.buildUpon().setMediaMetadata(item.mediaMetadata.buildUpon().setArtist(line).build()).build()
        )
    }

    private fun updatePauseAtEnd(player: ExoPlayer) {
        player.pauseAtEndOfMediaItems = SleepTimer.mode.value is SleepMode.EndOfTrack || kindOf(player) == AudioKind.RADIO
    }

    private suspend fun runSleepTimer(player: ExoPlayer, mode: SleepMode?) {
        updatePauseAtEnd(player)
        if (mode !is SleepMode.At) return
        try {
            while (true) {
                val left = mode.elapsedMs - SystemClock.elapsedRealtime()
                if (left <= 0) break
                if (left > SleepTimer.FADE_MS) delay((left - SleepTimer.FADE_MS).coerceAtMost(30_000L)) else {
                    player.volume = SleepTimer.volumeAt(left)
                    delay(100)
                }
            }
            player.pause()
        } finally {
            player.volume = 1f
        }
        SleepTimer.cancel()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /** Aplikasi digeser dari daftar Recent: tetap main bila lagu sedang diputar, berhenti bila tidak. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        ) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        SleepTimer.cancel()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    private companion object {
        const val REQUEST_OPEN_APP = 7301
    }
}

/** Alamat lagu "Suara tenang": aliran hening; suaranya ditambahkan oleh [SoundProcessor]. */
const val AMBIENT_URI = "ambient://hening"

/** `ambient:` = aliran hening yang panjang; selain itu sumber biasa (file HP, https). */
@OptIn(UnstableApi::class)
internal class MusicMediaSourceFactory(context: Context, private val ambientLengthUs: Long = AMBIENT_LENGTH_US) : MediaSource.Factory {
    private val normal = DefaultMediaSourceFactory(
        DefaultDataSource.Factory(context, DefaultHttpDataSource.Factory().setUserAgent(MUSIC_USER_AGENT))
    )

    override fun setDrmSessionManagerProvider(drmSessionManagerProvider: DrmSessionManagerProvider): MediaSource.Factory =
        apply { normal.setDrmSessionManagerProvider(drmSessionManagerProvider) }

    override fun setLoadErrorHandlingPolicy(loadErrorHandlingPolicy: LoadErrorHandlingPolicy): MediaSource.Factory =
        apply { normal.setLoadErrorHandlingPolicy(loadErrorHandlingPolicy) }

    override fun getSupportedTypes(): IntArray = normal.supportedTypes

    override fun createMediaSource(mediaItem: MediaItem): MediaSource =
        if (mediaItem.localConfiguration?.uri?.scheme == "ambient") {
            SilenceMediaSource.Factory().setDurationUs(ambientLengthUs).createMediaSource().also { it.updateMediaItem(mediaItem) }
        } else normal.createMediaSource(mediaItem)

    private companion object {
        const val AMBIENT_LENGTH_US = 24L * 60 * 60 * 1_000_000
    }
}
