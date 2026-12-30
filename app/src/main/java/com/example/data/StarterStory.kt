package com.example.data

import com.example.model.AssetKind
import com.example.model.BackgroundAnimation
import com.example.model.CharacterAnimation
import com.example.model.CharacterDef
import com.example.model.CharacterFitMode
import com.example.model.CharacterImageItem
import com.example.model.CharacterPosition
import com.example.model.DialogueChoice
import com.example.model.HudConfig
import com.example.model.MediaAsset
import com.example.model.SceneNode
import com.example.model.StageCharacter
import com.example.model.StatDef
import com.example.model.StatType
import com.example.model.StoryProject
import com.example.model.ZeroScenesConfig

object StarterStory {
    const val STARTER_ID = "starter_glass_station"

    fun createDefaultStory(userId: String): StoryProject {
        val bgStation = MediaAsset(
            id = "bg_station",
            name = "Стеклянный вокзал (ночь)",
            assetKey = "builtin:bg_station",
            assetKind = AssetKind.BACKGROUND
        )
        val bgLibrary = MediaAsset(
            id = "bg_library",
            name = "Звёздная обсерватория",
            assetKey = "builtin:bg_library",
            assetKind = AssetKind.BACKGROUND
        )
        val audioRain = MediaAsset(
            id = "audio_station",
            name = "Ночной перрон (эмбиент)",
            assetKey = "builtin:audio_station",
            assetKind = AssetKind.AUDIO
        )
        val audioLibrary = MediaAsset(
            id = "audio_library",
            name = "Тайны архива (эмбиент)",
            assetKey = "builtin:audio_library",
            assetKind = AssetKind.AUDIO
        )

        val alisa = CharacterDef(
            id = "char_alisa",
            name = "Алиса",
            accentColorHex = "#F4B860",
            portraitKey = "builtin:char_alisa",
            images = listOf(
                CharacterImageItem(
                    id = "img_alisa_main",
                    name = "В плаще (основной)",
                    imageKey = "builtin:char_alisa",
                    fitMode = CharacterFitMode.FULL,
                    fadeBottom = true
                )
            )
        )
        val marcus = CharacterDef(
            id = "char_marcus",
            name = "Маркус",
            accentColorHex = "#E07A70",
            portraitKey = "builtin:char_marcus",
            images = listOf(
                CharacterImageItem(
                    id = "img_marcus_main",
                    name = "Архивариус",
                    imageKey = "builtin:char_marcus",
                    fitMode = CharacterFitMode.FULL,
                    fadeBottom = true
                )
            )
        )

        val stats = listOf(
            StatDef(
                id = "health",
                name = "Энергия",
                varName = "energy",
                statType = StatType.NUMBER,
                initialValue = 100,
                minValue = 0,
                maxValue = 100,
                colorHex = "#E07A70",
                displayAsBar = true
            ),
            StatDef(
                id = "trust",
                name = "Доверие",
                varName = "trust",
                statType = StatType.NUMBER,
                initialValue = 40,
                minValue = 0,
                maxValue = 100,
                colorHex = "#F4B860",
                displayAsBar = true
            ),
            StatDef(
                id = "clues",
                name = "Улики",
                varName = "clues",
                statType = StatType.NUMBER,
                initialValue = 1,
                minValue = 0,
                maxValue = 10,
                colorHex = "#5CC8C2",
                displayAsBar = false
            )
        )

        val scenes = listOf(
            SceneNode(
                id = "scene_intro",
                sceneNumber = 1,
                title = "Полночь на перроне",
                speakerId = "", // Author narration (no name box)
                text = "Дождь мягко стучал по стеклянному куполу старого вокзала. Часы под аркой замерли на 23:59 — но издалека уже приближался тёплый золотой луч ночного экспресса.",
                backgroundId = bgStation.id,
                backgroundAnim = BackgroundAnimation.KEN_BURNS,
                musicId = audioRain.id,
                showStats = false,
                charactersOnStage = emptyList(),
                choices = emptyList(),
                nextSceneId = "scene_alisa_arrives"
            ),
            SceneNode(
                id = "scene_alisa_arrives",
                sceneNumber = 2,
                title = "Встреча с Алисой",
                speakerId = alisa.id,
                text = "Вы тоже получили билет без даты? Я собираю истории об этом поезде уже третий год, но впервые вижу, чтобы кто-то ещё вышел на эту платформу.",
                backgroundId = bgStation.id,
                backgroundAnim = BackgroundAnimation.FADE,
                musicId = audioRain.id,
                charactersOnStage = listOf(
                    StageCharacter(
                        characterId = alisa.id,
                        position = CharacterPosition.LEFT,
                        animation = CharacterAnimation.SLIDE_LEFT,
                        activeSpeaker = true
                    )
                ),
                choices = listOf(
                    DialogueChoice(
                        id = "ch_honest",
                        text = "Показать ей свой загадочный конверт",
                        targetSceneId = "scene_marcus_joins",
                        statEffects = mapOf("trust" to 20, "clues" to 1),
                        badgeText = "+Доверие, +1 Улика"
                    ),
                    DialogueChoice(
                        id = "ch_cautious",
                        text = "Промолчать и осмотреть рельсы",
                        targetSceneId = "scene_rails_danger",
                        statEffects = mapOf("trust" to -10, "clues" to 1),
                        badgeText = "+1 Улика"
                    )
                )
            ),
            SceneNode(
                id = "scene_rails_danger",
                sceneNumber = 3,
                title = "Искра на путях",
                speakerId = "",
                text = "Воздух резко охладел. Из-под мокрых шпал вырвалась синяя вспышка — вы отпрянули в последний миг, задев плечом чугунную ограду.",
                backgroundId = bgStation.id,
                backgroundAnim = BackgroundAnimation.FLASH,
                musicId = audioRain.id,
                charactersOnStage = listOf(
                    StageCharacter(
                        characterId = alisa.id,
                        position = CharacterPosition.LEFT,
                        animation = CharacterAnimation.SHAKE,
                        activeSpeaker = false
                    )
                ),
                entryStatEffects = mapOf("health" to -15),
                choices = emptyList(),
                nextSceneId = "scene_marcus_joins"
            ),
            SceneNode(
                id = "scene_marcus_joins",
                sceneNumber = 4,
                title = "Архивариус Маркус",
                speakerId = marcus.id,
                text = "Осторожнее с расписанием, гости. Этот поезд не возит пассажиров между городами — он перевозит непрожитые главы. Пойдёмте в Обсерваторию, пока стрелки не двинулись.",
                backgroundId = bgStation.id,
                backgroundAnim = BackgroundAnimation.NONE,
                musicId = audioRain.id,
                charactersOnStage = listOf(
                    StageCharacter(
                        characterId = alisa.id,
                        position = CharacterPosition.LEFT,
                        animation = CharacterAnimation.NONE,
                        activeSpeaker = false
                    ),
                    StageCharacter(
                        characterId = marcus.id,
                        position = CharacterPosition.RIGHT,
                        animation = CharacterAnimation.SLIDE_RIGHT,
                        activeSpeaker = true
                    )
                ),
                choices = emptyList(),
                nextSceneId = "scene_observatory"
            ),
            SceneNode(
                id = "scene_observatory",
                sceneNumber = 5,
                title = "Зал звёздного архива",
                speakerId = "",
                text = "Тяжёлая дубовая дверь открылась в круглый зал под ночным куполом. Латунная астролябия медленно вращалась, отбрасывая золотые блики на тысячи корешков.",
                backgroundId = bgLibrary.id,
                backgroundAnim = BackgroundAnimation.PAN_RIGHT,
                musicId = audioLibrary.id,
                charactersOnStage = listOf(
                    StageCharacter(
                        characterId = alisa.id,
                        position = CharacterPosition.LEFT,
                        animation = CharacterAnimation.RISE,
                        activeSpeaker = false
                    ),
                    StageCharacter(
                        characterId = marcus.id,
                        position = CharacterPosition.RIGHT,
                        animation = CharacterAnimation.RISE,
                        activeSpeaker = false
                    )
                ),
                choices = emptyList(),
                nextSceneId = "scene_argument"
            ),
            SceneNode(
                id = "scene_argument",
                sceneNumber = 6,
                title = "Две версии истины",
                speakerId = alisa.id,
                text = "Маркус скрывает последнюю страницу дневника. Если мы откроем астролябию сейчас, поезд вернётся в настоящий мир — но кто знает, что исчезнет вместе с ним?",
                backgroundId = bgLibrary.id,
                backgroundAnim = BackgroundAnimation.NONE,
                musicId = audioLibrary.id,
                charactersOnStage = listOf(
                    StageCharacter(
                        characterId = alisa.id,
                        position = CharacterPosition.LEFT,
                        animation = CharacterAnimation.POP,
                        activeSpeaker = true
                    ),
                    StageCharacter(
                        characterId = marcus.id,
                        position = CharacterPosition.RIGHT,
                        animation = CharacterAnimation.NONE,
                        activeSpeaker = false
                    )
                ),
                choices = listOf(
                    DialogueChoice(
                        id = "ch_trust_alisa",
                        text = "Встать на сторону Алисы и открыть механизм",
                        targetSceneId = "scene_ending_dawn",
                        statEffects = mapOf("trust" to 25),
                        badgeText = "Концовка: Рассвет"
                    ),
                    DialogueChoice(
                        id = "ch_trust_marcus",
                        text = "Остаться с Маркусом и сохранить архив",
                        targetSceneId = "scene_ending_keeper",
                        statEffects = mapOf("clues" to 2),
                        badgeText = "Концовка: Хранитель"
                    ),
                    DialogueChoice(
                        id = "ch_third_path",
                        text = "Вписать в книгу собственную главу",
                        targetSceneId = "scene_ending_author",
                        statEffects = mapOf("health" to 10, "clues" to 3, "trust" to 15),
                        badgeText = "Секретный финал"
                    )
                )
            ),
            SceneNode(
                id = "scene_ending_dawn",
                sceneNumber = 7,
                title = "Финал: Новый рассвет",
                speakerId = alisa.id,
                text = "Стрелки часов наконец шагнули на 00:00. Стеклянный купол озарился первым светом утра, и вы вышли на знакомый проспект с блокнотом, полным новых историй.",
                backgroundId = bgStation.id,
                backgroundAnim = BackgroundAnimation.FLASH,
                musicId = audioRain.id,
                charactersOnStage = listOf(
                    StageCharacter(
                        characterId = alisa.id,
                        position = CharacterPosition.CENTER,
                        animation = CharacterAnimation.BOUNCE,
                        activeSpeaker = true
                    )
                ),
                choices = emptyList(),
                nextSceneId = ""
            ),
            SceneNode(
                id = "scene_ending_keeper",
                sceneNumber = 8,
                title = "Финал: Хранитель времени",
                speakerId = marcus.id,
                text = "Вы приняли ключи от Обсерватории. Снаружи время течёт рекой, но здесь каждая недосказанная история ждёт своего читателя при свете латунных ламп.",
                backgroundId = bgLibrary.id,
                backgroundAnim = BackgroundAnimation.KEN_BURNS,
                musicId = audioLibrary.id,
                charactersOnStage = listOf(
                    StageCharacter(
                        characterId = marcus.id,
                        position = CharacterPosition.CENTER,
                        animation = CharacterAnimation.FADE,
                        activeSpeaker = true
                    )
                ),
                choices = emptyList(),
                nextSceneId = ""
            ),
            SceneNode(
                id = "scene_ending_author",
                sceneNumber = 9,
                title = "Финал: Автор судьбы",
                speakerId = "",
                text = "Вы взяли перо и вписали строки, которых не было ни в одном архиве. Астролябия вспыхнула мягким золотом — теперь именно вы решаете, как продолжится эта история. Попробуйте изменить сцены прямо в Редакторе!",
                backgroundId = bgLibrary.id,
                backgroundAnim = BackgroundAnimation.KEN_BURNS,
                musicId = audioLibrary.id,
                charactersOnStage = listOf(
                    StageCharacter(
                        characterId = alisa.id,
                        position = CharacterPosition.LEFT,
                        animation = CharacterAnimation.FADE,
                        activeSpeaker = true
                    ),
                    StageCharacter(
                        characterId = marcus.id,
                        position = CharacterPosition.RIGHT,
                        animation = CharacterAnimation.FADE,
                        activeSpeaker = true
                    )
                ),
                choices = emptyList(),
                nextSceneId = ""
            )
        )

        return StoryProject(
            id = STARTER_ID,
            userId = userId,
            title = "Тени у Стеклянного Вокзала",
            author = "Квестомания Студио",
            synopsis = "Интерактивный детектив в атмосфере дождливой ночи и звёздного архива. Познакомьтесь с Алисой и Маркусом, следите за доверием и уликами и откройте один из трёх финалов.",
            coverKey = "builtin:bg_station",
            startSceneId = "scene_intro",
            hudConfig = HudConfig(
                showStatsBar = true,
                showHealthBar = true,
                showCharacterNames = true,
                showSceneCounter = true,
                typewriterSpeed = 24,
                dialogueBoxOpacity = 0.9f
            ),
            zeroScenes = ZeroScenesConfig(
                menuEnabled = true,
                newGameEnabled = true,
                continueEnabled = true,
                helpEnabled = true,
                authorsEnabled = true
            ),
            stats = stats,
            characters = listOf(alisa, marcus),
            backgrounds = listOf(bgStation, bgLibrary),
            audioTracks = listOf(audioRain, audioLibrary),
            scenes = scenes
        )
    }

