package com.savagebuilder.app.ui.components

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

object DiceSoundEffects {
    private val audioScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val playMutex = Mutex()

    @Volatile
    private var currentJob: Job? = null

    fun playRollSound(
        isCriticalFailure: Boolean,
        hasExplosionOrRaise: Boolean
    ) {
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) return

        currentJob?.cancel()
        currentJob = audioScope.launch {
            playMutex.withLock {
                var track: AudioTrack? = null
                try {
                    val sampleRate = 22050
                    val durationMs = if (isCriticalFailure || hasExplosionOrRaise) 420 else 280
                    val totalSamples = (sampleRate * durationMs) / 1000
                    val pcm = ShortArray(totalSamples)
                    val rng = Random(System.nanoTime())

                    val clackTimesMs = listOf(10, 62, 128, 185)
                    for (clackMs in clackTimesMs) {
                        val startSample = (clackMs * sampleRate) / 1000
                        val clackLen = (sampleRate * 48) / 1000
                        val baseFreq = 260.0 + rng.nextDouble(0.0, 140.0)
                        for (i in 0 until clackLen) {
                            val idx = startSample + i
                            if (idx >= totalSamples) break
                            val t = i.toDouble() / sampleRate
                            val env = exp(-t * 85.0)
                            val woodKnock = sin(2.0 * PI * baseFreq * t) * 0.6 +
                                sin(2.0 * PI * (baseFreq * 2.35) * t) * 0.25 +
                                (rng.nextDouble(-1.0, 1.0) * 0.15)
                            val mixed = pcm[idx] + (woodKnock * env * 9500.0).toInt()
                            pcm[idx] = mixed.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        }
                    }

                    if (hasExplosionOrRaise) {
                        val chimeStart = (170 * sampleRate) / 1000
                        for (i in chimeStart until totalSamples) {
                            val t = (i - chimeStart).toDouble() / sampleRate
                            val env = exp(-t * 9.0)
                            val tone = (sin(2.0 * PI * 880.0 * t) + 0.5 * sin(2.0 * PI * 1318.5 * t)) * 0.5
                            val mixed = pcm[i] + (tone * env * 5200.0).toInt()
                            pcm[i] = mixed.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        }
                    } else if (isCriticalFailure) {
                        val thudStart = (160 * sampleRate) / 1000
                        for (i in thudStart until totalSamples) {
                            val t = (i - thudStart).toDouble() / sampleRate
                            val env = exp(-t * 10.5)
                            val tone = sin(2.0 * PI * 145.0 * t) + 0.6 * sin(2.0 * PI * 108.0 * t)
                            val mixed = pcm[i] + (tone * env * 6500.0).toInt()
                            pcm[i] = mixed.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        }
                    }

                    val bufferBytes = pcm.size * 2
                    val created = AudioTrack.Builder()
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
                    track = created

                    created.write(pcm, 0, pcm.size)
                    created.play()
                    delay(durationMs.toLong() + 80L)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                } finally {
                    track?.let { t ->
                        runCatching { t.stop() }
                        runCatching { t.release() }
                    }
                }
            }
        }
    }
}
