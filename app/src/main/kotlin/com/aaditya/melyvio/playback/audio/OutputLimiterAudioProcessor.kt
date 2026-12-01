package com.aaditya.melyvio.playback.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.tanh

/**
 * Final stage of the audio chain (runs AFTER the equalizer).
 *
 * It applies every "make it louder" gain in one place (Audio booster, normalization make-up gain and
 * the external speaker / Bluetooth compensation) and then protects the result with a smooth,
 * channel-linked peak limiter instead of hard clipping. A limiter reduces the gain only when the signal
 * would go over the ceiling, so the sound stays clean and punchy even when it is boosted a lot.
 */
@UnstableApi
class OutputLimiterAudioProcessor : BaseAudioProcessor() {
    private var encoding = C.ENCODING_INVALID
    private var bytesPerSample = 0
    private var channels = 0
    private var attackCoef = 0.2
    private var releaseCoef = 0.0005
    private var gainSmoothCoef = 0.001

    // Gains (linear). Written from other threads, read on the audio thread.
    @Volatile private var boostLinear = 1.0
    @Volatile private var routeLinear = 1.0
    @Volatile private var makeupLinear = 1.0

    // State used only on the audio thread
    private var smoothedGain = 1.0
    private var limiterGain = 1.0
    private var frame = DoubleArray(2)

    /** Audio booster. 0..100 % maps to 0..+[MAX_BOOST_DB] dB (a clean, usable range). */
    fun setBoostPercent(percent: Int) {
        val db = percent.coerceIn(0, 100) / 100.0 * MAX_BOOST_DB
        boostLinear = 10.0.pow(db / 20.0)
    }

    /** Extra gain for external outputs (Bluetooth / DJ speaker) that play much quieter than the phone speaker. */
    fun setRouteGainDb(db: Double) {
        routeLinear = 10.0.pow(db.coerceIn(0.0, MAX_ROUTE_DB) / 20.0)
    }

    /** Positive normalization gain handed over by [VolumeNormalizationAudioProcessor]. */
    fun setMakeupLinear(linear: Double) {
        makeupLinear = if (linear > 1.0) linear else 1.0
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        encoding = inputAudioFormat.encoding
        bytesPerSample =
            when (encoding) {
                C.ENCODING_PCM_16BIT -> 2
                C.ENCODING_PCM_24BIT -> 3
                C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 4
                else -> throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
            }
        channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        if (frame.size < channels) frame = DoubleArray(channels)
        val sr = inputAudioFormat.sampleRate.coerceAtLeast(8000).toDouble()
        attackCoef = 1.0 - exp(-1.0 / (sr * ATTACK_SECONDS))
        releaseCoef = 1.0 - exp(-1.0 / (sr * RELEASE_SECONDS))
        gainSmoothCoef = 1.0 - exp(-1.0 / (sr * GAIN_SMOOTH_SECONDS))
        return inputAudioFormat
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        limiterGain = 1.0
        smoothedGain = boostLinear * routeLinear * makeupLinear
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return
        val size = inputBuffer.remaining()
        val output = replaceOutputBuffer(size)

        val targetGain = boostLinear * routeLinear * makeupLinear
        // Nothing to do: unity gain and the limiter has fully recovered -> bit-perfect pass-through.
        if (targetGain == 1.0 && smoothedGain == 1.0 && limiterGain > 0.9999) {
            output.put(inputBuffer)
            output.flip()
            return
        }

        inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        output.order(ByteOrder.LITTLE_ENDIAN)

        val frameCount = size / (bytesPerSample * channels)
        repeat(frameCount) {
            // 1. read one frame as normalized doubles
            for (c in 0 until channels) frame[c] = readSample(inputBuffer)

            // 2. smooth gain (no clicks when the slider / route changes)
            smoothedGain += (targetGain - smoothedGain) * gainSmoothCoef
            if (abs(targetGain - smoothedGain) < 1e-6) smoothedGain = targetGain

            // 3. apply gain + find the loudest channel of this frame (linked => stereo image stays stable)
            var peak = 0.0
            for (c in 0 until channels) {
                val v = frame[c] * smoothedGain
                frame[c] = v
                peak = max(peak, abs(v))
            }

            // 4. limiter envelope: fast attack, slow release
            val wanted = if (peak > CEILING) CEILING / peak else 1.0
            val coef = if (wanted < limiterGain) attackCoef else releaseCoef
            limiterGain += (wanted - limiterGain) * coef
            if (limiterGain > 0.99999) limiterGain = 1.0

            // 5. write (tiny soft safety stage only catches the rare transient that beats the attack)
            for (c in 0 until channels) writeSample(output, safety(frame[c] * limiterGain))
        }

        // keep alignment if the buffer ever contains a partial frame
        while (inputBuffer.hasRemaining()) output.put(inputBuffer.get())
        output.flip()
    }

    private fun safety(value: Double): Double {
        val a = abs(value)
        return if (a <= SAFETY_KNEE) value else sign(value) * (SAFETY_KNEE + (1.0 - SAFETY_KNEE) * tanh((a - SAFETY_KNEE) / (1.0 - SAFETY_KNEE)))
    }

    private fun readSample(buffer: ByteBuffer): Double =
        when (encoding) {
            C.ENCODING_PCM_16BIT -> buffer.getShort() / 32768.0
            C.ENCODING_PCM_24BIT -> {
                val b0 = buffer.get().toInt() and 0xFF
                val b1 = buffer.get().toInt() and 0xFF
                val b2 = buffer.get().toInt()
                ((b2 shl 16) or (b1 shl 8) or b0) / 8388608.0
            }
            C.ENCODING_PCM_32BIT -> buffer.getInt() / 2147483648.0
            else -> buffer.getFloat().toDouble()
        }

    private fun writeSample(
        buffer: ByteBuffer,
        value: Double,
    ) {
        when (encoding) {
            C.ENCODING_PCM_16BIT ->
                buffer.putShort((value * 32767.0).roundToInt().coerceIn(-32768, 32767).toShort())
            C.ENCODING_PCM_24BIT -> {
                val v = (value * 8388607.0).roundToInt().coerceIn(-8388608, 8388607)
                buffer.put((v and 0xFF).toByte())
                buffer.put(((v shr 8) and 0xFF).toByte())
                buffer.put(((v shr 16) and 0xFF).toByte())
            }
            C.ENCODING_PCM_32BIT ->
                buffer.putInt((value * 2147483647.0).toLong().coerceIn(-2147483648L, 2147483647L).toInt())
            else -> buffer.putFloat(value.coerceIn(-1.0, 1.0).toFloat())
        }
    }

    override fun onReset() {
        encoding = C.ENCODING_INVALID
        bytesPerSample = 0
        channels = 0
        limiterGain = 1.0
        smoothedGain = 1.0
    }

    companion object {
        /** Audio booster range: 100 % = +9 dB (about 2.8x), kept clean by the limiter. */
        const val MAX_BOOST_DB = 9.0
        const val MAX_ROUTE_DB = 9.0

        private const val CEILING = 0.89 // about -1 dBFS
        private const val SAFETY_KNEE = 0.97
        private const val ATTACK_SECONDS = 0.0002
        private const val RELEASE_SECONDS = 0.12
        private const val GAIN_SMOOTH_SECONDS = 0.02
    }
}
