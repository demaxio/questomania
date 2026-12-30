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
    val portraitKey: String = "" // "builtin:char_alisa" or "local:file.png"
)

@Keep
data class StatDef(
    val id: String = "",
    val name: String = "",
    val initialValue: Int = 100,
    val minValue: Int = 0,
    val maxValue: Int = 100,
    val colorHex: String = "#E07A70",
    val displayAsBar: Boolean = true
)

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
data class StageCharacter(
    val characterId: String = "",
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
    val badgeText: String = ""
)

@Keep
data class SceneNode(
    val id: String = "",
    val title: String = "",
    val speakerId: String = "", // empty string = author narration (no name box)
    val text: String = "",
    val backgroundId: String = "",
    val backgroundAnim: BackgroundAnimation = BackgroundAnimation.FADE,
    val musicId: String = "",
    val charactersOnStage: List<StageCharacter> = emptyList(),
    val choices: List<DialogueChoice> = emptyList(),
    val nextSceneId: String = "",
    val entryStatEffects: Map<String, Int> = emptyMap()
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
