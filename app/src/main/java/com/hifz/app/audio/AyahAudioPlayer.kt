package com.hifz.app.audio

import android.content.Context
import android.media.MediaPlayer
import android.widget.Toast
import com.hifz.app.data.Reciter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Live playback position of one ayah clip, used to drive word-by-word highlighting.
 * [playIndex]/[playTotal] track which repetition of a looped range this is (1-based).
 */
data class PlaybackProgress(
    val ayahKey: String,
    val positionMs: Int,
    val durationMs: Int,
    val playIndex: Int = 1,
    val playTotal: Int = 1,
)

/**
 * Streams per-ayah reciter audio from the CDN, preferring files downloaded
 * for offline use. Also fakes word-level playback by seeking to the word's
 * proportional position in the ayah clip.
 */
class AyahAudioPlayer(private val context: Context) {

    private var player: MediaPlayer? = null
    private var wordStopJob: Job? = null
    private var progressJob: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    // Sequential/looped playback queue: (globalAyah, ayahKey, playIndex).
    private var seq: List<Triple<Int, String, Int>> = emptyList()
    private var seqPos = 0
    private var seqReciter: Reciter? = null
    private var seqTotal = 1
    private var seqGapMs = 0
    private var seqEveryAyah = false
    private var seqOnComplete: () -> Unit = {}
    private var gapJob: Job? = null
    // Show the "couldn't load" toast at most once per playback request.
    private var errorNotified = false

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying

    /** True while a clip is being prepared (buffering) but not yet sounding. */
    private val _isPreparing = MutableStateFlow(false)
    val isPreparing: StateFlow<Boolean> = _isPreparing

    /** Seconds remaining in the silent gap between repeats (0 = not pausing). */
    private val _pauseSeconds = MutableStateFlow(0)
    val pauseSeconds: StateFlow<Int> = _pauseSeconds

    /** Live position of the currently playing ayah clip, for word-by-word highlighting. */
    private val _progress = MutableStateFlow<PlaybackProgress?>(null)
    val progress: StateFlow<PlaybackProgress?> = _progress

    private fun localFile(reciter: Reciter, globalAyah: Int): File =
        File(File(context.filesDir, "audio/${reciter.id}"), "$globalAyah.mp3")

    fun isDownloaded(reciter: Reciter, globalAyah: Int): Boolean =
        localFile(reciter, globalAyah).exists()

    private fun sourceFor(reciter: Reciter, globalAyah: Int): String {
        val local = localFile(reciter, globalAyah)
        return if (local.exists()) local.absolutePath else reciter.audioUrl(globalAyah)
    }

    fun playAyah(
        reciter: Reciter,
        globalAyah: Int,
        ayahKey: String? = null,
        onDone: () -> Unit = {},
    ) {
        stop()
        errorNotified = false
        startOne(reciter, globalAyah, ayahKey, 1, 1) {
            _isPlaying.value = false
            onDone()
        }
    }

    /**
     * Plays [ayat] (each a globalAyah + ayahKey) in order, looped end-to-end
     * [repeats] times, with [gapMs] of silence between repeats (for reciting
     * from memory). The word highlight follows across every ayah, each clip
     * reports which repetition it belongs to, and [onComplete] fires once the
     * whole run finishes on its own (not when [stop] is called).
     */
    fun playSequence(
        reciter: Reciter,
        ayat: List<Pair<Int, String>>,
        repeats: Int = 1,
        gapMs: Int = 0,
        everyAyah: Boolean = false,
        onComplete: () -> Unit = {},
    ) {
        stop()
        if (ayat.isEmpty()) return
        errorNotified = false
        val total = repeats.coerceAtLeast(1)
        seqReciter = reciter
        seqTotal = total
        seqGapMs = gapMs.coerceAtLeast(0)
        seqEveryAyah = everyAyah
        seqOnComplete = onComplete
        seq = buildList {
            for (r in 1..total) ayat.forEach { (g, k) -> add(Triple(g, k, r)) }
        }
        seqPos = 0
        playSeqStep()
    }

    /**
     * Swap the reciter mid-playback: immediately restarts the currently-sounding
     * ayah (and the rest of the queued sequence) with [reciter]. No-op if nothing
     * is playing — the caller just updates its selection for the next play.
     */
    fun changeReciter(reciter: Reciter) {
        if (seq.isEmpty()) return
        seqReciter = reciter
        gapJob?.cancel()
        gapJob = null
        _pauseSeconds.value = 0
        playSeqStep()
    }

    private fun playSeqStep() {
        val reciter = seqReciter ?: return
        if (seqPos >= seq.size) {
            finishSequence()
            return
        }
        val (global, key, playIndex) = seq[seqPos]
        startOne(reciter, global, key, playIndex, seqTotal) {
            val next = seqPos + 1
            if (next >= seq.size) {
                seqPos = next
                finishSequence()
            } else {
                val crossingRepeat = seq[next].third != seq[seqPos].third
                seqPos = next
                if ((seqEveryAyah || crossingRepeat) && seqGapMs > 0) startGap() else playSeqStep()
            }
        }
    }

    /** Counts down the between-repeats silence, then resumes; keeps isPlaying true. */
    private fun startGap() {
        gapJob?.cancel()
        gapJob = scope.launch {
            var remaining = (seqGapMs + 999) / 1000
            _pauseSeconds.value = remaining
            while (remaining > 0) {
                delay(1000)
                remaining--
                _pauseSeconds.value = remaining
            }
            playSeqStep()
        }
    }

