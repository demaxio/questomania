package com.example.audio

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import com.example.data.MediaStoreManager
import java.io.File

class SoundEngine(private val mediaStore: MediaStoreManager) {

    private var player: MediaPlayer? = null
    private var currentKey: String = ""
    private var muted: Boolean = false

    fun setMuted(isMuted: Boolean) {
        muted = isMuted
        val vol = if (muted) 0f else 0.72f
        runCatching { player?.setVolume(vol, vol) }
    }

    fun playTrack(assetKey: String) {
        if (assetKey.isBlank()) {
            stop()
            return
        }
        if (assetKey == currentKey && player?.isPlaying == true) return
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
                isLooping = true
                val vol = if (muted) 0f else 0.72f
                setVolume(vol, vol)
                prepare()
                start()
            }
            player = mp
            currentKey = assetKey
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
    }
}
