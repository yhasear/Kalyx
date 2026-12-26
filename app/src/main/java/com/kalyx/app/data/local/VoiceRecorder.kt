package com.kalyx.app.data.local

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import kotlin.math.min

data class RecordingResult(
    val file: File,
    val durationMs: Long,
    val waveform: List<Float>
)

class VoiceRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L
    private var sampleJob: Job? = null
    private val collectedBars = mutableListOf<Float>()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _elapsedMs = MutableStateFlow(0L)
    val elapsedMs: StateFlow<Long> = _elapsedMs.asStateFlow()

    private val _liveWaveform = MutableStateFlow<List<Float>>(emptyList())
    val liveWaveform: StateFlow<List<Float>> = _liveWaveform.asStateFlow()

    @Suppress("DEPRECATION")
    fun start(scope: CoroutineScope): Boolean {
        if (_isRecording.value) return false
        return runCatching {
            val file = File(context.cacheDir, "kalyx_voice_${System.currentTimeMillis()}.m4a")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(64_000)
            mr.setAudioSamplingRate(44_100)
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()

            recorder = mr
            outputFile = file
            startedAtMs = System.currentTimeMillis()
            collectedBars.clear()
            _isRecording.value = true
            _elapsedMs.value = 0L
            _liveWaveform.value = emptyList()

            sampleJob = scope.launch(Dispatchers.Main) {
                while (isActive && _isRecording.value) {
                    val amp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                    val normalized = min(1f, (amp / 18_000f).coerceAtLeast(0.12f))
                    collectedBars.add(normalized)
                    _elapsedMs.value = System.currentTimeMillis() - startedAtMs
                    _liveWaveform.value = collectedBars.takeLast(28)
                    delay(100L)
                }
            }
            true
        }.getOrElse {
            cancel()
            false
        }
    }

    fun stop(): RecordingResult? {
        if (!_isRecording.value) return null
        sampleJob?.cancel()
        sampleJob = null
        val duration = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(500L)
        val file = outputFile
        runCatching {
            recorder?.stop()
            recorder?.release()
        }
        recorder = null
        _isRecording.value = false
        outputFile = null

        return if (file != null && file.exists() && file.length() > 0L) {
            RecordingResult(
                file = file,
                durationMs = duration,
                waveform = downsample(collectedBars, targetCount = 32)
            )
        } else {
            file?.delete()
            null
        }
    }

    fun cancel() {
        sampleJob?.cancel()
        sampleJob = null
        runCatching {
            recorder?.stop()
            recorder?.release()
        }
        recorder = null
        _isRecording.value = false
        outputFile?.delete()
        outputFile = null
        collectedBars.clear()
        _elapsedMs.value = 0L
        _liveWaveform.value = emptyList()
    }

    private fun downsample(raw: List<Float>, targetCount: Int): List<Float> {
        if (raw.isEmpty()) return List(targetCount) { 0.25f }
        if (raw.size <= targetCount) return raw
        val step = raw.size.toFloat() / targetCount
        return List(targetCount) { i ->
            val start = (i * step).toInt()
            val end = ((i + 1) * step).toInt().coerceAtMost(raw.size)
            raw.subList(start, end.coerceAtLeast(start + 1)).average().toFloat()
        }
    }
}
