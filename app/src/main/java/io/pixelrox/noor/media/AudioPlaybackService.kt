package io.pixelrox.noor.media

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import io.pixelrox.noor.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Current audio state, shared between [AudioPlaybackService] and the UI.
 * The reader observes [AudioPlayerState.state] to highlight the ayah that
 * is currently playing; Hifz and the Names screen reuse the same player
 * through [AudioPlayerState.playSingle].
 */
data class AudioState(
    val surahNumber: Int? = null,
    val ayahNumber: Int? = null,
    val isPlaying: Boolean = false,
    /** Label for single-URL playback (e.g. a dhikr or a Name of Allah). */
    val label: String? = null,
)

object AudioPlayerState {
    private val _state = MutableStateFlow(AudioState())
    val state: StateFlow<AudioState> = _state.asStateFlow()

    internal fun update(transform: (AudioState) -> AudioState) {
        _state.value = transform(_state.value)
    }

    /** Play a whole surah (or a slice of it) with auto-advance. */
    fun playSurah(
        context: Context,
        surahNumber: Int,
        audioUrls: List<String>,
        ayahNumbers: List<Int>,
        startIndex: Int = 0,
        speed: Float = 1f,
    ) {
        val intent = Intent(context, AudioPlaybackService::class.java).apply {
            action = AudioPlaybackService.ACTION_PLAY_QUEUE
            putExtra(AudioPlaybackService.EXTRA_SURAH, surahNumber)
            putExtra(AudioPlaybackService.EXTRA_URLS, audioUrls.toTypedArray())
            putExtra(AudioPlaybackService.EXTRA_AYAH_NUMBERS, ayahNumbers.toIntArray())
            putExtra(AudioPlaybackService.EXTRA_START_INDEX, startIndex)
            putExtra(AudioPlaybackService.EXTRA_SPEED, speed)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    /**
     * Play one audio URL (a single ayah for Hifz, a dhikr, one of the 99
     * Names). [repeatCount] repeats it that many times in total (1 = once).
     */
    fun playSingle(
        context: Context,
        url: String,
        label: String? = null,
        speed: Float = 1f,
        repeatCount: Int = 1,
    ) {
        val intent = Intent(context, AudioPlaybackService::class.java).apply {
            action = AudioPlaybackService.ACTION_PLAY_SINGLE
            putExtra(AudioPlaybackService.EXTRA_URL, url)
            putExtra(AudioPlaybackService.EXTRA_LABEL, label)
            putExtra(AudioPlaybackService.EXTRA_SPEED, speed)
            putExtra(AudioPlaybackService.EXTRA_REPEAT, repeatCount.coerceAtLeast(1))
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun pause(context: Context) {
        context.startService(
            Intent(context, AudioPlaybackService::class.java)
                .setAction(AudioPlaybackService.ACTION_PAUSE),
        )
    }

    fun resume(context: Context) {
        context.startService(
            Intent(context, AudioPlaybackService::class.java)
                .setAction(AudioPlaybackService.ACTION_RESUME),
        )
    }

    fun stop(context: Context) {
        context.startService(
            Intent(context, AudioPlaybackService::class.java)
                .setAction(AudioPlaybackService.ACTION_STOP),
        )
    }

    fun setSpeed(context: Context, speed: Float) {
        context.startService(
            Intent(context, AudioPlaybackService::class.java)
                .setAction(AudioPlaybackService.ACTION_SET_SPEED)
                .putExtra(AudioPlaybackService.EXTRA_SPEED, speed),
        )
    }
}

/**
 * Foreground MediaSessionService (declared in the manifest with
 * foregroundServiceType="mediaPlayback"). Owns one [ExoPlayer], plays a
 * queue of ayah audio URLs with auto-advance, and reports the currently
 * playing ayah back through [AudioPlayerState] so the reader can highlight
 * it. Generic enough for single-URL playback (names / dhikr) too.
 */
class AudioPlaybackService : MediaSessionService() {

    companion object {
        const val ACTION_PLAY_QUEUE = "io.pixelrox.noor.action.PLAY_QUEUE"
        const val ACTION_PLAY_SINGLE = "io.pixelrox.noor.action.PLAY_SINGLE"
        const val ACTION_PAUSE = "io.pixelrox.noor.action.PAUSE"
        const val ACTION_RESUME = "io.pixelrox.noor.action.RESUME"
        const val ACTION_STOP = "io.pixelrox.noor.action.STOP"
        const val ACTION_SET_SPEED = "io.pixelrox.noor.action.SET_SPEED"

        const val EXTRA_SURAH = "extra_surah"
        const val EXTRA_URLS = "extra_urls"
        const val EXTRA_AYAH_NUMBERS = "extra_ayah_numbers"
        const val EXTRA_START_INDEX = "extra_start_index"
        const val EXTRA_URL = "extra_url"
        const val EXTRA_LABEL = "extra_label"
        const val EXTRA_SPEED = "extra_speed"
        const val EXTRA_REPEAT = "extra_repeat"
    }

    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer

    /** Ayah numbers for the current queue, aligned with the playlist. */
    private var queueAyahNumbers: List<Int> = emptyList()
    private var queueSurah: Int? = null

    /** Repeat bookkeeping for playSingle: total plays wanted / repeats seen. */
    private var repeatTarget = 1
    private var repeatCount = 0

    private val listener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            when (reason) {
                Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT -> {
                    repeatCount++
                    // Stop repeating once the wanted number of plays is done.
                    if (repeatCount >= repeatTarget - 1) {
                        player.repeatMode = Player.REPEAT_MODE_OFF
                    }
                }
                Player.MEDIA_ITEM_TRANSITION_REASON_AUTO,
                Player.MEDIA_ITEM_TRANSITION_REASON_SEEK,
                Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED,
                -> {
                    mediaItem?.let { updateCurrentAyah(it) }
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            AudioPlayerState.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                AudioPlayerState.update { AudioState() }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        player = ExoPlayer.Builder(this).build().apply {
            addListener(listener)
        }
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_PLAY_QUEUE -> playQueue(intent)
            ACTION_PLAY_SINGLE -> playSingle(intent)
            ACTION_PAUSE -> player.pause()
            ACTION_RESUME -> player.play()
            ACTION_STOP -> stopPlayback()
            ACTION_SET_SPEED -> {
                player.setPlaybackSpeed(intent.getFloatExtra(EXTRA_SPEED, 1f))
            }
        }
        return START_NOT_STICKY
    }

    private fun playQueue(intent: Intent) {
        val urls = intent.getStringArrayExtra(EXTRA_URLS).orEmpty().toList()
        if (urls.isEmpty()) return
        queueAyahNumbers = intent.getIntArrayExtra(EXTRA_AYAH_NUMBERS)?.toList()
            ?: urls.indices.map { it + 1 }
        queueSurah = intent.getIntExtra(EXTRA_SURAH, -1).takeIf { it > 0 }
        val startIndex = intent.getIntExtra(EXTRA_START_INDEX, 0)
            .coerceIn(0, urls.lastIndex)
        repeatTarget = 1
        repeatCount = 0
        player.repeatMode = Player.REPEAT_MODE_OFF
        player.setPlaybackSpeed(intent.getFloatExtra(EXTRA_SPEED, 1f))
        player.setMediaItems(
            urls.mapIndexed { index, url ->
                MediaItem.Builder()
                    .setUri(Uri.parse(url))
                    .setMediaId("ayah:${queueAyahNumbers.getOrNull(index) ?: (index + 1)}")
                    .build()
            },
            startIndex,
            0L,
        )
        player.prepare()
        player.play()
        AudioPlayerState.update {
            AudioState(
                surahNumber = queueSurah,
                ayahNumber = queueAyahNumbers.getOrNull(startIndex),
                isPlaying = true,
            )
        }
    }

    private fun playSingle(intent: Intent) {
        val url = intent.getStringExtra(EXTRA_URL) ?: return
        val label = intent.getStringExtra(EXTRA_LABEL)
        repeatTarget = intent.getIntExtra(EXTRA_REPEAT, 1).coerceAtLeast(1)
        repeatCount = 0
        queueAyahNumbers = emptyList()
        queueSurah = null
        player.repeatMode =
            if (repeatTarget > 1) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        player.setPlaybackSpeed(intent.getFloatExtra(EXTRA_SPEED, 1f))
        player.setMediaItem(
            MediaItem.Builder().setUri(Uri.parse(url)).setMediaId("single").build(),
        )
        player.prepare()
        player.play()
        AudioPlayerState.update { AudioState(isPlaying = true, label = label) }
    }

    private fun updateCurrentAyah(mediaItem: MediaItem) {
        val ayah = mediaItem.mediaId.removePrefix("ayah:").toIntOrNull()
        if (ayah != null) {
            AudioPlayerState.update {
                it.copy(surahNumber = queueSurah, ayahNumber = ayah)
            }
        }
    }

    private fun stopPlayback() {
        player.stop()
        player.clearMediaItems()
        queueAyahNumbers = emptyList()
        queueSurah = null
        AudioPlayerState.update { AudioState() }
    }

    override fun onDestroy() {
        mediaSession?.release()
        player.removeListener(listener)
        player.release()
        super.onDestroy()
    }
}
