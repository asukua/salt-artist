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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.saltartist.artwork.Artwork
import dev.saltartist.artwork.ArtworkPalette
import dev.saltartist.artwork.heroGlassIconColor
import dev.saltartist.artwork.heroPrimaryContentColor
import dev.saltartist.data.ArtistAlbum
import dev.saltartist.data.ArtistPageModel
import dev.saltartist.data.ArtistTrack
import dev.saltartist.data.formatDuration
import dev.saltartist.data.selectLatestAddedAlbum

internal data class ArtistCatalogPlan(
    val albums: List<ArtistAlbum>, val latest: ArtistAlbum?, val tracks: List<ArtistTrack>,
    val totalCount: Int, val query: String,
    val sidePadding: Dp, val sideBySide: Boolean, val albumColumns: Int,
    val songs: CatalogSongLayout, val showDuration: Boolean,
)

@Composable
internal fun rememberArtistCatalog(
    model: ArtistPageModel,
    width: Dp,
    searchActive: Boolean,
    searchQuery: String,
    page: Int,
): ArtistCatalogPlan {
    val albums = remember(model.albums) {
        model.albums.sortedWith(compareByDescending<ArtistAlbum> { it.year }.thenBy { it.title }.thenBy { it.artist })
    }
    val latest = remember(model.albums) { selectLatestAddedAlbum(model.albums) }
    val query = if (searchActive) searchQuery.trim() else ""
    val tracks = remember(model.tracks, query) {
        filterArtistSongs(model.tracks, query)
    }
    val padding = if (width < 560.dp) 20.dp else 36.dp
    val innerWidth = (width - padding * 2).coerceAtMost(1320.dp)
    val sideBySide = innerWidth >= 820.dp && albums.isNotEmpty()
    val songWidth = innerWidth - if (sideBySide) 336.dp else 0.dp
    val columns = when { songWidth >= 760.dp -> 3; songWidth >= 480.dp -> 2; else -> 1 }
    val albumColumns = when { innerWidth >= 1120.dp -> 6; innerWidth >= 880.dp -> 5; innerWidth >= 620.dp -> 4; else -> 2 }
    return ArtistCatalogPlan(
        albums, latest, tracks, model.trackCount, query, padding, sideBySide,
        albumColumns, CatalogSongLayout(tracks.size, columns, page), songWidth / columns >= 260.dp,
    )
}

/** Only the fixed-size overview and visible song/album rows are composed. */
internal fun LazyListScope.artistCatalog(
    plan: ArtistCatalogPlan,
    deps: ArtistScreenDeps,
    palette: ArtworkPalette,
    currentTrackId: String,
    searchActive: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onPlayTrack: (ArtistTrack) -> Unit,
    onOpenAlbum: (ArtistAlbum) -> Unit,
    onPlayAlbum: (ArtistAlbum) -> Unit,
    onShuffle: () -> Unit,
    onPageChange: (Int) -> Unit,
    onShowAll: () -> Unit,
    glass: HostGlassScope? = null,
) {
    item(key = "catalogue", contentType = "overview") {
        CatalogContainer(plan) {
            Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                @Composable fun songs(modifier: Modifier) = CatalogSongs(
                    plan, deps, palette, currentTrackId, searchActive, searchQuery,
                    onPageChange, onShowAll, onSearchQueryChange, onPlayTrack, onShuffle, modifier, glass,
                )
                if (plan.sideBySide) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                        val album = checkNotNull(plan.latest)
                        LatestAdded(album, deps, palette, { onOpenAlbum(album) }, { onPlayAlbum(album) }, Modifier.width(304.dp), glass)
                        songs(Modifier.weight(1f))
                    }
                } else {
                    plan.latest?.let { album ->
                        LatestAdded(album, deps, palette, { onOpenAlbum(album) }, { onPlayAlbum(album) }, Modifier.widthIn(max = 400.dp).fillMaxWidth(), glass)
                        Spacer(Modifier.height(26.dp))
                    }
                    songs(Modifier.fillMaxWidth())
                }
            }
        }
    }
    if (plan.albums.isNotEmpty()) {
        item(key = "album-heading", contentType = "heading") {
            CatalogContainer(plan) {
                Column {
                    Spacer(Modifier.height(34.dp))
                    CatalogSectionTitle("专辑", "${plan.albums.size} 张", palette)
                    Spacer(Modifier.height(14.dp))
                }
            }
        }
        items(
            (plan.albums.size + plan.albumColumns - 1) / plan.albumColumns,
            key = { "album-row:$it:${plan.albumColumns}" },
            contentType = { "album-row" },
        ) { row ->
            CatalogContainer(plan) {
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        repeat(plan.albumColumns) { column ->
                            val album = plan.albums.getOrNull(row * plan.albumColumns + column)
                            if (album == null) Spacer(Modifier.weight(1f))
                            else CatalogAlbum(album, deps, palette, { onOpenAlbum(album) }, { onPlayAlbum(album) }, Modifier.weight(1f), glass)
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
    item(key = "catalogue-bottom", contentType = "spacing") { Spacer(Modifier.height(28.dp)) }
}

@Composable
private fun CatalogContainer(plan: ArtistCatalogPlan, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(horizontal = plan.sidePadding), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = 1320.dp).fillMaxWidth()) { content() }
    }
}

