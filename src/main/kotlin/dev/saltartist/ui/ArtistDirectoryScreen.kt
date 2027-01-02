package dev.saltartist.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import dev.saltartist.am.artistIdentityKey
import dev.saltartist.bridge.*
import dev.saltartist.settings.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val LocalDirectoryPalette = staticCompositionLocalOf { directoryPalette(Color(0xFF202020), true) }
private val directoryBackground: Color @Composable get() = LocalDirectoryPalette.current.background
private val directoryForeground: Color @Composable get() = LocalDirectoryPalette.current.foreground
private val directoryMuted: Color @Composable get() = directoryForeground.copy(alpha = 0.62f)
private val directoryAccent: Color @Composable get() = LocalDirectoryPalette.current.accent
private val directoryPanel: Color @Composable get() = LocalDirectoryPalette.current.panel
private val directorySelection: Color @Composable get() = directoryAccent.copy(alpha = LocalDirectoryPalette.current.selectionTint)
private val directoryScrollbarStyle: ScrollbarStyle @Composable get() = ScrollbarStyle(
    26.dp, 5.dp, RoundedCornerShape(3.dp), 150,
    directoryForeground.copy(alpha = 0.30f), directoryForeground.copy(alpha = 0.58f),
)

internal fun directoryArtistLabel(name: String, favorite: Boolean): String = if (favorite) "★ $name" else name

/** Collect the host's read-only flow without replacing its ViewModel or writing its state. */
@Composable
internal fun ArtistDirectoryHost(deps: ArtistScreenDeps, readyClass: String) {
    DisposableEffect(deps.directory) { onDispose { deps.directory.detach() } }
    val flow = deps.directory.flow ?: return
    val collectedState by flow.collectAsState()
    val latestState = flow.value
    val nativeState = if (latestState === collectedState) collectedState else latestState
    LaunchedEffect(flow, nativeState, readyClass) {
        if (nativeState?.javaClass?.name == readyClass) deps.directory.captureAsync(nativeState)
        else deps.directory.reset()
    }
    val theme = remember { ArtistDirectoryThemeBridge() }
    val local = remember { runCatching { theme.configLocal }.getOrNull() } ?: return
    val colorsLocal = remember { runCatching { theme.colorsLocal }.getOrNull() } ?: return
    val current = local.current
    val colors = colorsLocal.current
    val hostDark = runCatching { theme.isDark(current) }.getOrNull() ?: return
    val preference = deps.settings.read().directoryBackground
    val custom = preference.mode == DirectoryBackgroundMode.CUSTOM
    val base = parseBackgroundColor(preference.color) ?: Color(0xFF243448)
    val hostWallpaperPath = if (custom) "" else theme.wallpaperFilePath()
    val hostWallpaper = if (!custom && hostWallpaperPath.isNotBlank()) {
        deps.artwork.localLogo(java.io.File(hostWallpaperPath))
    } else null
    val image = if (custom && preference.imagePath.isNotBlank()) {
        deps.artwork.localLogo(java.io.File(preference.imagePath))
    } else hostWallpaper
    val dark = if (custom) image != null || base.luminance() < 0.179f else hostDark
    val hostSurface = runCatching { theme.background(colors, hostDark) }.getOrNull() ?: return
    val opaqueHostSurface = when {
        hostSurface.alpha >= 0.99f -> hostSurface
        hostDark -> Color(0xFF202020)
        else -> Color(0xFFF7F7F9)
    }
    val config = remember(current, dark, custom) { runCatching { if (custom) theme.configFor(current, dark) else current }.getOrNull() } ?: return
    val hostStyle = if (custom) null else theme.windowStyle()
    val hostTransparent = if (custom) false else theme.windowStyleTransparent()
    val hostBackdrop = directoryUsesHostBackdrop(preference.mode, hostStyle, hostTransparent, hostWallpaper != null)
    val navigator = deps.navigation.navigator()
    val active = if (deps.directoryTargets?.navigationTintClass != null)
        deps.navigation.isArtistDirectoryCurrent(navigator) else true
    val hostTint = if (!custom) theme.navigationTint(deps.directoryTargets) ?: run {
        if (hostBackdrop) deps.log.logOnce("directory-navigation-tint", "host navigation tint unavailable; keeping transparent backdrop")
        Color.Transparent
    } else Color.Transparent
    val classicSurface = if (!custom && !hostBackdrop && hostWallpaper == null) {
        hostTint.compositeOver(opaqueHostSurface)
    } else opaqueHostSurface
    val surface = if (!custom) classicSurface else if (image == null) base else Color(0xFF202020)
    val imageOverlay = if (!custom && hostWallpaper != null) {
        hostTint.compositeOver(hostSurface)
    } else Color.Black.copy(alpha = 0.64f)
    val fading = if (!custom && !active) deps.navigation.isDirectoryExitFading() else false
    val clearBackdrop = hostBackdrop || fading
    val tint = directoryExitTint(active, fading, if (hostBackdrop) hostTint else Color.Transparent)
    CompositionLocalProvider(local provides config, LocalDirectoryPalette provides directoryPalette(surface, dark, image != null)) {
        ArtistDirectoryScreen(deps, image, clearBackdrop, tint, deps.directory.isWaitingFor(nativeState, readyClass), imageOverlay)
    }
}

