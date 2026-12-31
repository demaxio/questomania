package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.data.MediaStoreManager
import com.example.model.MusicPlayMode
import com.example.model.SoundEffect
import java.io.File
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Dual-channel audio engine allowing one cyclic background track and one
 * optional one-shot melody delayed by 1 second after entering a scene.
 */
class SoundEngine(private val mediaStore: MediaStoreManager) {

    private val handler = Handler(Looper.getMainLooper())
    private var pendingOnceRunnable: Runnable? = null

    private var loopPlayer: MediaPlayer? = null
    private var currentLoopKey: String = ""

    private var oncePlayer: MediaPlayer? = null
    private var currentOnceKey: String = ""
    private var currentOnceSceneTag: String = ""

    private var muted: Boolean = false

    fun setMuted(isMuted: Boolean) {
        muted = isMuted
        val loopVol = if (muted) 0f else 0.68f
        val onceVol = if (muted) 0f else 0.85f
        runCatching { loopPlayer?.setVolume(loopVol, loopVol) }
        runCatching { oncePlayer?.setVolume(onceVol, onceVol) }
    }

    /**
     * Plays scene audio: [loopAssetKey] loops continuously across scenes if unchanged;
     * [onceAssetKey] fires ONCE after [onceDelayMs] (default 1000 ms) per scene transition.
     */
    fun playSceneAudio(
        loopAssetKey: String,
        onceAssetKey: String,
        sceneTag: String,
        onceDelayMs: Long = 1000L
    ) {
        if (loopAssetKey.isBlank()) {
            stopLoop()
        } else if (loopAssetKey != currentLoopKey || loopPlayer?.isPlaying != true) {
            startLoop(loopAssetKey)
        }

        if (onceAssetKey.isBlank()) {
            stopOnce()
        } else if (!(onceAssetKey == currentOnceKey && sceneTag.isNotBlank() && sceneTag == currentOnceSceneTag)) {
            scheduleOnce(onceAssetKey, sceneTag, onceDelayMs)
        }
    }

    /**
     * Legacy / preview playback entrypoint.
     */
    fun playTrack(
        assetKey: String,
        playMode: MusicPlayMode = MusicPlayMode.LOOP,
        sceneTag: String = ""
    ) {
        if (assetKey.isBlank()) {
            stop()
            return
        }
        if (playMode == MusicPlayMode.LOOP) {
            playSceneAudio(loopAssetKey = assetKey, onceAssetKey = "", sceneTag = sceneTag)
        } else {
            playSceneAudio(loopAssetKey = "", onceAssetKey = assetKey, sceneTag = sceneTag, onceDelayMs = 0L)
        }
    }

