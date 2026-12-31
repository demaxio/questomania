package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import java.io.File
import com.example.R
import com.example.data.MediaStoreManager
import com.example.model.AssetKind
import com.example.model.BackgroundAnimation
import com.example.model.CharacterAnimation
import com.example.model.CharacterFitMode
import com.example.model.CharacterImageItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun parseHexColor(hex: String, fallback: Color = Color(0xFFF4B860)): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)

@Composable
fun StoryImage(
    assetKey: String,
    kind: AssetKind,
    mediaStore: MediaStoreManager,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    colorFilter: ColorFilter? = null
) {
    val context = LocalContext.current
    val resolved: Any? = remember(assetKey, kind) {
        mediaStore.resolveDrawableRes(assetKey) ?: mediaStore.resolveLocalFile(assetKey, kind)
    }
    val model: Any? = if (resolved is File) {
        val mtime = resolved.lastModified()
        remember(resolved.absolutePath, mtime) {
            ImageRequest.Builder(context)
                .data(resolved)
                .memoryCacheKey("${resolved.absolutePath}_$mtime")
                .diskCachePolicy(CachePolicy.DISABLED)
                .crossfade(false)
                .build()
        }
    } else {
        resolved
    }
    val previewPainter = if (LocalInspectionMode.current && resolved is Int) {
        painterResource(resolved)
    } else if (LocalInspectionMode.current && kind == AssetKind.BACKGROUND) {
        painterResource(R.drawable.img_bg_station)
    } else {
        null
    }

    if (model != null) {
        AsyncImage(
            model = model,
            contentDescription = contentDescription,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = contentScale,
            colorFilter = colorFilter,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        MaterialTheme.colorScheme.surface
                    )
                )
            ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (kind == AssetKind.CHARACTER) Icons.Rounded.Person else Icons.Rounded.BrokenImage,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
        }
    }
}

@Composable
fun AnimatedStageBackground(
    assetKey: String,
    sceneId: String,
    animation: BackgroundAnimation,
    mediaStore: MediaStoreManager,
    modifier: Modifier = Modifier,
    fitMode: com.example.model.BackgroundFitMode = com.example.model.BackgroundFitMode.FILL
) {
    val enterAlpha = remember(sceneId, animation) { Animatable(if (animation == BackgroundAnimation.FADE) 0f else 1f) }
    val flashAlpha = remember(sceneId, animation) { Animatable(if (animation == BackgroundAnimation.FLASH) 0.85f else 0f) }

    val infinite = rememberInfiniteTransition(label = "bg_motion")
    val kbScale by infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(14000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "kb_scale"
    )
    val panProgress by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(16000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pan"
    )

    LaunchedEffect(sceneId, animation) {
        when (animation) {
            BackgroundAnimation.FADE -> enterAlpha.animateTo(1f, tween(650))
            BackgroundAnimation.FLASH -> {
                enterAlpha.snapTo(1f)
                flashAlpha.animateTo(0f, tween(520))
            }
            else -> enterAlpha.snapTo(1f)
        }
    }

    val appliedScale = when (animation) {
        BackgroundAnimation.KEN_BURNS -> kbScale
        BackgroundAnimation.PAN_LEFT, BackgroundAnimation.PAN_RIGHT -> 1.14f
        else -> 1f
    }
    val tx = when (animation) {
        BackgroundAnimation.PAN_LEFT -> -panProgress * 28f
        BackgroundAnimation.PAN_RIGHT -> panProgress * 28f
        else -> 0f
    }

    val contentScale = if (fitMode == com.example.model.BackgroundFitMode.FIT_WIDTH) {
        ContentScale.FillWidth
    } else {
        ContentScale.Crop
    }

    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        StoryImage(
            assetKey = assetKey,
            kind = AssetKind.BACKGROUND,
            mediaStore = mediaStore,
            contentDescription = "Фон сцены",
            contentScale = contentScale,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = enterAlpha.value
                    scaleX = appliedScale
                    scaleY = appliedScale
                    translationX = tx
                }
        )
        if (flashAlpha.value > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFFFF4D6).copy(alpha = flashAlpha.value))
            )
        }
    }
}

@Composable
fun CharacterSpriteImage(
    imageItem: CharacterImageItem,
    characterName: String,
    mediaStore: MediaStoreManager,
    modifier: Modifier = Modifier,
    colorFilter: ColorFilter? = null,
    isActive: Boolean = true,
    dimOthers: Boolean = false,
    accentColor: Color = Color(0xFFF4B860),
    assetKind: AssetKind = AssetKind.CHARACTER
) {
    val fadeMod = if (imageItem.fadeBottom) {
        Modifier
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Black,
                        0.68f to Color.Black,
                        1f to Color.Transparent
                    ),
                    blendMode = BlendMode.DstIn
                )
            }
    } else {
        Modifier
    }

    val scaleMode = if (imageItem.fitMode == CharacterFitMode.CROP) ContentScale.Crop else ContentScale.Fit
    val ratio = imageItem.cropPreset.ratio
    val isCrop = imageItem.fitMode == CharacterFitMode.CROP
    val borderMod = if (isCrop && imageItem.imageKey.startsWith("local:") && !imageItem.fadeBottom) {
        if (isActive && dimOthers) Modifier.border(2.dp, accentColor, RoundedCornerShape(18.dp))
        else Modifier.border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
    } else {
        Modifier
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.BottomCenter
    ) {
        val frameMod = Modifier
            .then(
                if (isCrop && ratio != null) Modifier.aspectRatio(ratio, matchHeightConstraintsFirst = true)
                else Modifier.fillMaxSize()
            )
            .then(if (isCrop && !imageItem.fadeBottom) Modifier.clip(RoundedCornerShape(18.dp)) else Modifier.clip(RoundedCornerShape(4.dp)))
            .then(borderMod)
            .then(fadeMod)

        Box(modifier = frameMod, contentAlignment = Alignment.BottomCenter) {
            StoryImage(
                assetKey = imageItem.imageKey,
                kind = assetKind,
                mediaStore = mediaStore,
                contentDescription = characterName,
                contentScale = scaleMode,
                colorFilter = colorFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (isCrop) {
                            val z = imageItem.cropZoom.coerceIn(1f, 3f)
                            scaleX = z
                            scaleY = z
                            translationX = imageItem.cropOffsetX * size.width * 0.35f
                            translationY = imageItem.cropOffsetY * size.height * 0.35f
                        }
                    }
            )
        }
    }
}