@Composable
private fun LatestAdded(
    album: ArtistAlbum,
    deps: ArtistScreenDeps,
    palette: ArtworkPalette,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
    glass: HostGlassScope? = null,
) {
    val cardInteraction = remember { MutableInteractionSource() }
    val cardHovered by cardInteraction.collectIsHoveredAsState()
    val playInteraction = remember { MutableInteractionSource() }
    val playHovered by playInteraction.collectIsHoveredAsState()
    val cardBg by animateColorAsState(
        targetValue = if (cardHovered) Color.White.copy(alpha = 0.055f) else Color.Transparent,
        animationSpec = tween(150),
        label = "latest-card-bg",
    )
    val primaryContent = remember(palette.accent) { heroPrimaryContentColor(palette.accent) }
    val accentIcon = remember(palette.accent) { heroGlassIconColor(palette.accent) }
    val playBg by animateColorAsState(
        targetValue = when {
            playHovered -> palette.accent
            cardHovered -> ArtistGlassTokens.PillHover
            else -> ArtistGlassTokens.PillFill
        },
        animationSpec = tween(140),
        label = "latest-play-bg",
    )
    Column(modifier) {
        CatalogSectionTitle("最新添加", "", palette)
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(cardBg)
                .hoverable(cardInteraction)
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(interactionSource = cardInteraction, indication = null, role = Role.Button, onClick = onOpen)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CatalogCover(album.coverTrackId, deps, palette, Modifier.size(122.dp), radius = 10)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f).padding(vertical = 2.dp)) {
                SaltText(
                    if (album.year > 0) "${album.year} · 专辑" else "本地资料库",
                    size = 11.5.sp,
                    color = palette.onBackdrop.copy(alpha = 0.56f),
                    tabularNums = true,
                )
                Spacer(Modifier.height(5.dp))
                SaltText(
                    album.title,
                    size = 14.5.sp,
                    weight = FontWeight.SemiBold,
                    color = palette.onBackdrop,
                    maxLines = 2,
                    lineHeight = 20.sp,
                )
                Spacer(Modifier.height(4.dp))
                SaltText(
                    "${album.trackCount} 首歌曲",
                    size = 12.sp,
                    color = palette.onBackdrop.copy(alpha = 0.62f),
                    tabularNums = true,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.height(30.dp)
                        .then(
                            when {
                                glass != null -> Modifier.liquidGlass(
                                    glass, CircleShape, hovered = playHovered || cardHovered,
                                    accent = if (playHovered) palette.accent else null, shadow = false,
                                )
                                else -> Modifier.clip(CircleShape).background(playBg)
                            },
                        )
                        .hoverable(playInteraction)
                        .pointerHoverIcon(PointerIcon.Hand)
                        .semantics { contentDescription = "播放专辑" }
                        .clickable(interactionSource = playInteraction, indication = null, role = Role.Button, onClick = onPlay)
                        .padding(horizontal = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(Modifier.offset(x = 0.5.dp)) {
                        PlayGlyph(if (playHovered) primaryContent else accentIcon, 10.5.dp)
                    }
                    SaltText(
                        "播放",
                        size = 12.sp,
                        weight = FontWeight.Medium,
                        color = if (playHovered) primaryContent else ArtistGlassTokens.RestingIcon,
                    )
                }
            }
        }
    }
}

