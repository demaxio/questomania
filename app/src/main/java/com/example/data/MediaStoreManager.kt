package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.compose.ui.text.font.FontFamily
import com.example.R
import com.example.model.AssetKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

class MediaStoreManager(private val context: Context) {

    private val mediaRoot = File(context.filesDir, "media").apply { mkdirs() }
    private val bgDir = File(mediaRoot, "backgrounds").apply { mkdirs() }
    private val charDir = File(mediaRoot, "characters").apply { mkdirs() }
    private val itemDir = File(mediaRoot, "items").apply { mkdirs() }
    private val audioDir = File(mediaRoot, "audio").apply { mkdirs() }
    private val fontDir = File(mediaRoot, "fonts").apply { mkdirs() }

    private val fontCache = ConcurrentHashMap<String, FontFamily>()

    private fun dirFor(kind: AssetKind): File = when (kind) {
        AssetKind.BACKGROUND -> bgDir
        AssetKind.CHARACTER -> charDir
        AssetKind.ITEM -> itemDir
        AssetKind.AUDIO -> audioDir
        AssetKind.FONT -> fontDir
    }

    suspend fun importMediaFromUri(uri: Uri, kind: AssetKind): Pair<String, String> =
        withContext(Dispatchers.IO) {
            val displayName = queryDisplayName(uri) ?: when (kind) {
                AssetKind.BACKGROUND -> "Фон_${System.currentTimeMillis() % 10000}"
                AssetKind.CHARACTER -> "Персонаж_${System.currentTimeMillis() % 10000}"
                AssetKind.ITEM -> "Вещь_${System.currentTimeMillis() % 10000}"
                AssetKind.AUDIO -> "Мелодия_${System.currentTimeMillis() % 10000}"
                AssetKind.FONT -> "Шрифт_${System.currentTimeMillis() % 10000}"
            }
            val mime = context.contentResolver.getType(uri)
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
                ?: displayName.substringAfterLast('.', missingDelimiterValue = "").takeIf { it.isNotBlank() }
                ?: when (kind) {
                    AssetKind.AUDIO -> "mp3"
                    AssetKind.FONT -> "ttf"
                    else -> "jpg"
                }
            val safeExt = if (kind == AssetKind.FONT && ext.lowercase() != "otf") "ttf" else ext.lowercase()
            val fileName = "${kind.name.lowercase()}_${System.currentTimeMillis()}.$safeExt"
            val target = File(dirFor(kind), fileName)

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output)
                }
            } ?: error("Не удалось прочитать выбранный файл")

            if (kind == AssetKind.FONT) {
                // Validate that Android can actually parse the TTF file
                val valid = runCatching { Typeface.createFromFile(target) }.getOrNull()
                if (valid == null) {
                    runCatching { target.delete() }
                    error("Выбранный файл не является корректным шрифтом TTF")
                }
            }

            val cleanLabel = displayName.substringBeforeLast('.').ifBlank { displayName }.take(48)
            cleanLabel to "local:$fileName"
        }

    fun loadFontFamily(assetKey: String): FontFamily? {
        if (assetKey.isBlank()) return null
        fontCache[assetKey]?.let { return it }
        val file = resolveLocalFile(assetKey, AssetKind.FONT) ?: return null
        return runCatching {
            val tf = Typeface.createFromFile(file)
            FontFamily(tf).also { fontCache[assetKey] = it }
        }.getOrNull()
    }

    fun loadBitmap(assetKey: String, kind: AssetKind, maxDim: Int = 1440): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val resId = resolveDrawableRes(assetKey)
        if (resId != null) {
            BitmapFactory.decodeResource(context.resources, resId, bounds)
        } else {
            val file = resolveLocalFile(assetKey, kind) ?: return@runCatching null
            BitmapFactory.decodeFile(file.absolutePath, bounds)
        }
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        if (resId != null) {
            BitmapFactory.decodeResource(context.resources, resId, opts)
        } else {
            val file = resolveLocalFile(assetKey, kind) ?: return@runCatching null
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }
    }.getOrNull()

    /**
     * Crops and optionally flips an image bitmap, saving either over the same local file
     * or into a brand new file. Always preserves transparency (PNG/WebP lossless).
     * Returns the resulting assetKey (e.g. "local:...").
     */
    suspend fun cropAndFlipImage(
        assetKey: String,
        kind: AssetKind,
        leftNorm: Float,
        topNorm: Float,
        rightNorm: Float,
        bottomNorm: Float,
        flipH: Boolean,
        flipV: Boolean,
        saveAsNew: Boolean
    ): String = withContext(Dispatchers.IO) {
        val src = loadBitmap(assetKey, kind, maxDim = 2048)
            ?: error("Не удалось загрузить изображение для редактирования")

        val matrix = Matrix().apply {
            postScale(if (flipH) -1f else 1f, if (flipV) -1f else 1f)
        }
        val transformed = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)

        val l = (leftNorm.coerceIn(0f, 0.95f) * transformed.width).roundToInt()
        val t = (topNorm.coerceIn(0f, 0.95f) * transformed.height).roundToInt()
        val r = (rightNorm.coerceIn(leftNorm + 0.05f, 1f) * transformed.width).roundToInt()
        val b = (bottomNorm.coerceIn(topNorm + 0.05f, 1f) * transformed.height).roundToInt()
        val w = (r - l).coerceAtLeast(16).coerceAtMost(transformed.width - l)
        val h = (b - t).coerceAtLeast(16).coerceAtMost(transformed.height - t)

        val cropped = Bitmap.createBitmap(transformed, l, t, w, h)

        val canOverwrite = !saveAsNew && assetKey.startsWith("local:")
        val targetFile = if (canOverwrite) {
            val fileName = assetKey.removePrefix("local:")
            File(dirFor(kind), fileName)
        } else {
            val ext = if (cropped.hasAlpha()) "png" else "jpg"
            File(dirFor(kind), "${kind.name.lowercase()}_edit_${System.currentTimeMillis()}.$ext")
        }

        val format = when {
            targetFile.extension.equals("webp", ignoreCase = true) -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY
                else @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
            }
            targetFile.extension.equals("png", ignoreCase = true) || cropped.hasAlpha() -> Bitmap.CompressFormat.PNG
            else -> Bitmap.CompressFormat.JPEG
        }

        FileOutputStream(targetFile).use { fos ->
            cropped.compress(format, 92, fos)
        }

        if (transformed !== src && !transformed.isRecycled) transformed.recycle()
        if (cropped !== transformed && cropped !== src && !cropped.isRecycled) cropped.recycle()

        "local:${targetFile.name}"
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
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val resId = resolveDrawableRes(assetKey)
        if (resId != null) {
            BitmapFactory.decodeResource(context.resources, resId, opts)
        } else {
            val file = resolveLocalFile(assetKey, kind) ?: return@runCatching null
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }
        if (opts.outWidth > 0 && opts.outHeight > 0) opts.outWidth to opts.outHeight else null
    }.getOrNull()

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()

    private fun chordsStation(): DoubleArray = doubleArrayOf(146.83, 220.0, 261.63, 329.63)
    private fun chordsLibrary(): DoubleArray = doubleArrayOf(130.81, 196.0, 246.94, 293.66)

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
