package com.example.data

import android.content.Context
import android.net.Uri
import com.example.model.AssetKind
import com.example.model.BackgroundAnimation
import com.example.model.BackgroundFitMode
import com.example.model.CharacterAnimation
import com.example.model.CharacterDef
import com.example.model.CharacterFitMode
import com.example.model.CharacterImageItem
import com.example.model.CharacterPosition
import com.example.model.ChoiceCondition
import com.example.model.ChoiceConditionType
import com.example.model.CropPreset
import com.example.model.DialogueChoice
import com.example.model.FontConfig
import com.example.model.HudConfig
import com.example.model.MediaAsset
import com.example.model.MusicPlayMode
import com.example.model.RichTextSpan
import com.example.model.SceneNode
import com.example.model.SceneTextBlock
import com.example.model.SlideEffect
import com.example.model.SlideInputConfig
import com.example.model.SlideInputMode
import com.example.model.SoundEffect
import com.example.model.SpeakerNameMode
import com.example.model.StageCharacter
import com.example.model.StageItem
import com.example.model.StatDef
import com.example.model.StatType
import com.example.model.StoryItem
import com.example.model.StoryProject
import com.example.model.ZeroBgStyle
import com.example.model.ZeroScenesConfig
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
            val extractedItems = mutableMapOf<String, File>()
            val extractedAudio = mutableMapOf<String, File>()
            val extractedFonts = mutableMapOf<String, File>()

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
                                        name.startsWith("assets/items/") -> extractedItems[baseId] = outFile
                                        name.startsWith("assets/audio/") -> extractedAudio[baseId] = outFile
                                        name.startsWith("assets/fonts/") -> extractedFonts[baseId] = outFile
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
                val itemDir = File(context.filesDir, "media/items").apply { mkdirs() }
                val audioDir = File(context.filesDir, "media/audio").apply { mkdirs() }
                val fontDir = File(context.filesDir, "media/fonts").apply { mkdirs() }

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
                        val imagesArr = obj.optJSONArray("images")
                        val gallery = mutableListOf<CharacterImageItem>()
                        if (imagesArr != null) {
                            for (j in 0 until imagesArr.length()) {
                                val imObj = imagesArr.optJSONObject(j) ?: continue
                                val imgId = imObj.optString("id").ifBlank { "${id}_img_$j" }
                                val imgOrigKey = imObj.optString("imageKey")
                                val imgKey = if (imgOrigKey.startsWith("builtin:") && mediaStore.resolveDrawableRes(imgOrigKey) != null) {
                                    imgOrigKey
                                } else {
                                    copyExtracted(extractedChars["${id}_${imgId}"], charDir, "char")
                                        ?: copyExtracted(extractedChars[id], charDir, "char")
                                        ?: imgOrigKey.takeIf { it.startsWith("builtin:") }
                                        ?: key
                                }
                                gallery += CharacterImageItem(
                                    id = imgId,
                                    name = imObj.optString("name").ifBlank { "Образ ${j + 1}" },
                                    imageKey = imgKey,
                                    fitMode = CharacterFitMode.fromRaw(imObj.optString("fitMode")),
                                    cropPreset = CropPreset.fromRaw(imObj.optString("cropPreset")),
                                    cropZoom = imObj.optDouble("cropZoom", 1.0).toFloat().coerceIn(1f, 3f),
                                    cropOffsetX = imObj.optDouble("cropOffsetX", 0.0).toFloat().coerceIn(-1f, 1f),
                                    cropOffsetY = imObj.optDouble("cropOffsetY", 0.0).toFloat().coerceIn(-1f, 1f),
                                    fadeBottom = imObj.optBoolean("fadeBottom", false)
                                )
                            }
                        }
                        characters += CharacterDef(
                            id = id,
                            name = obj.optString("name").ifBlank { "Персонаж ${i + 1}" }.take(40),
                            accentColorHex = obj.optString("accentColorHex").ifBlank { "#F4B860" },
                            portraitKey = gallery.firstOrNull()?.imageKey ?: key,
                            images = gallery
                        )
                    }
                }

                // Parse items
                val itemsArr = root.optJSONArray("items")
                val items = mutableListOf<StoryItem>()
                if (itemsArr != null) {
                    for (i in 0 until itemsArr.length()) {
                        val obj = itemsArr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").ifBlank { "item_$i" }
                        val origKey = obj.optString("imageKey")
                        val key = if (origKey.startsWith("builtin:") && mediaStore.resolveDrawableRes(origKey) != null) {
                            origKey
                        } else {
                            copyExtracted(extractedItems[id], itemDir, "item")
                                ?: origKey.takeIf { it.startsWith("builtin:") }
                                ?: ""
                        }
                        items += StoryItem(
                            id = id,
                            name = obj.optString("name").ifBlank { "Вещь ${i + 1}" }.take(60),
                            description = obj.optString("description").take(280),
                            varName = obj.optString("varName"),
                            imageKey = key,
                            fitMode = CharacterFitMode.fromRaw(obj.optString("fitMode")),
                            cropPreset = CropPreset.fromRaw(obj.optString("cropPreset")),
                            cropZoom = obj.optDouble("cropZoom", 1.0).toFloat().coerceIn(1f, 3f),
                            cropOffsetX = obj.optDouble("cropOffsetX", 0.0).toFloat().coerceIn(-1f, 1f),
                            cropOffsetY = obj.optDouble("cropOffsetY", 0.0).toFloat().coerceIn(-1f, 1f),
                            fadeBottom = obj.optBoolean("fadeBottom", false)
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
                            varName = obj.optString("varName"),
                            statType = StatType.fromRaw(obj.optString("statType")),
                            initialValue = obj.optInt("initialValue", 100),
                            initialTextValue = obj.optString("initialTextValue"),
                            minValue = obj.optInt("minValue", 0),
                            maxValue = obj.optInt("maxValue", 100).coerceAtLeast(1),
                            colorHex = obj.optString("colorHex").ifBlank { "#E07A70" },
                            displayAsBar = obj.optBoolean("displayAsBar", true)
                        )
                    }
                }

                // Parse custom TTF fonts
                val fontArray = root.optJSONArray("customFonts")
                val customFonts = mutableListOf<MediaAsset>()
                if (fontArray != null) {
                    for (i in 0 until fontArray.length()) {
                        val obj = fontArray.optJSONObject(i) ?: continue
                        val id = obj.optString("id").ifBlank { "font_$i" }
                        val origKey = obj.optString("assetKey")
                        val key = copyExtracted(extractedFonts[id], fontDir, "font") ?: origKey
                        if (key.isNotBlank()) {
                            customFonts += MediaAsset(
                                id = id,
                                name = obj.optString("name").ifBlank { "Шрифт ${i + 1}" }.take(48),
                                assetKey = key,
                                assetKind = AssetKind.FONT
                            )
                        }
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
                        showSceneTitle = hudObj.optBoolean("showSceneTitle", true),
                        showSceneTotalCount = hudObj.optBoolean("showSceneTotalCount", true),
                        typewriterSpeed = hudObj.optInt("typewriterSpeed", 24).coerceIn(0, 120),
                        dialogueBoxOpacity = hudObj.optDouble("dialogueBoxOpacity", 0.9).toFloat().coerceIn(0.4f, 1.0f)
                    )
                } else HudConfig()

                fun parseSpanArray(arr: org.json.JSONArray?): List<RichTextSpan> {
                    if (arr == null) return emptyList()
                    val list = mutableListOf<RichTextSpan>()
                    for (k in 0 until arr.length()) {
                        val sp = arr.optJSONObject(k) ?: continue
                        list += RichTextSpan(
                            start = sp.optInt("start", 0),
                            end = sp.optInt("end", 0),
                            bold = sp.optBoolean("bold", false),
                            italic = sp.optBoolean("italic", false),
                            underline = sp.optBoolean("underline", false),
                            colorHex = sp.optString("colorHex")
                        )
                    }
                    return list
                }

                val zeroObj = root.optJSONObject("zeroScenes")
                val zeroScenes = if (zeroObj != null) {
                    ZeroScenesConfig(
                        menuEnabled = zeroObj.optBoolean("menuEnabled", false),
                        showFrames = zeroObj.optBoolean("showFrames", true),
                        bgStyle = ZeroBgStyle.fromRaw(zeroObj.optString("bgStyle")),
                        newGameEnabled = zeroObj.optBoolean("newGameEnabled", true),
                        continueEnabled = zeroObj.optBoolean("continueEnabled", true),
                        helpEnabled = zeroObj.optBoolean("helpEnabled", true),
                        helpTitle = zeroObj.optString("helpTitle", "Страница 1"),
                        helpText = zeroObj.optString("helpText", ""),
                        helpTextSpans = parseSpanArray(zeroObj.optJSONArray("helpTextSpans")),
                        authorsEnabled = zeroObj.optBoolean("authorsEnabled", true),
                        authorsTitle = zeroObj.optString("authorsTitle", "Страница 2"),
                        authorsText = zeroObj.optString("authorsText", ""),
                        authorsTextSpans = parseSpanArray(zeroObj.optJSONArray("authorsTextSpans"))
                    )
                } else ZeroScenesConfig()

                val fontCfgObj = root.optJSONObject("fontConfig")
                val fontConfig = if (fontCfgObj != null) {
                    FontConfig(
                        menuTitleFontId = fontCfgObj.optString("menuTitleFontId"),
                        menuDescFontId = fontCfgObj.optString("menuDescFontId"),
                        menuItemsFontId = fontCfgObj.optString("menuItemsFontId"),
                        defaultSlideFontId = fontCfgObj.optString("defaultSlideFontId")
                    )
                } else FontConfig()

                // Parse scenes
                val sceneArray = root.optJSONArray("scenes")
                val rawScenes = mutableListOf<SceneNode>()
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
                                    imageId = stObj.optString("imageId"),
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
                                val setObj = cObj.optJSONObject("statSetValues")
                                val setVals = mutableMapOf<String, String>()
                                setObj?.keys()?.forEach { k -> setVals[k] = setObj.optString(k) }
                                val condObj = cObj.optJSONObject("condition")
                                val condition = if (condObj != null) {
                                    ChoiceCondition(
                                        type = ChoiceConditionType.fromRaw(condObj.optString("type")),
                                        targetVar = condObj.optString("targetVar"),
                                        value = condObj.optString("value")
                                    )
                                } else ChoiceCondition()
                                val cGrant = cObj.optJSONArray("grantItemIds")?.let { arr ->
                                    (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
                                } ?: emptyList()
                                val cRemove = cObj.optJSONArray("removeItemIds")?.let { arr ->
                                    (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
                                } ?: emptyList()
                                choices += DialogueChoice(
                                    id = cObj.optString("id").ifBlank { "ch_${i}_$j" },
                                    text = cObj.optString("text"),
                                    targetSceneId = cObj.optString("targetSceneId"),
                                    statEffects = eff,
                                    statSetValues = setVals,
                                    badgeText = cObj.optString("badgeText"),
                                    condition = condition,
                                    grantItemIds = cGrant,
                                    removeItemIds = cRemove
                                )
                            }
                        }

                        val entryObj = obj.optJSONObject("entryStatEffects")
                        val entryEff = mutableMapOf<String, Int>()
                        entryObj?.keys()?.forEach { k -> entryEff[k] = entryObj.optInt(k, 0) }

                        val entryValObj = obj.optJSONObject("entryStatValues")
                        val entryVals = mutableMapOf<String, String>()
                        entryValObj?.keys()?.forEach { k -> entryVals[k] = entryValObj.optString(k) }

                        val spansArr = obj.optJSONArray("textSpans")
                        val spans = mutableListOf<RichTextSpan>()
                        if (spansArr != null) {
                            for (j in 0 until spansArr.length()) {
                                val sp = spansArr.optJSONObject(j) ?: continue
                                spans += RichTextSpan(
                                    start = sp.optInt("start", 0),
                                    end = sp.optInt("end", 0),
                                    bold = sp.optBoolean("bold", false),
                                    italic = sp.optBoolean("italic", false),
                                    underline = sp.optBoolean("underline", false),
                                    colorHex = sp.optString("colorHex")
                                )
                            }
                        }

                        val stageItemsArr = obj.optJSONArray("itemsOnStage")
                        val stageItems = mutableListOf<StageItem>()
                        if (stageItemsArr != null) {
                            for (j in 0 until stageItemsArr.length()) {
                                val stObj = stageItemsArr.optJSONObject(j) ?: continue
                                stageItems += StageItem(
                                    itemId = stObj.optString("itemId"),
                                    position = CharacterPosition.fromRaw(stObj.optString("position")),
                                    animation = CharacterAnimation.fromRaw(stObj.optString("animation"))
                                )
                            }
                        }

                        val inpObj = obj.optJSONObject("inputConfig")
                        val inputConfig = if (inpObj != null) {
                            SlideInputConfig(
                                mode = SlideInputMode.fromRaw(inpObj.optString("mode")),
                                prompt = inpObj.optString("prompt"),
                                buttonText = inpObj.optString("buttonText", "Ответить"),
                                targetVarName = inpObj.optString("targetVarName"),
                                numericOnly = inpObj.optBoolean("numericOnly", false),
                                nextSceneId = inpObj.optString("nextSceneId"),
                                onEqualSceneId = inpObj.optString("onEqualSceneId"),
                                onGreaterSceneId = inpObj.optString("onGreaterSceneId"),
                                onLessSceneId = inpObj.optString("onLessSceneId"),
                                onOtherSceneId = inpObj.optString("onOtherSceneId")
                            )
                        } else SlideInputConfig()

                        val sGrant = obj.optJSONArray("grantItemIds")?.let { arr ->
                            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
                        } ?: emptyList()
                        val sRemove = obj.optJSONArray("removeItemIds")?.let { arr ->
                            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
                        } ?: emptyList()

                        val extraBlocksArr = obj.optJSONArray("extraTextBlocks")
                        val extraBlocks = mutableListOf<SceneTextBlock>()
                        if (extraBlocksArr != null) {
                            for (j in 0 until extraBlocksArr.length()) {
                                val bObj = extraBlocksArr.optJSONObject(j) ?: continue
                                val condObj = bObj.optJSONObject("condition")
                                val cond = if (condObj != null) {
                                    ChoiceCondition(
                                        type = ChoiceConditionType.fromRaw(condObj.optString("type")),
                                        targetVar = condObj.optString("targetVar"),
                                        value = condObj.optString("value")
                                    )
                                } else ChoiceCondition()
                                extraBlocks += SceneTextBlock(
                                    id = bObj.optString("id").ifBlank { "blk_${i}_$j" },
                                    text = bObj.optString("text"),
                                    textSpans = parseSpanArray(bObj.optJSONArray("textSpans")),
                                    condition = cond
                                )
                            }
                        }

                        rawScenes += SceneNode(
                            id = obj.optString("id").ifBlank { "scene_$i" },
                            sceneNumber = obj.optInt("sceneNumber", 0),
                            title = obj.optString("title").ifBlank { "Сцена ${i + 1}" }.take(120),
                            speakerId = obj.optString("speakerId"),
                            speakerNameMode = SpeakerNameMode.fromRaw(obj.optString("speakerNameMode")),
                            customSpeakerName = obj.optString("customSpeakerName"),
                            speakerColorOverrideHex = obj.optString("speakerColorOverrideHex"),
                            text = obj.optString("text"),
                            textSpans = spans,
                            extraTextBlocks = extraBlocks,
                            slideFontId = obj.optString("slideFontId"),
                            backgroundId = obj.optString("backgroundId"),
                            backgroundFitMode = BackgroundFitMode.fromRaw(obj.optString("backgroundFitMode")),
                            backgroundAnim = BackgroundAnimation.fromRaw(obj.optString("backgroundAnim")),
                            slideEffect = SlideEffect.fromRaw(obj.optString("slideEffect")),
                            soundEffect = SoundEffect.fromRaw(obj.optString("soundEffect")),
                            musicId = obj.optString("musicId"),
                            musicPlayMode = MusicPlayMode.fromRaw(obj.optString("musicPlayMode")),
                            onceMusicId = obj.optString("onceMusicId"),
                            showStats = obj.optBoolean("showStats", true),
                            charactersOnStage = stage,
                            itemsOnStage = stageItems,
                            grantItemIds = sGrant,
                            removeItemIds = sRemove,
                            inputConfig = inputConfig,
                            choices = choices,
                            nextSceneId = obj.optString("nextSceneId"),
                            entryStatEffects = entryEff,
                            entryStatValues = entryVals
                        )
                    }
                }

                val scenes = ensureUniqueSceneNumbers(rawScenes)
                if (scenes.isEmpty()) error("В проекте нет ни одной сцены")

                val coverOrigKey = root.optString("coverKey")
                val coverKey = when {
                    coverOrigKey.startsWith("builtin:") && mediaStore.resolveDrawableRes(coverOrigKey) != null -> coverOrigKey
                    extractedBgs.containsKey("cover_main") -> copyExtracted(extractedBgs["cover_main"], bgDir, "cover") ?: backgrounds.firstOrNull()?.assetKey ?: "builtin:bg_station"
                    else -> backgrounds.firstOrNull()?.assetKey ?: "builtin:bg_station"
                }
                val story = StoryProject(
                    id = root.optString("id").ifBlank { "imported_$stamp" },
                    userId = userId,
                    title = root.optString("title").ifBlank { "Импортированная новелла" }.take(120),
                    author = root.optString("author").take(80),
                    synopsis = root.optString("synopsis").take(600),
                    coverKey = coverKey,
                    startSceneId = root.optString("startSceneId").ifBlank { scenes.first().id },
                    hudConfig = hudConfig,
                    zeroScenes = zeroScenes,
                    fontConfig = fontConfig,
                    customFonts = customFonts,
                    stats = stats,
                    characters = characters,
                    items = items,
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