@Composable
private fun CatalogSongs(
    plan: ArtistCatalogPlan,
    deps: ArtistScreenDeps,
    palette: ArtworkPalette,
    currentTrackId: String,
    searchActive: Boolean,
    searchQuery: String,
    onPageChange: (Int) -> Unit,
    onShowAll: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onPlayTrack: (ArtistTrack) -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
    glass: HostGlassScope? = null,
) {
    BoxWithConstraints(modifier) {
        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
        val tracks = plan.tracks
        val totalCount = plan.totalCount
        val query = plan.query
        val layout = plan.songs
        // Query/data/column changes replace the shelf immediately, without replaying a page slide.
        val motion = remember(tracks, query, layout.maxColumns) { CatalogPageMotion(layout.page) }
        LaunchedEffect(motion, layout.page) { motion.showPage(layout.page) }
        // Structural flags belong to this composition. A LaunchedEffect may
        // update them before drawing; reading them in graphicsLayer would move
        // the old page before its replacement layers have been composed.
        val transitioning = motion.isRunning
        val direction = motion.direction
        val shownPage = motion.page
        val countText = if (query.isNotBlank()) "${tracks.size}/$totalCount 首" else "$totalCount 首"
        val ready = !motion.isRunning && motion.page == layout.page
        val titleInteraction = remember { MutableInteractionSource() }
        val titleHovered by titleInteraction.collectIsHoveredAsState()
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().height(30.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .hoverable(titleInteraction)
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable(interactionSource = titleInteraction, indication = null, role = Role.Button, onClick = onShowAll)
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SaltText(
                        "全部歌曲",
                        size = 18.sp,
                        weight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp,
                        color = palette.onBackdrop,
                    )
                    Spacer(Modifier.width(4.dp))
                    ChevronRightGlyph(palette.onBackdrop.copy(alpha = if (titleHovered) 0.92f else 0.56f), 12.dp)
                }
                Spacer(Modifier.width(8.dp))
                SaltText(countText, size = 12.sp, color = palette.onBackdrop.copy(alpha = 0.52f), tabularNums = true)
                Spacer(Modifier.weight(1f))
                CatalogShuffle(palette, enabled = totalCount > 0, onShuffle = onShuffle, glass = glass)
                if (layout.pageCount > 1) {
                    Spacer(Modifier.width(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        CatalogPageButton(
                            next = false,
                            palette = palette,
                            enabled = ready && layout.hasPrevious,
                            onClick = { onPageChange(layout.page - 1) },
                            glass = glass,
                        )
                        CatalogPageButton(
                            next = true,
                            palette = palette,
                            enabled = ready && layout.hasNext,
                            onClick = { onPageChange(layout.page + 1) },
                            glass = glass,
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (searchActive) {
                CatalogSearch(searchQuery, palette, onSearchQueryChange, glass)
                Spacer(Modifier.height(10.dp))
            }
            if (tracks.isEmpty()) {
                SaltText(
                    if (query.isNotBlank()) "没有匹配的歌曲" else "曲库中暂无该艺人的歌曲",
                    size = 13.sp,
                    color = palette.onBackdrop.copy(alpha = 0.62f),
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            } else {
                Box(
                    Modifier.fillMaxWidth().heightIn(min = if (layout.pageCount > 1) 166.dp else 0.dp)
                        .semantics {
                            stateDescription = "第 ${shownPage + 1} 页，共 ${layout.pageCount} 页" + if (transitioning) "，切换中" else ""
                        },
                ) {
                    Box(Modifier.fillMaxWidth().clipToBounds()) {
                        motion.previousPage?.let { page ->
                            key("outgoing", page) {
                                CatalogSongPage(
                                    plan, CatalogSongLayout(tracks.size, layout.maxColumns, page), deps,
                                    palette, currentTrackId, false, onPlayTrack,
                                    Modifier.graphicsLayer { translationX = -direction * motion.fraction * widthPx }
                                        .clearAndSetSemantics { },
                                )
                            }
                        }
                        key("current", shownPage) {
                            CatalogSongPage(
                                plan, CatalogSongLayout(tracks.size, layout.maxColumns, shownPage), deps,
                                palette, currentTrackId, !transitioning, onPlayTrack,
                                Modifier.graphicsLayer {
                                    translationX = if (transitioning) direction * (1f - motion.fraction) * widthPx else 0f
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogSongPage(
    plan: ArtistCatalogPlan,
    layout: CatalogSongLayout,
    deps: ArtistScreenDeps,
    palette: ArtworkPalette,
    currentTrackId: String,
    enabled: Boolean,
    onPlayTrack: (ArtistTrack) -> Unit,
    modifier: Modifier,
) {
    // 始终按网格完整列槽排布（与专辑网格一致），1 首或 4 首歌的艺人也保持均衡列宽并与顶部标题栏对齐。
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        repeat(layout.maxColumns) { column ->
            if (column >= layout.columns) {
                Spacer(Modifier.weight(1f))
            } else {
                Column(Modifier.weight(1f)) {
                    repeat(layout.rows) { row ->
                        layout.index(row, column)?.let { index ->
                            val track = plan.tracks[index]
                            val isCurrent = currentTrackId.isNotBlank() && track.id == currentTrackId
                            val nextCurrent = layout.index(row + 1, column)?.let { nextIdx ->
                                currentTrackId.isNotBlank() && plan.tracks[nextIdx].id == currentTrackId
                            } == true
                            CatalogTrack(
                                track, deps, palette, isCurrent,
                                layout.divider(row, column) && !isCurrent && !nextCurrent,
                                plan.showDuration, enabled,
                            ) { onPlayTrack(track) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogPageButton(next: Boolean, palette: ArtworkPalette, enabled: Boolean, onClick: () -> Unit, glass: HostGlassScope? = null) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val bg by animateColorAsState(
        targetValue = when {
            !enabled -> Color.White.copy(alpha = 0.045f)
            hovered -> ArtistGlassTokens.PillHover
            else -> ArtistGlassTokens.PillFill
        },
        animationSpec = tween(130),
        label = "page-btn-bg",
    )
    val tint = palette.onBackdrop.copy(alpha = if (!enabled) 0.26f else if (hovered) 0.96f else 0.88f)
    Box(
        Modifier.size(30.dp)
            .then(
                if (glass != null) Modifier.graphicsLayer { alpha = if (enabled) 1f else 0.45f }
                    .liquidGlass(glass, CircleShape, hovered = hovered && enabled, shadow = false, interactive = enabled)
                else Modifier.clip(CircleShape).background(bg),
            )
            .hoverable(interaction, enabled = enabled)
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
            .semantics { contentDescription = if (next) "下一页歌曲" else "上一页歌曲" }
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (next) ChevronRightGlyph(tint, 11.dp) else BackGlyph(tint, 11.dp)
    }
}

@Composable
internal fun CatalogTrack(
    track: ArtistTrack,
    deps: ArtistScreenDeps,
    palette: ArtworkPalette,
    current: Boolean,
    divider: Boolean,
    showDuration: Boolean,
    enabled: Boolean = true,
    onPlay: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val activeAccent = remember(palette.accent) { heroGlassIconColor(palette.accent) }
    val background by animateColorAsState(
        targetValue = when {
            hovered -> Color.White.copy(alpha = 0.07f)
            current -> Color.White.copy(alpha = 0.045f)
            else -> Color.Transparent
        },
        animationSpec = tween(140),
        label = "track-row-bg",
    )
    val overlayAlpha by animateFloatAsState(
        targetValue = if (hovered && enabled) 1f else 0f,
        animationSpec = tween(140),
        label = "track-play-overlay",
    )
    TrackContextArea(track, deps, palette, onPlay, enabled) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().height(54.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(background)
                    .hoverable(interaction, enabled = enabled)
                    .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
                    .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onPlay)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(40.dp)) {
                    CatalogCover(track.id, deps, palette, Modifier.fillMaxSize(), radius = 7, maxSide = 96)
                    if (current && overlayAlpha <= 0.05f) {
                        Box(
                            Modifier.fillMaxSize()
                                .clip(RoundedCornerShape(7.dp))
                                .background(Color.Black.copy(alpha = 0.44f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            NowPlayingBarsGlyph(activeAccent, 14.dp)
                        }
                    }
                    if (overlayAlpha > 0.01f) {
                        Box(
                            Modifier.fillMaxSize()
                                .clip(RoundedCornerShape(7.dp))
                                .graphicsLayer { alpha = overlayAlpha }
                                .background(Color.Black.copy(alpha = 0.48f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.offset(x = 0.5.dp)) {
                                PlayGlyph(Color.White, 14.dp)
                            }
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    SaltText(
                        track.title,
                        size = 13.5.sp,
                        weight = FontWeight.Medium,
                        color = if (current) activeAccent else palette.onBackdrop,
                    )
                    Spacer(Modifier.height(2.dp))
                    SaltText(
                        track.album.ifBlank { track.artist },
                        size = 12.sp,
                        color = palette.onBackdrop.copy(alpha = 0.58f),
                    )
                }
                if (showDuration) {
                    Spacer(Modifier.width(10.dp))
                    SaltText(
                        formatDuration(track.durationMs),
                        size = 12.sp,
                        color = palette.onBackdrop.copy(alpha = 0.46f),
                        tabularNums = true,
                    )
                }
            }
            if (divider) {
                Box(
                    Modifier.fillMaxWidth()
                        .padding(start = 60.dp, end = 8.dp)
                        .height(0.5.dp)
                        .graphicsLayer { alpha = if (hovered) 0f else 1f }
                        .background(Color.White.copy(alpha = 0.06f)),
                )
            }
        }
    }
}

/** Apple Music 风格正在播放声波指示图标，取代之前突兀的整行彩色底块与封面粗框。 */
@Composable
internal fun NowPlayingBarsGlyph(color: Color, box: Dp = 14.dp) {
    Canvas(Modifier.size(box)) {
        val barWidth = size.width * 0.17f
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
        val heights = floatArrayOf(0.52f, 0.88f, 0.66f)
        val xs = floatArrayOf(0.14f, 0.415f, 0.69f)
        for (i in 0 until 3) {
            val h = size.height * heights[i]
            drawRoundRect(
                color = color,
                topLeft = Offset(size.width * xs[i], size.height * 0.90f - h),
                size = Size(barWidth, h),
                cornerRadius = radius,
            )
        }
    }
}

@Composable
private fun CatalogAlbum(
    album: ArtistAlbum,
    deps: ArtistScreenDeps,
    palette: ArtworkPalette,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier,
    glass: HostGlassScope? = null,
) {
    val cardInteraction = remember { MutableInteractionSource() }
    val hovered by cardInteraction.collectIsHoveredAsState()
    val playInteraction = remember { MutableInteractionSource() }
    val playHovered by playInteraction.collectIsHoveredAsState()
    val coverScale by animateFloatAsState(
        targetValue = if (hovered) 1.022f else 1f,
        animationSpec = spring(stiffness = 420f, dampingRatio = 0.78f),
        label = "album-scale",
    )
    val playAlpha by animateFloatAsState(
        targetValue = if (hovered) 1f else 0f,
        animationSpec = tween(160),
        label = "album-play-alpha",
    )
    Column(
        modifier
            .hoverable(cardInteraction)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(interactionSource = cardInteraction, indication = null, role = Role.Button, onClick = onOpen),
    ) {
        Box(
            Modifier.fillMaxWidth()
                .aspectRatio(1f)
                .graphicsLayer {
                    scaleX = coverScale
                    scaleY = coverScale
                },
        ) {
            CatalogCover(album.coverTrackId, deps, palette, Modifier.fillMaxSize(), radius = 10)
            if (playAlpha > 0.01f) {
                Box(
                    Modifier.fillMaxSize()
                        .clip(RoundedCornerShape(10.dp))
                        .graphicsLayer { alpha = playAlpha }
                        .background(Color.Black.copy(alpha = 0.14f)),
                )
                Box(
                    Modifier.align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .size(36.dp)
                        .graphicsLayer { alpha = playAlpha }
                        .clip(CircleShape)
                        .background(
                            if (playHovered) palette.accent
                            else Color(0xFF1A1B1E).copy(alpha = 0.72f),
                        )
                        .hoverable(playInteraction)
                        .pointerHoverIcon(PointerIcon.Hand)
                        .semantics { contentDescription = "播放专辑" }
                        .clickable(interactionSource = playInteraction, indication = null, role = Role.Button, onClick = onPlay),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.offset(x = 1.dp)) {
                        PlayGlyph(if (playHovered) heroPrimaryContentColor(palette.accent) else Color.White, 14.dp)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        SaltText(
            album.title,
            size = 13.5.sp,
            weight = FontWeight.Medium,
            color = palette.onBackdrop,
            maxLines = 2,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(3.dp))
        SaltText(
            buildList {
                if (album.year > 0) add(album.year.toString())
                add("${album.trackCount} 首")
            }.joinToString(" · "),
            size = 12.sp,
            color = palette.onBackdrop.copy(alpha = 0.56f),
            tabularNums = true,
        )
    }
}

@Composable
internal fun CatalogCover(
    trackId: String,
    deps: ArtistScreenDeps,
    palette: ArtworkPalette,
    modifier: Modifier,
    radius: Int,
    maxSide: Int = 640,
) {
    val cover = rememberLibraryCover(trackId, deps, maxSide)
    val shape = RoundedCornerShape(radius.dp)
    Box(
        modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.055f))
            .border(0.5.dp, Color.White.copy(alpha = 0.11f), shape),
        contentAlignment = Alignment.Center,
    ) {
        if (cover != null) {
            Image(cover.image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            PlayGlyph(palette.onBackdrop.copy(alpha = 0.22f), 14.dp)
        }
    }
}

@Composable
internal fun rememberLibraryCover(trackId: String, deps: ArtistScreenDeps, maxSide: Int = 320, hero: Boolean = false): Artwork? {
    if (trackId.isBlank()) return null
    val request = remember(deps.artwork, trackId, maxSide, hero, deps.artwork.coverGeneration) {
        deps.artwork.acquireCover(trackId, maxSide, hero)
    }
    return request.state.value
}

@Composable
internal fun rememberDirectoryCover(path: String?, deps: ArtistScreenDeps): Artwork? {
    val file = deps.artwork.directoryCoverFile(path) ?: return null
    val request = remember(deps.artwork, file, file.lastModified(), file.length(), deps.artwork.coverGeneration) {
        deps.artwork.acquireDirectoryCover(file)
    }
    return request.state.value
}

@Composable
private fun CatalogSectionTitle(title: String, count: String, palette: ArtworkPalette) {
    Row(Modifier.height(30.dp), verticalAlignment = Alignment.CenterVertically) {
        SaltText(
            title,
            size = 18.sp,
            weight = FontWeight.Bold,
            letterSpacing = (-0.2).sp,
            color = palette.onBackdrop,
        )
        if (count.isNotEmpty()) {
            Spacer(Modifier.width(9.dp))
            SaltText(count, size = 12.sp, color = palette.onBackdrop.copy(alpha = 0.52f), tabularNums = true)
        }
    }
}

@Composable
private fun CatalogShuffle(palette: ArtworkPalette, enabled: Boolean, onShuffle: () -> Unit, glass: HostGlassScope? = null) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val primaryContent = remember(palette.accent) { heroPrimaryContentColor(palette.accent) }
    val accentIcon = remember(palette.accent) { heroGlassIconColor(palette.accent) }
    val bg by animateColorAsState(
        targetValue = when {
            !enabled -> Color.White.copy(alpha = 0.045f)
            hovered -> palette.accent
            else -> ArtistGlassTokens.PillFill
        },
        animationSpec = tween(140),
        label = "shuffle-bg",
    )
    Box(
        Modifier.height(30.dp)
            .semantics { contentDescription = "随机播放" }
            .then(
                when {
                    glass != null -> Modifier.graphicsLayer { alpha = if (enabled) 1f else 0.45f }
                        .liquidGlass(
                            glass, CircleShape, hovered = hovered && enabled,
                            accent = if (hovered && enabled) palette.accent else null,
                            shadow = false, interactive = enabled,
                        )
                    else -> Modifier.clip(CircleShape).background(bg)
                },
            )
            .hoverable(interaction, enabled = enabled)
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, enabled = enabled, onClick = onShuffle),
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.padding(horizontal = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            ShuffleGlyph(
                when {
                    !enabled -> palette.onBackdrop.copy(alpha = 0.26f)
                    hovered -> primaryContent
                    else -> accentIcon
                },
                12.dp,
            )
            Spacer(Modifier.width(6.dp))
            SaltText(
                "随机播放",
                size = 12.sp,
                weight = FontWeight.Medium,
                color = when {
                    !enabled -> palette.onBackdrop.copy(alpha = 0.30f)
                    hovered -> primaryContent
                    else -> ArtistGlassTokens.RestingIcon
                },
            )
        }
    }
}

@Composable
internal fun CatalogSearch(
    query: String,
    palette: ArtworkPalette,
    onQueryChange: (String) -> Unit,
    glass: HostGlassScope? = null,
) {
    val focusRequester = remember { FocusRequester() }
    val shape = RoundedCornerShape(12.dp)
    LaunchedEffect(focusRequester) { focusRequester.requestFocus() }
    Row(
        Modifier.fillMaxWidth().height(38.dp)
            .then(
                if (glass != null) {
                    Modifier.liquidGlass(
                        glass,
                        shape,
                        tintOverride = Color(0xFF0E1017).copy(alpha = 0.24f),
                        shadow = false,
                        interactive = false,
                    )
                } else {
                    Modifier.clip(shape)
                        .background(palette.onBackdrop.copy(alpha = 0.06f))
                        .border(0.75.dp, palette.onBackdrop.copy(alpha = 0.12f), shape)
                },
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchGlyph(palette.onBackdrop.copy(alpha = 0.56f), 14.dp)
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(1f).focusRequester(focusRequester),
            singleLine = true,
            textStyle = TextStyle(fontFamily = hostFontFamily(), color = palette.onBackdrop, fontSize = 13.sp),
            cursorBrush = SolidColor(palette.accent),
            decorationBox = { inner ->
                if (query.isEmpty()) {
                    SaltText("搜索歌曲或专辑", size = 13.sp, color = palette.onBackdrop.copy(alpha = 0.46f))
                }
                inner()
            },
        )
        if (query.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            SaltText(
                "清除", size = 12.sp, weight = FontWeight.Medium, color = palette.onBackdrop.copy(alpha = 0.72f),
                modifier = Modifier.clip(RoundedCornerShape(6.dp))
                    .pointerHoverIcon(PointerIcon.Hand)
                    .clickable(role = Role.Button) { onQueryChange("") }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
    }
}
