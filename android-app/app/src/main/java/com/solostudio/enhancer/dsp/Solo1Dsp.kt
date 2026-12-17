package com.solostudio.enhancer.dsp

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.expm1
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object Solo1Dsp {
    const val SAMPLE_RATE = 48_000
    const val N_FFT = 960
    const val HOP_SIZE = 480
    const val FREQ_BINS = N_FFT / 2 + 1 // 481
    const val NB_ERB = 32
    const val NB_DF = 96
    const val MIN_NB_ERB_FREQS = 2
    const val CHUNK_FRAMES = 200

    private val vorbisWin: FloatArray by lazy {
        FloatArray(N_FFT) { t ->
            val inner = sin(PI * (t + 0.5) / N_FFT)
            sin(0.5 * PI * inner * inner).toFloat()
        }
    }

    private val erbFilterbank: Array<FloatArray> by lazy { buildErbFilterbank() }

    // Precomputed twiddle tables for 960 = 64 * 15 mixed-radix FFT
    private const val N1 = 64
    private const val N2 = 15
    private val cos64 = DoubleArray(64) { k -> cos(2.0 * PI * k / 64.0) }
    private val sin64 = DoubleArray(64) { k -> sin(2.0 * PI * k / 64.0) }
    private val twiddleCos = Array(N1) { k1 -> DoubleArray(N2) { n2 -> cos(2.0 * PI * k1 * n2 / N_FFT) } }
    private val twiddleSin = Array(N1) { k1 -> DoubleArray(N2) { n2 -> sin(2.0 * PI * k1 * n2 / N_FFT) } }
    private val cos15 = Array(N2) { k -> DoubleArray(N2) { n -> cos(2.0 * PI * k * n / N2) } }
    private val sin15 = Array(N2) { k -> DoubleArray(N2) { n -> sin(2.0 * PI * k * n / N2) } }

    fun window(): FloatArray = vorbisWin
    fun erbFb(): Array<FloatArray> = erbFilterbank

    private fun hzToErb(hz: Double): Double = 9.265 * ln(1.0 + hz / (24.7 * 9.265))
    private fun erbToHz(erb: Double): Double = 24.7 * 9.265 * expm1(erb / 9.265)

    private fun buildErbFilterbank(): Array<FloatArray> {
        val erb0 = hzToErb(0.0)
        val erbMax = hzToErb(SAMPLE_RATE / 2.0)
        val binWidth = SAMPLE_RATE.toDouble() / N_FFT
        val fb = Array(FREQ_BINS) { FloatArray(NB_ERB) }
        var bPrev = 0
        for (i in 0 until NB_ERB) {
            val edge = erb0 + (erbMax - erb0) * (i + 1) / NB_ERB
            var bNext = (erbToHz(edge) / binWidth).roundToInt()
            bNext = max(bNext, bPrev + MIN_NB_ERB_FREQS)
            if (i == NB_ERB - 1) bNext = FREQ_BINS
            bNext = min(bNext, FREQ_BINS)
            val width = max(1, bNext - bPrev)
            val w = 1.0f / width
            for (b in bPrev until bNext) {
                fb[b][i] = w
            }
            bPrev = bNext
        }
        return fb
    }

    /**
     * Exact 960-point real-to-complex FFT returning [FREQ_BINS * 2] interleaved (re, im)
     * normalized by 1 / N_FFT.
     */
    fun forwardStftFrame(frame: FloatArray, outRe: FloatArray, outIm: FloatArray) {
        // Cooley-Tukey 960 = 64 x 15: n = 15*n1 + n2, k = 64*k2 + k1
        val gRe = DoubleArray(N_FFT)
        val gIm = DoubleArray(N_FFT)

        val bufRe = DoubleArray(N1)
        val bufIm = DoubleArray(N1)

        // Step 1: 15 FFTs of size 64
        for (n2 in 0 until N2) {
            for (n1 in 0 until N1) {
                bufRe[n1] = frame[N2 * n1 + n2].toDouble()
                bufIm[n1] = 0.0
            }
            fft64(bufRe, bufIm, inverse = false)
            for (k1 in 0 until N1) {
                val c = twiddleCos[k1][n2]
                val s = twiddleSin[k1][n2]
                val r = bufRe[k1]
                val im = bufIm[k1]
                val idx = k1 * N2 + n2
                gRe[idx] = r * c + im * s
                gIm[idx] = im * c - r * s
            }
        }

        // Step 2: 64 DFTs of size 15 (only need k = 0..480)
        val invN = 1.0f / N_FFT
        for (k in 0 until FREQ_BINS) {
            val k1 = k % N1
            val k2 = k / N1
            var sumRe = 0.0
            var sumIm = 0.0
            val base = k1 * N2
            val cRow = cos15[k2]
            val sRow = sin15[k2]
            for (n2 in 0 until N2) {
                val xr = gRe[base + n2]
                val xi = gIm[base + n2]
                val c = cRow[n2]
                val s = sRow[n2]
                sumRe += xr * c + xi * s
                sumIm += xi * c - xr * s
            }
            outRe[k] = (sumRe * invN).toFloat()
            outIm[k] = (sumIm * invN).toFloat()
        }
    }

    /**
     * Exact 960-point complex-to-real iFFT from [FREQ_BINS] (re, im) scaled by N_FFT.
     */
    fun inverseStftFrame(inRe: FloatArray, inIm: FloatArray, outTime: FloatArray) {
        val fullRe = DoubleArray(N_FFT)
        val fullIm = DoubleArray(N_FFT)
        for (k in 0 until FREQ_BINS) {
            fullRe[k] = inRe[k].toDouble() * N_FFT
            fullIm[k] = inIm[k].toDouble() * N_FFT
        }
        for (k in 1 until N_FFT / 2) {
            fullRe[N_FFT - k] = fullRe[k]
            fullIm[N_FFT - k] = -fullIm[k]
        }

        val gRe = DoubleArray(N_FFT)
        val gIm = DoubleArray(N_FFT)
        val bufRe = DoubleArray(N1)
        val bufIm = DoubleArray(N1)

        for (n2 in 0 until N2) {
            for (n1 in 0 until N1) {
                val idx = N2 * n1 + n2
                bufRe[n1] = fullRe[idx]
                bufIm[n1] = fullIm[idx]
            }
            fft64(bufRe, bufIm, inverse = true)
            for (k1 in 0 until N1) {
                val c = twiddleCos[k1][n2]
                val s = twiddleSin[k1][n2]
                val r = bufRe[k1]
                val im = bufIm[k1]
                val idx = k1 * N2 + n2
                gRe[idx] = r * c - im * s
                gIm[idx] = im * c + r * s
            }
        }

        val invN = 1.0 / N_FFT
        for (k in 0 until N_FFT) {
            val k1 = k % N1
            val k2 = k / N1
            var sumRe = 0.0
            val base = k1 * N2
            val cRow = cos15[k2]
            val sRow = sin15[k2]
            for (n2 in 0 until N2) {
                sumRe += gRe[base + n2] * cRow[n2] - gIm[base + n2] * sRow[n2]
            }
            outTime[k] = (sumRe * invN).toFloat()
        }
    }

    private fun fft64(re: DoubleArray, im: DoubleArray, inverse: Boolean) {
        // Bit-reversal permutation for N = 64 (6 bits)
        var j = 0
        for (i in 1 until 64) {
            var bit = 32
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }

        var len = 2
        while (len <= 64) {
            val half = len / 2
            val step = 64 / len
            for (i in 0 until 64 step len) {
                for (k in 0 until half) {
                    val idx = k * step
                    val c = cos64[idx]
                    val s = if (inverse) sin64[idx] else -sin64[idx]
                    val uR = re[i + k]
                    val uI = im[i + k]
                    val vR = re[i + k + half] * c - im[i + k + half] * s
                    val vI = re[i + k + half] * s + im[i + k + half] * c
                    re[i + k] = uR + vR
                    im[i + k] = uI + vI
                    re[i + k + half] = uR - vR
                    im[i + k + half] = uI - vI
                }
            }
            len = len shl 1
        }
    }

    fun resampleChannel(input: FloatArray, origSr: Int, targetSr: Int = SAMPLE_RATE): FloatArray {
        if (origSr == targetSr || input.isEmpty()) return input
        val ratio = origSr.toDouble() / targetSr.toDouble()
        val outLen = max(1, (input.size / ratio).roundToInt())
        val out = FloatArray(outLen)
        for (i in 0 until outLen) {
            val pos = i * ratio
            val i0 = pos.toInt().coerceIn(0, input.lastIndex)
            val i1 = min(i0 + 1, input.lastIndex)
            val frac = (pos - i0).toFloat()
            out[i] = input[i0] + (input[i1] - input[i0]) * frac
        }
        return out
    }

    data class ChunkFeatures(
        val nChunks: Int,
        val origLen: Int,
        val spec: FloatArray,      // [nChunks, 200, 481, 2]
        val featErb: FloatArray,   // [nChunks, 200, 32]
        val featSpec: FloatArray   // [nChunks, 200, 96, 2]
    )

    fun extractChunkFeatures(mono48k: FloatArray): ChunkFeatures {
        val origLen = mono48k.size
        val chunkSamples = CHUNK_FRAMES * HOP_SIZE // 96,000
        val rem = origLen % chunkSamples
        val padSamples = if (origLen == 0) chunkSamples else if (rem != 0) chunkSamples - rem else 0
        val totalBody = origLen + padSamples
        val padded = FloatArray(HOP_SIZE + totalBody + N_FFT)
        mono48k.copyInto(padded, destinationOffset = HOP_SIZE)

        val nChunks = totalBody / chunkSamples
        val totalFrames = nChunks * CHUNK_FRAMES

        val spec = FloatArray(nChunks * CHUNK_FRAMES * FREQ_BINS * 2)
        val featErb = FloatArray(nChunks * CHUNK_FRAMES * NB_ERB)
        val featSpec = FloatArray(nChunks * CHUNK_FRAMES * NB_DF * 2)

        val frameBuf = FloatArray(N_FFT)
        val reBuf = FloatArray(FREQ_BINS)
        val imBuf = FloatArray(FREQ_BINS)
        val win = vorbisWin
        val fb = erbFilterbank

        for (c in 0 until nChunks) {
            val erbChunk = FloatArray(CHUNK_FRAMES * NB_ERB)
            val dfRe = FloatArray(CHUNK_FRAMES * NB_DF)
            val dfIm = FloatArray(CHUNK_FRAMES * NB_DF)

            for (f in 0 until CHUNK_FRAMES) {
                val globalFrame = c * CHUNK_FRAMES + f
                val start = globalFrame * HOP_SIZE
                for (k in 0 until N_FFT) {
                    frameBuf[k] = padded[start + k] * win[k]
                }
                forwardStftFrame(frameBuf, reBuf, imBuf)

                val specBase = ((c * CHUNK_FRAMES + f) * FREQ_BINS) * 2
                for (b in 0 until FREQ_BINS) {
                    spec[specBase + b * 2] = reBuf[b]
                    spec[specBase + b * 2 + 1] = imBuf[b]
                }

                // ERB log10 power
                val erbFrameBase = f * NB_ERB
                val powBins = FloatArray(FREQ_BINS) { b -> reBuf[b] * reBuf[b] + imBuf[b] * imBuf[b] }
                for (e in 0 until NB_ERB) {
                    var sum = 0f
                    for (b in 0 until FREQ_BINS) {
                        val w = fb[b][e]
                        if (w > 0f) sum += powBins[b] * w
                    }
                    erbChunk[erbFrameBase + e] = log10(max(sum, 1e-10f))
                }

                val dfFrameBase = f * NB_DF
                for (b in 0 until NB_DF) {
                    dfRe[dfFrameBase + b] = reBuf[b]
                    dfIm[dfFrameBase + b] = imBuf[b]
                }
            }

            // Per-chunk ERB mean/std normalization
            for (e in 0 until NB_ERB) {
                var mean = 0.0
                for (f in 0 until CHUNK_FRAMES) mean += erbChunk[f * NB_ERB + e]
                mean /= CHUNK_FRAMES
                var variance = 0.0
                for (f in 0 until CHUNK_FRAMES) {
                    val d = erbChunk[f * NB_ERB + e] - mean
                    variance += d * d
                }
                val std = sqrt(variance / CHUNK_FRAMES) + 1e-8
                for (f in 0 until CHUNK_FRAMES) {
                    val outIdx = (c * CHUNK_FRAMES + f) * NB_ERB + e
                    featErb[outIdx] = ((erbChunk[f * NB_ERB + e] - mean) / std).toFloat()
                }
            }

            // Per-chunk DF RMS normalization
            for (b in 0 until NB_DF) {
                var meanMagSq = 0.0
                for (f in 0 until CHUNK_FRAMES) {
                    val idx = f * NB_DF + b
                    meanMagSq += dfRe[idx] * dfRe[idx] + dfIm[idx] * dfIm[idx] + 1e-8
                }
                val rms = sqrt(meanMagSq / CHUNK_FRAMES + 1e-8).toFloat()
                for (f in 0 until CHUNK_FRAMES) {
                    val srcIdx = f * NB_DF + b
                    val dstIdx = ((c * CHUNK_FRAMES + f) * NB_DF + b) * 2
                    featSpec[dstIdx] = dfRe[srcIdx] / rms
                    featSpec[dstIdx + 1] = dfIm[srcIdx] / rms
                }
            }
        }

        return ChunkFeatures(nChunks, origLen, spec, featErb, featSpec)
    }

    fun reconstructAudio(specEnhanced: FloatArray, nChunks: Int, targetSamples: Int): FloatArray {
        val totalFrames = nChunks * CHUNK_FRAMES
        val outLen = totalFrames * HOP_SIZE + N_FFT
        val output = FloatArray(outLen)
        val reBuf = FloatArray(FREQ_BINS)
        val imBuf = FloatArray(FREQ_BINS)
        val timeBuf = FloatArray(N_FFT)
        val win = vorbisWin

        for (f in 0 until totalFrames) {
            val specBase = f * FREQ_BINS * 2
            for (b in 0 until FREQ_BINS) {
                reBuf[b] = specEnhanced[specBase + b * 2]
                imBuf[b] = specEnhanced[specBase + b * 2 + 1]
            }
            inverseStftFrame(reBuf, imBuf, timeBuf)
            val start = f * HOP_SIZE
            for (k in 0 until N_FFT) {
                output[start + k] += timeBuf[k] * win[k]
            }
        }

        val result = FloatArray(targetSamples)
        val copyLen = min(targetSamples, outLen - HOP_SIZE)
        if (copyLen > 0) {
            output.copyInto(result, destinationOffset = 0, startIndex = HOP_SIZE, endIndex = HOP_SIZE + copyLen)
        }
        return result
    }

    // ITU-R BS.1770-4 K-weighting at 48 kHz
    private val b1 = doubleArrayOf(1.53512485958697, -2.69169618940638, 1.19839281085285)
    private val a1 = doubleArrayOf(1.0, -1.69065929318241, 0.73248077421585)
    private val b2 = doubleArrayOf(1.0, -2.0, 1.0)
    private val a2 = doubleArrayOf(1.0, -1.99004745483398, 0.99007225036621)

    private fun biquad(x: FloatArray, b: DoubleArray, a: DoubleArray): DoubleArray {
        val y = DoubleArray(x.size)
        var x1 = 0.0; var x2 = 0.0
        var y1 = 0.0; var y2 = 0.0
        for (i in x.indices) {
            val x0 = x[i].toDouble()
            val y0 = b[0] * x0 + b[1] * x1 + b[2] * x2 - a[1] * y1 - a[2] * y2
            y[i] = y0
            x2 = x1; x1 = x0
            y2 = y1; y1 = y0
        }
        return y
    }

    private fun biquadD(x: DoubleArray, b: DoubleArray, a: DoubleArray): DoubleArray {
        val y = DoubleArray(x.size)
        var x1 = 0.0; var x2 = 0.0
        var y1 = 0.0; var y2 = 0.0
        for (i in x.indices) {
            val x0 = x[i]
            val y0 = b[0] * x0 + b[1] * x1 + b[2] * x2 - a[1] * y1 - a[2] * y2
            y[i] = y0
            x2 = x1; x1 = x0
            y2 = y1; y1 = y0
        }
        return y
    }

    fun measureLufs(channels: Array<FloatArray>, sr: Int = SAMPLE_RATE): Float {
        if (channels.isEmpty() || channels[0].isEmpty()) return -70.0f
        val kw = Array(channels.size) { c -> biquadD(biquad(channels[c], b1, a1), b2, a2) }
        val nSamples = kw[0].size
        val blockLen = (0.4 * sr).toInt()
        val step = (0.1 * sr).toInt()
        if (nSamples < blockLen) {
            var power = 0.0
            for (c in kw.indices) {
                var sumSq = 0.0
                for (v in kw[c]) sumSq += v * v
                power += sumSq / nSamples
            }
            return (-0.691 + 10.0 * log10(max(power, 1e-12))).toFloat()
        }

        val blockPowers = ArrayList<Double>()
        var s = 0
        while (s <= nSamples - blockLen) {
            var power = 0.0
            for (c in kw.indices) {
                var sumSq = 0.0
                for (i in s until s + blockLen) {
                    val v = kw[c][i]
                    sumSq += v * v
                }
                power += sumSq / blockLen
            }
            blockPowers.add(power)
            s += step
        }

        val absValid = blockPowers.filter { -0.691 + 10.0 * log10(max(it, 1e-12)) > -70.0 }
        if (absValid.isEmpty()) return -70.0f
        val gammaA = -0.691 + 10.0 * log10(max(absValid.average(), 1e-12))
        val relValid = blockPowers.filter { -0.691 + 10.0 * log10(max(it, 1e-12)) > gammaA - 10.0 }
        if (relValid.isEmpty()) return gammaA.toFloat()
        return (-0.691 + 10.0 * log10(max(relValid.average(), 1e-12))).toFloat()
    }

    fun measureTruePeakDbfs(channels: Array<FloatArray>): Float {
        var peak = 0.0
        for (ch in channels) {
            for (i in 0 until ch.size - 1) {
                val a = ch[i].toDouble()
                val b = ch[i + 1].toDouble()
                for (k in 0..3) {
                    val v = abs(a + (b - a) * (k * 0.25))
                    if (v > peak) peak = v
                }
            }
            if (ch.isNotEmpty()) {
                peak = max(peak, abs(ch.last().toDouble()))
            }
        }
        return (20.0 * log10(max(peak, 1e-12))).toFloat()
    }

    fun masterAudio(
        channels: Array<FloatArray>,
        targetLufs: Float?,
        ceilingDbfs: Float,
        balanceChannels: Boolean
    ): Array<FloatArray> {
        val out = Array(channels.size) { c -> channels[c].copyOf() }
        if (targetLufs != null) {
            if (balanceChannels && out.size > 1) {
                for (c in out.indices) {
                    val chLufs = measureLufs(arrayOf(out[c]), SAMPLE_RATE)
                    val gainDb = (targetLufs - chLufs).coerceIn(-24f, 24f)
                    val gain = 10.0f.pow(gainDb / 20f)
                    for (i in out[c].indices) out[c][i] *= gain
                }
            } else {
                val curLufs = measureLufs(out, SAMPLE_RATE)
                val gainDb = (targetLufs - curLufs).coerceIn(-24f, 24f)
                val gain = 10.0f.pow(gainDb / 20f)
                for (c in out.indices) {
                    for (i in out[c].indices) out[c][i] *= gain
                }
            }
        }

        // True-peak ceiling limiter
        val ceilingLin = 10.0f.pow(ceilingDbfs / 20f)
        val nSamples = out[0].size
        for (i in 0 until nSamples) {
            var framePeak = 0f
            for (c in out.indices) {
                val a = abs(out[c][i])
                if (a > framePeak) framePeak = a
            }
            if (framePeak > ceilingLin) {
                val scale = ceilingLin / framePeak
                for (c in out.indices) out[c][i] *= scale
            }
        }
        return out
    }

    fun computePeaks(channels: Array<FloatArray>, bins: Int = 120): List<Float> {
        if (channels.isEmpty() || channels[0].isEmpty()) return List(bins) { 0f }
        val total = channels[0].size
        val step = max(1, total / bins)
        val raw = FloatArray(bins)
        var globalMax = 1e-5f
        for (b in 0 until bins) {
            val start = b * step
            val end = min(total, start + step)
            var peak = 0f
            for (i in start until end) {
                var sum = 0f
                for (c in channels.indices) sum += abs(channels[c][i])
                val avg = sum / channels.size
                if (avg > peak) peak = avg
            }
            raw[b] = peak
            if (peak > globalMax) globalMax = peak
        }
        val norm = max(globalMax, 0.2f)
        return raw.map { (it / norm).coerceIn(0f, 1f) }
    }

    data class DecodedAudio(val channels: Array<FloatArray>, val sampleRate: Int)

    fun readWav(stream: InputStream): DecodedAudio {
        val bytes = stream.readBytes()
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        require(bytes.size >= 44) { "Invalid WAV file" }
        buf.position(12)
        var audioFormat = 1
        var numChannels = 1
        var sampleRate = SAMPLE_RATE
        var bitsPerSample = 16
        var dataOffset = -1
        var dataSize = 0

        while (buf.remaining() >= 8) {
            val chunkId = ByteArray(4).also { buf.get(it) }.toString(Charsets.US_ASCII)
            val chunkSize = buf.int
            if (chunkId == "fmt ") {
                audioFormat = buf.short.toInt() and 0xFFFF
                numChannels = buf.short.toInt() and 0xFFFF
                sampleRate = buf.int
                buf.int // byteRate
                buf.short // blockAlign
                bitsPerSample = buf.short.toInt() and 0xFFFF
                val extra = chunkSize - 16
                if (extra > 0) buf.position(buf.position() + extra)
            } else if (chunkId == "data") {
                dataOffset = buf.position()
                dataSize = min(chunkSize, bytes.size - dataOffset)
                break
            } else {
                buf.position(min(bytes.size, buf.position() + chunkSize))
            }
        }
        require(dataOffset >= 0) { "WAV missing data chunk" }
        val bytesPerSample = bitsPerSample / 8
        val frameCount = dataSize / (numChannels * bytesPerSample)
        val channels = Array(numChannels) { FloatArray(frameCount) }
        buf.position(dataOffset)

        for (i in 0 until frameCount) {
            for (c in 0 until numChannels) {
                channels[c][i] = when {
                    audioFormat == 3 && bitsPerSample == 32 -> buf.float
                    bitsPerSample == 16 -> buf.short / 32768f
                    bitsPerSample == 24 -> {
                        val b0 = buf.get().toInt() and 0xFF
                        val b1 = buf.get().toInt() and 0xFF
                        val b2 = buf.get().toInt()
                        val sample = (b2 shl 16) or (b1 shl 8) or b0
                        sample / 8388608f
                    }
                    bitsPerSample == 32 -> buf.int / 2147483648f
                    else -> 0f
                }
            }
        }
        return DecodedAudio(channels, sampleRate)
    }

    fun writeWav16(file: File, channels: Array<FloatArray>, sampleRate: Int = SAMPLE_RATE) {
        val numChannels = channels.size
        val numSamples = channels[0].size
        val dataBytes = numSamples * numChannels * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataBytes)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(numChannels.toShort())
            putInt(sampleRate)
            putInt(sampleRate * numChannels * 2)
            putShort((numChannels * 2).toShort())
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataBytes)
        }
        val pcmBuf = ByteBuffer.allocate(dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until numSamples) {
            for (c in 0 until numChannels) {
                val s = (channels[c][i].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                pcmBuf.putShort(s)
            }
        }
        FileOutputStream(file).use { out ->
            out.write(header.array())
            out.write(pcmBuf.array())
        }
    }
}
