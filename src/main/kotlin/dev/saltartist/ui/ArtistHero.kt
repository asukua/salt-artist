package dev.saltartist.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.saltartist.artwork.Artwork
import dev.saltartist.artwork.ArtworkPalette
import dev.saltartist.artwork.heroGlassIconColor
import dev.saltartist.artwork.heroPrimaryContentColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Apple Music 风格洁净哑光半透控件视觉令牌（无强描边、无外光晕、无液态透镜畸变）。 */
internal object ArtistGlassTokens {
    val RestingFill = Color(0xFF28292F).copy(alpha = 0.50f)
    val HoverFill = Color(0xFF383942).copy(alpha = 0.66f)
    val DisabledFill = Color(0xFF28292F).copy(alpha = 0.24f)
    val ToolbarFillDark = Color(0xFF1E1F24).copy(alpha = 0.44f)
    val ToolbarFillLight = Color(0xFF1A1B20).copy(alpha = 0.30f)
    val ToolbarHover = Color(0xFF2C2D34).copy(alpha = 0.62f)
    val PillFill = Color.White.copy(alpha = 0.11f)
    val PillHover = Color.White.copy(alpha = 0.19f)
    val RestingBorder = Color.White.copy(alpha = 0.06f)
    val HoverBorder = Color.White.copy(alpha = 0.12f)
    val DisabledBorder = Color.White.copy(alpha = 0.04f)
    val RestingIcon = Color.White.copy(alpha = 0.93f)

    // Retained for optional SaltUI Liquid Glass helpers and host tests.
    val LiquidTint = Color(0xFF0C0E14).copy(alpha = 0.16f)
    val LiquidHoverTint = Color(0xFF161922).copy(alpha = 0.22f)
}

/** 头图背景几何：轻视差锚定在顶部，随滚动缓慢虚化并溶入统一底色，在歌手名离场时完全消失并停帧。 */
internal class HeroBackdropGeometry(
    val totalHeight: Dp,
    val heroPx: Float,
    val totalPx: Float,
) {
    val heroFrac = heroPx / totalPx
    val blurStartFrac = heroFrac * 0.56f
    val glassStartFrac = blurStartFrac

    fun rawProgress(scroll: Float): Float = (scroll / heroPx).coerceAtLeast(0f)
    fun fadeOut(scroll: Float): Float = heroOpacity(rawProgress(scroll))

    // Gentle anchored parallax matching Apple Music's 6-frame scroll transition.
    fun travelY(scroll: Float): Float = -scroll * 0.26f
    fun imageOffset(scroll: Float): Float = 0f
}

internal fun heroBackdropGeometry(viewportHeight: Dp, heroHeight: Dp, density: androidx.compose.ui.unit.Density): HeroBackdropGeometry {
    val totalHeight = maxOf(viewportHeight, heroHeight + 168.dp).coerceAtMost(heroHeight + 240.dp)
    return with(density) {
        HeroBackdropGeometry(totalHeight, heroHeight.roundToPx().coerceAtLeast(1).toFloat(),
            totalHeight.roundToPx().coerceAtLeast(1).toFloat())
    }
}

/** Carry the lower photograph colour smoothly into the songs and albums with no abrupt seam. */
internal fun Modifier.artistCatalogueBackdrop(palette: ArtworkPalette, heroPx: Float, scroll: State<Float>) =
    drawWithCache {
        val extent = 420.dp.toPx()
        val wash = Brush.verticalGradient(listOf(palette.backdrop, palette.backdropDeep), endY = extent)
        onDrawBehind {
            val edge = (heroPx - scroll.value * 0.65f).coerceAtLeast(0f)
            drawRect(palette.backdrop)
            translate(top = edge) { drawRect(wash) }
        }
    }