    private fun finishSequence() {
        seq = emptyList()
        _isPlaying.value = false
        _pauseSeconds.value = 0
        val cb = seqOnComplete
        seqOnComplete = {}
        cb()
    }

    private fun startOne(
        reciter: Reciter,
        globalAyah: Int,
        ayahKey: String?,
        playIndex: Int,
        playTotal: Int,
        onDone: () -> Unit,
    ) {
        stopPlayer()
        val mp = MediaPlayer()
        player = mp
        _isPreparing.value = true
        try {
            mp.setDataSource(sourceFor(reciter, globalAyah))
            mp.setOnPreparedListener {
                _isPreparing.value = false
                it.start()
                _isPlaying.value = true
                if (ayahKey != null) startProgress(mp, ayahKey, playIndex, playTotal)
            }
            mp.setOnCompletionListener {
                clearProgress()
                // Advance on the next main-loop tick so we don't release this
                // MediaPlayer from inside its own completion callback (which can
                // abort the loop on some devices).
                scope.launch { onDone() }
            }
            mp.setOnErrorListener { _, _, _ ->
                _isPreparing.value = false
                clearProgress()
                if (!isDownloaded(reciter, globalAyah)) notifyLoadError()
                scope.launch { onDone() }
                true
            }
            mp.prepareAsync()
        } catch (e: Exception) {
            _isPreparing.value = false
            clearProgress()
            if (!isDownloaded(reciter, globalAyah)) notifyLoadError()
            onDone()
        }
    }

    /** Once per playback request, tell the user a stream couldn't be reached. */
    private fun notifyLoadError() {
        if (errorNotified) return
        errorNotified = true
        Toast.makeText(
            context,
            "Couldn't load audio — check your connection, or download it for offline use.",
            Toast.LENGTH_SHORT,
        ).show()
    }

    private fun startProgress(mp: MediaPlayer, ayahKey: String, playIndex: Int, playTotal: Int) {
        progressJob?.cancel()
        val duration = try { mp.duration } catch (_: Exception) { 0 }
        progressJob = scope.launch {
            while (isActive) {
                val pos = try {
                    if (mp.isPlaying) mp.currentPosition else break
                } catch (_: Exception) {
                    break
                }
                _progress.value = PlaybackProgress(ayahKey, pos, duration, playIndex, playTotal)
                delay(40)
            }
        }
    }

    private fun clearProgress() {
        progressJob?.cancel()
        progressJob = null
        _progress.value = null
    }

    /**
     * Plays roughly just [wordIndex] of [wordCount] by seeking proportionally
     * into the clip. Real word timings replace this once alignment data exists.
     */
    fun playWord(reciter: Reciter, globalAyah: Int, wordIndex: Int, wordCount: Int) {
        stop()
        val mp = MediaPlayer()
        player = mp
        try {
            mp.setDataSource(sourceFor(reciter, globalAyah))
            mp.setOnPreparedListener {
                val duration = it.duration
                if (duration <= 0) {
                    it.start(); _isPlaying.value = true; return@setOnPreparedListener
                }
                val wordMs = duration / wordCount.coerceAtLeast(1)
                val startMs = (wordIndex * wordMs).coerceIn(0, duration - 1)
                it.seekTo(startMs)
                it.start()
                _isPlaying.value = true
                wordStopJob = scope.launch {
                    delay((wordMs * 1.4).toLong().coerceAtLeast(500L))
                    stop()
                }
            }
            mp.setOnCompletionListener { _isPlaying.value = false }
            mp.setOnErrorListener { _, _, _ -> _isPlaying.value = false; true }
            mp.prepareAsync()
        } catch (e: Exception) {
            _isPlaying.value = false
        }
    }

    /** Tears down the current MediaPlayer but keeps any pending sequence. */
    private fun stopPlayer() {
        wordStopJob?.cancel()
        wordStopJob = null
        clearProgress()
        player?.let {
            try {
                if (it.isPlaying) it.stop()
            } catch (_: Exception) {
            }
            try {
                it.release()
            } catch (_: Exception) {
            }
        }
        player = null
    }

    fun stop() {
        seq = emptyList()
        seqReciter = null
        seqOnComplete = {}
        gapJob?.cancel()
        gapJob = null
        _pauseSeconds.value = 0
        _isPreparing.value = false
        stopPlayer()
        _isPlaying.value = false
    }

    /** Downloads one ayah's audio for offline playback. Returns success. */
    suspend fun downloadAyah(reciter: Reciter, globalAyah: Int): Boolean =
        withContext(Dispatchers.IO) {
            val target = localFile(reciter, globalAyah)
            if (target.exists()) return@withContext true
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, target.name + ".part")
            try {
                val conn = URL(reciter.audioUrl(globalAyah)).openConnection() as HttpURLConnection
                conn.connectTimeout = 15000
                conn.readTimeout = 30000
                conn.inputStream.use { input ->
                    tmp.outputStream().use { output -> input.copyTo(output) }
                }
                conn.disconnect()
                tmp.renameTo(target)
                true
            } catch (e: Exception) {
                tmp.delete()
                false
            }
        }

    fun downloadedCount(reciter: Reciter): Int =
        File(context.filesDir, "audio/${reciter.id}").listFiles()?.count {
            it.extension == "mp3"
        } ?: 0
}