internal fun directoryExitTint(active: Boolean, fading: Boolean, tint: Color): Color =
    if (!active && fading) Color.Transparent else tint

/** Sibling overlay in the navigation Box, below the host's mini player. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ArtistDirectoryScreen(
    deps: ArtistScreenDeps,
    backgroundImage: androidx.compose.ui.graphics.ImageBitmap? = null,
    windowMaterial: Boolean = false,
    navigationTint: Color = Color.Transparent,
    waitingForCapture: Boolean = false,
    imageOverlay: Color = Color.Black.copy(alpha = 0.64f),
) {
    val source = deps.directory.artists
    val browsing = deps.directoryBrowsing
    if (source == null) {
        if (waitingForCapture && !browsing.nativeInterface) {
            DirectoryLoadingBackdrop(windowMaterial, directoryBackground, navigationTint, backgroundImage, imageOverlay)
        }
        return
    }
    if (browsing.nativeInterface) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            val backInteraction = remember { MutableInteractionSource() }
            val backHovered by backInteraction.collectIsHoveredAsState()
            Box(
                Modifier.padding(top = 10.dp).size(36.dp).clip(CircleShape)
                    .background(directoryBackground)
                    .border(0.75.dp, directoryForeground.copy(alpha = if (backHovered) 0.24f else 0.12f), CircleShape)
                    .hoverable(backInteraction)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .semantics { contentDescription = "返回艺人视图" }
                    .clickable(interactionSource = backInteraction, indication = null, role = Role.Button) {
                        browsing.nativeInterface = false
                    },
                contentAlignment = Alignment.Center,
            ) {
                BackGlyph(directoryForeground)
            }
        }
        return
    }
    val settings = deps.settings.read()
    val prefs = settings.directory
    val tracks = deps.repository.tracks.orEmpty()
    val stats by produceState(initialValue = emptyMap<String, DirectoryStats>(), tracks) {
        value = withContext(Dispatchers.Default) { directoryStatistics(tracks) }
    }
    val favorites = deps.settings.favorites()
    val navigator = deps.navigation.navigator()
    val query = browsing.query
    var downloadsOpen by remember { mutableStateOf(false) }
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var confirming by remember { mutableStateOf(false) }
    var removalCount by remember { mutableStateOf(0) }
    var restoring by remember { mutableStateOf(false) }
    var restoreSelected by remember { mutableStateOf(emptySet<String>()) }
    var message by remember { mutableStateOf("") }
    val visible = remember(source, prefs, stats, favorites, settings.favoritesFirst, query) {
        orderDirectoryArtists(source, prefs, stats, favorites, settings.favoritesFirst, query)
    }
    val scrollKey = DirectoryScrollKey(prefs, query)
    fun save(transform: (ArtistDirectoryPreferences) -> ArtistDirectoryPreferences): Boolean {
        val ok = deps.settings.updateDirectory(transform)
        message = if (ok) "" else "设置保存失败，请重试"
        return ok
    }
    fun activate(artist: DirectoryArtist) {
        if (selecting) selected = if (artist.name in selected) selected - artist.name else selected + artist.name
        else if (!deps.navigation.openArtist(navigator, artist.name)) message = "无法打开艺人页面"
    }

    Box(
        Modifier.fillMaxSize()
            .directoryBackdrop(windowMaterial, directoryBackground, navigationTint)
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { },
    ) {
        DirectoryBackdropImage(backgroundImage, imageOverlay)
        Column(Modifier.fillMaxSize().padding(horizontal = 26.dp).padding(top = 18.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SaltText("艺术家", size = 26.sp, weight = FontWeight.Bold, letterSpacing = (-0.3).sp, color = directoryForeground)
                SaltText(
                    if (query.isBlank()) "${source.count { !prefs.isHidden(it.name) }} 位艺人" else "${visible.size} 个结果",
                    size = 13.sp,
                    color = directoryMuted,
                    tabularNums = true,
                )
                Spacer(Modifier.weight(1f))
                val progress = deps.artwork.batchDownloads.progress
                val preparing = deps.preparingDownloads.value
                val downloading = progress.running || preparing
                val dlInteraction = remember { MutableInteractionSource() }
                val dlHovered by dlInteraction.collectIsHoveredAsState()
                val dlBg by animateColorAsState(
                    targetValue = if (dlHovered) directoryForeground.copy(alpha = 0.12f) else directoryForeground.copy(alpha = 0.065f),
                    animationSpec = tween(140),
                    label = "dir-dl-bg",
                )
                Box(
                    Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                        .background(dlBg)
                        .border(0.75.dp, directoryForeground.copy(alpha = if (downloading) 0.24f else 0.10f), RoundedCornerShape(10.dp))
                        .hoverable(dlInteraction)
                        .pointerHoverIcon(PointerIcon.Hand)
                        .semantics {
                            contentDescription = "一键全部下载"
                            if (preparing) stateDescription = "正在准备下载"
                            else if (progress.running) stateDescription = "已下载 ${progress.completed}/${progress.total}"
                        }
                        .clickable(interactionSource = dlInteraction, indication = null, role = Role.Button) {
                            if (!downloading) deps.downloadAllArtists()
                            downloadsOpen = true
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    DownloadGlyph(if (downloading) directoryAccent else directoryForeground)
                }
                DirectorySearch(query, { browsing.query = it }, Modifier.width(276.dp))
                DirectorySettingsMenu(
                    prefs, ::save,
                    onRemove = { selecting = true; selected = emptySet() },
                    onRestore = { restoreSelected = emptySet(); restoring = true },
                    onNative = { browsing.nativeInterface = true },
                )
            }
            Spacer(Modifier.height(14.dp))
            if (selecting) FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DirectoryButton("取消选择") { selecting = false; selected = emptySet() }
                DirectoryButton("全选结果") { selected = visible.mapTo(linkedSetOf()) { it.name } }
                DirectoryButton("移除 (${selected.size})", enabled = selected.isNotEmpty(), accent = true) {
                    removalCount = selected.size
                    confirming = true
                }
            }
            if (message.isNotEmpty()) SaltText(message, Modifier.padding(top = 8.dp), size = 13.sp, color = directoryAccent)
            Spacer(Modifier.height(14.dp))
            if (visible.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                SaltText(if (source.isEmpty()) "曲库中还没有艺人" else "没有符合条件的艺人", size = 14.sp, color = directoryMuted)
            } else if (prefs.view == ArtistDirectoryView.GRID || prefs.view == ArtistDirectoryView.PORTRAITS) {
                key(scrollKey) {
                    val initial = remember { browsing.restore(scrollKey, visible) }
                    val grid = rememberLazyGridState(initial.index, initial.offset)
                    val currentArtists by rememberUpdatedState(visible)
                    DisposableEffect(grid, scrollKey) {
                        onDispose {
                            browsing.save(scrollKey, currentArtists, grid.firstVisibleItemIndex, grid.firstVisibleItemScrollOffset)
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        LazyVerticalGrid(
                            GridCells.Adaptive((160 * prefs.size.scale).dp),
                            state = grid,
                            modifier = Modifier.fillMaxSize().padding(end = 10.dp),
                            contentPadding = PaddingValues(bottom = 116.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            items(visible, key = { it.name }) { artist ->
                                DirectoryCard(
                                    artist,
                                    stats[artistIdentityKey(artist.name)] ?: DirectoryStats(),
                                    prefs,
                                    selecting,
                                    artist.name in selected,
                                    artist.favorite || deps.settings.isFavorite(artist.name),
                                    deps,
                                ) { activate(artist) }
                            }
                        }
                        VerticalScrollbar(rememberScrollbarAdapter(grid), Modifier.align(Alignment.CenterEnd).fillMaxHeight(), style = directoryScrollbarStyle)
                    }
                }
            } else {
                key(scrollKey) {
                    val initial = remember { browsing.restore(scrollKey, visible) }
                    val list = rememberLazyListState(initial.index, initial.offset)
                    val currentArtists by rememberUpdatedState(visible)
                    DisposableEffect(list, scrollKey) {
                        onDispose {
                            browsing.save(scrollKey, currentArtists, list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 8.dp)) {
                        SaltText("艺人", Modifier.weight(1f), size = 12.sp, weight = FontWeight.Medium, color = directoryMuted)
                        SaltText("歌曲 / 专辑", Modifier.width(116.dp), size = 12.sp, weight = FontWeight.Medium, color = directoryMuted)
                        SaltText("最新添加", Modifier.width(116.dp), size = 12.sp, weight = FontWeight.Medium, color = directoryMuted)
                    }
                    Box(Modifier.fillMaxWidth().padding(end = 10.dp).height(0.5.dp).background(directoryForeground.copy(alpha = 0.08f)))
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        LazyColumn(state = list, modifier = Modifier.fillMaxSize().padding(end = 10.dp), contentPadding = PaddingValues(bottom = 116.dp)) {
                            items(visible, key = { it.name }) { artist ->
                                DirectoryRow(
                                    artist,
                                    stats[artistIdentityKey(artist.name)] ?: DirectoryStats(),
                                    prefs,
                                    selecting,
                                    artist.name in selected,
                                    artist.favorite || deps.settings.isFavorite(artist.name),
                                    deps,
                                ) { activate(artist) }
                            }
                        }
                        VerticalScrollbar(rememberScrollbarAdapter(list), Modifier.align(Alignment.CenterEnd).fillMaxHeight(), style = directoryScrollbarStyle)
                    }
                }
            }
        }
        ArtistOverlayTransition(downloadsOpen) {
            DirectoryDownloadsPanel(deps, directoryForeground, directoryPanel) { downloadsOpen = false }
        }
        ArtistOverlayTransition(confirming) {
            DirectoryDialog("移除 $removalCount 位艺人？", { confirming = false }) {
                SaltText("仅移出列表，可恢复；歌曲和文件保留。", color = directoryMuted, size = 14.sp, maxLines = 3, lineHeight = 21.sp)
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DirectoryButton("取消") { confirming = false }
                    DirectoryButton("确认移除", accent = true) {
                        if (save { it.copy(hidden = it.hidden + selected) }) {
                            confirming = false; selecting = false; selected = emptySet()
                        }
                    }
                }
            }
        }
        ArtistOverlayTransition(restoring) {
            DirectoryDialog("已移除的艺人", { restoring = false }) {
                if (prefs.hidden.isEmpty()) SaltText("没有已移除的艺人", size = 14.sp, color = directoryMuted)
                else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DirectoryButton(if (restoreSelected == prefs.hidden) "取消全选" else "全选") {
                            restoreSelected = if (restoreSelected == prefs.hidden) emptySet() else prefs.hidden
                        }
                        DirectoryButton("恢复所选 (${restoreSelected.size})", enabled = restoreSelected.isNotEmpty(), accent = true) {
                            if (save { it.copy(hidden = it.hidden - restoreSelected) }) restoreSelected = emptySet()
                        }
                        DirectoryButton("全部恢复") { if (save { it.copy(hidden = emptySet()) }) restoreSelected = emptySet() }
                    }
                    LazyColumn(Modifier.heightIn(max = 360.dp).fillMaxWidth().padding(top = 12.dp)) {
                        items(prefs.hidden.toList().sorted(), key = { it }) { name ->
                            Row(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .semantics {
                                        contentDescription = "恢复选择 $name"
                                        toggleableState = ToggleableState(name in restoreSelected)
                                    }
                                    .clickable(role = Role.Checkbox) {
                                        restoreSelected = if (name in restoreSelected) restoreSelected - name else restoreSelected + name
                                    }
                                    .padding(horizontal = 6.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                DirectorySelectionIndicator(name in restoreSelected, Modifier.size(22.dp))
                                Spacer(Modifier.width(10.dp))
                                SaltText(name, Modifier.weight(1f), size = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = directoryForeground)
                                DirectoryButton("恢复") {
                                    if (save { p -> p.copy(hidden = p.hidden - name) }) restoreSelected = restoreSelected - name
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DirectoryLoadingBackdrop(
    windowMaterial: Boolean,
    color: Color,
    tint: Color,
    image: androidx.compose.ui.graphics.ImageBitmap?,
    imageOverlay: Color = Color.Black.copy(alpha = 0.64f),
) {
    Box(
        Modifier.fillMaxSize().directoryBackdrop(windowMaterial, color, tint).clickable(
            indication = null,
            interactionSource = remember { MutableInteractionSource() },
        ) { },
    ) {
        DirectoryBackdropImage(image, imageOverlay)
    }
}

@Composable
private fun BoxScope.DirectoryBackdropImage(
    image: androidx.compose.ui.graphics.ImageBitmap?,
    overlay: Color = Color.Black.copy(alpha = 0.64f),
) {
    if (image != null) {
        Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (overlay.alpha > 0f) Box(Modifier.fillMaxSize().background(overlay))
    }
}

/** Clear native content and restore the host navigation tint over the window backdrop. */
internal fun Modifier.directoryBackdrop(windowMaterial: Boolean, color: Color, tint: Color = Color.Transparent): Modifier =
    if (!windowMaterial) background(color) else drawWithContent {
        drawRect(Color.Transparent, blendMode = BlendMode.Clear)
        drawRect(tint)
        drawContent()
    }