/** The background lens travels with the photograph. Feather its edges before drawing text. */
@Composable
internal fun ArtistHeroGlassBand(
    glass: HostGlassScope,
    scroll: State<Float>,
    viewportHeight: Dp,
    heroHeight: Dp,
) {
    val lens = glass.backdrop ?: return
    val density = LocalDensity.current
    val geometry = remember(viewportHeight, heroHeight, density) { heroBackdropGeometry(viewportHeight, heroHeight, density) }
    val visible by remember(geometry, scroll) { androidx.compose.runtime.derivedStateOf { scroll.value < geometry.heroPx } }
    if (!visible) return
    val bandTopPx = geometry.glassStartFrac * geometry.totalPx
    val bandHeight = with(density) { (geometry.totalPx - bandTopPx).toDp() }
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(bandHeight)
            .offset { androidx.compose.ui.unit.IntOffset(0, kotlin.math.round(bandTopPx + geometry.travelY(scroll.value)).toInt()) }
            .clip(RectangleShape),
        contentAlignment = Alignment.TopCenter,
    ) {
        // Overscan left/right beyond the 28.dp edge profile so window borders never bend sideways.
        Box(
            Modifier
                .requiredWidth(maxWidth + 80.dp)
                .height(bandHeight)
                .graphicsLayer {
                    alpha = geometry.fadeOut(scroll.value)
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithCache {
                    val mask = Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.18f to Color.Black,
                        0.58f to Color.Black,
                        0.92f to Color.Transparent,
                    )
                    onDrawWithContent {
                        drawContent()
                        drawRect(mask, blendMode = BlendMode.DstIn)
                    }
                }
                .then(lens),
        )
    }
}

/**
 * Keep text and buttons outside the sampled photograph. The native lens and the baked
 * lower blur are mutually exclusive. Scroll blur is an independent user preference.
 */
