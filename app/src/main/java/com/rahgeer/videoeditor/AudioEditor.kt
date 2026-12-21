package com.rahgeer.videoeditor

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import kotlin.math.exp

/** PCM audio processor for clip gain, EQ, noise gating, and fades. */
internal class AudioFxProcessor(
    private val gain: Float,
    private val eqMode: Int,
    private val gateLevel: Int,
    private val fadeInMs: Int,
    private val fadeOutMs: Int,
    private val totalMs: Long
) : BaseAudioProcessor() {
    private var channels = 2
    private var sampleRate = 44100
    private var lpLow = FloatArray(2)
    private var lpHigh = FloatArray(2)
    private var env = 0f
    private var frames = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        channels = inputAudioFormat.channelCount
        sampleRate = inputAudioFormat.sampleRate
        lpLow = FloatArray(channels)
        lpHigh = FloatArray(channels)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val out = replaceOutputBuffer(inputBuffer.remaining())
        val aLow = 1f - exp(-2.0 * Math.PI * 200.0 / sampleRate).toFloat()
        val aHigh = 1f - exp(-2.0 * Math.PI * 3000.0 / sampleRate).toFloat()
        val envA = 1f - exp(-1.0 / (sampleRate * 0.02)).toFloat()
        val gate = when (gateLevel) {
            1 -> 0.01f
            2 -> 0.02f
            3 -> 0.04f
            else -> 0f
        } * 32768f
        val samples = FloatArray(channels)

        while (inputBuffer.remaining() >= 2 * channels) {
            val tMs = frames * 1000f / sampleRate
            var fade = 1f
            if (fadeInMs > 0 && tMs < fadeInMs) {
                fade = tMs / fadeInMs
            }
            if (fadeOutMs > 0) {
                val left = totalMs - tMs
                if (left < fadeOutMs) {
                    val f = (left / fadeOutMs).coerceIn(0f, 1f)
                    if (f < fade) fade = f
                }
            }
            var peak = 0f
            for (ch in 0 until channels) {
                val x0 = inputBuffer.short.toFloat()
                var x = x0
                if (eqMode == 1 || eqMode == 3) {
                    lpLow[ch] += aLow * (x0 - lpLow[ch])
                    x += (if (eqMode == 3) 0.7f else 1.2f) * lpLow[ch]
                }
                if (eqMode == 2 || eqMode == 3) {
                    lpHigh[ch] += aHigh * (x0 - lpHigh[ch])
                    x += (if (eqMode == 3) 0.6f else 1.0f) * (x0 - lpHigh[ch])
                }
                samples[ch] = x
                val a = if (x < 0f) -x else x
                if (a > peak) peak = a
            }
            env += envA * (peak - env)
            var g = gain * fade
            if (gate > 0f && env < gate) g *= 0.15f
            for (ch in 0 until channels) {
                val v = (samples[ch] * g).toInt().coerceIn(-32768, 32767)
                out.putShort(v.toShort())
            }
            frames++
        }
        while (inputBuffer.hasRemaining()) {
            inputBuffer.get()
        }
        out.flip()
    }
}

