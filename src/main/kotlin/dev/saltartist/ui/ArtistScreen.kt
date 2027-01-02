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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.xuncorp.spw.workshop.api.WorkshopApi
import dev.saltartist.artwork.ArtworkPalette
import dev.saltartist.artwork.ArtistMotionSurface
import dev.saltartist.artwork.heroPrimaryContentColor
import dev.saltartist.artwork.nativeMotionEnabled
import dev.saltartist.data.ArtistAlbum
import dev.saltartist.data.ArtistTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Local-library artist page: cinematic hero, compact catalogue, host playback/navigation. */
@Composable
fun ArtistScreen(artistName: String, deps: ArtistScreenDeps) {
    val settings = deps.settings.read()
    val revision = deps.profiles.revision.value
    val rawModel = remember(artistName, deps.repository.tracks) { deps.repository.model(artistName) }
    val model = remember(rawModel, revision, deps.repository.allTracks) {
        deps.profiles.apply(rawModel, deps.repository.allTracks)
    }
    val customPhoto = remember(artistName, revision) { deps.profiles.photoPath(artistName) }
    // Read asynchronous snapshot caches directly so completed local/cover loads recompose.
    // Enqueue local photos before optional network artwork on the shared executor.
    val resolvedArtwork = if (customPhoto != null) {
        deps.artwork.localPhoto(artistName, customPhoto)
    } else {
        deps.artwork.artworkFor(artistName, rawModel.heroTrackId, settings.languagePolicy, settings.identityPolicy, settings.visualPolicy)
    }
    val amArt = deps.artwork.appleArt(artistName, settings.languagePolicy, settings.identityPolicy, settings.visualPolicy)
    val artwork = resolvedArtwork ?: amArt?.hero ?: rememberLibraryCover(rawModel.heroTrackId, deps, 640, hero = true)
    val logoFile = remember(artistName, revision) { deps.profiles.logoPath(artistName) }
    val customLogoBitmap = deps.artwork.localLogo(logoFile)
    val logoAccent = if (logoFile != null) deps.artwork.localLogoAccent(logoFile) else amArt?.logoAccent
    val basePalette = artwork?.palette ?: ArtworkPalette.Fallback
    val palette = remember(basePalette, logoAccent) {
        if (logoAccent != null) basePalette.copy(accent = logoAccent) else basePalette
    }
    val motion = amArt?.motion?.takeIf {
        nativeMotionEnabled() && settings.animatedHero && customPhoto == null && artwork != null && artwork === amArt.hero
    }
    val listState = rememberLazyListState()
    val allSongsListState = rememberLazyListState()
    val allSongsProgress = remember { mutableStateOf(1f) }
    val scope = rememberCoroutineScope()
    val catalogTopInsetPx = with(LocalDensity.current) { 64.dp.roundToPx() }
    val navigator = deps.navigation.navigator()
    val isFavorite = deps.settings.isFavorite(artistName)
    var searchActive by remember(artistName) { mutableStateOf(false) }
    var searchQuery by remember(artistName) { mutableStateOf("") }
    var catalogPage by remember(artistName) { mutableStateOf(0) }
    var allSongsOpen by remember(artistName) { mutableStateOf(false) }
    var allSongsSearchActive by remember(artistName) { mutableStateOf(false) }
    var allSongsSearchQuery by remember(artistName) { mutableStateOf("") }
    var editorOpen by remember(artistName) { mutableStateOf(false) }
    var infoOpen by remember(artistName) { mutableStateOf(false) }
    var logoEditorOpen by remember(artistName) { mutableStateOf(false) }
    var matcherOpen by remember(artistName) { mutableStateOf(false) }
    var currentTrackId by remember(artistName) { mutableStateOf("") }

    LaunchedEffect(artistName) {
        deps.repository.ensureLoaded()
        listState.scrollToItem(0)
    }
    LaunchedEffect(artistName, settings.languagePolicy, settings.identityPolicy.cacheToken, settings.visualPolicy) {
        deps.artwork.appleArt(artistName, settings.languagePolicy, settings.identityPolicy, settings.visualPolicy,
            checkForUpdates = true)
    }
    LaunchedEffect(artistName) {
        while (isActive) {
            currentTrackId = runCatching { WorkshopApi.playback.getCurrentMediaItem()?.id.orEmpty() }.getOrDefault("")
            delay(1200)
        }
    }

    fun toast(message: String, warning: Boolean = false) {
        runCatching {
            WorkshopApi.ui.toast(message, if (warning) WorkshopApi.Ui.ToastType.Warning else WorkshopApi.Ui.ToastType.Success)
        }
    }
    fun playAt(index: Int) {
        val ok = deps.playback.play(model.tracks, index.coerceIn(0, (model.tracks.size - 1).coerceAtLeast(0)))
        deps.log.log("play index=$index ok=$ok artist=${model.name}")
        if (!ok) toast("无法写入宿主播放队列", warning = true)
    }
    fun playAlbum(album: ArtistAlbum) {
        val ok = deps.playback.play(album.tracks, 0)
        deps.log.log("play album \"${album.title}\" tracks=${album.trackCount} ok=$ok")
        if (!ok) toast("无法写入宿主播放队列", warning = true)
    }
    fun openAlbum(album: ArtistAlbum): Boolean {
        val route = album.hostRoute()
        val ok = route != null && deps.navigation.openAlbum(navigator, route.first, route.second)
        if (!ok) toast("无法打开宿主专辑页", warning = true)
        return ok
    }
    fun shuffle() {
        if (model.tracks.isEmpty()) return
        val ok = deps.playback.play(model.tracks.shuffled(), 0)
        deps.log.log("shuffle ok=$ok artist=${model.name}")
        if (!ok) toast("无法写入宿主播放队列", warning = true)
    }
    fun toggleFavorite() {
        val nowFavorite = deps.settings.toggleFavorite(artistName)
        deps.log.log("favorite ${if (nowFavorite) "add" else "remove"}: $artistName")
    }
    fun share() {
        val summary = "${model.name} · ${model.trackCount} 首歌曲 / ${model.albumCount} 张专辑"
        val copied = runCatching {
            java.awt.Toolkit.getDefaultToolkit().systemClipboard
                .setContents(java.awt.datatransfer.StringSelection(summary), null)
        }.isSuccess
        toast(if (copied) "已复制艺人信息" else "复制失败", warning = !copied)
        deps.log.log("share copied=$copied artist=${model.name}")
    }
    fun customHero() {
        val file = pickImageFile() ?: return
        deps.profiles.setPhoto(artistName, file)
        toast("已设置自定义头图")
        deps.log.log("custom hero: ${file.absolutePath}")
    }
    fun chooseCustomLogo() {
        val file = pickImageFile("选择艺人艺术字") ?: return
        scope.launch {
            val valid = withContext(Dispatchers.IO) { deps.artwork.cacheLocalLogo(file) }
            if (valid) {
                deps.profiles.setLogo(artistName, file)
                toast("已设置自定义艺术字")
            } else toast("无法读取这张图片，请选择 PNG 或 WebP 图片", warning = true)
        }
    }
    fun refreshHero() {
        if (deps.profiles.photoPath(artistName) != null) {
            toast("正在使用自定义头图，请在编辑艺人中恢复 Apple Music 头图")
            return
        }
        deps.artwork.invalidateArtist(artistName)
        deps.profiles.revision.value++
        toast("正在刷新头图")
        deps.log.log("refresh hero: apple music cache cleared for $artistName")
    }
    fun toggleSearch() {
        if (allSongsOpen) {
            allSongsSearchActive = !allSongsSearchActive
            if (!allSongsSearchActive) allSongsSearchQuery = ""
            return
        }
        searchActive = !searchActive
        if (!searchActive) { searchQuery = ""; catalogPage = 0 }
        else scope.launch { listState.animateScrollToItem(1, scrollOffset = -catalogTopInsetPx) }
        deps.log.log("search toggled active=$searchActive")
    }

    val nativePalette = hostSongPalette(palette)
    val screenPalette = if (allSongsOpen) nativePalette else palette
    // 0.5.0 艺人详情页采用 Apple Music 洁净哑光半透质感与平滑渐进虚化，暂不启用 Liquid Glass。
    val hostGlass: HostGlassScope? = null
    val pageGlass: HostGlassScope? = null
    BoxWithConstraints(Modifier.fillMaxSize().background(screenPalette.backdropDeep)) {
        val catalog = rememberArtistCatalog(model, maxWidth, searchActive, searchQuery, catalogPage)
        val viewportHeight = maxHeight
        val heroHeight = if (settings.immersiveHero) (viewportHeight * 0.84f).coerceIn(480.dp, 900.dp)
            else (viewportHeight * 0.62f).coerceIn(370.dp, 430.dp)
        val heroPx = with(LocalDensity.current) { heroHeight.roundToPx().toFloat() }
        val scroll = remember(listState, heroPx) {
            derivedStateOf {
                when (listState.firstVisibleItemIndex) {
                    0 -> listState.firstVisibleItemScrollOffset.toFloat()
                    1 -> heroPx + listState.firstVisibleItemScrollOffset.toFloat()
                    else -> heroPx * 2.5f
                }
            }
        }
        val toolbarReveal = remember(scroll, heroPx, heroHeight) {
            derivedStateOf { heroToolbarReveal(scroll.value / heroPx, heroHeight.value) }
        }
        ArtistPageTransition(allSongsOpen) { showAllSongs ->
            if (showAllSongs) {
                ArtistAllSongsScreen(model, deps, nativePalette, currentTrackId, allSongsSearchQuery,
                    onQueryChange = { allSongsSearchQuery = it },
                    onPlayTrack = { track -> playAt(model.tracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)) },
                    searchActive = allSongsSearchActive, listState = allSongsListState)
            } else WithHostDarkGlass(hostGlass) {
                Box(Modifier.fillMaxSize().background(palette.backdropDeep)) {
                    // 玻璃光源：不透明底色 + 头图/动态视频。按钮、顶栏和下缘的透明玻璃从这里实时取样。
                    Box(Modifier.fillMaxSize().hostGlassSource(hostGlass).artistCatalogueBackdrop(palette, heroPx, scroll)) {
                        ArtistHeroBackdrop(
                            palette = palette,
                            artwork = artwork,
                            scroll = scroll,
                            viewportHeight = viewportHeight,
                            heroHeight = heroHeight,
                            immersive = settings.immersiveHero,
                            scrollBlur = settings.scrollHeroBlur,
                            nativeGlassBand = hostGlass?.supportsBand == true,
                            motionContent = motion?.let { clip ->
                                { modifier, blur, glassStart ->
                                    ArtistMotionSurface(
                                        clip.url, modifier, deps.log,
                                        frameRate = settings.motionFrameRate,
                                        blurProgress = blur,
                                        resolution = settings.motionResolution,
                                        cache = deps.artwork.motionCache,
                                        lowerGlassStart = glassStart,
                                    )
                                }
                            },
                        )
                    }
                    if (hostGlass != null && settings.immersiveHero && artwork != null) {
                        ArtistHeroGlassBand(hostGlass, scroll, viewportHeight, heroHeight)
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 112.dp),
                    ) {
                        item(key = "hero") {
                            ArtistHero(
                                name = model.name,
                                meta = "${model.trackCount} 首歌曲 · ${model.albumCount} 张专辑",
                                palette = palette,
                                portrait = if (customPhoto != null) resolvedArtwork?.image ?: amArt?.avatar
                                    else amArt?.avatar ?: artwork?.image,
                                logo = customLogoBitmap ?: amArt?.logo,
                                scroll = scroll,
                                immersive = settings.immersiveHero,
                                height = heroHeight,
                                isFavorite = isFavorite,
                                enabled = model.tracks.isNotEmpty(),
                                onInfo = { infoOpen = true },
                                onPlay = { playAt(0) },
                                onToggleFavorite = ::toggleFavorite,
                                glass = hostGlass,
                            )
                        }
                        artistCatalog(
                            plan = catalog,
                            deps = deps,
                            palette = palette,
                            currentTrackId = currentTrackId,
                            glass = hostGlass,
                            searchActive = searchActive,
                            searchQuery = searchQuery,
                            onSearchQueryChange = { searchQuery = it; catalogPage = 0 },
                            onPlayTrack = { track: ArtistTrack ->
                                val index = model.tracks.indexOfFirst { it.id == track.id }
                                playAt(index.coerceAtLeast(0))
                            },
                            onOpenAlbum = { openAlbum(it) },
                            onPlayAlbum = ::playAlbum,
                            onShuffle = ::shuffle,
                            onPageChange = { catalogPage = it },
                            onShowAll = {
                                allSongsSearchActive = false
                                allSongsSearchQuery = ""
                                allSongsOpen = true
                            },
                        )
                    }
                }
            }
        }
        WithHostDarkGlass(pageGlass, enabled = !allSongsOpen) {
            ArtistToolbar(
            title = model.name,
            progress = if (allSongsOpen) allSongsProgress else toolbarReveal,
            isScrolling = if (allSongsOpen) allSongsListState.isScrollInProgress else listState.isScrollInProgress,
            palette = screenPalette,
            glass = pageGlass,
            searchActive = if (allSongsOpen) allSongsSearchActive else searchActive,
            onBack = {
                if (allSongsOpen) allSongsOpen = false
                else if (!deps.navigation.back(navigator)) deps.log.log("navigator.back unavailable")
            },
            onShare = ::share,
            onInfo = { infoOpen = true },
            onSearch = ::toggleSearch,
            onShuffle = ::shuffle,
            onEdit = {
                editorOpen = true
                deps.log.log("open artist editor: ${model.name}")
            },
            onCustomHero = ::customHero,
            onRefreshHero = ::refreshHero,
            onCustomLogo = { logoEditorOpen = true },
            onMatchArtist = { matcherOpen = true },
        )
        }
        ArtistOverlayTransition(matcherOpen) {
            ArtistMatcher(artistName, palette, deps,
                onClose = { matcherOpen = false },
                onChanged = {
                    deps.artwork.identityChanged(artistName)
                    deps.profiles.revision.value++
                    matcherOpen = false
                    toast("已更新 Apple Music 匹配")
                },
            )
        }
        ArtistOverlayTransition(infoOpen) {
            ArtistInfo(model, palette, amArt?.avatar, amArt?.details) { infoOpen = false }
        }
        ArtistOverlayTransition(logoEditorOpen) {
            ArtistLogoEditor(
                name = model.name,
                logo = customLogoBitmap ?: amArt?.logo,
                isCustom = deps.profiles.hasCustomLogo(artistName),
                palette = palette,
                onChoose = ::chooseCustomLogo,
                onReset = { deps.profiles.setLogo(artistName, null); toast("已恢复默认艺术字") },
                onClose = { logoEditorOpen = false },
            )
        }
        ArtistOverlayTransition(editorOpen) {
            // Persist edits against the original route name, even after a display-name change.
            ArtistEditor(rawModel, palette, deps.profiles, deps.repository.allTracks) {
                editorOpen = false
                deps.profiles.revision.value++
            }
        }
    }
}

