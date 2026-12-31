package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.AssetKind
import com.example.model.StoryProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ExportSummary(
    val zipFile: File,
    val fileName: String,
    val sizeBytes: Long,
    val bundledAssetCount: Int
)

class ProjectExporter(
    private val context: Context,
    private val mediaStore: MediaStoreManager
) {

    suspend fun exportProjectToZip(story: StoryProject): ExportSummary = withContext(Dispatchers.IO) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val cleanTitle = story.title
            .replace('_', ' ')
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('.')
            .take(80)
            .trim()
            .ifBlank { "novel" }
        val fileName = "$cleanTitle.qmania.zip"
        val outFile = File(exportDir, fileName)

        var assetCount = 0
        FileOutputStream(outFile).use { fos ->
            assetCount = writeZipArchive(story, fos)
        }

        ExportSummary(
            zipFile = outFile,
            fileName = fileName,
            sizeBytes = outFile.length(),
            bundledAssetCount = assetCount
        )
    }

    suspend fun writeProjectToUri(story: StoryProject, targetUri: Uri): Int = withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(targetUri)?.use { out ->
            writeZipArchive(story, out)
        } ?: error("Не удалось открыть выбранный файл для записи")
    }

    fun buildShareIntent(zipFile: File, storyTitle: String): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            zipFile
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Проект Квестомании: $storyTitle")
            putExtra(Intent.EXTRA_TEXT, "Архив визуальной новеллы «$storyTitle» (.qmania.zip) со сценарием, ресурсами и шаблоном для сборки APK.")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun buildGoogleDriveIntent(zipFile: File, storyTitle: String): Intent {
        val base = buildShareIntent(zipFile, storyTitle)
        val drivePackage = "com.google.android.apps.docs"
        val canHandle = runCatching {
            context.packageManager.getPackageInfo(drivePackage, 0)
            true
        }.getOrDefault(false)
        return if (canHandle) {
            base.apply { setPackage(drivePackage) }
        } else {
            Intent.createChooser(base, "Загрузить на Google Диск / поделиться")
        }
    }

    private fun writeZipArchive(story: StoryProject, outputStream: OutputStream): Int {
        var bundledAssets = 0
        ZipOutputStream(outputStream).use { zos ->
            // 1. story.json
            zos.putNextEntry(ZipEntry("story.json"))
            zos.write(buildStoryJson(story).toString(2).toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            // 2. android_template/build_config.json
            zos.putNextEntry(ZipEntry("android_template/build_config.json"))
            val cfg = JSONObject().apply {
                put("appName", story.title)
                put("packageName", "com.kvestomania.export.${story.id.replace(Regex("[^a-z0-9]"), "").take(16).ifBlank { "novel" }}")
                put("versionCode", 1)
                put("versionName", "1.0.0")
                put("minSdk", 24)
                put("targetSdk", 37)
                put("engine", "kvestomania-compose-1.0")
                put("sceneCount", story.scenes.size)
            }
            zos.write(cfg.toString(2).toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            // 3. android_template/AndroidManifest.xml
            zos.putNextEntry(ZipEntry("android_template/AndroidManifest.xml"))
            zos.write(buildManifestTemplate(story.title).toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            // 4. README_APK.txt (honest Russian instructions for building APK)
            zos.putNextEntry(ZipEntry("README_APK.txt"))
            zos.write(buildReadmeRu(story).toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            // 5. Backgrounds
            val addedKeys = mutableSetOf<String>()
            story.backgrounds.forEach { bg ->
                if (addedKeys.add(bg.assetKey)) {
                    if (addImageAsset(zos, bg.assetKey, AssetKind.BACKGROUND, "assets/backgrounds/${bg.id}")) {
                        bundledAssets++
                    }
                }
            }

            // 6. Character sprites (full gallery + legacy portraitKey)
            story.characters.forEach { ch ->
                ch.effectiveGallery().forEach { img ->
                    if (img.imageKey.isNotBlank() && addedKeys.add(img.imageKey)) {
                        if (addImageAsset(zos, img.imageKey, AssetKind.CHARACTER, "assets/characters/${ch.id}_${img.id}")) {
                            bundledAssets++
                        }
                    }
                }
                if (ch.portraitKey.isNotBlank() && addedKeys.add(ch.portraitKey)) {
                    if (addImageAsset(zos, ch.portraitKey, AssetKind.CHARACTER, "assets/characters/${ch.id}")) {
                        bundledAssets++
                    }
                }
            }
            if (story.coverKey.isNotBlank() && addedKeys.add(story.coverKey)) {
                if (addImageAsset(zos, story.coverKey, AssetKind.BACKGROUND, "assets/backgrounds/cover_main")) {
                    bundledAssets++
                }
            }

            // 6b. Item images
            story.items.forEach { item ->
                if (item.imageKey.isNotBlank() && addedKeys.add(item.imageKey)) {
                    if (addImageAsset(zos, item.imageKey, AssetKind.ITEM, "assets/items/${item.id}")) {
                        bundledAssets++
                    }
                }
            }

            // 7. Audio tracks
            story.audioTracks.forEach { tr ->
                val audioFile = mediaStore.resolveAudioFile(tr.assetKey)
                if (audioFile != null && addedKeys.add(tr.assetKey)) {
                    val ext = audioFile.extension.ifBlank { "wav" }
                    zos.putNextEntry(ZipEntry("assets/audio/${tr.id}.$ext"))
                    audioFile.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                    bundledAssets++
                }
            }
            // 8. Custom TTF fonts
            story.customFonts.forEach { font ->
                val fontFile = mediaStore.resolveLocalFile(font.assetKey, AssetKind.FONT)
                if (fontFile != null && addedKeys.add(font.assetKey)) {
                    val ext = fontFile.extension.ifBlank { "ttf" }
                    zos.putNextEntry(ZipEntry("assets/fonts/${font.id}.$ext"))
                    fontFile.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                    bundledAssets++
                }
            }
        }
        return bundledAssets
    }

    private fun addImageAsset(zos: ZipOutputStream, key: String, kind: AssetKind, entryBase: String): Boolean {
        val localFile = mediaStore.resolveLocalFile(key, kind)
        if (localFile != null) {
            val ext = localFile.extension.ifBlank { "jpg" }
            zos.putNextEntry(ZipEntry("$entryBase.$ext"))
            localFile.inputStream().use { it.copyTo(zos) }
            zos.closeEntry()
            return true
        }
        val resId = mediaStore.resolveDrawableRes(key) ?: return false
        return runCatching {
            val bmp = BitmapFactory.decodeResource(context.resources, resId) ?: return false
            val baos = ByteArrayOutputStream()
            val isChar = kind == AssetKind.CHARACTER
            val ext = if (isChar) "png" else "jpg"
            bmp.compress(if (isChar) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 90, baos)
            zos.putNextEntry(ZipEntry("$entryBase.$ext"))
            zos.write(baos.toByteArray())
            zos.closeEntry()
            bmp.recycle()
            true
        }.getOrDefault(false)
    }

    private fun buildStoryJson(s: StoryProject): JSONObject = JSONObject().apply {
        put("format", "kvestomania_project_v1")
        put("id", s.id)
        put("title", s.title)
        put("author", s.author)
        put("synopsis", s.synopsis)
        put("coverKey", s.coverKey)
        put("startSceneId", s.startSceneId)
        put("hudConfig", JSONObject().apply {
            put("showStatsBar", s.hudConfig.showStatsBar)
            put("showHealthBar", s.hudConfig.showHealthBar)
            put("showCharacterNames", s.hudConfig.showCharacterNames)
            put("showSceneCounter", s.hudConfig.showSceneCounter)
            put("showSceneTitle", s.hudConfig.showSceneTitle)
            put("showSceneTotalCount", s.hudConfig.showSceneTotalCount)
            put("typewriterSpeed", s.hudConfig.typewriterSpeed)
            put("dialogueBoxOpacity", s.hudConfig.dialogueBoxOpacity.toDouble())
        })
        put("zeroScenes", JSONObject().apply {
            put("menuEnabled", s.zeroScenes.menuEnabled)
            put("showFrames", s.zeroScenes.showFrames)
            put("bgStyle", s.zeroScenes.bgStyle.name)
            put("newGameEnabled", s.zeroScenes.newGameEnabled)
            put("continueEnabled", s.zeroScenes.continueEnabled)
            put("helpEnabled", s.zeroScenes.helpEnabled)
            put("helpTitle", s.zeroScenes.helpTitle)
            put("helpText", s.zeroScenes.helpText)
            put("helpTextSpans", JSONArray().apply {
                s.zeroScenes.helpTextSpans.forEach { sp ->
                    put(JSONObject().apply {
                        put("start", sp.start)
                        put("end", sp.end)
                        put("bold", sp.bold)
                        put("italic", sp.italic)
                        put("underline", sp.underline)
                        put("colorHex", sp.colorHex)
                    })
                }
            })
            put("authorsEnabled", s.zeroScenes.authorsEnabled)
            put("authorsTitle", s.zeroScenes.authorsTitle)
            put("authorsText", s.zeroScenes.authorsText)
            put("authorsTextSpans", JSONArray().apply {
                s.zeroScenes.authorsTextSpans.forEach { sp ->
                    put(JSONObject().apply {
                        put("start", sp.start)
                        put("end", sp.end)
                        put("bold", sp.bold)
                        put("italic", sp.italic)
                        put("underline", sp.underline)
                        put("colorHex", sp.colorHex)
                    })
                }
            })
        })
        put("fontConfig", JSONObject().apply {
            put("menuTitleFontId", s.fontConfig.menuTitleFontId)
            put("menuDescFontId", s.fontConfig.menuDescFontId)
            put("menuItemsFontId", s.fontConfig.menuItemsFontId)
            put("defaultSlideFontId", s.fontConfig.defaultSlideFontId)
        })
        put("customFonts", JSONArray().apply {
            s.customFonts.forEach { f ->
                put(JSONObject().apply {
                    put("id", f.id)
                    put("name", f.name)
                    put("assetKey", f.assetKey)
                })
            }
        })
        put("stats", JSONArray().apply {
            s.stats.forEach { st ->
                put(JSONObject().apply {
                    put("id", st.id)
                    put("name", st.name)
                    put("varName", st.effectiveVarName())
                    put("statType", st.statType.name)
                    put("initialValue", st.initialValue)
                    put("initialTextValue", st.initialTextValue)
                    put("minValue", st.minValue)
                    put("maxValue", st.maxValue)
                    put("colorHex", st.colorHex)
                    put("displayAsBar", st.displayAsBar)
                })
            }
        })
        put("characters", JSONArray().apply {
            s.characters.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("accentColorHex", c.accentColorHex)
                    put("portraitKey", c.portraitKey)
                    put("images", JSONArray().apply {
                        c.effectiveGallery().forEach { img ->
                            put(JSONObject().apply {
                                put("id", img.id)
                                put("name", img.name)
                                put("imageKey", img.imageKey)
                                put("fitMode", img.fitMode.name)
                                put("cropPreset", img.cropPreset.name)
                                put("cropZoom", img.cropZoom.toDouble())
                                put("cropOffsetX", img.cropOffsetX.toDouble())
                                put("cropOffsetY", img.cropOffsetY.toDouble())
                                put("fadeBottom", img.fadeBottom)
                            })
                        }
                    })
                })
            }
        })
        put("items", JSONArray().apply {
            s.items.forEach { item ->
                put(JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name)
                    put("description", item.description)
                    put("varName", item.effectiveVarName())
                    put("imageKey", item.imageKey)
                    put("fitMode", item.fitMode.name)
                    put("cropPreset", item.cropPreset.name)
                    put("cropZoom", item.cropZoom.toDouble())
                    put("cropOffsetX", item.cropOffsetX.toDouble())
                    put("cropOffsetY", item.cropOffsetY.toDouble())
                    put("fadeBottom", item.fadeBottom)
                })
            }
        })
        put("backgrounds", JSONArray().apply {
            s.backgrounds.forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id)
                    put("name", b.name)
                    put("assetKey", b.assetKey)
                })
            }
        })
        put("audioTracks", JSONArray().apply {
            s.audioTracks.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("name", a.name)
                    put("assetKey", a.assetKey)
                })
            }
        })
        put("scenes", JSONArray().apply {
            s.scenes.forEach { sc ->
                put(JSONObject().apply {
                    put("id", sc.id)
                    put("sceneNumber", sc.sceneNumber)
                    put("title", sc.title)
                    put("speakerId", sc.speakerId)
                    put("speakerNameMode", sc.speakerNameMode.name)
                    put("customSpeakerName", sc.customSpeakerName)
                    put("speakerColorOverrideHex", sc.speakerColorOverrideHex)
                    put("text", sc.text)
                    put("textSpans", JSONArray().apply {
                        sc.textSpans.forEach { sp ->
                            put(JSONObject().apply {
                                put("start", sp.start)
                                put("end", sp.end)
                                put("bold", sp.bold)
                                put("italic", sp.italic)
                                put("underline", sp.underline)
                                put("colorHex", sp.colorHex)
                            })
                        }
                    })
                    put("extraTextBlocks", JSONArray().apply {
                        sc.extraTextBlocks.forEach { blk ->
                            put(JSONObject().apply {
                                put("id", blk.id)
                                put("text", blk.text)
                                put("textSpans", JSONArray().apply {
                                    blk.textSpans.forEach { sp ->
                                        put(JSONObject().apply {
                                            put("start", sp.start)
                                            put("end", sp.end)
                                            put("bold", sp.bold)
                                            put("italic", sp.italic)
                                            put("underline", sp.underline)
                                            put("colorHex", sp.colorHex)
                                        })
                                    }
                                })
                                put("condition", JSONObject().apply {
                                    put("type", blk.condition.type.name)
                                    put("targetVar", blk.condition.targetVar)
                                    put("value", blk.condition.value)
                                })
                            })
                        }
                    })
                    put("slideFontId", sc.slideFontId)
                    put("backgroundId", sc.backgroundId)
                    put("backgroundFitMode", sc.backgroundFitMode.name)
                    put("backgroundAnim", sc.backgroundAnim.name)
                    put("slideEffect", sc.slideEffect.name)
                    put("soundEffect", sc.soundEffect.name)
                    put("musicId", sc.musicId)
                    put("musicPlayMode", sc.musicPlayMode.name)
                    put("onceMusicId", sc.onceMusicId)
                    put("showStats", sc.showStats)
                    put("nextSceneId", sc.nextSceneId)
                    put("entryStatEffects", JSONObject(sc.entryStatEffects))
                    put("entryStatValues", JSONObject(sc.entryStatValues))
                    put("charactersOnStage", JSONArray().apply {
                        sc.charactersOnStage.forEach { cs ->
                            put(JSONObject().apply {
                                put("characterId", cs.characterId)
                                put("imageId", cs.imageId)
                                put("position", cs.position.name)
                                put("animation", cs.animation.name)
                                put("activeSpeaker", cs.activeSpeaker)
                            })
                        }
                    })
                    put("itemsOnStage", JSONArray().apply {
                        sc.itemsOnStage.forEach { si ->
                            put(JSONObject().apply {
                                put("itemId", si.itemId)
                                put("position", si.position.name)
                                put("animation", si.animation.name)
                            })
                        }
                    })
                    put("grantItemIds", JSONArray(sc.grantItemIds))
                    put("removeItemIds", JSONArray(sc.removeItemIds))
                    put("inputConfig", JSONObject().apply {
                        put("mode", sc.inputConfig.mode.name)
                        put("prompt", sc.inputConfig.prompt)
                        put("buttonText", sc.inputConfig.buttonText)
                        put("targetVarName", sc.inputConfig.targetVarName)
                        put("numericOnly", sc.inputConfig.numericOnly)
                        put("nextSceneId", sc.inputConfig.nextSceneId)
                        put("onEqualSceneId", sc.inputConfig.onEqualSceneId)
                        put("onGreaterSceneId", sc.inputConfig.onGreaterSceneId)
                        put("onLessSceneId", sc.inputConfig.onLessSceneId)
                        put("onOtherSceneId", sc.inputConfig.onOtherSceneId)
                    })
                    put("choices", JSONArray().apply {
                        sc.choices.forEach { ch ->
                            put(JSONObject().apply {
                                put("id", ch.id)
                                put("text", ch.text)
                                put("targetSceneId", ch.targetSceneId)
                                put("badgeText", ch.badgeText)
                                put("statEffects", JSONObject(ch.statEffects))
                                put("statSetValues", JSONObject(ch.statSetValues))
                                put("condition", JSONObject().apply {
                                    put("type", ch.condition.type.name)
                                    put("targetVar", ch.condition.targetVar)
                                    put("value", ch.condition.value)
                                })
                                put("grantItemIds", JSONArray(ch.grantItemIds))
                                put("removeItemIds", JSONArray(ch.removeItemIds))
                            })
                        }
                    })
                })
            }
        })
    }

    private fun buildManifestTemplate(title: String): String = """
        <?xml version="1.0" encoding="utf-8"?>
        <manifest xmlns:android="http://schemas.android.com/apk/res/android">
            <application
                android:allowBackup="true"
                android:label="${title.replace("\"", "")}"
                android:supportsRtl="true">
                <activity
                    android:name=".MainActivity"
                    android:exported="true">
                    <intent-filter>
                        <action android:name="android.intent.action.MAIN" />
                        <category android:name="android.intent.category.LAUNCHER" />
                    </intent-filter>
                </activity>
            </application>
        </manifest>
    """.trimIndent()

    private fun buildReadmeRu(story: StoryProject): String = """
        КВЕСТОМАНИЯ — ПАКЕТ ПРОЕКТА ДЛЯ СБОРКИ APK
        ==========================================
        Название: ${story.title}
        Автор: ${story.author.ifBlank { "Не указан" }}
        Сцен: ${story.scenes.size} | Персонажей: ${story.characters.size}

        Содержимое архива:
        - story.json — полный сценарий, выборы, характеристики, позиции и анимации.
        - assets/backgrounds/ — фоновые изображения сцен.
        - assets/characters/ — изображения персонажей.
        - assets/audio/ — музыкальные треки.
        - android_template/ — шаблон AndroidManifest.xml и build_config.json.

        Как собрать готовый APK:
        1. Перенесите этот архив (.qmania.zip) на компьютер.
        2. Распакуйте его в папку assets/ шаблона Android-проекта (Android Studio).
        3. При необходимости обновите applicationId и подпись в build.gradle.kts.
        4. Выполните: ./gradlew assembleRelease (или Build → Build APK в Android Studio).
        5. Готовый файл APK появится в app/build/outputs/apk/.
    """.trimIndent()
}
