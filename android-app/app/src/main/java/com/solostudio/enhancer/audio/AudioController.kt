package com.solostudio.enhancer.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import com.solostudio.enhancer.dsp.Solo1Dsp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.min
import kotlin.math.sqrt

class MicRecorder(private val context: Context) {
    private var audioRecord: AudioRecord? = null
    private var recordJob: Job? = null
    private val samples = ArrayList<FloatArray>()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording

    private val _level = MutableStateFlow(0f)
    val level: StateFlow<Float> = _level

    private val _elapsedSec = MutableStateFlow(0)
    val elapsedSec: StateFlow<Int> = _elapsedSec

    @SuppressLint("MissingPermission")
    fun start(scope: CoroutineScope) {
        if (_isRecording.value) return
        val minBuf = AudioRecord.getMinBufferSize(
            Solo1Dsp.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val rec = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            Solo1Dsp.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2
        )
        samples.clear()
        audioRecord = rec
        rec.startRecording()
        _isRecording.value = true
        _elapsedSec.value = 0

        val startMs = System.currentTimeMillis()
        recordJob = scope.launch(Dispatchers.IO) {
            val shortBuf = ShortArray(2048)
            while (isActive && _isRecording.value) {
                val read = rec.read(shortBuf, 0, shortBuf.size)
                if (read > 0) {
                    val fArr = FloatArray(read)
                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val v = shortBuf[i] / 32768f
                        fArr[i] = v
                        sumSq += v * v
                    }
                    samples.add(fArr)
                    val rms = sqrt(sumSq / read).toFloat()
                    _level.value = min(1f, rms * 4.5f)
                    _elapsedSec.value = ((System.currentTimeMillis() - startMs) / 1000L).toInt()
                }
            }
        }
    }

    fun stopAndSaveWav(): File? {
        if (!_isRecording.value) return null
        _isRecording.value = false
        recordJob?.cancel()
        audioRecord?.apply {
            stop()
            release()
        }
        audioRecord = null
        _level.value = 0f

        val total = samples.sumOf { it.size }
        if (total == 0) return null
        val merged = FloatArray(total)
        var offset = 0
        for (chunk in samples) {
            chunk.copyInto(merged, destinationOffset = offset)
            offset += chunk.size
        }
        val outFile = File(context.cacheDir, "mic_take_${System.currentTimeMillis()}.wav")
        Solo1Dsp.writeWav16(outFile, arrayOf(merged), Solo1Dsp.SAMPLE_RATE)
        return outFile
    }
}

class AbAudioPlayer {
    private var origPlayer: MediaPlayer? = null
    private var enhPlayer: MediaPlayer? = null
    private var tickerJob: Job? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying

    private val _mode = MutableStateFlow("enhanced")
    val mode: StateFlow<String> = _mode

    private val _positionMs = MutableStateFlow(0)
    val positionMs: StateFlow<Int> = _positionMs

    private val _durationMs = MutableStateFlow(0)
    val durationMs: StateFlow<Int> = _durationMs

    fun load(originalPath: String, enhancedPath: String, scope: CoroutineScope) {
        release()
        origPlayer = MediaPlayer().apply {
            setDataSource(originalPath)
            prepare()
        }
        enhPlayer = MediaPlayer().apply {
            setDataSource(enhancedPath)
            prepare()
            setOnCompletionListener {
                _isPlaying.value = false
                _positionMs.value = 0
            }
        }
        origPlayer?.setOnCompletionListener {
            _isPlaying.value = false
            _positionMs.value = 0
        }
        _mode.value = "enhanced"
        _durationMs.value = enhPlayer?.duration ?: 0
        _positionMs.value = 0
        _isPlaying.value = false

        tickerJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                val active = if (_mode.value == "enhanced") enhPlayer else origPlayer
                if (active != null && _isPlaying.value) {
                    _positionMs.value = active.currentPosition
                }
                delay(50L)
            }
        }
    }

    fun togglePlay() {
        val active = if (_mode.value == "enhanced") enhPlayer else origPlayer ?: return
        if (active == null) return
        if (active.isPlaying) {
            active.pause()
            _isPlaying.value = false
        } else {
            active.start()
            _isPlaying.value = true
        }
    }

    fun switchMode(nextMode: String) {
        if (_mode.value == nextMode) return
        val oldPlayer = if (_mode.value == "enhanced") enhPlayer else origPlayer
        val newPlayer = if (nextMode == "enhanced") enhPlayer else origPlayer
        val wasPlaying = oldPlayer?.isPlaying == true
        val pos = oldPlayer?.currentPosition ?: _positionMs.value
        oldPlayer?.pause()
        newPlayer?.seekTo(pos)
        if (wasPlaying) newPlayer?.start()
        _mode.value = nextMode
    }

    fun seekTo(ms: Int) {
        val active = if (_mode.value == "enhanced") enhPlayer else origPlayer
        active?.seekTo(ms)
        _positionMs.value = ms
    }

    fun release() {
        tickerJob?.cancel()
        tickerJob = null
        origPlayer?.release()
        enhPlayer?.release()
        origPlayer = null
        enhPlayer = null
        _isPlaying.value = false
        _positionMs.value = 0
    }
}
