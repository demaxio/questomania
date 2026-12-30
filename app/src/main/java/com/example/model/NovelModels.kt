package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp

@Keep
enum class CharacterPosition(val labelRu: String) {
    LEFT("Слева"),
    CENTER("В центре"),
    RIGHT("Справа");

    companion object {
        fun fromRaw(raw: String?): CharacterPosition =
            entries.firstOrNull { it.name == raw } ?: CENTER
    }
}

@Keep
enum class CharacterAnimation(val labelRu: String) {
    NONE("Без анимации"),
    FADE("Появление"),
    RISE("Выезд снизу"),
    SLIDE_LEFT("Вход слева"),
    SLIDE_RIGHT("Вход справа"),
    POP("Масштаб"),
    BOUNCE("Покачивание"),
    SHAKE("Встряска");

    companion object {
        fun fromRaw(raw: String?): CharacterAnimation =
            entries.firstOrNull { it.name == raw } ?: FADE
    }
}

@Keep
enum class BackgroundAnimation(val labelRu: String) {
    NONE("Статично"),
    FADE("Плавное появление"),
    KEN_BURNS("Наезд камеры"),
    PAN_LEFT("Панорама влево"),
    PAN_RIGHT("Панорама вправо"),
    FLASH("Световая вспышка");

    companion object {
        fun fromRaw(raw: String?): BackgroundAnimation =
            entries.firstOrNull { it.name == raw } ?: FADE
    }
}

@Keep
enum class AssetKind(val labelRu: String) {
    BACKGROUND("Фон"),
    CHARACTER("Персонаж"),
    AUDIO("Музыка");

    companion object {
        fun fromRaw(raw: String?): AssetKind =
            entries.firstOrNull { it.name == raw } ?: BACKGROUND
    }
}

@Keep
enum class MusicPlayMode(val labelRu: String) {
    LOOP("Циклично"),
    ONCE("Разово в начале сцены");

    companion object {
        fun fromRaw(raw: String?): MusicPlayMode =
            entries.firstOrNull { it.name == raw } ?: LOOP
    }
}

@Keep
enum class StatType(val labelRu: String) {
    NUMBER("Числовой"),
    TEXT("Текстовый");

    companion object {
        fun fromRaw(raw: String?): StatType =
            entries.firstOrNull { it.name == raw } ?: NUMBER
    }
}

@Keep
enum class CharacterFitMode(val labelRu: String) {
    FULL("Целиком"),
    CROP("Обрезка");

    companion object {
        fun fromRaw(raw: String?): CharacterFitMode =
            entries.firstOrNull { it.name == raw } ?: FULL
    }
}

@Keep
enum class CropPreset(val labelRu: String, val ratio: Float?) {
    FREE("Свободная", null),
    R1_1("1:1", 1f),
    R2_3("2:3", 2f / 3f),
    R3_2("3:2", 3f / 2f),
    R3_4("3:4", 3f / 4f),
    R9_16("9:16", 9f / 16f);

    companion object {
        fun fromRaw(raw: String?): CropPreset =
            entries.firstOrNull { it.name == raw } ?: R2_3
    }
}

@Keep
data class CharacterImageItem(
    val id: String = "",
    val name: String = "Основной",
    val imageKey: String = "",
    val fitMode: CharacterFitMode = CharacterFitMode.FULL,
    val cropPreset: CropPreset = CropPreset.R2_3,
    val cropZoom: Float = 1f,
    val cropOffsetX: Float = 0f,
    val cropOffsetY: Float = 0f,
    val fadeBottom: Boolean = false
)

@Keep
data class MediaAsset(
    val id: String = "",
    val name: String = "",
    val assetKey: String = "", // "builtin:bg_station" or "local:filename.jpg"
    val assetKind: AssetKind = AssetKind.BACKGROUND
)

@Keep
data class CharacterDef(
    val id: String = "",
    val name: String = "",
    val accentColorHex: String = "#F4B860",
    val portraitKey: String = "", // Legacy fallback & primary preview key
    val images: List<CharacterImageItem> = emptyList()
) {
    fun effectiveGallery(): List<CharacterImageItem> {
        if (images.isNotEmpty()) return images
        if (portraitKey.isBlank()) return emptyList()
        return listOf(
            CharacterImageItem(
                id = "${id}_default",
                name = "Основной",
                imageKey = portraitKey,
                fitMode = CharacterFitMode.FULL,
                fadeBottom = false
            )
        )
    }

    fun resolveImage(imageId: String): CharacterImageItem? {
        val gal = effectiveGallery()
        if (imageId.isNotBlank()) {
            gal.firstOrNull { it.id == imageId }?.let { return it }
        }
        return gal.firstOrNull()
    }
}

