package com.example.audio

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import com.example.data.MediaStoreManager
import com.example.model.MusicPlayMode
import java.io.File

class SoundEngine(private val mediaStore: MediaStoreManager) {

    private var player: MediaPlayer? = null
    private var currentKey: String = ""
    private var currentMode: MusicPlayMode = MusicPlayMode.LOOP
    private var currentSceneTag: String = ""
    private var muted: Boolean = false

    fun setMuted(isMuted: Boolean) {
        muted = isMuted
        val vol = if (muted) 0f else 0.72f
        runCatching { player?.setVolume(vol, vol) }
    }

    fun playTrack(
        assetKey: String,
        playMode: MusicPlayMode = MusicPlayMode.LOOP,
        sceneTag: String = ""
    ) {
        if (assetKey.isBlank()) {
            stop()
            return
        }
        // In LOOP mode, keep playing seamlessly if the same track is already looping.
        if (playMode == MusicPlayMode.LOOP &&
            currentMode == MusicPlayMode.LOOP &&
            assetKey == currentKey &&
            player?.isPlaying == true
        ) {
            return
        }
        // In ONCE mode, only replay when entering a different scene instance.
        if (playMode == MusicPlayMode.ONCE &&
            currentMode == MusicPlayMode.ONCE &&
            assetKey == currentKey &&
            sceneTag.isNotBlank() &&
            sceneTag == currentSceneTag
        ) {
            return
        }
        val file: File = mediaStore.resolveAudioFile(assetKey) ?: run {
            stop()
            return
        }
        stop()
        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .build()
                )
                setDataSource(file.absolutePath)
                isLooping = (playMode == MusicPlayMode.LOOP)
                val vol = if (muted) 0f else 0.72f
                setVolume(vol, vol)
                setOnCompletionListener { finished ->
                    if (playMode == MusicPlayMode.ONCE) {
                        runCatching { finished.release() }
                        if (player === finished) {
                            player = null
                        }
                    }
                }
                prepare()
                start()
            }
            player = mp
            currentKey = assetKey
            currentMode = playMode
            currentSceneTag = sceneTag
        }.onFailure { err ->
            Log.w("SoundEngine", "Failed to play audio $assetKey: ${err.message}")
            stop()
        }
    }

    fun stop() {
        runCatching {
            player?.stop()
            player?.release()
        }
        player = null
        currentKey = ""
        currentSceneTag = ""
    }
}
