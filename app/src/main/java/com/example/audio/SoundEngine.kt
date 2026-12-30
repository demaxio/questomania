package com.example.audio

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.data.MediaStoreManager
import com.example.model.MusicPlayMode
import java.io.File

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
}
