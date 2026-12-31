package com.example.data

import android.content.Context
import com.example.R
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
import com.example.model.CloudSaveSlot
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
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreNovelRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Войдите в аккаунт Google для доступа к облачным данным.")

    private fun sanitizeId(raw: String, prefix: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        return cleaned.ifBlank { "${prefix}_${System.currentTimeMillis()}" }
    }

    fun observeStories(): Flow<List<StoryProject>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/stories"
        emitAll(
            db.collection("users").document(uid).collection("stories")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .mapNotNull { doc -> parseStory(doc) }
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSaves(): Flow<List<CloudSaveSlot>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/saves"
        emitAll(
            db.collection("users").document(uid).collection("saves")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .mapNotNull { doc -> parseSave(doc) }
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertStory(story: StoryProject): Result<StoryProject> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/stories"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeId(story.id, "story")
            val docRef = db.collection("users").document(uid).collection("stories").document(safeId)
            docPath = docRef.path

            val normalized = story.copy(
                id = safeId,
                userId = uid,
                title = story.title.trim().ifBlank { "Без названия" }.take(120),
                author = story.author.trim().take(80),
                synopsis = story.synopsis.trim().take(600),
                coverKey = story.coverKey.take(240),
                startSceneId = story.startSceneId.ifBlank { story.scenes.firstOrNull()?.id.orEmpty() }.take(128),
                hudConfig = story.hudConfig.copy(
                    typewriterSpeed = story.hudConfig.typewriterSpeed.coerceIn(0, 120),
                    dialogueBoxOpacity = story.hudConfig.dialogueBoxOpacity.coerceIn(0.4f, 1.0f)
                ),
                stats = story.stats.take(20),
                characters = story.characters.take(60),
                items = story.items.take(80),
                backgrounds = story.backgrounds.take(80),
                audioTracks = story.audioTracks.take(60),
                customFonts = story.customFonts.take(30),
                scenes = ensureUniqueSceneNumbers(story.scenes.take(200))
            )

            val existing = docRef.get().await()
            if (existing.exists()) {
                val updatePayload = storyToMutableMap(normalized)
                docRef.update(updatePayload).await()
            } else {
                val createPayload = storyToMutableMap(normalized).toMutableMap()
                createPayload["userId"] = uid
                createPayload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(createPayload).await()
            }
            Result.success(normalized)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/stories/$storyId"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeId(storyId, "story")
            val docRef = db.collection("users").document(uid).collection("stories").document(safeId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertSave(slot: CloudSaveSlot): Result<CloudSaveSlot> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/saves"
        return try {
            val uid = requireUserId()
            val safeSaveId = sanitizeId(slot.id, "save")
            val safeStoryId = sanitizeId(slot.storyId, "story")
            val docRef = db.collection("users").document(uid).collection("saves").document(safeSaveId)
            docPath = docRef.path

            val normalized = slot.copy(
                id = safeSaveId,
                userId = uid,
                storyId = safeStoryId,
                storyTitle = slot.storyTitle.trim().ifBlank { "Новелла" }.take(120),
                slotLabel = slot.slotLabel.trim().ifBlank { "Сохранение" }.take(80),
                sceneId = slot.sceneId.trim().ifBlank { "scene_1" }.take(128),
                sceneTitle = slot.sceneTitle.trim().take(120),
                scenePreview = slot.scenePreview.trim().take(240),
                statValues = slot.statValues.entries.take(25).associate { it.key to it.value },
                statTextValues = slot.statTextValues.entries.take(25).associate { it.key to it.value.take(160) },
                collectedItemIds = slot.collectedItemIds.distinct().take(100),
                visitedSceneIds = slot.visitedSceneIds.take(500)
            )

            val existing = docRef.get().await()
            val mutablePayload = mapOf(
                "storyTitle" to normalized.storyTitle,
                "slotLabel" to normalized.slotLabel,
                "sceneId" to normalized.sceneId,
                "sceneTitle" to normalized.sceneTitle,
                "scenePreview" to normalized.scenePreview,
                "statValues" to normalized.statValues.mapValues { it.value.toLong() },
                "statTextValues" to normalized.statTextValues,
                "collectedItemIds" to normalized.collectedItemIds,
                "visitedSceneIds" to normalized.visitedSceneIds,
                "autoSave" to normalized.autoSave,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.exists()) {
                docRef.update(mutablePayload).await()
            } else {
                val createPayload = mutablePayload.toMutableMap()
                createPayload["userId"] = uid
                createPayload["storyId"] = normalized.storyId
                createPayload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(createPayload).await()
            }
            Result.success(normalized)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSave(saveId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/saves/$saveId"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeId(saveId, "save")
            val docRef = db.collection("users").document(uid).collection("saves").document(safeId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun storyToMutableMap(s: StoryProject): Map<String, Any> = mapOf(
        "title" to s.title,
        "author" to s.author,
        "synopsis" to s.synopsis,
        "coverKey" to s.coverKey,
        "startSceneId" to s.startSceneId,
        "sceneCount" to s.scenes.size.toLong(),
        "characterCount" to s.characters.size.toLong(),
        "hudConfig" to mapOf(
            "showStatsBar" to s.hudConfig.showStatsBar,
            "showHealthBar" to s.hudConfig.showHealthBar,
            "showCharacterNames" to s.hudConfig.showCharacterNames,
            "showSceneCounter" to s.hudConfig.showSceneCounter,
            "showSceneTitle" to s.hudConfig.showSceneTitle,
            "showSceneTotalCount" to s.hudConfig.showSceneTotalCount,
            "typewriterSpeed" to s.hudConfig.typewriterSpeed.toLong(),
            "dialogueBoxOpacity" to s.hudConfig.dialogueBoxOpacity.toDouble()
        ),
        "zeroScenes" to mapOf(
            "menuEnabled" to s.zeroScenes.menuEnabled,
            "showFrames" to s.zeroScenes.showFrames,
            "bgStyle" to s.zeroScenes.bgStyle.name,
            "newGameEnabled" to s.zeroScenes.newGameEnabled,
            "continueEnabled" to s.zeroScenes.continueEnabled,
            "helpEnabled" to s.zeroScenes.helpEnabled,
            "helpTitle" to s.zeroScenes.helpTitle.take(60),
            "helpText" to s.zeroScenes.helpText.take(3000),
            "helpTextSpans" to s.zeroScenes.helpTextSpans.map { sp ->
                mapOf(
                    "start" to sp.start.toLong(),
                    "end" to sp.end.toLong(),
                    "bold" to sp.bold,
                    "italic" to sp.italic,
                    "underline" to sp.underline,
                    "colorHex" to sp.colorHex
                )
            },
            "authorsEnabled" to s.zeroScenes.authorsEnabled,
            "authorsTitle" to s.zeroScenes.authorsTitle.take(60),
            "authorsText" to s.zeroScenes.authorsText.take(3000),
            "authorsTextSpans" to s.zeroScenes.authorsTextSpans.map { sp ->
                mapOf(
                    "start" to sp.start.toLong(),
                    "end" to sp.end.toLong(),
                    "bold" to sp.bold,
                    "italic" to sp.italic,
                    "underline" to sp.underline,
                    "colorHex" to sp.colorHex
                )
            }
        ),
        "fontConfig" to mapOf(
            "menuTitleFontId" to s.fontConfig.menuTitleFontId,
            "menuDescFontId" to s.fontConfig.menuDescFontId,
            "menuItemsFontId" to s.fontConfig.menuItemsFontId,
            "defaultSlideFontId" to s.fontConfig.defaultSlideFontId
        ),
        "customFonts" to s.customFonts.map { f ->
            mapOf(
                "id" to f.id,
                "name" to f.name,
                "assetKey" to f.assetKey,
                "assetKind" to AssetKind.FONT.name
            )
        },
        "stats" to s.stats.map { st ->
            mapOf(
                "id" to st.id,
                "name" to st.name,
                "varName" to st.effectiveVarName(),
                "statType" to st.statType.name,
                "initialValue" to st.initialValue.toLong(),
                "initialTextValue" to st.initialTextValue.take(120),
                "minValue" to st.minValue.toLong(),
                "maxValue" to st.maxValue.toLong(),
                "colorHex" to st.colorHex,
                "displayAsBar" to st.displayAsBar
            )
        },
        "characters" to s.characters.map { c ->
            mapOf(
                "id" to c.id,
                "name" to c.name,
                "accentColorHex" to c.accentColorHex,
                "portraitKey" to c.portraitKey,
                "images" to c.effectiveGallery().map { img ->
                    mapOf(
                        "id" to img.id,
                        "name" to img.name,
                        "imageKey" to img.imageKey,
                        "fitMode" to img.fitMode.name,
                        "cropPreset" to img.cropPreset.name,
                        "cropZoom" to img.cropZoom.toDouble(),
                        "cropOffsetX" to img.cropOffsetX.toDouble(),
                        "cropOffsetY" to img.cropOffsetY.toDouble(),
                        "fadeBottom" to img.fadeBottom
                    )
                }
            )
        },
        "items" to s.items.map { it ->
            mapOf(
                "id" to it.id,
                "name" to it.name.take(60),
                "description" to it.description.take(280),
                "varName" to it.effectiveVarName(),
                "imageKey" to it.imageKey,
                "fitMode" to it.fitMode.name,
                "cropPreset" to it.cropPreset.name,
                "cropZoom" to it.cropZoom.toDouble(),
                "cropOffsetX" to it.cropOffsetX.toDouble(),
                "cropOffsetY" to it.cropOffsetY.toDouble(),
                "fadeBottom" to it.fadeBottom
            )
        },
        "backgrounds" to s.backgrounds.map { m ->
            mapOf(
                "id" to m.id,
                "name" to m.name,
                "assetKey" to m.assetKey,
                "assetKind" to m.assetKind.name
            )
        },
        "audioTracks" to s.audioTracks.map { m ->
            mapOf(
                "id" to m.id,
                "name" to m.name,
                "assetKey" to m.assetKey,
                "assetKind" to m.assetKind.name
            )
        },
        "scenes" to s.scenes.map { sc ->
            mapOf(
                "id" to sc.id,
                "sceneNumber" to sc.sceneNumber.toLong(),
                "title" to sc.title,
                "speakerId" to sc.speakerId,
                "speakerNameMode" to sc.speakerNameMode.name,
                "customSpeakerName" to sc.customSpeakerName.take(40),
                "speakerColorOverrideHex" to sc.speakerColorOverrideHex,
                "text" to sc.text,
                "textSpans" to sc.textSpans.map { sp ->
                    mapOf(
                        "start" to sp.start.toLong(),
                        "end" to sp.end.toLong(),
                        "bold" to sp.bold,
                        "italic" to sp.italic,
                        "underline" to sp.underline,
                        "colorHex" to sp.colorHex
                    )
                },
                "extraTextBlocks" to sc.extraTextBlocks.map { blk ->
                    mapOf(
                        "id" to blk.id,
                        "text" to blk.text,
                        "textSpans" to blk.textSpans.map { sp ->
                            mapOf(
                                "start" to sp.start.toLong(),
                                "end" to sp.end.toLong(),
                                "bold" to sp.bold,
                                "italic" to sp.italic,
                                "underline" to sp.underline,
                                "colorHex" to sp.colorHex
                            )
                        },
                        "condition" to mapOf(
                            "type" to blk.condition.type.name,
                            "targetVar" to blk.condition.targetVar,
                            "value" to blk.condition.value
                        )
                    )
                },
                "slideFontId" to sc.slideFontId,
                "backgroundId" to sc.backgroundId,
                "backgroundFitMode" to sc.backgroundFitMode.name,
                "backgroundAnim" to sc.backgroundAnim.name,
                "slideEffect" to sc.slideEffect.name,
                "soundEffect" to sc.soundEffect.name,
                "musicId" to sc.musicId,
                "musicPlayMode" to sc.musicPlayMode.name,
                "onceMusicId" to sc.onceMusicId,
                "showStats" to sc.showStats,
                "charactersOnStage" to sc.charactersOnStage.map { st ->
                    mapOf(
                        "characterId" to st.characterId,
                        "imageId" to st.imageId,
                        "position" to st.position.name,
                        "animation" to st.animation.name,
                        "activeSpeaker" to st.activeSpeaker
                    )
                },
                "itemsOnStage" to sc.itemsOnStage.map { st ->
                    mapOf(
                        "itemId" to st.itemId,
                        "position" to st.position.name,
                        "animation" to st.animation.name
                    )
                },
                "grantItemIds" to sc.grantItemIds.distinct(),
                "removeItemIds" to sc.removeItemIds.distinct(),
                "inputConfig" to mapOf(
                    "mode" to sc.inputConfig.mode.name,
                    "prompt" to sc.inputConfig.prompt.take(120),
                    "buttonText" to sc.inputConfig.buttonText.take(40),
                    "targetVarName" to sc.inputConfig.targetVarName.take(48),
                    "numericOnly" to sc.inputConfig.numericOnly,
                    "nextSceneId" to sc.inputConfig.nextSceneId,
                    "onEqualSceneId" to sc.inputConfig.onEqualSceneId,
                    "onGreaterSceneId" to sc.inputConfig.onGreaterSceneId,
                    "onLessSceneId" to sc.inputConfig.onLessSceneId,
                    "onOtherSceneId" to sc.inputConfig.onOtherSceneId
                ),
                "choices" to sc.choices.map { ch ->
                    mapOf(
                        "id" to ch.id,
                        "text" to ch.text,
                        "targetSceneId" to ch.targetSceneId,
                        "statEffects" to ch.statEffects.mapValues { it.value.toLong() },
                        "statSetValues" to ch.statSetValues,
                        "badgeText" to ch.badgeText,
                        "condition" to mapOf(
                            "type" to ch.condition.type.name,
                            "targetVar" to ch.condition.targetVar,
                            "value" to ch.condition.value
                        ),
                        "grantItemIds" to ch.grantItemIds.distinct(),
                        "removeItemIds" to ch.removeItemIds.distinct()
                    )
                },
                "nextSceneId" to sc.nextSceneId,
                "entryStatEffects" to sc.entryStatEffects.mapValues { it.value.toLong() },
                "entryStatValues" to sc.entryStatValues
            )
        },
        "updatedAt" to FieldValue.serverTimestamp()
    )

    @Suppress("UNCHECKED_CAST")
    private fun parseStory(doc: DocumentSnapshot): StoryProject? {
        val data = doc.data ?: return null
        val hudMap = data["hudConfig"] as? Map<String, Any?> ?: emptyMap()
        val hud = HudConfig(
            showStatsBar = hudMap["showStatsBar"] as? Boolean ?: true,
            showHealthBar = hudMap["showHealthBar"] as? Boolean ?: true,
            showCharacterNames = hudMap["showCharacterNames"] as? Boolean ?: true,
            showSceneCounter = hudMap["showSceneCounter"] as? Boolean ?: true,
            showSceneTitle = hudMap["showSceneTitle"] as? Boolean ?: true,
            showSceneTotalCount = hudMap["showSceneTotalCount"] as? Boolean ?: true,
            typewriterSpeed = ((hudMap["typewriterSpeed"] as? Number)?.toInt() ?: 24).coerceIn(0, 120),
            dialogueBoxOpacity = ((hudMap["dialogueBoxOpacity"] as? Number)?.toFloat() ?: 0.9f).coerceIn(0.4f, 1.0f)
        )

        fun parseSpans(raw: Any?): List<RichTextSpan> =
            (raw as? List<*>)?.mapNotNull { spItem ->
                val sm = spItem as? Map<String, Any?> ?: return@mapNotNull null
                RichTextSpan(
                    start = (sm["start"] as? Number)?.toInt() ?: 0,
                    end = (sm["end"] as? Number)?.toInt() ?: 0,
                    bold = sm["bold"] as? Boolean ?: false,
                    italic = sm["italic"] as? Boolean ?: false,
                    underline = sm["underline"] as? Boolean ?: false,
                    colorHex = sm["colorHex"] as? String ?: ""
                )
            } ?: emptyList()

        val zeroMap = data["zeroScenes"] as? Map<String, Any?>
        val zeroScenes = if (zeroMap != null) {
            ZeroScenesConfig(
                menuEnabled = zeroMap["menuEnabled"] as? Boolean ?: false,
                showFrames = zeroMap["showFrames"] as? Boolean ?: true,
                bgStyle = ZeroBgStyle.fromRaw(zeroMap["bgStyle"] as? String),
                newGameEnabled = zeroMap["newGameEnabled"] as? Boolean ?: true,
                continueEnabled = zeroMap["continueEnabled"] as? Boolean ?: true,
                helpEnabled = zeroMap["helpEnabled"] as? Boolean ?: true,
                helpTitle = zeroMap["helpTitle"] as? String ?: "Страница 1",
                helpText = zeroMap["helpText"] as? String ?: "",
                helpTextSpans = parseSpans(zeroMap["helpTextSpans"]),
                authorsEnabled = zeroMap["authorsEnabled"] as? Boolean ?: true,
                authorsTitle = zeroMap["authorsTitle"] as? String ?: "Страница 2",
                authorsText = zeroMap["authorsText"] as? String ?: "",
                authorsTextSpans = parseSpans(zeroMap["authorsTextSpans"])
            )
        } else ZeroScenesConfig()

        val fontMap = data["fontConfig"] as? Map<String, Any?>
        val fontConfig = if (fontMap != null) {
            FontConfig(
                menuTitleFontId = fontMap["menuTitleFontId"] as? String ?: "",
                menuDescFontId = fontMap["menuDescFontId"] as? String ?: "",
                menuItemsFontId = fontMap["menuItemsFontId"] as? String ?: "",
                defaultSlideFontId = fontMap["defaultSlideFontId"] as? String ?: ""
            )
        } else FontConfig()

        val stats = (data["stats"] as? List<*>)?.mapNotNull { item ->
            val m = item as? Map<String, Any?> ?: return@mapNotNull null
            StatDef(
                id = m["id"] as? String ?: return@mapNotNull null,
                name = m["name"] as? String ?: "Показатель",
                varName = m["varName"] as? String ?: "",
                statType = StatType.fromRaw(m["statType"] as? String),
                initialValue = (m["initialValue"] as? Number)?.toInt() ?: 100,
                initialTextValue = m["initialTextValue"] as? String ?: "",
                minValue = (m["minValue"] as? Number)?.toInt() ?: 0,
                maxValue = (m["maxValue"] as? Number)?.toInt() ?: 100,
                colorHex = m["colorHex"] as? String ?: "#F4B860",
                displayAsBar = m["displayAsBar"] as? Boolean ?: true
            )
        } ?: emptyList()

        val characters = (data["characters"] as? List<*>)?.mapNotNull { item ->
            val m = item as? Map<String, Any?> ?: return@mapNotNull null
            val cid = m["id"] as? String ?: return@mapNotNull null
            val pKey = m["portraitKey"] as? String ?: ""
            val rawImages = (m["images"] as? List<*>)?.mapNotNull { imgItem ->
                val im = imgItem as? Map<String, Any?> ?: return@mapNotNull null
                CharacterImageItem(
                    id = im["id"] as? String ?: return@mapNotNull null,
                    name = im["name"] as? String ?: "Образ",
                    imageKey = im["imageKey"] as? String ?: "",
                    fitMode = CharacterFitMode.fromRaw(im["fitMode"] as? String),
                    cropPreset = CropPreset.fromRaw(im["cropPreset"] as? String),
                    cropZoom = ((im["cropZoom"] as? Number)?.toFloat() ?: 1f).coerceIn(1f, 3f),
                    cropOffsetX = ((im["cropOffsetX"] as? Number)?.toFloat() ?: 0f).coerceIn(-1f, 1f),
                    cropOffsetY = ((im["cropOffsetY"] as? Number)?.toFloat() ?: 0f).coerceIn(-1f, 1f),
                    fadeBottom = im["fadeBottom"] as? Boolean ?: false
                )
            } ?: emptyList()
            CharacterDef(
                id = cid,
                name = m["name"] as? String ?: "Персонаж",
                accentColorHex = m["accentColorHex"] as? String ?: "#F4B860",
                portraitKey = pKey.ifBlank { rawImages.firstOrNull()?.imageKey.orEmpty() },
                images = rawImages
            )
        } ?: emptyList()

        val items = (data["items"] as? List<*>)?.mapNotNull { item ->
            val m = item as? Map<String, Any?> ?: return@mapNotNull null
            val iid = m["id"] as? String ?: return@mapNotNull null
            StoryItem(
                id = iid,
                name = m["name"] as? String ?: "Вещь",
                description = m["description"] as? String ?: "",
                varName = m["varName"] as? String ?: "",
                imageKey = m["imageKey"] as? String ?: "",
                fitMode = CharacterFitMode.fromRaw(m["fitMode"] as? String),
                cropPreset = CropPreset.fromRaw(m["cropPreset"] as? String),
                cropZoom = ((m["cropZoom"] as? Number)?.toFloat() ?: 1f).coerceIn(1f, 3f),
                cropOffsetX = ((m["cropOffsetX"] as? Number)?.toFloat() ?: 0f).coerceIn(-1f, 1f),
                cropOffsetY = ((m["cropOffsetY"] as? Number)?.toFloat() ?: 0f).coerceIn(-1f, 1f),
                fadeBottom = m["fadeBottom"] as? Boolean ?: false
            )
        } ?: emptyList()

        fun parseAssets(rawList: Any?, fallbackKind: AssetKind): List<MediaAsset> =
            (rawList as? List<*>)?.mapNotNull { item ->
                val m = item as? Map<String, Any?> ?: return@mapNotNull null
                MediaAsset(
                    id = m["id"] as? String ?: return@mapNotNull null,
                    name = m["name"] as? String ?: "Файл",
                    assetKey = m["assetKey"] as? String ?: "",
                    assetKind = AssetKind.fromRaw(m["assetKind"] as? String ?: fallbackKind.name)
                )
            } ?: emptyList()

        val rawScenes = (data["scenes"] as? List<*>)?.mapNotNull { item ->
            val m = item as? Map<String, Any?> ?: return@mapNotNull null
            val stage = (m["charactersOnStage"] as? List<*>)?.mapNotNull { sItem ->
                val sm = sItem as? Map<String, Any?> ?: return@mapNotNull null
                StageCharacter(
                    characterId = sm["characterId"] as? String ?: return@mapNotNull null,
                    imageId = sm["imageId"] as? String ?: "",
                    position = CharacterPosition.fromRaw(sm["position"] as? String),
                    animation = CharacterAnimation.fromRaw(sm["animation"] as? String),
                    activeSpeaker = sm["activeSpeaker"] as? Boolean ?: false
                )
            } ?: emptyList()

            val choices = (m["choices"] as? List<*>)?.mapNotNull { cItem ->
                val cm = cItem as? Map<String, Any?> ?: return@mapNotNull null
                val eff = (cm["statEffects"] as? Map<*, *>)?.entries?.mapNotNull { e ->
                    val k = e.key as? String ?: return@mapNotNull null
                    val v = (e.value as? Number)?.toInt() ?: return@mapNotNull null
                    k to v
                }?.toMap() ?: emptyMap()
                val setVals = (cm["statSetValues"] as? Map<*, *>)?.entries?.mapNotNull { e ->
                    val k = e.key as? String ?: return@mapNotNull null
                    val v = e.value as? String ?: return@mapNotNull null
                    k to v
                }?.toMap() ?: emptyMap()
                val condMap = cm["condition"] as? Map<*, *>
                val condition = if (condMap != null) {
                    ChoiceCondition(
                        type = ChoiceConditionType.fromRaw(condMap["type"] as? String),
                        targetVar = condMap["targetVar"] as? String ?: "",
                        value = condMap["value"] as? String ?: ""
                    )
                } else ChoiceCondition()
                val grantItems = (cm["grantItemIds"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val removeItems = (cm["removeItemIds"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                DialogueChoice(
                    id = cm["id"] as? String ?: return@mapNotNull null,
                    text = cm["text"] as? String ?: "",
                    targetSceneId = cm["targetSceneId"] as? String ?: "",
                    statEffects = eff,
                    statSetValues = setVals,
                    badgeText = cm["badgeText"] as? String ?: "",
                    condition = condition,
                    grantItemIds = grantItems,
                    removeItemIds = removeItems
                )
            } ?: emptyList()

            val entryEffects = (m["entryStatEffects"] as? Map<*, *>)?.entries?.mapNotNull { e ->
                val k = e.key as? String ?: return@mapNotNull null
                val v = (e.value as? Number)?.toInt() ?: return@mapNotNull null
                k to v
            }?.toMap() ?: emptyMap()

            val entryValues = (m["entryStatValues"] as? Map<*, *>)?.entries?.mapNotNull { e ->
                val k = e.key as? String ?: return@mapNotNull null
                val v = e.value as? String ?: return@mapNotNull null
                k to v
            }?.toMap() ?: emptyMap()

            val spans = (m["textSpans"] as? List<*>)?.mapNotNull { spItem ->
                val sm = spItem as? Map<String, Any?> ?: return@mapNotNull null
                RichTextSpan(
                    start = (sm["start"] as? Number)?.toInt() ?: 0,
                    end = (sm["end"] as? Number)?.toInt() ?: 0,
                    bold = sm["bold"] as? Boolean ?: false,
                    italic = sm["italic"] as? Boolean ?: false,
                    underline = sm["underline"] as? Boolean ?: false,
                    colorHex = sm["colorHex"] as? String ?: ""
                )
            } ?: emptyList()

            val stageItems = (m["itemsOnStage"] as? List<*>)?.mapNotNull { sItem ->
                val sm = sItem as? Map<String, Any?> ?: return@mapNotNull null
                StageItem(
                    itemId = sm["itemId"] as? String ?: return@mapNotNull null,
                    position = CharacterPosition.fromRaw(sm["position"] as? String),
                    animation = CharacterAnimation.fromRaw(sm["animation"] as? String)
                )
            } ?: emptyList()

            val inpMap = m["inputConfig"] as? Map<String, Any?>
            val inputConfig = if (inpMap != null) {
                SlideInputConfig(
                    mode = SlideInputMode.fromRaw(inpMap["mode"] as? String),
                    prompt = inpMap["prompt"] as? String ?: "",
                    buttonText = inpMap["buttonText"] as? String ?: "Ответить",
                    targetVarName = inpMap["targetVarName"] as? String ?: "",
                    numericOnly = inpMap["numericOnly"] as? Boolean ?: false,
                    nextSceneId = inpMap["nextSceneId"] as? String ?: "",
                    onEqualSceneId = inpMap["onEqualSceneId"] as? String ?: "",
                    onGreaterSceneId = inpMap["onGreaterSceneId"] as? String ?: "",
                    onLessSceneId = inpMap["onLessSceneId"] as? String ?: "",
                    onOtherSceneId = inpMap["onOtherSceneId"] as? String ?: ""
                )
            } else SlideInputConfig()

            val extraBlocks = (m["extraTextBlocks"] as? List<*>)?.mapNotNull { bItem ->
                val bm = bItem as? Map<String, Any?> ?: return@mapNotNull null
                val condMap = bm["condition"] as? Map<*, *>
                val cond = if (condMap != null) {
                    ChoiceCondition(
                        type = ChoiceConditionType.fromRaw(condMap["type"] as? String),
                        targetVar = condMap["targetVar"] as? String ?: "",
                        value = condMap["value"] as? String ?: ""
                    )
                } else ChoiceCondition()
                SceneTextBlock(
                    id = bm["id"] as? String ?: return@mapNotNull null,
                    text = bm["text"] as? String ?: "",
                    textSpans = parseSpans(bm["textSpans"]),
                    condition = cond
                )
            } ?: emptyList()

            SceneNode(
                id = m["id"] as? String ?: return@mapNotNull null,
                sceneNumber = (m["sceneNumber"] as? Number)?.toInt() ?: 0,
                title = m["title"] as? String ?: "Сцена",
                speakerId = m["speakerId"] as? String ?: "",
                speakerNameMode = SpeakerNameMode.fromRaw(m["speakerNameMode"] as? String),
                customSpeakerName = m["customSpeakerName"] as? String ?: "",
                speakerColorOverrideHex = m["speakerColorOverrideHex"] as? String ?: "",
                text = m["text"] as? String ?: "",
                textSpans = spans,
                extraTextBlocks = extraBlocks,
                slideFontId = m["slideFontId"] as? String ?: "",
                backgroundId = m["backgroundId"] as? String ?: "",
                backgroundFitMode = BackgroundFitMode.fromRaw(m["backgroundFitMode"] as? String),
                backgroundAnim = BackgroundAnimation.fromRaw(m["backgroundAnim"] as? String),
                slideEffect = SlideEffect.fromRaw(m["slideEffect"] as? String),
                soundEffect = SoundEffect.fromRaw(m["soundEffect"] as? String),
                musicId = m["musicId"] as? String ?: "",
                musicPlayMode = MusicPlayMode.fromRaw(m["musicPlayMode"] as? String),
                onceMusicId = m["onceMusicId"] as? String ?: "",
                showStats = m["showStats"] as? Boolean ?: true,
                charactersOnStage = stage,
                itemsOnStage = stageItems,
                grantItemIds = (m["grantItemIds"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                removeItemIds = (m["removeItemIds"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                inputConfig = inputConfig,
                choices = choices,
                nextSceneId = m["nextSceneId"] as? String ?: "",
                entryStatEffects = entryEffects,
                entryStatValues = entryValues
            )
        } ?: emptyList()

        val scenes = ensureUniqueSceneNumbers(rawScenes)

        return StoryProject(
            id = doc.id,
            userId = data["userId"] as? String ?: "",
            title = data["title"] as? String ?: "Без названия",
            author = data["author"] as? String ?: "",
            synopsis = data["synopsis"] as? String ?: "",
            coverKey = data["coverKey"] as? String ?: "builtin:bg_station",
            startSceneId = data["startSceneId"] as? String ?: scenes.firstOrNull()?.id.orEmpty(),
            hudConfig = hud,
            zeroScenes = zeroScenes,
            fontConfig = fontConfig,
            customFonts = parseAssets(data["customFonts"], AssetKind.FONT),
            stats = stats,
            characters = characters,
            items = items,
            backgrounds = parseAssets(data["backgrounds"], AssetKind.BACKGROUND),
            audioTracks = parseAssets(data["audioTracks"], AssetKind.AUDIO),
            scenes = scenes,
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun parseSave(doc: DocumentSnapshot): CloudSaveSlot? {
        val data = doc.data ?: return null
        val statMap = (data["statValues"] as? Map<*, *>)?.entries?.mapNotNull { e ->
            val k = e.key as? String ?: return@mapNotNull null
            val v = (e.value as? Number)?.toInt() ?: return@mapNotNull null
            k to v
        }?.toMap() ?: emptyMap()

        val statTextMap = (data["statTextValues"] as? Map<*, *>)?.entries?.mapNotNull { e ->
            val k = e.key as? String ?: return@mapNotNull null
            val v = e.value as? String ?: return@mapNotNull null
            k to v
        }?.toMap() ?: emptyMap()

        val collected = (data["collectedItemIds"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val visited = (data["visitedSceneIds"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

        return CloudSaveSlot(
            id = doc.id,
            userId = data["userId"] as? String ?: "",
            storyId = data["storyId"] as? String ?: "",
            storyTitle = data["storyTitle"] as? String ?: "",
            slotLabel = data["slotLabel"] as? String ?: "Сохранение",
            sceneId = data["sceneId"] as? String ?: "",
            sceneTitle = data["sceneTitle"] as? String ?: "",
            scenePreview = data["scenePreview"] as? String ?: "",
            statValues = statMap,
            statTextValues = statTextMap,
            collectedItemIds = collected,
            visitedSceneIds = visited,
            autoSave = data["autoSave"] as? Boolean ?: false,
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }
}
