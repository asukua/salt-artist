package dev.saltartist.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.saltartist.artwork.ArtworkPalette
import dev.saltartist.artwork.heroGlassIconColor
import dev.saltartist.bridge.NativeTrackListBridge
import dev.saltartist.data.ArtistPageModel
import dev.saltartist.data.ArtistTrack
import dev.saltartist.data.formatDuration

/** Use the host's main song list, retaining edited metadata with a lazy table fallback. */
@Composable
internal fun ArtistAllSongsScreen(
    model: ArtistPageModel,
    deps: ArtistScreenDeps,
    palette: ArtworkPalette,
    currentTrackId: String,
    query: String,
    onQueryChange: (String) -> Unit,
    onPlayTrack: (ArtistTrack) -> Unit,
    searchActive: Boolean = false,
    listState: LazyListState = rememberLazyListState(),
) {
    val trimmed = query.trim()
    val tracks = remember(model.tracks, trimmed) { filterArtistSongs(model.tracks, trimmed) }
    val native = remember(deps) {
        NativeTrackListBridge(deps.log, deps.nativeTrackProfile)
    }
    val originals = deps.repository.nativeTracks
    val hostContext = native.hasHostContext()
    val nativeOnEntry = remember(native, model.name) { hostContext && originals.isNotEmpty() }
    val nativeList = remember(native, tracks, originals, hostContext, trimmed, nativeOnEntry) {
        if (nativeOnEntry && hostContext && trimmed.isBlank()) native.prepare(tracks, originals) else null
    }
    LaunchedEffect(model.name, trimmed) { listState.scrollToItem(0) }
    BoxWithConstraints(Modifier.fillMaxSize().background(palette.backdropDeep)) {
        val sidePadding = if (maxWidth < 560.dp) 20.dp else 36.dp
        val showArtist = maxWidth >= 740.dp
        val showAlbum = maxWidth >= 560.dp
        Box(
            Modifier.fillMaxSize().padding(horizontal = sidePadding).padding(top = 76.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(Modifier.widthIn(max = 1320.dp).fillMaxSize()) {
                SaltText("全部歌曲", Modifier.semantics { heading() }, size = 28.sp, weight = FontWeight.Bold, letterSpacing = (-0.3).sp, color = palette.onBackdrop)
                Spacer(Modifier.height(6.dp))
                SaltText(
                    "${model.name} · ${if (trimmed.isBlank()) model.trackCount else "${tracks.size}/${model.trackCount}"} 首歌曲",
                    size = 13.sp,
                    color = palette.onBackdrop.copy(alpha = 0.60f),
                    tabularNums = true,
                )
                Spacer(Modifier.height(18.dp))
                if (searchActive) {
                    CatalogSearch(query, palette, onQueryChange)
                    Spacer(Modifier.height(16.dp))
                }
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    if (nativeList != null) {
                        key(model.name, trimmed) { nativeList.Content(Modifier.fillMaxSize()) }
                    } else {
                        Column(Modifier.fillMaxSize().padding(end = 12.dp)) {
                            if (tracks.isNotEmpty()) SongTableHeading(palette, showArtist, showAlbum)
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(top = 4.dp, bottom = 116.dp),
                            ) {
                                if (tracks.isEmpty()) item(key = "empty") {
                                    SaltText(
                                        if (trimmed.isBlank()) "曲库中暂无该艺人的歌曲" else "没有匹配的歌曲",
                                        Modifier.padding(vertical = 24.dp),
                                        size = 13.5.sp,
                                        color = palette.onBackdrop.copy(alpha = 0.62f),
                                    )
                                }
                                items(tracks.size, key = { "song:$it:${tracks[it].id}" }, contentType = { "song" }) { index ->
                                    val track = tracks[index]
                                    TrackContextArea(track, deps, palette, { onPlayTrack(track) }) {
                                        SongTableRow(
                                            track, index + 1, deps, palette,
                                            currentTrackId.isNotBlank() && track.id == currentTrackId,
                                            showArtist, showAlbum,
                                        ) { onPlayTrack(track) }
                                    }
                                }
                            }
                        }
                        VerticalScrollbar(
                            rememberScrollbarAdapter(listState),
                            Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(top = 36.dp, bottom = 112.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SongTableHeading(palette: ArtworkPalette, showArtist: Boolean, showAlbum: Boolean) {
    Row(
        Modifier.fillMaxWidth().height(36.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = palette.onBackdrop.copy(alpha = 0.50f)
        SaltText("#", Modifier.width(36.dp), size = 12.sp, weight = FontWeight.Medium, color = color, tabularNums = true)
        SaltText("标题", Modifier.weight(1.7f), size = 12.sp, weight = FontWeight.Medium, color = color)
        if (showArtist) SaltText("艺术家", Modifier.weight(1f), size = 12.sp, weight = FontWeight.Medium, color = color)
        if (showAlbum) SaltText("专辑", Modifier.weight(1.2f), size = 12.sp, weight = FontWeight.Medium, color = color)
        SaltText("时长", Modifier.width(52.dp), size = 12.sp, weight = FontWeight.Medium, color = color, align = TextAlign.End)
    }
    Box(Modifier.fillMaxWidth().height(0.5.dp).background(palette.onBackdrop.copy(alpha = 0.09f)))
}

@Composable
private fun SongTableRow(
    track: ArtistTrack,
    index: Int,
    deps: ArtistScreenDeps,
    palette: ArtworkPalette,
    current: Boolean,
    showArtist: Boolean,
    showAlbum: Boolean,
    onPlay: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val activeAccent = remember(palette.accent) { heroGlassIconColor(palette.accent) }
    val foreground = if (current) activeAccent else palette.onBackdrop
    val rowBg by animateColorAsState(
        targetValue = when {
            hovered -> palette.onBackdrop.copy(alpha = 0.065f)
            current -> palette.onBackdrop.copy(alpha = 0.04f)
            else -> Color.Transparent
        },
        animationSpec = tween(140),
        label = "song-table-row-bg",
    )
    val overlayAlpha by animateFloatAsState(
        targetValue = if (hovered) 1f else 0f,
        animationSpec = tween(140),
        label = "song-table-overlay",
    )
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(rowBg)
            .hoverable(interaction)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onPlay)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SaltText(
            index.toString(),
            Modifier.width(36.dp),
            size = 12.sp,
            color = if (current) foreground else palette.onBackdrop.copy(alpha = 0.42f),
            tabularNums = true,
        )
        Row(Modifier.weight(1.7f).padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp)) {
                CatalogCover(track.id, deps, palette, Modifier.fillMaxSize(), radius = 7, maxSide = 128)
                if (current && overlayAlpha <= 0.05f) {
                    Box(
                        Modifier.fillMaxSize()
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color.Black.copy(alpha = 0.44f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        NowPlayingBarsGlyph(activeAccent, 15.dp)
                    }
                }
                if (overlayAlpha > 0.01f) {
                    Box(
                        Modifier.fillMaxSize()
                            .clip(RoundedCornerShape(7.dp))
                            .graphicsLayer { alpha = overlayAlpha }
                            .background(Color.Black.copy(alpha = 0.46f)),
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
                SaltText(track.title, size = 13.5.sp, color = foreground, weight = FontWeight.Medium)
                if (!showArtist || !showAlbum) {
                    Spacer(Modifier.height(2.dp))
                    SaltText(
                        listOfNotNull(
                            track.artist.takeIf { it.isNotBlank() },
                            track.album.takeIf { !showAlbum && it.isNotBlank() },
                        ).joinToString(" · "),
                        size = 12.sp,
                        color = palette.onBackdrop.copy(alpha = 0.56f),
                    )
                }
            }
        }
        if (showArtist) SaltText(
            track.artist,
            Modifier.weight(1f).padding(end = 16.dp),
            size = 12.5.sp,
            color = palette.onBackdrop.copy(alpha = 0.65f),
        )
        if (showAlbum) SaltText(
            track.album,
            Modifier.weight(1.2f).padding(end = 16.dp),
            size = 12.5.sp,
            color = palette.onBackdrop.copy(alpha = 0.65f),
        )
        SaltText(
            formatDuration(track.durationMs),
            Modifier.width(52.dp),
            size = 12.sp,
            color = palette.onBackdrop.copy(alpha = 0.50f),
            align = TextAlign.End,
            tabularNums = true,
        )
    }
}

internal fun filterArtistSongs(tracks: List<ArtistTrack>, query: String): List<ArtistTrack> =
    if (query.isBlank()) tracks else tracks.filter {
        it.title.contains(query, ignoreCase = true) || it.album.contains(query, ignoreCase = true)
    }