/** Fixed-size geometry keeps selected and unselected controls circular in every font and scale. */
@Composable
private fun DirectorySelectionIndicator(selected: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalDirectoryPalette.current
    Canvas(modifier) {
        val radius = size.minDimension / 2f
        drawCircle(if (selected) colors.accent else colors.panel, radius = radius)
        if (selected) {
            val stroke = size.minDimension * 0.095f
            drawLine(colors.accentContent, Offset(size.width * 0.25f, size.height * 0.51f),
                Offset(size.width * 0.43f, size.height * 0.68f), stroke, StrokeCap.Round)
            drawLine(colors.accentContent, Offset(size.width * 0.43f, size.height * 0.68f),
                Offset(size.width * 0.75f, size.height * 0.33f), stroke, StrokeCap.Round)
        } else {
            drawCircle(colors.foreground.copy(alpha = 0.7f), radius = radius - size.minDimension * 0.055f,
                style = Stroke(width = size.minDimension * 0.08f))
        }
    }
}

@Composable
private fun DirectoryCheckmark(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = size.minDimension * 0.11f
        drawLine(color, Offset(size.width * 0.18f, size.height * 0.51f),
            Offset(size.width * 0.41f, size.height * 0.73f), stroke, StrokeCap.Round)
        drawLine(color, Offset(size.width * 0.41f, size.height * 0.73f),
            Offset(size.width * 0.82f, size.height * 0.28f), stroke, StrokeCap.Round)
    }
}

