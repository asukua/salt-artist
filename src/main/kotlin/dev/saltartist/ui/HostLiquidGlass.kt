package dev.saltartist.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.currentComposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import dev.saltartist.PluginLog
import dev.saltartist.bridge.HostGlassBridge

/** One live source per artist page. Never capture the controls into their own backdrop. */
@Stable
internal class HostGlassScope(val contract: HostGlassBridge.Contract) {
    val source: Any = contract.glassSourceCtor.newInstance()
    val sourceLayer = contract.glassSourceModifier.invoke(null, Modifier, source) as Modifier
    val backdrop = runCatching { contract.backdrop?.modifier(source) }.getOrNull()
    val supportsBand: Boolean get() = backdrop != null
}

@Composable
internal fun rememberHostGlassScope(log: PluginLog): HostGlassScope? {
    val contract = remember { HostGlassBridge.contract(log) } ?: return null
    if (contract.solidEffect.isInstance(contract.localGlassEffect.current)) return null
    return remember(contract) {
        runCatching { HostGlassScope(contract) }
            .onFailure { log.logOnce("glass-source", "host glass source unavailable: " + log.describe(it)) }
            .getOrNull()
    }
}

internal fun Modifier.hostGlassSource(scope: HostGlassScope?): Modifier = then(scope?.sourceLayer ?: Modifier)

/**
 * 艺人详情头图始终为深色沉浸背景；当宿主处于浅色模式时，局部切换 SaltConfigs 为深色，
 * 避免 SaltUI 液态玻璃套用浅色高白点参数而在深色照片上泛白。
 */
@Composable
internal fun WithHostDarkGlass(
    scope: HostGlassScope?,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val theme = if (enabled) scope?.contract?.themeConfigs else null
    val current = theme?.local?.current
    val darkConfigs = remember(theme, current) { theme?.asDark(current) }
    if (theme != null && darkConfigs != null && darkConfigs !== current) {
        CompositionLocalProvider(theme.local provides darkConfigs, content = content)
    } else {
        content()
    }
}

/** 仅供脱离 GlassSource 的独立浮层（如弹出菜单、专辑封面悬停钮）使用的克制微光泽。 */
internal fun Modifier.glassSpecularHighlight(shape: Shape, accented: Boolean = false): Modifier =
    drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val shine = Brush.verticalGradient(
            0f to Color.White.copy(alpha = if (accented) 0.16f else 0.10f),
            0.48f to Color.Transparent,
            1f to Color.White.copy(alpha = 0.04f),
        )
        val rim = Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.36f),
            0.42f to Color.White.copy(alpha = 0.06f),
            0.65f to Color.White.copy(alpha = 0.03f),
            1f to Color.White.copy(alpha = 0.24f),
        )
        val stroke = Stroke(0.65.dp.toPx())
        onDrawWithContent {
            drawOutline(outline, shine)
            drawOutline(outline, rim, style = stroke)
            drawContent()
        }
    }

/**
 * Mounts SaltUI's genuine refractive Liquid Glass shader (curved 3D edge bevel refraction,
 * chromatic dispersion, Fresnel specular rim, and interactive pointer physics) with shader-level
 * dynamic tinting — without painting flat fills or artificial white borders over the lens.
 */
@Composable
internal fun Modifier.liquidGlass(
    scope: HostGlassScope,
    shape: RoundedCornerShape,
    hovered: Boolean = false,
    accent: Color? = null,
    tintOverride: Color? = null,
    shadow: Boolean = true,
    interactive: Boolean = true,
): Modifier {
    val contract = scope.contract
    val lens = contract.lens
    val targetTint = when {
        accent != null && hovered -> lerp(accent, Color.White, 0.10f).copy(alpha = 0.78f)
        accent != null -> accent.copy(alpha = 0.73f)
        tintOverride != null -> tintOverride
        hovered -> ArtistGlassTokens.LiquidHoverTint
        else -> ArtistGlassTokens.LiquidTint
    }
    val tint by animateColorAsState(targetTint, tween(150), label = "liquid-glass-tint")
    val composer = currentComposer
    val shadowToken = if (shadow) contract.shadowLow else contract.shadowNone

    if (lens != null) {
        val selection = remember(scope.source, lens) { lens.createSelection(scope.source) }
        val style = remember(lens, shape, tint, hovered, accent != null) {
            lens.styles.controlStyle(shape, tint, hovered, accented = accent != null)
        }
        composer.startReplaceGroup(0x5A1761A6)
        val interactionState = lens.rememberState(composer)
        val modifier = lens.decorate(
            sourceSelection = selection,
            interactionState = interactionState,
            shape = shape,
            style = style,
            shadowToken = shadowToken,
            interactive = interactive,
            composer = composer,
        )
        composer.endReplaceGroup()
        return then(modifier)
    }

    // Fallback path if internal GlassOptics ABI changes on a future host build.
    composer.startReplaceGroup(0x5A1761A5)
    val glass = contract.glass.invoke(
        null, Modifier, scope.source, shape, contract.clearEffect,
        null, null, !interactive, shadowToken,
        composer, 0, 8 or 16,
    ) as Modifier
    composer.endReplaceGroup()
    return then(glass)
        .background(tint, shape)
        .glassSpecularHighlight(shape, accented = accent != null)
}
