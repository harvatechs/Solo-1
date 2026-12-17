package com.solostudio.enhancer.engine

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.provider.OpenableColumns
import com.solostudio.enhancer.dsp.Solo1Dsp
import com.solostudio.enhancer.model.AudioSession
import com.solostudio.enhancer.model.ChannelMode
import com.solostudio.enhancer.model.EnhancementParams
import com.solostudio.enhancer.model.EnhancementVariant
import com.solostudio.enhancer.model.MasteringProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.tensorflow.lite.Interpreter
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import java.util.UUID
import kotlin.math.max

class Solo1Engine(private val context: Context) {

    private val interpreters = mutableMapOf<EnhancementVariant, Interpreter>()

    @Synchronized
    private fun getInterpreter(variant: EnhancementVariant): Interpreter {
        return interpreters.getOrPut(variant) {
            val modelBuffer = loadAssetModel(variant.assetName)
            val opts = Interpreter.Options().apply {
                setNumThreads(4)
                setUseXNNPACK(true)
            }
            Interpreter(modelBuffer, opts)
        }
    }

    private fun loadAssetModel(assetName: String): MappedByteBuffer {
        val fd = context.assets.openFd(assetName)
        FileInputStream(fd.fileDescriptor).use { fis ->
            return fis.channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.length)
        }
    }

    suspend fun enhanceUri(
        uri: Uri,
        params: EnhancementParams,
        onProgress: (stage: String, fraction: Float) -> Unit
    ): AudioSession = withContext(Dispatchers.Default) {
        val tStart = System.nanoTime()
        val filename = queryFilename(uri) ?: "audio_take.wav"
        onProgress("Decoding & resampling to 48 kHz", 0.08f)

        val decoded = decodeAudioUri(uri)
        val inputSr = decoded.sampleRate
        var channels48k = Array(decoded.channels.size) { c ->
            Solo1Dsp.resampleChannel(decoded.channels[c], inputSr, Solo1Dsp.SAMPLE_RATE)
        }

        if (params.channelMode == ChannelMode.MONO && channels48k.size > 1) {
            val n = channels48k[0].size
            val mono = FloatArray(n)
            for (i in 0 until n) {
                var sum = 0f
                for (c in channels48k.indices) sum += channels48k[c][i]
                mono[i] = sum / channels48k.size
            }
            channels48k = arrayOf(mono)
        }

        val inputLufs = Solo1Dsp.measureLufs(channels48k, Solo1Dsp.SAMPLE_RATE)
        val inputTp = Solo1Dsp.measureTruePeakDbfs(channels48k)

        val interpreter = getInterpreter(params.variant)
        val enhancedChannels = Array(channels48k.size) { chIdx ->
            onProgress("Extracting ERB & Vorbis STFT features", 0.16f)
            val feats = Solo1Dsp.extractChunkFeatures(channels48k[chIdx])
            val nChunks = feats.nChunks
            val specEnhanced = FloatArray(feats.spec.size)

            val specIn = Array(1) { Array(1) { Array(Solo1Dsp.CHUNK_FRAMES) { Array(Solo1Dsp.FREQ_BINS) { FloatArray(2) } } } }
            val erbIn = Array(1) { Array(1) { Array(Solo1Dsp.CHUNK_FRAMES) { FloatArray(Solo1Dsp.NB_ERB) } } }
            val dfIn = Array(1) { Array(1) { Array(Solo1Dsp.CHUNK_FRAMES) { Array(Solo1Dsp.NB_DF) { FloatArray(2) } } } }
            val specOut = Array(1) { Array(1) { Array(Solo1Dsp.CHUNK_FRAMES) { Array(Solo1Dsp.FREQ_BINS) { FloatArray(2) } } } }

            // Resolve input tensor indices by name
            val specIdx = findInputIndex(interpreter, "spec", 0)
            val erbIdx = findInputIndex(interpreter, "feat_erb", 1)
            val dfIdx = findInputIndex(interpreter, "feat_spec", 2)

            for (c in 0 until nChunks) {
                val frac = 0.22f + 0.62f * ((chIdx * nChunks + c).toFloat() / max(1, channels48k.size * nChunks))
                onProgress("Running Solo-1 TFLite (${c + 1}/$nChunks)", frac)

                // Populate chunk tensors
                for (f in 0 until Solo1Dsp.CHUNK_FRAMES) {
                    val sBase = ((c * Solo1Dsp.CHUNK_FRAMES + f) * Solo1Dsp.FREQ_BINS) * 2
                    for (b in 0 until Solo1Dsp.FREQ_BINS) {
                        specIn[0][0][f][b][0] = feats.spec[sBase + b * 2]
                        specIn[0][0][f][b][1] = feats.spec[sBase + b * 2 + 1]
                    }
                    val eBase = (c * Solo1Dsp.CHUNK_FRAMES + f) * Solo1Dsp.NB_ERB
                    for (e in 0 until Solo1Dsp.NB_ERB) {
                        erbIn[0][0][f][e] = feats.featErb[eBase + e]
                    }
                    val dBase = ((c * Solo1Dsp.CHUNK_FRAMES + f) * Solo1Dsp.NB_DF) * 2
                    for (d in 0 until Solo1Dsp.NB_DF) {
                        dfIn[0][0][f][d][0] = feats.featSpec[dBase + d * 2]
                        dfIn[0][0][f][d][1] = feats.featSpec[dBase + d * 2 + 1]
                    }
                }

                val inputs = arrayOfNulls<Any>(3)
                inputs[specIdx] = specIn
                inputs[erbIdx] = erbIn
                inputs[dfIdx] = dfIn
                val outputs = hashMapOf<Int, Any>(0 to specOut)

                interpreter.runForMultipleInputsOutputs(inputs, outputs)

                for (f in 0 until Solo1Dsp.CHUNK_FRAMES) {
                    val sBase = ((c * Solo1Dsp.CHUNK_FRAMES + f) * Solo1Dsp.FREQ_BINS) * 2
                    for (b in 0 until Solo1Dsp.FREQ_BINS) {
                        specEnhanced[sBase + b * 2] = specOut[0][0][f][b][0]
                        specEnhanced[sBase + b * 2 + 1] = specOut[0][0][f][b][1]
                    }
                }
            }

            onProgress("Reconstructing Vorbis overlap-add waveform", 0.88f)
            Solo1Dsp.reconstructAudio(specEnhanced, nChunks, feats.origLen)
        }

        onProgress("Mastering ITU-R BS.1770-4 & true-peak limiter", 0.94f)
        val targetLufs = when (params.profile) {
            MasteringProfile.CUSTOM -> params.customLufs
            else -> params.profile.targetLufs
        }
        val mastered = Solo1Dsp.masterAudio(
            channels = enhancedChannels,
            targetLufs = targetLufs,
            ceilingDbfs = params.truePeakDbfs,
            balanceChannels = params.balanceChannelsLufs
        )

        val outputLufs = Solo1Dsp.measureLufs(mastered, Solo1Dsp.SAMPLE_RATE)
        val outputTp = Solo1Dsp.measureTruePeakDbfs(mastered)

        val sessionId = UUID.randomUUID().toString().take(12)
        val sessionsDir = File(context.filesDir, "sessions").apply { mkdirs() }
        val origFile = File(sessionsDir, "${sessionId}_orig.wav")
        val enhFile = File(sessionsDir, "${sessionId}_enh.wav")
        Solo1Dsp.writeWav16(origFile, channels48k, Solo1Dsp.SAMPLE_RATE)
        Solo1Dsp.writeWav16(enhFile, mastered, Solo1Dsp.SAMPLE_RATE)

        val durationSec = mastered[0].size.toFloat() / Solo1Dsp.SAMPLE_RATE
        val elapsedSec = ((System.nanoTime() - tStart) / 1_000_000_000.0).toFloat()
        val rtf = if (elapsedSec > 0.001f) durationSec / elapsedSec else 1.0f

        onProgress("Complete", 1.0f)
        AudioSession(
            id = sessionId,
            filename = filename,
            createdAtMs = System.currentTimeMillis(),
            variant = params.variant,
            profile = params.profile,
            channelMode = params.channelMode,
            durationSec = durationSec,
            inputSampleRate = inputSr,
            outputChannels = mastered.size,
            inputLufs = inputLufs,
            outputLufs = outputLufs,
            inputTruePeakDbfs = inputTp,
            outputTruePeakDbfs = outputTp,
            realtimeFactor = rtf,
            inputPeaks = Solo1Dsp.computePeaks(channels48k),
            outputPeaks = Solo1Dsp.computePeaks(mastered),
            originalPath = origFile.absolutePath,
            enhancedPath = enhFile.absolutePath,
            active = true
        )
    }

    private fun findInputIndex(interpreter: Interpreter, name: String, fallback: Int): Int {
        for (i in 0 until interpreter.inputTensorCount) {
            if (interpreter.getInputTensor(i).name().contains(name, ignoreCase = true)) return i
        }
        return fallback
    }

    private fun decodeAudioUri(uri: Uri): Solo1Dsp.DecodedAudio {
        // Fast path for WAV files
        try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val header = ByteArray(12)
                val read = stream.read(header)
                if (read == 12 && header.sliceArray(0..3).toString(Charsets.US_ASCII) == "RIFF") {
                    context.contentResolver.openInputStream(uri)?.use { full ->
                        return Solo1Dsp.readWav(full)
                    }
                }
            }
        } catch (_: Exception) {
            // Fall through to MediaExtractor/MediaCodec for MP3/M4A/OGG/AAC
        }

        val extractor = MediaExtractor()
        extractor.setDataSource(context, uri, null)
        var trackIndex = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
            if (mime.startsWith("audio/")) {
                trackIndex = i
                format = f
                break
            }
        }
        require(trackIndex >= 0 && format != null) { "No audio track found in file" }
        extractor.selectTrack(trackIndex)

        val mime = format.getString(MediaFormat.KEY_MIME)!!
        var sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        var channelCount = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

        val codec = MediaCodec.createDecoderByType(mime)
        codec.configure(format, null, null, 0)
        codec.start()

        val pcmChunks = ArrayList<ShortArray>()
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false

        while (!outputDone) {
            if (!inputDone) {
                val inIdx = codec.dequeueInputBuffer(10_000)
                if (inIdx >= 0) {
                    val inBuf = codec.getInputBuffer(inIdx)!!
                    val size = extractor.readSampleData(inBuf, 0)
                    if (size < 0) {
                        codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        codec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }

            val outIdx = codec.dequeueOutputBuffer(info, 10_000)
            if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                val outFmt = codec.outputFormat
                sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                channelCount = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else if (outIdx >= 0) {
                val outBuf = codec.getOutputBuffer(outIdx)!!
                val chunk = ShortArray(info.size / 2)
                outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(chunk)
                pcmChunks.add(chunk)
                codec.releaseOutputBuffer(outIdx, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                    outputDone = true
                }
            }
        }

        codec.stop()
        codec.release()
        extractor.release()

        val totalShorts = pcmChunks.sumOf { it.size }
        val frames = totalShorts / max(1, channelCount)
        val channels = Array(channelCount) { FloatArray(frames) }
        var frameIdx = 0
        for (chunk in pcmChunks) {
            var i = 0
            while (i + channelCount <= chunk.size && frameIdx < frames) {
                for (c in 0 until channelCount) {
                    channels[c][frameIdx] = chunk[i + c] / 32768f
                }
                frameIdx++
                i += channelCount
            }
        }
        return Solo1Dsp.DecodedAudio(channels, sampleRate)
    }

    private fun queryFilename(uri: Uri): String? {
        if (uri.scheme == "file") return File(uri.path ?: "").name
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
        return null
    }
}