@Composable
private fun DirectorySearch(query: String, onChange: (String) -> Unit, modifier: Modifier) {
    Row(
        modifier.height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(directoryForeground.copy(alpha = 0.065f))
            .border(0.75.dp, directoryForeground.copy(alpha = 0.10f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchGlyph(directoryMuted, 14.dp)
        Spacer(Modifier.width(8.dp))
        BasicTextField(
            query,
            onChange,
            Modifier.weight(1f).semantics { contentDescription = "搜索艺人" },
            singleLine = true,
            textStyle = TextStyle(fontFamily = hostFontFamily(), color = directoryForeground, fontSize = 13.5.sp),
            cursorBrush = SolidColor(directoryAccent),
            decorationBox = { field ->
                Box {
                    if (query.isEmpty()) SaltText("在艺人中搜索", size = 13.5.sp, color = directoryMuted)
                    field()
                }
            },
        )
        if (query.isNotEmpty()) {
            Box(
                Modifier.padding(start = 6.dp).size(20.dp).clip(CircleShape)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .clickable { onChange("") },
                contentAlignment = Alignment.Center,
            ) {
                CloseGlyph(directoryMuted, 10.dp)
            }
        }
    }
}

@Composable
private fun DirectoryOption(label: String, selected: Boolean, click: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val bg by animateColorAsState(
        targetValue = if (hovered) directoryForeground.copy(alpha = 0.08f) else Color.Transparent,
        animationSpec = tween(120),
        label = "dir-opt-bg",
    )
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .hoverable(interaction)
            .pointerHoverIcon(PointerIcon.Hand)
            .semantics { this.selected = selected }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = click)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SaltText(
            label,
            Modifier.weight(1f),
            size = 13.5.sp,
            weight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = if (selected) directoryAccent else directoryForeground,
        )
        if (selected) DirectoryCheckmark(directoryAccent, Modifier.size(15.dp))
    }
}