@Composable
internal fun ArtistHeroBackdrop(
    palette: ArtworkPalette,
    artwork: Artwork?,
    scroll: State<Float>,
    viewportHeight: Dp,
    heroHeight: Dp,
    immersive: Boolean,
    scrollBlur: Boolean = true,
    nativeGlassBand: Boolean = false,
    motionContent: (@Composable (Modifier, Float, Float) -> Unit)? = null,
) {
    val density = LocalDensity.current
    val geometry = remember(viewportHeight, heroHeight, density) { heroBackdropGeometry(viewportHeight, heroHeight, density) }
    val totalHeight = geometry.totalHeight
    val rawProgress = geometry.rawProgress(scroll.value)
    // Stop rendering (and unmount motion video) right as the artist title leaves the top edge.
    if (rawProgress >= HERO_VIDEO_STOP_PROGRESS) return
    val blurProgress = heroBlurProgress(rawProgress, scrollBlur)
    val fadeOut = geometry.fadeOut(scroll.value)
    val travelY = geometry.travelY(scroll.value)

    if (!immersive) {
        Box(
            Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true).height(totalHeight)
                .graphicsLayer {
                    translationY = travelY
                    alpha = fadeOut
                }
                .background(
                    Brush.verticalGradient(
                        0.00f to lerp(palette.backdrop, palette.accent, 0.24f),
                        0.52f to lerp(palette.backdrop, palette.backdropDeep, 0.42f),
                        0.85f to palette.backdropDeep,
                        0.94f to Color.Transparent,
                        1.00f to Color.Transparent,
                    ),
                ),
        )
        return
    }

    if (artwork == null) return

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight(Alignment.Top, unbounded = true)
            .height(totalHeight)
            .graphicsLayer {
                translationY = travelY
                alpha = fadeOut
            }
            .clip(RectangleShape),
    ) {
        val imageAspect = artwork.image.width.toFloat() / artwork.image.height.coerceAtLeast(1)
        val wide = imageAspect >= 1.45f
        val blurStartFrac = geometry.blurStartFrac
        val fittedWidth = minOf(maxWidth, heroHeight * imageAspect)
        val fittedHeight = fittedWidth / imageAspect

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithCache {
                    val h = geometry.heroFrac
                    val mask = Brush.verticalGradient(
                        0f to Color.Black,
                        h * 0.64f to Color.Black,
                        h * 0.78f to Color.Black.copy(alpha = 0.92f),
                        h * 0.90f to Color.Black.copy(alpha = 0.66f),
                        h to Color.Black.copy(alpha = 0.34f),
                        h + (1f - h) * 0.42f to Color.Black.copy(alpha = 0.11f),
                        h + (1f - h) * 0.84f to Color.Transparent,
                        1f to Color.Transparent,
                    )
                    onDrawWithContent {
                        drawContent()
                        drawRect(mask, blendMode = BlendMode.DstIn)
                    }
                },
        ) {
            Box(Modifier.fillMaxSize()) {
                if (!wide) {
                    // 方图满幅背景已采用最深一档柔焦铺底，自然向下延伸到歌曲背后，无需再叠错位的全宽模糊层。
                    Image(
                        bitmap = artwork.forBlurProgress(1f),
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.08f
                                scaleY = 1.08f
                            },
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                    )
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.14f)))
                }

                if (wide) {
                    HeroStillImage(
                        artwork = artwork,
                        blurProgress = blurProgress,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                    )
                    if (motionContent != null) {
                        motionContent.invoke(Modifier.fillMaxSize(), blurProgress, if (nativeGlassBand) 1f else blurStartFrac)
                    } else if (!nativeGlassBand && artwork.blurred.size >= 5) {
                        val lowerAlpha = (1f - blurProgress * 0.85f).coerceIn(0f, 1f)
                        if (lowerAlpha > 0.01f) {
                            ProgressiveBlurBand(
                                bitmap = artwork.blurred[1],
                                startFrac = blurStartFrac,
                                endFrac = (blurStartFrac + 0.22f).coerceAtMost(0.86f),
                                contentScale = ContentScale.Crop,
                                layerAlpha = lowerAlpha,
                            )
                            ProgressiveBlurBand(
                                bitmap = artwork.blurred[3],
                                startFrac = (blurStartFrac + 0.10f).coerceAtMost(0.76f),
                                endFrac = (blurStartFrac + 0.34f).coerceAtMost(0.94f),
                                contentScale = ContentScale.Crop,
                                layerAlpha = lowerAlpha,
                            )
                            ProgressiveBlurBand(
                                bitmap = artwork.blurred[4],
                                startFrac = (blurStartFrac + 0.20f).coerceAtMost(0.84f),
                                endFrac = 0.98f,
                                contentScale = ContentScale.Crop,
                                layerAlpha = lowerAlpha,
                            )
                        }
                    } else if (!nativeGlassBand && artwork.blurred.isNotEmpty()) {
                        ProgressiveBlurBand(
                            bitmap = artwork.blurred.last(),
                            startFrac = blurStartFrac,
                            endFrac = 0.96f,
                            contentScale = ContentScale.Crop,
                        )
                    }
                } else {
                    // 方图/竖图：高清主体及其下半渐进柔化严格处于同一个居中 fitted 容器中，
                    // 并在 93% 提前彻底归零，杜绝在头图与歌曲交界处留下任何方图底边细横线。
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .size(width = fittedWidth, height = fittedHeight)
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        0.00f to Color.Transparent,
                                        0.06f to Color.Black.copy(alpha = 0.18f),
                                        0.14f to Color.Black.copy(alpha = 0.64f),
                                        0.23f to Color.Black.copy(alpha = 0.94f),
                                        0.28f to Color.Black,
                                        0.72f to Color.Black,
                                        0.77f to Color.Black.copy(alpha = 0.94f),
                                        0.86f to Color.Black.copy(alpha = 0.64f),
                                        0.94f to Color.Black.copy(alpha = 0.18f),
                                        1.00f to Color.Transparent,
                                    ),
                                    blendMode = BlendMode.DstIn,
                                )
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0.00f to Color.Black,
                                        0.60f to Color.Black,
                                        0.72f to Color.Black.copy(alpha = 0.82f),
                                        0.82f to Color.Black.copy(alpha = 0.44f),
                                        0.90f to Color.Black.copy(alpha = 0.12f),
                                        0.95f to Color.Transparent,
                                        1.00f to Color.Transparent,
                                    ),
                                    blendMode = BlendMode.DstIn,
                                )
                            },
                    ) {
                        HeroStillImage(
                            artwork = artwork,
                            blurProgress = blurProgress,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit,
                        )
                        if (motionContent != null) {
                            motionContent.invoke(Modifier.fillMaxSize(), blurProgress, if (nativeGlassBand) 1f else 0.64f)
                        } else if (!nativeGlassBand && artwork.blurred.size >= 4) {
                            ProgressiveBlurBand(
                                bitmap = artwork.blurred[2],
                                startFrac = 0.60f,
                                endFrac = 0.92f,
                                contentScale = ContentScale.Fit,
                                layerAlpha = (1f - blurProgress * 0.85f).coerceIn(0f, 1f),
                            )
                        }
                    }
                }

            }

            // Soft atmospheric scrim matching Apple Music's gentle bottom darkening for white text.
            val shade = lerp(palette.backdrop, palette.backdropDeep, 0.45f)
            val midDarkAlpha = if (palette.heroLight) 0.40f else 0.16f
            val bottomDarkAlpha = if (palette.heroLight) 0.60f else 0.34f
            val h = geometry.heroFrac
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0.00f to Color.Black.copy(alpha = if (palette.heroLight) 0.12f else 0.10f),
                        0.10f to Color.Transparent,
                        h * 0.50f to Color.Transparent,
                        h * 0.68f to shade.copy(alpha = midDarkAlpha * 0.48f),
                        h * 0.82f to shade.copy(alpha = midDarkAlpha),
                        h to shade.copy(alpha = bottomDarkAlpha),
                        1f to shade.copy(alpha = bottomDarkAlpha),
                    ),
                ),
            )
        }
    }
}