@Composable
fun AnimatedCharacterSprite(
    imageItem: CharacterImageItem,
    characterName: String,
    accentHex: String,
    sceneId: String,
    animation: CharacterAnimation,
    isActive: Boolean,
    dimOthers: Boolean,
    mediaStore: MediaStoreManager,
    modifier: Modifier = Modifier,
    assetKind: AssetKind = AssetKind.CHARACTER
) {
    val assetKey = imageItem.imageKey
    val enterAlpha = remember(sceneId, assetKey, animation) {
        Animatable(if (animation == CharacterAnimation.NONE) 1f else 0f)
    }
    val enterTx = remember(sceneId, assetKey, animation) {
        Animatable(
            when (animation) {
                CharacterAnimation.SLIDE_LEFT -> -140f
                CharacterAnimation.SLIDE_RIGHT -> 140f
                else -> 0f
            }
        )
    }
    val enterTy = remember(sceneId, assetKey, animation) {
        Animatable(if (animation == CharacterAnimation.RISE) 90f else 0f)
    }
    val enterScale = remember(sceneId, assetKey, animation) {
        Animatable(if (animation == CharacterAnimation.POP) 0.72f else 1f)
    }
    val shakeOffset = remember(sceneId, assetKey, animation) { Animatable(0f) }

    val focusScale by animateFloatAsState(
        targetValue = when {
            isActive && dimOthers -> 1.045f
            !isActive && dimOthers -> 0.92f
            else -> 1f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "focus_scale"
    )
    val focusAlpha by animateFloatAsState(
        targetValue = if (!isActive && dimOthers) 0.56f else 1f,
        animationSpec = tween(260),
        label = "focus_alpha"
    )

    val dimMatrix = remember {
        ColorMatrix().apply {
            setToScale(0.56f, 0.54f, 0.64f, 1f)
        }
    }

    LaunchedEffect(sceneId, assetKey, animation) {
        when (animation) {
            CharacterAnimation.NONE -> {
                enterAlpha.snapTo(1f); enterTx.snapTo(0f); enterTy.snapTo(0f); enterScale.snapTo(1f)
            }
            CharacterAnimation.FADE -> enterAlpha.animateTo(1f, tween(420))
            CharacterAnimation.RISE -> {
                launchAndWait(
                    { enterAlpha.animateTo(1f, tween(340)) },
                    { enterTy.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow)) }
                )
            }
            CharacterAnimation.SLIDE_LEFT, CharacterAnimation.SLIDE_RIGHT -> {
                launchAndWait(
                    { enterAlpha.animateTo(1f, tween(320)) },
                    { enterTx.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) }
                )
            }
            CharacterAnimation.POP -> {
                enterAlpha.animateTo(1f, tween(200))
                enterScale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium))
            }
            CharacterAnimation.BOUNCE -> {
                enterAlpha.snapTo(1f)
                enterTy.animateTo(-28f, tween(180))
                enterTy.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
            }
            CharacterAnimation.SHAKE -> {
                enterAlpha.snapTo(1f)
                listOf(-18f, 18f, -12f, 12f, -6f, 0f).forEach { off ->
                    shakeOffset.animateTo(off, tween(55))
                    delay(10)
                }
            }
        }
    }

    val accentColor = remember(accentHex) { parseHexColor(accentHex) }

    Box(
        modifier = modifier
            .graphicsLayer {
                alpha = enterAlpha.value * focusAlpha
                translationX = enterTx.value + shakeOffset.value
                translationY = enterTy.value
                scaleX = enterScale.value * focusScale
                scaleY = enterScale.value * focusScale
            }
    ) {
        CharacterSpriteImage(
            imageItem = imageItem,
            characterName = characterName,
            mediaStore = mediaStore,
            colorFilter = if (!isActive && dimOthers) ColorFilter.colorMatrix(dimMatrix) else null,
            isActive = isActive,
            dimOthers = dimOthers,
            accentColor = accentColor,
            assetKind = assetKind,
            modifier = Modifier
                .fillMaxSize()
                .alpha(1f)
        )
    }
}

private suspend fun launchAndWait(vararg blocks: suspend () -> Unit) {
    kotlinx.coroutines.coroutineScope {
        blocks.forEach { block ->
            launch { block() }
        }
    }
}