@Composable
private fun DirectoryPortrait(artist: DirectoryArtist, stats: DirectoryStats, deps: ArtistScreenDeps, modifier: Modifier) {
    val identity = deps.settings.read().identityPolicy
    val retained = remember(
        artist.name,
        identity.artistCacheToken(artist.name),
        deps.artwork.directoryAvatarRevision(artist.name),
        deps.artwork.coverGeneration,
        artist.coverPath,
        stats.coverId,
    ) {
        DirectoryPortraitMemory<androidx.compose.ui.graphics.ImageBitmap>()
    }
    val avatar = deps.artwork.artistAvatar(artist.name, identity)
    val customCover = if (avatar == null) rememberDirectoryCover(artist.coverPath, deps)?.image else null
    val libraryCover = if (avatar == null && customCover == null) rememberLibraryCover(stats.coverId, deps)?.image else null
    val portrait = retained.resolve(avatar) { customCover ?: libraryCover }
    Box(
        modifier
            .clip(CircleShape)
            .background(directoryForeground.copy(alpha = 0.07f))
            .border(0.75.dp, directoryForeground.copy(alpha = 0.12f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (portrait != null) Image(portrait, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else SaltText(artist.name.take(1), size = 26.sp, weight = FontWeight.SemiBold, color = directoryMuted)
    }
}

@Composable
private fun DirectoryCard(
    artist: DirectoryArtist,
    stats: DirectoryStats,
    prefs: ArtistDirectoryPreferences,
    selecting: Boolean,
    selected: Boolean,
    favorite: Boolean,
    deps: ArtistScreenDeps,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val cardBg by animateColorAsState(
        targetValue = when {
            selected -> directorySelection
            hovered -> directoryForeground.copy(alpha = 0.06f)
            else -> Color.Transparent
        },
        animationSpec = tween(150),
        label = "dir-card-bg",
    )
    val avatarScale by animateFloatAsState(
        targetValue = if (hovered) 1.03f else 1f,
        animationSpec = spring(stiffness = 420f, dampingRatio = 0.78f),
        label = "dir-avatar-scale",
    )
    BoxWithConstraints(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardBg)
            .hoverable(interaction)
            .pointerHoverIcon(PointerIcon.Hand)
            .semantics {
                contentDescription = artist.name
                if (selecting) toggleableState = ToggleableState(selected)
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = if (selecting) Role.Checkbox else Role.Button,
                onClick = onClick,
            )
            .padding(10.dp),
    ) {
        val diameter = minOf(maxWidth, (148 * prefs.size.scale).dp)
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            DirectoryPortrait(
                artist,
                stats,
                deps,
                Modifier.size(diameter).graphicsLayer {
                    scaleX = avatarScale
                    scaleY = avatarScale
                },
            )
            if (prefs.view != ArtistDirectoryView.PORTRAITS) {
                SaltText(
                    directoryArtistLabel(artist.name, favorite),
                    Modifier.fillMaxWidth().padding(top = 11.dp),
                    size = 14.5.sp,
                    weight = FontWeight.Medium,
                    maxLines = 1,
                    align = TextAlign.Center,
                    overflow = TextOverflow.Ellipsis,
                    color = directoryForeground,
                )
                if (stats.tracks > 0) SaltText(
                    "${stats.tracks} 首歌曲 · ${stats.albums} 张专辑",
                    Modifier.fillMaxWidth().padding(top = 3.dp),
                    size = 12.sp,
                    color = directoryMuted,
                    maxLines = 1,
                    align = TextAlign.Center,
                    tabularNums = true,
                )
            }
        }
        if (selecting) DirectorySelectionIndicator(selected, Modifier.align(Alignment.TopEnd).size(26.dp))
    }
}

@Composable
private fun DirectoryRow(
    artist: DirectoryArtist,
    stats: DirectoryStats,
    prefs: ArtistDirectoryPreferences,
    selecting: Boolean,
    selected: Boolean,
    favorite: Boolean,
    deps: ArtistScreenDeps,
    onClick: () -> Unit,
) {
    val compact = prefs.view == ArtistDirectoryView.COMPACT
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val bg by animateColorAsState(
        targetValue = when {
            selected -> directorySelection
            hovered -> directoryForeground.copy(alpha = 0.055f)
            else -> Color.Transparent
        },
        animationSpec = tween(140),
        label = "dir-row-bg",
    )
    Row(
        Modifier.fillMaxWidth()
            .height(((if (compact) 42 else 68) * prefs.size.scale).dp.coerceAtLeast(36.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .hoverable(interaction)
            .pointerHoverIcon(PointerIcon.Hand)
            .semantics {
                contentDescription = artist.name
                if (selecting) toggleableState = ToggleableState(selected)
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = if (selecting) Role.Checkbox else Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selecting) {
            DirectorySelectionIndicator(selected, Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
        }
        if (!compact) {
            DirectoryPortrait(artist, stats, deps, Modifier.size((46 * prefs.size.scale).dp))
            Spacer(Modifier.width(14.dp))
        }
        SaltText(
            directoryArtistLabel(artist.name, favorite),
            Modifier.weight(1f),
            size = if (compact) 14.sp else 15.5.sp,
            weight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = directoryForeground,
        )
        SaltText(
            if (stats.tracks > 0) "${stats.tracks} / ${stats.albums}" else "—",
            Modifier.width(116.dp),
            size = 12.sp,
            color = directoryMuted,
            tabularNums = true,
        )
        SaltText(
            directoryAddedDate(stats.added),
            Modifier.width(116.dp),
            size = 12.sp,
            color = directoryMuted,
            tabularNums = true,
        )
    }
}

private fun directoryAddedDate(time: Long): String = if (time <= 0) "—" else runCatching {
    DateTimeFormatter.ofPattern("yyyy年M月d日").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(time))
}.getOrDefault("—")

@Composable
private fun DirectoryButton(label: String, enabled: Boolean = true, accent: Boolean = false, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val tintAlpha = if (accent) LocalDirectoryPalette.current.buttonTint else if (hovered && enabled) 0.12f else 0.07f
    SaltText(
        label,
        Modifier.clip(RoundedCornerShape(9.dp))
            .background(if (accent) directoryAccent.copy(alpha = tintAlpha) else directoryForeground.copy(alpha = tintAlpha))
            .hoverable(interaction, enabled = enabled)
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        size = 13.sp,
        weight = FontWeight.Medium,
        color = if (!enabled) directoryMuted.copy(alpha = 0.4f) else if (accent) directoryAccent else directoryForeground,
    )
}

@Composable
private fun DirectorySettingsMenu(
    prefs: ArtistDirectoryPreferences,
    save: ((ArtistDirectoryPreferences) -> ArtistDirectoryPreferences) -> Boolean,
    onRemove: () -> Unit,
    onRestore: () -> Unit,
    onNative: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val menuOffset = with(LocalDensity.current) { 42.dp.roundToPx() }
    val triggerInteraction = remember { MutableInteractionSource() }
    val triggerHovered by triggerInteraction.collectIsHoveredAsState()
    val triggerBg by animateColorAsState(
        targetValue = if (expanded || triggerHovered) directoryForeground.copy(alpha = 0.11f) else directoryForeground.copy(alpha = 0.065f),
        animationSpec = tween(130),
        label = "dir-menu-trigger-bg",
    )
    Box {
        Row(
            Modifier.height(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(triggerBg)
                .border(0.75.dp, directoryForeground.copy(alpha = 0.10f), RoundedCornerShape(10.dp))
                .hoverable(triggerInteraction)
                .pointerHoverIcon(PointerIcon.Hand)
                .semantics { contentDescription = "列表选项" }
                .clickable(interactionSource = triggerInteraction, indication = null, role = Role.Button) { expanded = !expanded }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SaltText(prefs.sort.label, size = 13.5.sp, weight = FontWeight.Medium, color = directoryForeground)
            DirectorySortGlyph()
        }
        if (expanded) Popup(
            alignment = Alignment.TopEnd,
            offset = IntOffset(0, menuOffset),
            onDismissRequest = { expanded = false },
            properties = PopupProperties(focusable = true),
        ) {
            Column(
                Modifier.width(248.dp).heightIn(max = 560.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(directoryPanel)
                    .border(0.75.dp, directoryForeground.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                    .padding(8.dp),
            ) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    DirectoryMenuHeading("排序")
                    ArtistDirectorySort.entries.forEach { sort -> DirectoryOption(sort.label, sort == prefs.sort) { save { it.copy(sort = sort) } } }
                    DirectoryMenuHeading("视图")
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(directoryForeground.copy(alpha = 0.05f)).padding(3.dp)) {
                        ArtistDirectoryView.entries.forEach { view ->
                            val active = view == prefs.view
                            Box(
                                Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(7.dp))
                                    .background(if (active) directoryForeground.copy(alpha = 0.12f) else Color.Transparent)
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .semantics { contentDescription = view.label; selected = active }
                                    .clickable(role = Role.Button) { save { it.copy(view = view) } },
                                contentAlignment = Alignment.Center,
                            ) {
                                DirectoryViewGlyph(view, if (active) directoryAccent else directoryForeground)
                            }
                        }
                    }
                    DirectoryMenuHeading("大小")
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(directoryForeground.copy(alpha = 0.05f)).padding(3.dp)) {
                        ArtistDirectorySize.entries.forEach { size ->
                            val active = size == prefs.size
                            Box(
                                Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(7.dp))
                                    .background(if (active) directoryForeground.copy(alpha = 0.12f) else Color.Transparent)
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .semantics { contentDescription = "大小：${size.label}"; selected = active }
                                    .clickable(role = Role.Button) { save { it.copy(size = size) } },
                                contentAlignment = Alignment.Center,
                            ) {
                                SaltText(
                                    size.label,
                                    size = 13.5.sp,
                                    weight = if (active) FontWeight.Medium else FontWeight.Normal,
                                    color = if (active) directoryAccent else directoryForeground,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.padding(vertical = 6.dp).fillMaxWidth().height(0.5.dp).background(directoryForeground.copy(alpha = 0.12f)))
                DirectoryOption("移除", false) { expanded = false; onRemove() }
                DirectoryOption("恢复 (${prefs.hidden.size})", false) { expanded = false; onRestore() }
                DirectoryOption("原生界面", false) { expanded = false; onNative() }
            }
        }
    }
}

@Composable
private fun DirectorySortGlyph() {
    val foreground = directoryForeground
    Canvas(Modifier.size(16.dp)) {
        for (row in 0..2) {
            val y = size.height * (0.22f + row * 0.28f)
            drawCircle(foreground, size.width * 0.048f, Offset(size.width * 0.12f, y))
            drawLine(foreground, Offset(size.width * 0.34f, y), Offset(size.width * 0.92f, y), size.width * 0.095f, StrokeCap.Round)
        }
    }
}

@Composable
private fun DirectoryViewGlyph(view: ArtistDirectoryView, color: Color) {
    Canvas(Modifier.size(19.dp)) {
        val stroke = size.width * 0.08f
        if (view == ArtistDirectoryView.GRID || view == ArtistDirectoryView.PORTRAITS) {
            for (row in 0..1) for (col in 0..1) {
                val center = Offset(size.width * (0.27f + col * 0.46f), size.height * (0.27f + row * 0.46f))
                if (view == ArtistDirectoryView.PORTRAITS) drawCircle(color, size.width * 0.135f, center)
                else drawRoundRect(
                    color,
                    center - Offset(size.width * 0.13f, size.height * 0.13f),
                    Size(size.width * 0.26f, size.height * 0.26f),
                    androidx.compose.ui.geometry.CornerRadius(size.width * 0.06f),
                    style = Stroke(stroke, join = StrokeJoin.Round),
                )
            }
        } else for (row in 0..2) {
            val y = size.height * (0.22f + row * 0.28f)
            if (view == ArtistDirectoryView.LIST) drawCircle(color, size.width * 0.075f, Offset(size.width * 0.13f, y))
            drawLine(color, Offset(size.width * (if (view == ArtistDirectoryView.LIST) 0.33f else 0.10f), y), Offset(size.width * 0.94f, y), stroke, StrokeCap.Round)
        }
    }
}

@Composable
private fun DirectoryMenuHeading(label: String) {
    SaltText(label, Modifier.padding(horizontal = 12.dp, vertical = 7.dp), size = 12.sp, weight = FontWeight.Medium, color = directoryMuted)
}

@Composable
private fun DirectoryDialog(title: String, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.60f)).clickable(onClick = close), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(24.dp).widthIn(max = 560.dp).fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(directoryPanel)
                .border(0.75.dp, directoryForeground.copy(alpha = 0.16f), RoundedCornerShape(20.dp))
                .clickable { }.padding(24.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SaltText(title, Modifier.weight(1f), size = 20.sp, weight = FontWeight.Bold, color = directoryForeground)
                DirectoryButton("关闭", onClick = close)
            }
            Spacer(Modifier.height(18.dp))
            content()
        }
    }
}
