package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.example.R
import com.example.model.AssetKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

class MediaStoreManager(private val context: Context) {

    private val mediaRoot = File(context.filesDir, "media").apply { mkdirs() }
    private val bgDir = File(mediaRoot, "backgrounds").apply { mkdirs() }
    private val charDir = File(mediaRoot, "characters").apply { mkdirs() }
    private val audioDir = File(mediaRoot, "audio").apply { mkdirs() }

    private fun dirFor(kind: AssetKind): File = when (kind) {
        AssetKind.BACKGROUND -> bgDir
        AssetKind.CHARACTER -> charDir
        AssetKind.AUDIO -> audioDir
    }

    suspend fun importMediaFromUri(uri: Uri, kind: AssetKind): Pair<String, String> =
        withContext(Dispatchers.IO) {
            val displayName = queryDisplayName(uri) ?: when (kind) {
                AssetKind.BACKGROUND -> "Фон_${System.currentTimeMillis() % 10000}"
                AssetKind.CHARACTER -> "Персонаж_${System.currentTimeMillis() % 10000}"
                AssetKind.AUDIO -> "Мелодия_${System.currentTimeMillis() % 10000}"
            }
            val mime = context.contentResolver.getType(uri)
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
                ?: displayName.substringAfterLast('.', missingDelimiterValue = "").takeIf { it.isNotBlank() }
                ?: if (kind == AssetKind.AUDIO) "mp3" else "jpg"
            val fileName = "${kind.name.lowercase()}_${System.currentTimeMillis()}.${ext.lowercase()}"
            val target = File(dirFor(kind), fileName)

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output)
                }
            } ?: error("Не удалось прочитать выбранный файл")

            val cleanLabel = displayName.substringBeforeLast('.').ifBlank { displayName }.take(48)
            cleanLabel to "local:$fileName"
        }

    fun resolveLocalFile(assetKey: String, kind: AssetKind): File? {
        if (!assetKey.startsWith("local:")) return null
        val fileName = assetKey.removePrefix("local:")
        if (fileName.contains("..") || fileName.contains("/")) return null
        val f = File(dirFor(kind), fileName)
        return f.takeIf { it.exists() && it.length() > 0 }
    }

    fun resolveAudioFile(assetKey: String): File? {
        return when {
            assetKey == "builtin:audio_station" -> ensureAmbientWav("ambient_station.wav", chordsStation())
            assetKey == "builtin:audio_library" -> ensureAmbientWav("ambient_library.wav", chordsLibrary())
            assetKey.startsWith("local:") -> resolveLocalFile(assetKey, AssetKind.AUDIO)
            else -> null
        }
    }

    fun resolveDrawableRes(assetKey: String): Int? = when (assetKey) {
        "builtin:bg_station" -> R.drawable.img_bg_station
        "builtin:bg_library" -> R.drawable.img_bg_library
        "builtin:char_alisa" -> R.drawable.img_char_alisa
        "builtin:char_marcus" -> R.drawable.img_char_marcus
        else -> null
    }

    fun getImageDimensions(assetKey: String, kind: AssetKind): Pair<Int, Int>? = runCatching {
        val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val resId = resolveDrawableRes(assetKey)
        if (resId != null) {
            android.graphics.BitmapFactory.decodeResource(context.resources, resId, opts)
        } else {
            val file = resolveLocalFile(assetKey, kind) ?: return@runCatching null
            android.graphics.BitmapFactory.decodeFile(file.absolutePath, opts)
        }
        if (opts.outWidth > 0 && opts.outHeight > 0) opts.outWidth to opts.outHeight else null
    }.getOrNull()

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()

    private fun chordsStation(): DoubleArray = doubleArrayOf(146.83, 220.0, 261.63, 329.63) // Dm7 warm night pad
    private fun chordsLibrary(): DoubleArray = doubleArrayOf(130.81, 196.0, 246.94, 293.66) // Cmaj9 starry pad

    private fun ensureAmbientWav(fileName: String, freqs: DoubleArray): File {
        val outFile = File(audioDir, fileName)
        if (outFile.exists() && outFile.length() > 1000L) return outFile

        val sampleRate = 16000
        val durationSec = 8
        val numSamples = sampleRate * durationSec
        val pcmBytes = ByteArray(numSamples * 2)
        val buffer = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)

        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate.toDouble()
            // Seamless cross-looping envelope
            val lfo = 0.65 + 0.35 * sin(2.0 * PI * (t / durationSec.toDouble()))
            val shimmer = 0.8 + 0.2 * sin(2.0 * PI * 0.25 * t)
            var sample = 0.0
            for ((idx, f) in freqs.withIndex()) {
                val weight = if (idx == 0) 0.38 else 0.22
                sample += weight * sin(2.0 * PI * f * t + idx * 0.7) * shimmer
            }
            val value = (sample * lfo * 4200.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            buffer.putShort(value.toShort())
        }

        FileOutputStream(outFile).use { fos ->
            fos.write(createWavHeader(pcmBytes.size, sampleRate, 1, 16))
            fos.write(pcmBytes)
        }
        return outFile
    }

    private fun createWavHeader(dataLen: Int, sampleRate: Int, channels: Int, bitsPerSample: Int): ByteArray {
        val totalLen = dataLen + 36
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(totalLen)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1.toShort())
        header.putShort(channels.toShort())
        header.putInt(sampleRate)
        header.putInt(byteRate)
        header.putShort((channels * bitsPerSample / 8).toShort())
        header.putShort(bitsPerSample.toShort())
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataLen)
        return header.array()
    }
}
