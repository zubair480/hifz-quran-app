package com.hifz.app.audio

import android.content.Context
import android.media.MediaPlayer
import android.widget.Toast
import com.hifz.app.data.QuranData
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

data class PlaybackProgress(
    val ayahKey: String,
    val positionMs: Int,
    val durationMs: Int,
    val playIndex: Int = 1,
    val playTotal: Int = 1,
)

data class CurrentPlaybackInfo(
    val surahName: String,
    val ayahNumber: Int,
)

class AyahAudioPlayer(private val context: Context) {

    private var player: MediaPlayer? = null
    private var preloadPlayer: MediaPlayer? = null
    private var preloadAyah: Int? = null
    private var preloadReady = false
    private var wordStopJob: Job? = null
    private var progressJob: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private var seq: List<Triple<Int, String, Int>> = emptyList()
    private var seqPos = 0
    private var seqReciter: Reciter? = null
    private var seqTotal = 1
    private var seqGapMs = 0
    private var seqEveryAyah = false
    private var seqOnComplete: () -> Unit = {}
    private var gapJob: Job? = null
    private var errorNotified = false

    private var resumeInfo: ResumeInfo? = null
    private data class ResumeInfo(
        val reciter: Reciter,
        val globalAyah: Int,
        val ayahKey: String,
        val playIndex: Int,
        val playTotal: Int,
    )

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying

    private val _isPreparing = MutableStateFlow(false)
    val isPreparing: StateFlow<Boolean> = _isPreparing

    private val _pauseSeconds = MutableStateFlow(0)
    val pauseSeconds: StateFlow<Int> = _pauseSeconds

    private val _progress = MutableStateFlow<PlaybackProgress?>(null)
    val progress: StateFlow<PlaybackProgress?> = _progress

    private val quran = QuranData.get(context)

    fun currentPlaybackInfo(): CurrentPlaybackInfo? {
        val info = resumeInfo ?: return null
        val ref = quran.refFromGlobal(info.globalAyah)
        return CurrentPlaybackInfo(
            surahName = quran.surah(ref.surah).englishName,
            ayahNumber = ref.ayah,
        )
    }

    /** Returns the first and last global ayah numbers of the current sequence, or null. */
    fun playingRange(): Pair<Int, Int>? {
        if (seq.isEmpty()) return null
        return Pair(seq.first().first, seq.last().first)
    }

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
            AudioPlaybackService.stop(context)
            onDone()
        }
    }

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

    fun changeReciter(reciter: Reciter) {
        if (seq.isEmpty()) return
        seqReciter = reciter
        gapJob?.cancel()
        gapJob = null
        _pauseSeconds.value = 0
        clearPreload()
        playSeqStep()
    }

    fun pause() {
        player?.let {
            if (it.isPlaying) {
                it.pause()
                _isPlaying.value = false
                AudioPlaybackService.updatePlayState(context, false)
                return
            }
        }
    }

    fun resume() {
        if (resumeInfo != null && player != null) {
            val info = resumeInfo!!
            if (!player!!.isPlaying) {
                player!!.start()
                _isPlaying.value = true
                AudioPlaybackService.updatePlayState(context, true)
                startProgress(player!!, info.ayahKey, info.playIndex, info.playTotal)
                return
            }
        }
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
        val preloadPos = seqPos + 1
        if (preloadPos < seq.size) preloadNext(reciter, seq[preloadPos].first)
    }

    private fun preloadNext(reciter: Reciter, globalAyah: Int) {
        preloadPlayer?.release()
        preloadPlayer = null
        preloadAyah = null
        preloadReady = false
        val mp = MediaPlayer()
        try {
            mp.setDataSource(sourceFor(reciter, globalAyah))
            mp.setOnPreparedListener { preloadReady = true }
            mp.setOnErrorListener { _, _, _ -> preloadPlayer = null; preloadAyah = null; true }
            mp.prepareAsync()
            preloadPlayer = mp
            preloadAyah = globalAyah
        } catch (e: Exception) {
            mp.release()
        }
    }

    private fun clearPreload() {
        preloadPlayer?.release()
        preloadPlayer = null
        preloadAyah = null
        preloadReady = false
    }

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
        clearPreload()
        AudioPlaybackService.stop(context)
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
        val isPreloaded = preloadAyah == globalAyah && preloadPlayer != null
        val mp = if (isPreloaded) {
            val p = preloadPlayer!!
            preloadPlayer = null
            preloadAyah = null
            p
        } else {
            MediaPlayer()
        }
        player = mp
        resumeInfo = ayahKey?.let { ResumeInfo(reciter, globalAyah, it, playIndex, playTotal) }
        _isPreparing.value = true
        try {
            if (!isPreloaded) mp.setDataSource(sourceFor(reciter, globalAyah))
            mp.setOnPreparedListener {
                _isPreparing.value = false
                if (!it.isPlaying) it.start()
                _isPlaying.value = true
                if (ayahKey != null) startProgress(mp, ayahKey, playIndex, playTotal)
            }
            mp.setOnCompletionListener {
                clearProgress()
                resumeInfo = null
                scope.launch { onDone() }
            }
            mp.setOnErrorListener { _, _, _ ->
                _isPreparing.value = false
                clearProgress()
                resumeInfo = null
                if (!isDownloaded(reciter, globalAyah)) notifyLoadError()
                scope.launch { onDone() }
                true
            }
            if (isPreloaded && preloadReady) {
                _isPreparing.value = false
                mp.start()
                _isPlaying.value = true
                if (ayahKey != null) startProgress(mp, ayahKey, playIndex, playTotal)
            } else {
                mp.prepareAsync()
            }
        } catch (e: Exception) {
            _isPreparing.value = false
            clearProgress()
            resumeInfo = null
            if (!isDownloaded(reciter, globalAyah)) notifyLoadError()
            onDone()
        }
    }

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
            mp.setOnCompletionListener {
                _isPlaying.value = false
                AudioPlaybackService.stop(context)
            }
            mp.setOnErrorListener { _, _, _ ->
                _isPlaying.value = false; AudioPlaybackService.stop(context); true
            }
            mp.prepareAsync()
        } catch (e: Exception) {
            _isPlaying.value = false
            AudioPlaybackService.stop(context)
        }
    }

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
        resumeInfo = null
        clearPreload()
        AudioPlaybackService.stop(context)
    }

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

    private fun downloadDir(reciter: Reciter): File =
        File(context.filesDir, "audio/${reciter.id}")

    fun downloadedCount(reciter: Reciter): Int =
        downloadDir(reciter).listFiles()?.count { it.extension == "mp3" } ?: 0

    /** Total bytes stored on disk for this reciter's downloaded ayat. */
    fun downloadedBytes(reciter: Reciter): Long =
        downloadDir(reciter).listFiles()?.sumOf { it.length() } ?: 0L

    /** Removes all downloaded audio for this reciter. */
    fun deleteDownloads(reciter: Reciter) {
        downloadDir(reciter).deleteRecursively()
    }
}
