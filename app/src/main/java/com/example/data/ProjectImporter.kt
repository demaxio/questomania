package com.example.data

import android.content.Context
import android.net.Uri
import com.example.model.AssetKind
import com.example.model.BackgroundAnimation
import com.example.model.CharacterAnimation
import com.example.model.CharacterDef
import com.example.model.CharacterPosition
import com.example.model.DialogueChoice
import com.example.model.HudConfig
import com.example.model.MediaAsset
import com.example.model.SceneNode
import com.example.model.StageCharacter
import com.example.model.StatDef
import com.example.model.StoryProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

data class ImportedZipPreview(
    val story: StoryProject,
    val extractedMediaCount: Int,
    val sourceFileName: String
)

class ProjectImporter(
    private val context: Context,
    private val mediaStore: MediaStoreManager
) {
    private val maxEntries = 300
    private val maxTotalBytes = 100L * 1024L * 1024L

    suspend fun inspectAndExtractZip(uri: Uri, userId: String): ImportedZipPreview =
        withContext(Dispatchers.IO) {
            val tempRoot = File(context.cacheDir, "zip_import_${System.currentTimeMillis()}").apply { mkdirs() }
            val canonicalRoot = tempRoot.canonicalFile
            var storyJsonText: String? = null
            var entryCount = 0
            var totalBytes = 0L

            val extractedBgs = mutableMapOf<String, File>()
            val extractedChars = mutableMapOf<String, File>()
            val extractedAudio = mutableMapOf<String, File>()

            try {
                context.contentResolver.openInputStream(uri)?.use { rawIn ->
                    ZipInputStream(rawIn).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            entryCount++
                            if (entryCount > maxEntries) error("Слишком много файлов в архиве (макс. $maxEntries)")
                            val name = entry.name.replace('\\', '/').trimStart('/')
                            if (name.isNotBlank() && !entry.isDirectory && !name.contains("..")) {
                                val outFile = File(tempRoot, name).canonicalFile
                                if (!outFile.path.startsWith(canonicalRoot.path + File.separator)) {
                                    error("Обнаружен небезопасный путь в архиве: $name")
                                }
                                outFile.parentFile?.mkdirs()

                                if (name == "story.json") {
                                    val baos = ByteArrayOutputStream()
                                    val buf = ByteArray(8192)
                                    var len = zis.read(buf)
                                    while (len > 0) {
                                        totalBytes += len
                                        if (totalBytes > maxTotalBytes) error("Архив превышает лимит 100 МБ")
                                        baos.write(buf, 0, len)
                                        len = zis.read(buf)
                                    }
                                    storyJsonText = baos.toString(Charsets.UTF_8.name())
                                } else if (name.startsWith("assets/")) {
                                    FileOutputStream(outFile).use { fos ->
                                        val buf = ByteArray(8192)
                                        var len = zis.read(buf)
                                        while (len > 0) {
                                            totalBytes += len
                                            if (totalBytes > maxTotalBytes) error("Архив превышает лимит 100 МБ")
                                            fos.write(buf, 0, len)
                                            len = zis.read(buf)
                                        }
                                    }
                                    val baseId = outFile.nameWithoutExtension
                                    when {
                                        name.startsWith("assets/backgrounds/") -> extractedBgs[baseId] = outFile
                                        name.startsWith("assets/characters/") -> extractedChars[baseId] = outFile
                                        name.startsWith("assets/audio/") -> extractedAudio[baseId] = outFile
                                    }
                                }
                            }
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                } ?: error("Не удалось открыть выбранный ZIP-архив")

                val jsonRaw = storyJsonText ?: error("В архиве не найден файл story.json")
                val root = JSONObject(jsonRaw)
                var copiedMedia = 0

                val stamp = System.currentTimeMillis()
                val bgDir = File(context.filesDir, "media/backgrounds").apply { mkdirs() }
                val charDir = File(context.filesDir, "media/characters").apply { mkdirs() }
                val audioDir = File(context.filesDir, "media/audio").apply { mkdirs() }

                fun copyExtracted(file: File?, destDir: File, prefix: String): String? {
                    if (file == null || !file.exists() || file.length() == 0L) return null
                    val ext = file.extension.lowercase().ifBlank { "bin" }
                    val destName = "${prefix}_${stamp}_${file.nameWithoutExtension.replace(Regex("[^a-zA-Z0-9_]"), "").take(20)}.$ext"
                    val destFile = File(destDir, destName)
                    file.copyTo(destFile, overwrite = true)
                    copiedMedia++
                    return "local:$destName"
                }

                // Parse backgrounds
                val bgArray = root.optJSONArray("backgrounds")
                val backgrounds = mutableListOf<MediaAsset>()
                if (bgArray != null) {
                    for (i in 0 until bgArray.length()) {
                        val obj = bgArray.optJSONObject(i) ?: continue
                        val id = obj.optString("id").ifBlank { "bg_$i" }
                        val origKey = obj.optString("assetKey")
                        val key = if (origKey.startsWith("builtin:") && mediaStore.resolveDrawableRes(origKey) != null) {
                            origKey
                        } else {
                            copyExtracted(extractedBgs[id], bgDir, "bg")
                                ?: origKey.takeIf { it.startsWith("builtin:") }
                                ?: "builtin:bg_station"
                        }
                        backgrounds += MediaAsset(
                            id = id,
                            name = obj.optString("name").ifBlank { "Фон ${i + 1}" }.take(60),
                            assetKey = key,
                            assetKind = AssetKind.BACKGROUND
                        )
                    }
                }

                // Parse audio tracks
                val audioArray = root.optJSONArray("audioTracks")
                val audioTracks = mutableListOf<MediaAsset>()
                if (audioArray != null) {
                    for (i in 0 until audioArray.length()) {
                        val obj = audioArray.optJSONObject(i) ?: continue
                        val id = obj.optString("id").ifBlank { "audio_$i" }
                        val origKey = obj.optString("assetKey")
                        val key = if (origKey == "builtin:audio_station" || origKey == "builtin:audio_library") {
                            origKey
                        } else {
                            copyExtracted(extractedAudio[id], audioDir, "audio") ?: origKey
                        }
                        audioTracks += MediaAsset(
                            id = id,
                            name = obj.optString("name").ifBlank { "Трек ${i + 1}" }.take(60),
                            assetKey = key,
                            assetKind = AssetKind.AUDIO
                        )
                    }
                }

                // Parse characters
                val charArray = root.optJSONArray("characters")
                val characters = mutableListOf<CharacterDef>()
                if (charArray != null) {
                    for (i in 0 until charArray.length()) {
                        val obj = charArray.optJSONObject(i) ?: continue
                        val id = obj.optString("id").ifBlank { "char_$i" }
                        val origKey = obj.optString("portraitKey")
                        val key = if (origKey.startsWith("builtin:") && mediaStore.resolveDrawableRes(origKey) != null) {
                            origKey
                        } else {
                            copyExtracted(extractedChars[id], charDir, "char")
                                ?: origKey.takeIf { it.startsWith("builtin:") }
                                ?: "builtin:char_alisa"
                        }
                        characters += CharacterDef(
                            id = id,
                            name = obj.optString("name").ifBlank { "Персонаж ${i + 1}" }.take(40),
                            accentColorHex = obj.optString("accentColorHex").ifBlank { "#F4B860" },
                            portraitKey = key
                        )
                    }
                }

                // Parse stats
                val statsArray = root.optJSONArray("stats")
                val stats = mutableListOf<StatDef>()
                if (statsArray != null) {
                    for (i in 0 until statsArray.length()) {
                        val obj = statsArray.optJSONObject(i) ?: continue
                        stats += StatDef(
                            id = obj.optString("id").ifBlank { "stat_$i" },
                            name = obj.optString("name").ifBlank { "Показатель" }.take(32),
                            initialValue = obj.optInt("initialValue", 100),
                            minValue = obj.optInt("minValue", 0),
                            maxValue = obj.optInt("maxValue", 100).coerceAtLeast(1),
                            colorHex = obj.optString("colorHex").ifBlank { "#E07A70" },
                            displayAsBar = obj.optBoolean("displayAsBar", true)
                        )
                    }
                }

                // Parse HUD config
                val hudObj = root.optJSONObject("hudConfig")
                val hudConfig = if (hudObj != null) {
                    HudConfig(
                        showStatsBar = hudObj.optBoolean("showStatsBar", true),
                        showHealthBar = hudObj.optBoolean("showHealthBar", true),
                        showCharacterNames = hudObj.optBoolean("showCharacterNames", true),
                        showSceneCounter = hudObj.optBoolean("showSceneCounter", true),
                        typewriterSpeed = hudObj.optInt("typewriterSpeed", 24).coerceIn(0, 120),
                        dialogueBoxOpacity = hudObj.optDouble("dialogueBoxOpacity", 0.9).toFloat().coerceIn(0.4f, 1.0f)
                    )
                } else HudConfig()

                // Parse scenes
                val sceneArray = root.optJSONArray("scenes")
                val scenes = mutableListOf<SceneNode>()
                if (sceneArray != null) {
                    for (i in 0 until sceneArray.length()) {
                        val obj = sceneArray.optJSONObject(i) ?: continue
                        val stageArr = obj.optJSONArray("charactersOnStage")
                        val stage = mutableListOf<StageCharacter>()
                        if (stageArr != null) {
                            for (j in 0 until stageArr.length()) {
                                val stObj = stageArr.optJSONObject(j) ?: continue
                                stage += StageCharacter(
                                    characterId = stObj.optString("characterId"),
                                    position = CharacterPosition.fromRaw(stObj.optString("position")),
                                    animation = CharacterAnimation.fromRaw(stObj.optString("animation")),
                                    activeSpeaker = stObj.optBoolean("activeSpeaker", false)
                                )
                            }
                        }

                        val choicesArr = obj.optJSONArray("choices")
                        val choices = mutableListOf<DialogueChoice>()
                        if (choicesArr != null) {
                            for (j in 0 until choicesArr.length()) {
                                val cObj = choicesArr.optJSONObject(j) ?: continue
                                val effObj = cObj.optJSONObject("statEffects")
                                val eff = mutableMapOf<String, Int>()
                                effObj?.keys()?.forEach { k -> eff[k] = effObj.optInt(k, 0) }
                                choices += DialogueChoice(
                                    id = cObj.optString("id").ifBlank { "ch_${i}_$j" },
                                    text = cObj.optString("text"),
                                    targetSceneId = cObj.optString("targetSceneId"),
                                    statEffects = eff,
                                    badgeText = cObj.optString("badgeText")
                                )
                            }
                        }

                        val entryObj = obj.optJSONObject("entryStatEffects")
                        val entryEff = mutableMapOf<String, Int>()
                        entryObj?.keys()?.forEach { k -> entryEff[k] = entryObj.optInt(k, 0) }

                        scenes += SceneNode(
                            id = obj.optString("id").ifBlank { "scene_$i" },
                            title = obj.optString("title").ifBlank { "Сцена ${i + 1}" }.take(120),
                            speakerId = obj.optString("speakerId"),
                            text = obj.optString("text"),
                            backgroundId = obj.optString("backgroundId"),
                            backgroundAnim = BackgroundAnimation.fromRaw(obj.optString("backgroundAnim")),
                            musicId = obj.optString("musicId"),
                            charactersOnStage = stage,
                            choices = choices,
                            nextSceneId = obj.optString("nextSceneId"),
                            entryStatEffects = entryEff
                        )
                    }
                }

                if (scenes.isEmpty()) error("В проекте нет ни одной сцены")

                val coverKey = backgrounds.firstOrNull()?.assetKey ?: "builtin:bg_station"
                val story = StoryProject(
                    id = root.optString("id").ifBlank { "imported_$stamp" },
                    userId = userId,
                    title = root.optString("title").ifBlank { "Импортированная новелла" }.take(120),
                    author = root.optString("author").take(80),
                    synopsis = root.optString("synopsis").take(600),
                    coverKey = coverKey,
                    startSceneId = root.optString("startSceneId").ifBlank { scenes.first().id },
                    hudConfig = hudConfig,
                    stats = stats,
                    characters = characters,
                    backgrounds = backgrounds,
                    audioTracks = audioTracks,
                    scenes = scenes
                )

                ImportedZipPreview(
                    story = story,
                    extractedMediaCount = copiedMedia,
                    sourceFileName = uri.lastPathSegment?.substringAfterLast('/') ?: "project.qmania.zip"
                )
            } finally {
                tempRoot.deleteRecursively()
            }
        }
}