@Composable
private fun ArtistToolbar(
    title: String,
    progress: State<Float>,
    isScrolling: Boolean,
    palette: ArtworkPalette,
    glass: HostGlassScope?,
    searchActive: Boolean,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onInfo: () -> Unit,
    onSearch: () -> Unit,
    onShuffle: () -> Unit,
    onEdit: () -> Unit,
    onCustomHero: () -> Unit,
    onRefreshHero: () -> Unit,
    onCustomLogo: () -> Unit,
    onMatchArtist: () -> Unit,
) {
    val foreground = palette.onBackdrop
    var menuOpen by remember(title) { mutableStateOf(false) }
    LaunchedEffect(isScrolling) { if (isScrolling) menuOpen = false }
    Box(
        Modifier.fillMaxWidth().drawBehind {
            val solid = progress.value
            if (solid > 0f) {
                // Hide passing catalogue labels behind the toolbar, then feather below the buttons.
                val surface = palette.backdropDeep.copy(alpha = solid)
                val bottom = size.height + 16.dp.toPx()
                drawRect(
                    Brush.verticalGradient(
                        0.00f to surface,
                        0.58f to surface,
                        0.69f to surface.copy(alpha = solid * 0.90f),
                        0.83f to surface.copy(alpha = solid * 0.40f),
                        1.00f to Color.Transparent,
                        endY = bottom,
                    ),
                    size = Size(size.width, bottom),
                )
            }
        }.padding(horizontal = 22.dp, vertical = 14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ToolbarButton("返回", onBack, foreground = foreground, accent = palette.accent, lightHero = palette.heroLight, glass = glass) { BackGlyph(it, 15.dp) }
            Spacer(Modifier.width(14.dp))
            SaltText(
                title,
                size = 15.sp,
                weight = FontWeight.SemiBold,
                color = foreground,
                modifier = Modifier.weight(1f).graphicsLayer {
                    alpha = progress.value
                },
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(12.dp))
            ToolbarButton("搜索歌曲", onSearch, selected = searchActive, foreground = foreground, accent = palette.accent, lightHero = palette.heroLight, glass = glass) {
                SearchGlyph(it, 15.dp)
            }
            Spacer(Modifier.width(9.dp))
            ToolbarButton("更多艺人操作", { menuOpen = !menuOpen }, selected = menuOpen, foreground = foreground, accent = palette.accent, lightHero = palette.heroLight, glass = glass) {
                MoreGlyph(it, 17.dp)
            }
        }
        if (menuOpen) {
            val density = LocalDensity.current
            val menuShape = RoundedCornerShape(15.dp)
            val menuBg = lerp(palette.backdropDeep, Color(0xFF1C1C20), 0.42f).copy(alpha = if (glass != null) 0.90f else 0.96f)
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, with(density) { 44.dp.roundToPx() }),
                onDismissRequest = { menuOpen = false },
                properties = PopupProperties(focusable = false, dismissOnClickOutside = true),
            ) {
                Column(
                    Modifier.width(216.dp).clip(menuShape)
                        .background(menuBg)
                        .then(
                            if (glass != null) Modifier.glassSpecularHighlight(menuShape)
                            else Modifier.border(0.75.dp, foreground.copy(alpha = 0.14f), menuShape),
                        )
                        .padding(6.dp),
                ) {
                    val entries = listOf(
                        "艺人信息" to onInfo,
                        "复制艺人信息" to onShare,
                        "随机播放" to onShuffle,
                        "匹配 Apple Music 艺人" to onMatchArtist,
                        "编辑艺人" to onEdit,
                        "更换头图" to onCustomHero,
                        "刷新头图" to onRefreshHero,
                        "自定义艺术字" to onCustomLogo,
                    )
                    entries.forEachIndexed { index, (label, action) ->
                        if (index == 3) {
                            Box(
                                Modifier.fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                    .height(0.5.dp)
                                    .background(foreground.copy(alpha = 0.11f)),
                            )
                        }
                        ToolbarMenuRow(
                            label = label,
                            foreground = foreground,
                            onClick = {
                                menuOpen = false
                                action()
                            },
                        ) {
                            val iconTint = foreground.copy(alpha = 0.68f)
                            when (index) {
                                0 -> InfoGlyph(iconTint, 14.dp)
                                1 -> CopyGlyph(iconTint, 14.dp)
                                2 -> ShuffleGlyph(iconTint, 14.dp)
                                3 -> SearchGlyph(iconTint, 14.dp)
                                4 -> EditGlyph(iconTint, 14.dp)
                                5 -> PhotoGlyph(iconTint, 14.dp)
                                6 -> RefreshGlyph(iconTint, 14.dp)
                                7 -> LetterGlyph(iconTint, 14.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolbarMenuRow(
    label: String,
    foreground: Color,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val bg by animateColorAsState(
        targetValue = if (hovered) foreground.copy(alpha = 0.09f) else Color.Transparent,
        animationSpec = tween(120),
        label = "menu-row-bg",
    )
    Row(
        Modifier.fillMaxWidth()
            .height(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .hoverable(interaction)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SaltText(label, size = 13.sp, color = foreground.copy(alpha = 0.94f), modifier = Modifier.weight(1f))
        icon()
    }
}

@Composable
private fun ToolbarButton(
    label: String,
    onClick: () -> Unit,
    selected: Boolean = false,
    foreground: Color = Color.White,
    accent: Color = Color.White,
    lightHero: Boolean = false,
    glass: HostGlassScope? = null,
    content: @Composable (Color) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val resting = if (lightHero) ArtistGlassTokens.ToolbarFillLight else ArtistGlassTokens.ToolbarFillDark
    val targetBg = when {
        selected && hovered -> lerp(accent, Color.White, 0.11f)
        selected -> accent
        hovered -> ArtistGlassTokens.ToolbarHover
        else -> resting
    }
    val bg by animateColorAsState(targetBg, tween(140), label = "toolbar-btn-bg")
    val iconColor = if (selected) heroPrimaryContentColor(accent) else ArtistGlassTokens.RestingIcon
    Box(
        Modifier.size(36.dp)
            .then(
                when {
                    glass != null -> Modifier.liquidGlass(glass, CircleShape, hovered = hovered, accent = if (selected) accent else null)
                    else -> Modifier.clip(CircleShape).background(bg)
                },
            )
            .semantics { contentDescription = label }
            .hoverable(interaction)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content(iconColor) }
}
