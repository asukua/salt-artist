package dev.saltartist.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.saltartist.am.AmArtistDetails
import dev.saltartist.artwork.ArtworkPalette
import dev.saltartist.artwork.heroPrimaryContentColor
import dev.saltartist.data.ArtistPageModel

/** Artist facts are remote metadata only; missing fields do not get library substitutes. */
@Composable
internal fun ArtistInfo(
    model: ArtistPageModel,
    palette: ArtworkPalette,
    portrait: ImageBitmap?,
    details: AmArtistDetails?,
    onClose: () -> Unit,
) {
    if (showLibraryArtistInfo(details)) {
        LibraryArtistInfo(model, palette, onClose)
        return
    }
    val name = model.name
    val scrollState = rememberLazyListState()
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.58f)).clickable(onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        val panelHeight = (maxHeight - 132.dp).coerceIn(260.dp, 700.dp)
        val background = lerp(palette.backdropDeep, Color(0xFF1A1A1E), 0.35f)
        Box(
            Modifier.padding(horizontal = 24.dp).padding(bottom = 80.dp)
                .widthIn(max = 580.dp).fillMaxWidth().height(if (portrait == null && details == null) 200.dp else panelHeight)
                .clip(RoundedCornerShape(22.dp)).background(background)
                .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
                .clickable { },
        ) {
            LazyColumn(state = scrollState, modifier = Modifier.fillMaxSize()) {
                item {
                    Box(Modifier.fillMaxWidth().height(if (portrait != null) 340.dp else 155.dp)) {
                        portrait?.let {
                            Image(it, "$name 的艺人照片", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                        Box(
                            Modifier.fillMaxSize().background(
                                Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 0.22f),
                                    0.18f to Color.Transparent,
                                    0.44f to Color.Transparent,
                                    0.78f to background.copy(alpha = 0.72f),
                                    1f to background,
                                ),
                            ),
                        )
                        SaltText(
                            name,
                            Modifier.align(Alignment.BottomStart).padding(horizontal = 28.dp, vertical = 20.dp),
                            size = 30.sp,
                            weight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp,
                            color = Color.White,
                            maxLines = 2,
                        )
                    }
                }
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, bottom = 30.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        val facts = buildList {
                            details?.born?.takeIf(String::isNotBlank)?.let { add("出生" to it) }
                            details?.formed?.takeIf(String::isNotBlank)?.let { add("成立" to it) }
                            details?.origin?.takeIf(String::isNotBlank)?.let { add("来自" to it) }
                            if (!details?.genres.isNullOrEmpty()) add("流派" to details.genres.joinToString(" · "))
                        }
                        if (facts.isNotEmpty()) {
                            Column(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.045f))
                                    .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                facts.forEachIndexed { index, (label, value) ->
                                    if (index > 0) Box(Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.07f)))
                                    ArtistFact(label, value)
                                }
                            }
                        }
                        details?.biography?.takeIf(String::isNotBlank)?.let {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SaltText("关于 $name", size = 19.sp, weight = FontWeight.Bold, color = Color.White, maxLines = 2)
                                SaltText(
                                    it,
                                    size = 14.sp,
                                    lineHeight = 24.sp,
                                    color = Color.White.copy(alpha = 0.86f),
                                    maxLines = Int.MAX_VALUE,
                                )
                            }
                        }
                        if (details != null || portrait != null) {
                            SaltText("资料来自 Apple Music", size = 12.sp, color = Color.White.copy(alpha = 0.42f))
                        }
                    }
                }
            }
            VerticalScrollbar(
                adapter = rememberScrollbarAdapter(scrollState),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 14.dp, horizontal = 5.dp),
                style = ScrollbarStyle(
                    26.dp, 4.dp, RoundedCornerShape(2.dp), 150,
                    Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.48f),
                ),
            )
            PanelCloseButton(onClose, Modifier.align(Alignment.TopStart).padding(16.dp))
        }
    }
}