@Keep
data class StatDef(
    val id: String = "",
    val name: String = "",
    val varName: String = "", // Usable in text as $varName
    val statType: StatType = StatType.NUMBER,
    val initialValue: Int = 100,
    val initialTextValue: String = "",
    val minValue: Int = 0,
    val maxValue: Int = 100,
    val colorHex: String = "#E07A70",
    val displayAsBar: Boolean = true
) {
    fun effectiveVarName(): String {
        val cleaned = varName.trim().removePrefix("$").replace(Regex("[^a-zA-Z0-9_а-яА-ЯёЁ]"), "_")
        if (cleaned.isNotBlank()) return cleaned
        return id.replace(Regex("[^a-zA-Z0-9_]"), "_").ifBlank { "stat" }
    }

    fun defaultDisplayValue(): String = when (statType) {
        StatType.NUMBER -> initialValue.toString()
        StatType.TEXT -> initialTextValue
    }
}

@Keep
data class HudConfig(
    val showStatsBar: Boolean = true,
    val showHealthBar: Boolean = true,
    val showCharacterNames: Boolean = true,
    val showSceneCounter: Boolean = true,
    val typewriterSpeed: Int = 28, // ms per char, 0 = instant
    val dialogueBoxOpacity: Float = 0.9f
)

@Keep
data class ZeroScenesConfig(
    val menuEnabled: Boolean = false,
    val newGameEnabled: Boolean = true,
    val continueEnabled: Boolean = true,
    val helpEnabled: Boolean = true,
    val helpTitle: String = "Помощь",
    val helpText: String = "Нажимайте на экран или кнопку «Далее», чтобы переходить к следующей реплике.\n\nДелайте выборы, следите за показателями и сохраняйте прогресс в облаке, чтобы вернуться к истории в любой момент.",
    val authorsEnabled: Boolean = true,
    val authorsTitle: String = "Авторы",
    val authorsText: String = "Интерактивная визуальная новелла, созданная в студии «Квестомания».\n\nСценарий, персонажи и оформление могут свободно редактироваться автором проекта."
)

@Keep
data class StageCharacter(
    val characterId: String = "",
    val imageId: String = "", // References CharacterImageItem.id in character's gallery
    val position: CharacterPosition = CharacterPosition.CENTER,
    val animation: CharacterAnimation = CharacterAnimation.FADE,
    val activeSpeaker: Boolean = false
)

@Keep
data class DialogueChoice(
    val id: String = "",
    val text: String = "",
    val targetSceneId: String = "",
    val statEffects: Map<String, Int> = emptyMap(),
    val statSetValues: Map<String, String> = emptyMap(),
    val badgeText: String = ""
)

@Keep
data class SceneNode(
    val id: String = "",
    val sceneNumber: Int = 0, // Unique positive ID inside the project
    val title: String = "",
    val speakerId: String = "", // empty string = author narration (no name box)
    val text: String = "",
    val backgroundId: String = "",
    val backgroundAnim: BackgroundAnimation = BackgroundAnimation.FADE,
    val musicId: String = "",
    val musicPlayMode: MusicPlayMode = MusicPlayMode.LOOP,
    val showStats: Boolean = true, // Per-scene checkbox controlling indicator overlay visibility
    val charactersOnStage: List<StageCharacter> = emptyList(),
    val choices: List<DialogueChoice> = emptyList(),
    val nextSceneId: String = "",
    val entryStatEffects: Map<String, Int> = emptyMap(), // Legacy delta compatibility
    val entryStatValues: Map<String, String> = emptyMap() // Manual absolute value assignment per statId
)

@Keep
data class StoryProject(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val author: String = "",
    val synopsis: String = "",
    val coverKey: String = "builtin:bg_station",
    val startSceneId: String = "",
    val hudConfig: HudConfig = HudConfig(),
    val zeroScenes: ZeroScenesConfig = ZeroScenesConfig(),
    val stats: List<StatDef> = emptyList(),
    val characters: List<CharacterDef> = emptyList(),
    val backgrounds: List<MediaAsset> = emptyList(),
    val audioTracks: List<MediaAsset> = emptyList(),
    val scenes: List<SceneNode> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class CloudSaveSlot(
    val id: String = "",
    val userId: String = "",
    val storyId: String = "",
    val storyTitle: String = "",
    val slotLabel: String = "",
    val sceneId: String = "",
    val sceneTitle: String = "",
    val scenePreview: String = "",
    val statValues: Map<String, Int> = emptyMap(),
    val statTextValues: Map<String, String> = emptyMap(),
    val visitedSceneIds: List<String> = emptyList(),
    val autoSave: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
