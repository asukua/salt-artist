package dev.saltartist.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.saltartist.artwork.heroPrimaryContentColor

/** 玻璃质感底色：半透明白 + 细描边，Windows 上没有 backdrop blur，用叠色模拟。 */
internal fun Modifier.glassSurface(alpha: Float = 0.10f, radius: Float = 999f): Modifier = this
    .clip(RoundedCornerShape(radius.dp))
    .background(Color.White.copy(alpha = alpha))
    .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(radius.dp))

internal fun contentColorOn(color: Color): Color = heroPrimaryContentColor(color)

/**
 * 主操作胶囊按钮。点击区域用 clickable + hover 状态控制亮度，
 * 不使用 Material Button，避免宿主主题覆盖插件配色。
 */
@Composable
internal fun GlassPill(
    label: String,
    onClick: () -> Unit,
    accent: Color,
    filled: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: (@Composable RowScope.() -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val targetBg = when {
        filled && hovered && enabled -> lerp(accent, Color.White, 0.14f)
        filled -> accent.copy(alpha = if (enabled) 1f else 0.4f)
        hovered && enabled -> Color.White.copy(alpha = 0.17f)
        else -> Color.White.copy(alpha = 0.09f)
    }
    val background by animateColorAsState(targetBg, tween(130), label = "glass-pill-bg")
    val textColor = if (filled) contentColorOn(accent) else Color.White.copy(alpha = if (enabled) 0.92f else 0.45f)

    Row(
        modifier = modifier
            .height(34.dp)
            .defaultMinSize(minWidth = 96.dp)
            .clip(CircleShape)
            .background(background)
            .border(0.75.dp, Color.White.copy(alpha = if (filled) 0.16f else 0.14f), CircleShape)
            .hoverable(interaction, enabled = enabled)
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            icon()
            Spacer(Modifier.width(7.dp))
        }
        SaltText(label, size = 12.5.sp, weight = FontWeight.Medium, color = textColor)
    }
}

/** 圆形图标按钮（返回、展开等）。 */
@Composable
internal fun GlassCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    tint: Color = Color.White.copy(alpha = 0.92f),
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val bg by animateColorAsState(
        targetValue = Color.Black.copy(alpha = if (hovered) 0.46f else 0.28f),
        animationSpec = tween(130),
        label = "glass-circle-bg",
    )
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(0.75.dp, Color.White.copy(alpha = if (hovered) 0.22f else 0.13f), CircleShape)
            .hoverable(interaction)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(PaddingValues(0.dp)),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