    fun createBlankStory(userId: String, title: String, synopsis: String, author: String): StoryProject {
        val storyId = "story_${System.currentTimeMillis()}"
        val bgId = "bg_station"
        val sceneId = "scene_1"
        return StoryProject(
            id = storyId,
            userId = userId,
            title = title.trim().ifBlank { "Новая новелла" }.take(120),
            author = author.trim().take(80),
            synopsis = synopsis.trim().take(600),
            coverKey = "builtin:bg_station",
            startSceneId = sceneId,
            hudConfig = HudConfig(),
            stats = listOf(
                StatDef(
                    id = "energy",
                    name = "Энергия",
                    varName = "energy",
                    statType = StatType.NUMBER,
                    initialValue = 100,
                    minValue = 0,
                    maxValue = 100,
                    colorHex = "#E07A70",
                    displayAsBar = true
                )
            ),
            characters = emptyList(),
            backgrounds = listOf(
                MediaAsset(
                    id = bgId,
                    name = "Стеклянный вокзал",
                    assetKey = "builtin:bg_station",
                    assetKind = AssetKind.BACKGROUND
                ),
                MediaAsset(
                    id = "bg_library",
                    name = "Обсерватория",
                    assetKey = "builtin:bg_library",
                    assetKind = AssetKind.BACKGROUND
                )
            ),
            audioTracks = listOf(
                MediaAsset(
                    id = "audio_station",
                    name = "Ночной эмбиент",
                    assetKey = "builtin:audio_station",
                    assetKind = AssetKind.AUDIO
                )
            ),
            scenes = listOf(
                SceneNode(
                    id = sceneId,
                    sceneNumber = 1,
                    title = "Первая сцена",
                    speakerId = "",
                    text = "Здесь начинается ваша история. Нажмите на сцену, чтобы добавить персонажей, фоны, музыку и ветвления.",
                    backgroundId = bgId,
                    backgroundAnim = BackgroundAnimation.FADE,
                    musicId = "",
                    showStats = true,
                    charactersOnStage = emptyList(),
                    choices = emptyList(),
                    nextSceneId = ""
                )
            )
        )
    }
}
