package com.hifz.app.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/**
 * Mic recorder for recitation attempts. Emits a rolling amplitude buffer for
 * the live waveform. Recordings land in cache and are deleted after scoring
 * unless the learner opted to keep them.
 */
class RecitationRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var pollJob: Job? = null
    private var currentFile: File? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording

    /** Rolling window of normalized amplitudes (0f..1f), newest last. */
    private val _amplitudes = MutableStateFlow<List<Float>>(emptyList())
    val amplitudes: StateFlow<List<Float>> = _amplitudes

    fun start(): Boolean {
        if (_isRecording.value) return true
        val file = File(context.cacheDir, "attempt_${System.currentTimeMillis()}.m4a")
        val rec = if (Build.VERSION.SDK_INT >= 31) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        return try {
            rec.setAudioSource(MediaRecorder.AudioSource.MIC)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            rec.setAudioEncodingBitRate(96000)
            rec.setAudioSamplingRate(44100)
            rec.setOutputFile(file.absolutePath)
            rec.prepare()
            rec.start()
            recorder = rec
            currentFile = file
            _amplitudes.value = emptyList()
            _isRecording.value = true
            pollJob = scope.launch {
                while (isActive) {
                    val amp = try {
                        (recorder?.maxAmplitude ?: 0) / 32767f
                    } catch (e: Exception) {
                        0f
                    }
                    _amplitudes.value = (_amplitudes.value + amp.coerceIn(0f, 1f)).takeLast(48)
                    delay(60)
                }
            }
            true
        } catch (e: Exception) {
            rec.release()
            file.delete()
            false
        }
    }

    /** Stops recording and returns the captured file (null if nothing usable). */
    fun stop(): File? {
        pollJob?.cancel()
        pollJob = null
        val rec = recorder ?: return null
        recorder = null
        _isRecording.value = false
        return try {
            rec.stop()
            rec.release()
            currentFile
        } catch (e: Exception) {
            rec.release()
            currentFile?.delete()
            null
        } finally {
            currentFile = null
        }
    }

    fun discard(file: File?) {
        file?.delete()
    }
}