/** 单阶平滑三次曲线渐进虚化层：用多采样点拟合 smoothstep 曲线，彻底消除线性渐变折点的马赫带细线。 */
@Composable
private fun ProgressiveBlurBand(
    bitmap: ImageBitmap,
    startFrac: Float,
    endFrac: Float,
    contentScale: ContentScale,
    layerAlpha: Float = 1f,
) {
    val span = (endFrac - startFrac).coerceAtLeast(0.04f)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                alpha = layerAlpha
            }
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.verticalGradient(
                        0.00f to Color.Transparent,
                        startFrac to Color.Transparent,
                        (startFrac + span * 0.20f) to Color.Black.copy(alpha = 0.10f),
                        (startFrac + span * 0.40f) to Color.Black.copy(alpha = 0.35f),
                        (startFrac + span * 0.60f) to Color.Black.copy(alpha = 0.65f),
                        (startFrac + span * 0.80f) to Color.Black.copy(alpha = 0.90f),
                        endFrac to Color.Black,
                        1.00f to Color.Black,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            },
    ) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = contentScale,
            alignment = if (contentScale == ContentScale.Crop) Alignment.TopCenter else Alignment.Center,
        )
    }
}

/**
 * 头图前景层（置于 LazyColumn 第一项）：仅承载艺人标题/艺术字、非沉浸圆形头像和统一风格的动态操作按钮。
 */
