package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Zero-asset procedural tactical sound synthesizer using short pre-baked PCM buffers
 * played on low-latency static AudioTracks or lightweight worker threads.
 */
class TacticalAudioEngine {
    @Volatile
    var enabled: Boolean = true

    private val sampleRate = 22050
    private val shotPcm: ShortArray = synthesizeRifleShot()
    private val hitPcm: ShortArray = synthesizeHitMarker(isHeadshot = false)
    private val headshotPcm: ShortArray = synthesizeHitMarker(isHeadshot = true)
    private val reloadPcm: ShortArray = synthesizeReloadClick()
    private val emptyPcm: ShortArray = synthesizeEmptyClick()

    fun playShot() {
        if (!enabled) return
        playBuffer(shotPcm, 0.55f)
    }

    fun playHit(headshot: Boolean) {
        if (!enabled) return
        playBuffer(if (headshot) headshotPcm else hitPcm, 0.65f)
    }

    fun playReload() {
        if (!enabled) return
        playBuffer(reloadPcm, 0.5f)
    }

    fun playEmptyClick() {
        if (!enabled) return
        playBuffer(emptyPcm, 0.45f)
    }

    private fun playBuffer(pcm: ShortArray, volume: Float) {
        try {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val bufferBytes = maxOf(minBuf, pcm.size * 2)
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            if (track.state == AudioTrack.STATE_INITIALIZED) {
                track.setVolume(volume)
                track.write(pcm, 0, pcm.size)
                track.setNotificationMarkerPosition(pcm.size)
                track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                    override fun onMarkerReached(t: AudioTrack?) {
                        try {
                            t?.stop()
                            t?.release()
                        } catch (_: Throwable) {
                        }
                    }

                    override fun onPeriodicNotification(t: AudioTrack?) {}
                })
                track.play()
            } else {
                track.release()
            }
        } catch (_: Throwable) {
            // Gracefully ignore audio errors on headless/emulated audio devices
        }
    }

    private fun synthesizeRifleShot(): ShortArray {
        val len = (sampleRate * 0.11f).toInt()
        val out = ShortArray(len)
        val rng = Random(42)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val noise = rng.nextFloat() * 2f - 1f
            val punch = sin(2.0 * PI * (150.0 - 95.0 * (t / 0.11)) * t).toFloat()
            val env = exp(-t * 36.0).toFloat()
            val sample = (noise * 0.68f + punch * 0.45f) * env
            out[i] = (sample.coerceIn(-1f, 1f) * 30000f).toInt().toShort()
        }
        return out
    }

    private fun synthesizeHitMarker(isHeadshot: Boolean): ShortArray {
        val len = (sampleRate * 0.06f).toInt()
        val out = ShortArray(len)
        val freq = if (isHeadshot) 1680.0 else 960.0
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 60.0).toFloat()
            val tone = sin(2.0 * PI * freq * t).toFloat()
            val overtone = if (isHeadshot) sin(2.0 * PI * 2420.0 * t).toFloat() * 0.5f else 0f
            val sample = (tone * 0.7f + overtone) * env
            out[i] = (sample.coerceIn(-1f, 1f) * 26000f).toInt().toShort()
        }
        return out
    }

    private fun synthesizeReloadClick(): ShortArray {
        val len = (sampleRate * 0.08f).toInt()
        val out = ShortArray(len)
        val rng = Random(7)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 55.0).toFloat()
            val click = sin(2.0 * PI * 520.0 * t).toFloat() * 0.6f + (rng.nextFloat() * 2f - 1f) * 0.4f
            out[i] = ((click * env).coerceIn(-1f, 1f) * 24000f).toInt().toShort()
        }
        return out
    }

    private fun synthesizeEmptyClick(): ShortArray {
        val len = (sampleRate * 0.04f).toInt()
        val out = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 95.0).toFloat()
            val tone = sin(2.0 * PI * 720.0 * t).toFloat()
            out[i] = ((tone * env).coerceIn(-1f, 1f) * 20000f).toInt().toShort()
        }
        return out
    }
}