/** Keep local collection facts separate from the remote artist biography. */
@Composable
private fun LibraryArtistInfo(model: ArtistPageModel, palette: ArtworkPalette, onClose: () -> Unit) {
    val background = lerp(palette.backdropDeep, Color(0xFF1A1A1E), 0.35f)
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.54f)).clickable(onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(horizontal = 28.dp).padding(bottom = 76.dp).widthIn(max = 440.dp).fillMaxWidth()
                .clip(RoundedCornerShape(20.dp)).background(background)
                .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                .clickable { }.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SaltText(model.name, size = 22.sp, weight = FontWeight.Bold, color = Color.White, maxLines = 2, modifier = Modifier.weight(1f))
                PanelCloseButton(onClose)
            }
            SaltText("${model.trackCount} 首歌曲 · ${model.albumCount} 张专辑", size = 13.5.sp, color = Color.White.copy(alpha = 0.72f), tabularNums = true)
            model.yearRange?.let { years ->
                SaltText(
                    if (years.first == years.last) "${years.first}" else "${years.first}–${years.last}",
                    size = 13.sp,
                    color = Color.White.copy(alpha = 0.68f),
                    tabularNums = true,
                )
            }
            if (model.genres.isNotEmpty()) {
                SaltText(model.genres.joinToString(" · "), size = 13.sp, color = Color.White.copy(alpha = 0.72f), maxLines = 3, lineHeight = 20.sp)
            }
            SaltText("来自你的音乐资料库", size = 12.sp, color = Color.White.copy(alpha = 0.45f))
            Spacer(Modifier.height(4.dp))
            PanelAction("完成", onClose, palette.accent, Modifier.fillMaxWidth(), primary = true)
        }
    }
}

@Composable
private fun ArtistFact(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SaltText(label, size = 12.sp, weight = FontWeight.Medium, color = Color.White.copy(alpha = 0.50f))
        SaltText(value, size = 14.5.sp, color = Color.White.copy(alpha = 0.94f), maxLines = 4, lineHeight = 21.sp)
    }
}

@Composable
internal fun ArtistLogoEditor(
    name: String,
    logo: ImageBitmap?,
    isCustom: Boolean,
    palette: ArtworkPalette,
    onChoose: () -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit,
) {
    val background = lerp(palette.backdropDeep, Color(0xFF1A1A1E), 0.35f)
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.58f)).clickable(onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(horizontal = 24.dp).padding(bottom = 80.dp).widthIn(max = 468.dp).fillMaxWidth()
                .clip(RoundedCornerShape(22.dp)).background(background)
                .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp)).clickable { }.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SaltText("自定义艺术字", size = 20.sp, weight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f))
                PanelCloseButton(onClose)
            }
            Box(
                Modifier.fillMaxWidth().height(126.dp).clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(14.dp))
                    .padding(22.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (logo != null) Image(logo, "当前艺术字预览", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                else SaltText(name, size = 28.sp, weight = FontWeight.Bold, color = Color.White, maxLines = 2)
            }
            SaltText(
                "支持透明背景的 PNG 或 WebP 图片，彩色艺术字会自动驱动头图动态按钮配色。",
                size = 12.5.sp,
                color = Color.White.copy(alpha = 0.62f),
                maxLines = 3,
                lineHeight = 20.sp,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PanelAction("选择图片", onChoose, palette.accent, Modifier.weight(1f), primary = true)
                PanelAction("恢复默认", onReset, palette.accent, Modifier.weight(1f), enabled = isCustom)
            }
        }
    }
}

@Composable
private fun PanelAction(
    label: String,
    onClick: () -> Unit,
    accent: Color,
    modifier: Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val targetBg = when {
        primary && hovered && enabled -> lerp(accent, Color.White, 0.14f)
        primary && enabled -> accent
        primary -> Color.White.copy(alpha = 0.16f)
        hovered && enabled -> Color.White.copy(alpha = 0.16f)
        enabled -> Color.White.copy(alpha = 0.09f)
        else -> Color.White.copy(alpha = 0.035f)
    }
    val bg by animateColorAsState(targetBg, tween(140), label = "panel-action-bg")
    val fg = if (primary && enabled) heroPrimaryContentColor(accent) else Color.White.copy(alpha = if (enabled) 0.92f else 0.32f)
    Box(
        modifier.height(38.dp).clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(0.5.dp, Color.White.copy(alpha = if (primary) 0.16f else if (enabled) 0.12f else 0.04f), RoundedCornerShape(10.dp))
            .hoverable(interaction, enabled = enabled)
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        SaltText(label, size = 13.sp, weight = FontWeight.Medium, color = fg)
    }
}

@Composable
internal fun PanelCloseButton(onClose: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val bg by animateColorAsState(
        targetValue = if (hovered) Color.Black.copy(alpha = 0.52f) else Color.Black.copy(alpha = 0.32f),
        animationSpec = tween(130),
        label = "panel-close-bg",
    )
    Box(
        modifier.size(32.dp).clip(CircleShape)
            .background(bg)
            .border(0.75.dp, Color.White.copy(alpha = if (hovered) 0.24f else 0.14f), CircleShape)
            .hoverable(interaction)
            .pointerHoverIcon(PointerIcon.Hand)
            .semantics { contentDescription = "关闭" }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        CloseGlyph(Color.White, 13.dp)
    }
}