@Composable
internal fun ArtistHero(
    name: String,
    meta: String,
    palette: ArtworkPalette,
    portrait: ImageBitmap?,
    logo: ImageBitmap?,
    scroll: State<Float>,
    immersive: Boolean,
    height: Dp,
    isFavorite: Boolean,
    enabled: Boolean,
    onInfo: () -> Unit,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    glass: HostGlassScope? = null,
) {
    val buttonAccent = palette.accent
    val favoriteIconTint = remember(buttonAccent) { heroGlassIconColor(buttonAccent) }
    val primaryIconTint = remember(buttonAccent) { heroPrimaryContentColor(buttonAccent) }
    val heroPx = with(LocalDensity.current) { height.roundToPx().toFloat().coerceAtLeast(1f) }
    val scrollFrac = (scroll.value / heroPx).coerceIn(0f, 1f)
    val titleAlpha = 1f - heroToolbarReveal(scrollFrac, height.value)
    val controlsAlpha = heroControlsAlpha(scrollFrac, height.value)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
    ) {
        if (controlsAlpha <= 0f) return@BoxWithConstraints
        val compact = maxWidth < 640.dp
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .then(if (immersive) Modifier.fillMaxWidth() else Modifier.fillMaxSize())
                .graphicsLayer { alpha = controlsAlpha }
                .padding(horizontal = 32.dp)
                .padding(top = if (immersive) 0.dp else 32.dp, bottom = if (immersive) 26.dp else 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Bottom,
        ) {
            if (!immersive) {
                val portraitSize = if (compact) 176.dp else 196.dp
                val portraitModifier = Modifier
                    .weight(1f, fill = false)
                    .sizeIn(maxWidth = portraitSize, maxHeight = portraitSize)
                    .aspectRatio(1f)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                if (portrait != null) {
                    Image(
                        bitmap = portrait,
                        contentDescription = "$name 头像",
                        modifier = portraitModifier,
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Box(portraitModifier, contentAlignment = Alignment.Center) {
                        SaltText(
                            name.trim().take(1).ifEmpty { "♪" },
                            size = 64.sp,
                            weight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                }
                Spacer(Modifier.height(22.dp))
            }
            if (logo != null && immersive) {
                Image(
                    bitmap = logo,
                    contentDescription = name,
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .graphicsLayer { alpha = titleAlpha }
                        .height(if (compact) 60.dp else 74.dp),
                    contentScale = ContentScale.Fit,
                )
            } else {
                val hostFamily = hostFontFamily()
                val titleFont = remember(name, hostFamily) {
                    ArtistTitleTypography.fontFamilyFor(name, hostFamily)
                }
                val titleTracking = remember(name, immersive) {
                    ArtistTitleTypography.titleLetterSpacing(name, immersive)
                }
                BasicText(
                    text = name,
                    modifier = Modifier.widthIn(max = 780.dp).graphicsLayer { alpha = titleAlpha },
                    style = TextStyle(
                        fontFamily = titleFont,
                        color = Color.White,
                        fontSize = if (!immersive) {
                            if (compact) 38.sp else 46.sp
                        } else if (compact) 42.sp else 56.sp,
                        lineHeight = if (!immersive) {
                            if (compact) 44.sp else 54.sp
                        } else if (compact) 48.sp else 62.sp,
                        letterSpacing = titleTracking,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        shadow = if (immersive) Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 4f), 22f) else null,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 仿 Apple Music：主播放键纯色强调圆钮，两侧 i / ☆ 哑光半透圆钮搭配同源强调色图标。
                HeroCircle(
                    description = if (meta.isBlank()) "艺人信息" else "艺人信息，$meta",
                    size = if (immersive) 42.dp else 46.dp,
                    accent = buttonAccent,
                    glass = glass,
                    onClick = onInfo,
                ) {
                    HeroInfoGlyph(color = favoriteIconTint, glyphSize = if (immersive) 16.dp else 18.dp)
                }
                HeroCircle(
                    description = "播放 $name",
                    size = if (immersive) 58.dp else 66.dp,
                    primary = true,
                    accent = buttonAccent,
                    glass = glass,
                    enabled = enabled,
                    onClick = onPlay,
                ) {
                    Box(Modifier.offset(x = 1.5.dp)) {
                        PlayGlyph(primaryIconTint, if (immersive) 23.dp else 26.dp)
                    }
                }
                HeroCircle(
                    description = if (isFavorite) "取消收藏 $name" else "收藏 $name",
                    modifier = Modifier.semantics {
                        stateDescription = if (isFavorite) "已收藏" else "未收藏"
                    },
                    size = if (immersive) 42.dp else 46.dp,
                    accent = buttonAccent,
                    glass = glass,
                    onClick = onToggleFavorite,
                ) {
                    HeroStarGlyph(
                        filled = isFavorite,
                        color = favoriteIconTint,
                        glyphSize = if (immersive) 18.dp else 20.dp,
                    )
                }
            }
        }
    }
}

/** Continuous interpolation through the baked blur images, with clear type/controls above. */
@Composable
private fun HeroStillImage(
    artwork: Artwork,
    blurProgress: Float,
    modifier: Modifier,
    contentScale: ContentScale,
    alignment: Alignment = Alignment.Center,
) {
    val images = listOf(artwork.image) + artwork.blurred
    val blend = heroBlurBlend(blurProgress, images.size)
    Box(modifier) {
        Image(images[blend.first], null, Modifier.fillMaxSize(), contentScale = contentScale, alignment = alignment)
        if (blend.second != blend.first) {
            Image(
                images[blend.second],
                null,
                Modifier.fillMaxSize().graphicsLayer { alpha = blend.alpha },
                contentScale = contentScale,
                alignment = alignment,
            )
        }
    }
}

@Composable
private fun HeroCircle(
    description: String,
    onClick: () -> Unit,
    accent: Color,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    primary: Boolean = false,
    enabled: Boolean = true,
    glass: HostGlassScope? = null,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val liquid = glass != null
    val scale by animateFloatAsState(
        targetValue = if (hovered && enabled && !liquid) 1.045f else 1f,
        animationSpec = spring(stiffness = 520f, dampingRatio = 0.76f),
        label = "hero-circle-scale",
    )
    val targetBg = if (primary) {
        if (hovered && enabled) lerp(accent, Color.White, 0.11f) else accent
    } else {
        if (hovered && enabled) ArtistGlassTokens.HoverFill else ArtistGlassTokens.RestingFill
    }
    val background by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(durationMillis = 150),
        label = "hero-circle-bg",
    )
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                alpha = if (enabled) 1f else 0.42f
                scaleX = scale
                scaleY = scale
            }
            .then(
                when {
                    glass != null -> Modifier.liquidGlass(
                        glass, CircleShape, hovered = hovered && enabled, accent = if (primary) accent else null,
                    )
                    else -> Modifier.clip(CircleShape).background(background)
                },
            )
            .semantics { contentDescription = description }
            .hoverable(interaction, enabled = enabled)
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun HeroInfoGlyph(color: Color, glyphSize: Dp = 16.dp) {
    Canvas(Modifier.size(glyphSize)) {
        val stroke = size.width * 0.125f
        drawCircle(color, radius = stroke * 0.58f, center = Offset(size.width * 0.50f, size.height * 0.22f))
        drawLine(
            color = color,
            start = Offset(size.width * 0.50f, size.height * 0.42f),
            end = Offset(size.width * 0.50f, size.height * 0.80f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** 圆润五角星（参照 Apple Music 收藏星标，拐角柔化）。 */
@Composable
private fun HeroStarGlyph(filled: Boolean, color: Color, glyphSize: Dp = 18.dp) {
    Canvas(Modifier.size(glyphSize)) {
        val cx = size.width / 2f
        val cy = size.height / 2f + size.minDimension * 0.02f
        val outer = size.minDimension * 0.46f
        val inner = outer * 0.44f
        val points = Array(10) { i ->
            val angle = -PI / 2.0 + i * PI / 5.0
            val r = if (i % 2 == 0) outer else inner
            Offset(cx + cos(angle).toFloat() * r, cy + sin(angle).toFloat() * r)
        }
        val path = Path()
        for (i in 0 until 10) {
            val prev = points[(i + 9) % 10]
            val curr = points[i]
            val next = points[(i + 1) % 10]
            val t = if (i % 2 == 0) 0.16f else 0.12f
            val before = Offset(curr.x + (prev.x - curr.x) * t, curr.y + (prev.y - curr.y) * t)
            val after = Offset(curr.x + (next.x - curr.x) * t, curr.y + (next.y - curr.y) * t)
            if (i == 0) path.moveTo(before.x, before.y) else path.lineTo(before.x, before.y)
            path.quadraticTo(curr.x, curr.y, after.x, after.y)
        }
        path.close()
        drawPath(
            path,
            color,
            style = if (filled) Fill else Stroke(
                width = size.minDimension * 0.092f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}