    private fun startLoop(assetKey: String) {
        val file: File = mediaStore.resolveAudioFile(assetKey) ?: run {
            stopLoop()
            return
        }
        stopLoop()
        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .build()
                )
                setDataSource(file.absolutePath)
                isLooping = true
                val vol = if (muted) 0f else 0.68f
                setVolume(vol, vol)
                prepare()
                start()
            }
            loopPlayer = mp
            currentLoopKey = assetKey
        }.onFailure { err ->
            Log.w("SoundEngine", "Failed to play loop audio $assetKey: ${err.message}")
            stopLoop()
        }
    }

    private fun scheduleOnce(assetKey: String, sceneTag: String, delayMs: Long) {
        stopOnce()
        val file: File = mediaStore.resolveAudioFile(assetKey) ?: return
        currentOnceKey = assetKey
        currentOnceSceneTag = sceneTag
        val runnable = Runnable {
            pendingOnceRunnable = null
            runCatching {
                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .build()
                    )
                    setDataSource(file.absolutePath)
                    isLooping = false
                    val vol = if (muted) 0f else 0.85f
                    setVolume(vol, vol)
                    setOnCompletionListener { finished ->
                        runCatching { finished.release() }
                        if (oncePlayer === finished) oncePlayer = null
                    }
                    prepare()
                    start()
                }
                oncePlayer = mp
            }.onFailure { err ->
                Log.w("SoundEngine", "Failed to play one-shot audio $assetKey: ${err.message}")
                stopOnce()
            }
        }
        pendingOnceRunnable = runnable
        if (delayMs <= 0L) runnable.run() else handler.postDelayed(runnable, delayMs)
    }

    fun stopLoop() {
        runCatching {
            loopPlayer?.stop()
            loopPlayer?.release()
        }
        loopPlayer = null
        currentLoopKey = ""
    }

    fun stopOnce() {
        pendingOnceRunnable?.let { handler.removeCallbacks(it) }
        pendingOnceRunnable = null
        runCatching {
            oncePlayer?.stop()
            oncePlayer?.release()
        }
        oncePlayer = null
        currentOnceKey = ""
        currentOnceSceneTag = ""
    }

    fun stop() {
        stopLoop()
        stopOnce()
    }

    /**
     * Synthesizes lightweight procedural PCM sound effects (0 KB added to APK).
     */
    fun playSfx(effect: SoundEffect, ignoreMute: Boolean = false) {
        if (effect == SoundEffect.NONE) return
        if (muted && !ignoreMute) return
        Thread {
            var track: AudioTrack? = null
            try {
                val sampleRate = 22050
                val pcm = synthesizeSfxPcm(effect, sampleRate)
                if (pcm.isEmpty()) return@Thread
                val byteCount = pcm.size * 2
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sampleRate)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(byteCount)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.setVolume(0.75f)
                track.play()
                val durationMs = (pcm.size * 1000L) / sampleRate + 150L
                Thread.sleep(durationMs)
            } catch (e: Exception) {
                Log.w("SoundEngine", "Failed to play procedural SFX $effect: ${e.message}")
            } finally {
                runCatching { track?.stop() }
                runCatching { track?.release() }
            }
        }.apply {
            isDaemon = true
            start()
        }
    }

    private fun synthesizeSfxPcm(effect: SoundEffect, sr: Int): ShortArray {
        val durationSec = when (effect) {
            SoundEffect.NONE -> return ShortArray(0)
            SoundEffect.DOOR_KNOCK -> 0.85
            SoundEffect.FOOTSTEPS -> 1.1
            SoundEffect.CHIME -> 0.9
            SoundEffect.WHOOSH -> 0.75
            SoundEffect.HEARTBEAT -> 1.0
            SoundEffect.THUNDER -> 1.6
        }
        val n = (sr * durationSec).toInt()
        val out = ShortArray(n)
        val rng = Random(42)
        var lpState = 0.0

        for (i in 0 until n) {
            val t = i.toDouble() / sr
            val sample = when (effect) {
                SoundEffect.NONE -> 0.0
                SoundEffect.DOOR_KNOCK -> {
                    var s = 0.0
                    for (hit in doubleArrayOf(0.0, 0.25, 0.52)) {
                        val dt = t - hit
                        if (dt >= 0.0 && dt < 0.16) {
                            val env = exp(-dt * 34.0)
                            s += (sin(2.0 * PI * 145.0 * dt) * 0.75 + sin(2.0 * PI * 320.0 * dt) * 0.25) * env
                        }
                    }
                    s * 0.85
                }
                SoundEffect.FOOTSTEPS -> {
                    var s = 0.0
                    for (hit in doubleArrayOf(0.0, 0.36, 0.72)) {
                        val dt = t - hit
                        if (dt >= 0.0 && dt < 0.18) {
                            val env = exp(-dt * 28.0)
                            val noise = rng.nextDouble(-1.0, 1.0)
                            lpState = lpState * 0.86 + noise * 0.14
                            s += (lpState * 2.2 + sin(2.0 * PI * 90.0 * dt) * 0.45) * env
                        }
                    }
                    s * 0.8
                }
                SoundEffect.CHIME -> {
                    val env = exp(-t * 4.2)
                    val s1 = sin(2.0 * PI * 1046.5 * t) * 0.45
                    val s2 = sin(2.0 * PI * 1568.0 * t) * 0.30 * exp(-t * 5.5)
                    val s3 = sin(2.0 * PI * 2093.0 * t) * 0.18 * exp(-t * 7.5)
                    (s1 + s2 + s3) * env
                }
                SoundEffect.WHOOSH -> {
                    val env = sin(PI * (t / durationSec).coerceIn(0.0, 1.0))
                    val noise = rng.nextDouble(-1.0, 1.0)
                    lpState = lpState * 0.88 + noise * 0.12
                    lpState * env * 2.6
                }
                SoundEffect.HEARTBEAT -> {
                    var s = 0.0
                    val hits = doubleArrayOf(0.02, 0.22, 0.58, 0.78)
                    hits.forEachIndexed { idx, hit ->
                        val dt = t - hit
                        if (dt >= 0.0 && dt < 0.18) {
                            val freq = if (idx % 2 == 0) 64.0 else 52.0
                            val gain = if (idx % 2 == 0) 0.95 else 0.65
                            s += sin(2.0 * PI * freq * dt) * exp(-dt * 24.0) * gain
                        }
                    }
                    s
                }
                SoundEffect.THUNDER -> {
                    val env = exp(-t * 1.6) * (0.65 + 0.35 * sin(2.0 * PI * 5.5 * t).coerceAtLeast(0.0))
                    val noise = rng.nextDouble(-1.0, 1.0)
                    lpState = lpState * 0.955 + noise * 0.045
                    (lpState * 5.5 + sin(2.0 * PI * 42.0 * t) * 0.35) * env
                }
            }
            out[i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE * 0.88).toInt().toShort()
        }
        return out
    }
}
