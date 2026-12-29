package dev.saltartist.bridge

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composer
import androidx.compose.runtime.InternalComposeApi
import androidx.compose.runtime.currentComposer
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.saltartist.PluginLog
import dev.saltartist.data.ArtistTrack
import dev.saltartist.hook.HookTargets.NativeTrackProfile
import java.lang.reflect.Constructor
import java.lang.reflect.Method
import java.lang.reflect.Modifier as JavaModifier

/**
 * The host TrackLazyColumn provides native selection, playback and popup handling.
 * Resolve its versioned contract only after page hooks exist.
 */
internal class NativeTrackListBridge(private val log: PluginLog, private val profile: NativeTrackProfile?) {
    private data class Target(
        val renderer: String,
        val group: String,
        val state: String,
        val groupKey: String,
        val rowConfig: String,
        val columns: String,
    )

    private data class Access(
        val render: Method,
        val trackType: Class<*>,
        val group: Constructor<*>,
        val noGroup: Any,
        val display: List<Method>,
        val locals: List<NativeTrackContext.Local>,
    )

    private val access: Access? by lazy {
        val verifiedProfile = profile ?: return@lazy null
        runCatching { inspect(verifiedProfile) }.getOrElse {
            log.logOnce("native-track-list-contract", "native song list unavailable: ${log.describe(it)}")
            null
        }
    }

    /** No host composable is entered while validating data or the live theme. */
    @OptIn(InternalComposeApi::class)
    @Composable
    fun hasHostContext(): Boolean {
        val current = access ?: return false
        val composer = currentComposer
        return current.locals.all { it.isAvailable(composer) }
    }

    fun prepare(tracks: List<ArtistTrack>, originals: Map<String, Any>): Prepared? {
        val current = access ?: return null
        return runCatching {
            val selected = matchingNativeTracks(tracks, originals, current.trackType) { track, native ->
                val values = current.display.map { it.invoke(native) }
                values == listOf(track.id, track.title, track.artist, track.album, track.albumArtist, track.durationMs)
            } ?: return null
            Prepared(current.render, listOf(current.group.newInstance(current.noGroup, selected)))
        }.getOrElse {
            log.logOnce("native-track-list-data", "native song list kept plugin display: ${log.describe(it)}")
            null
        }
    }

    internal class Prepared internal constructor(private val render: Method, private val groups: List<Any>) {
        @OptIn(InternalComposeApi::class)
        @Composable
        fun Content(modifier: Modifier = Modifier) {
            // Never catch an exception and compose a fallback in this Composer:
            // a native renderer may already have opened groups. All optional
            // compatibility decisions happen before this invocation.
            render.invoke(null, groups, modifier, null, false, false, false, null, null, null, null,
                PaddingValues(bottom = 112.dp), currentComposer, 0, 0, DEFAULTS)
        }
    }

    private fun inspect(profile: NativeTrackProfile): Access {
        val target = when (profile) {
            NativeTrackProfile.SPW_1_19_3 -> Target("\u05EA", "\u06CB", "\u049B", "\u03D3", "\u0936", "\u071A")
            NativeTrackProfile.SPW_1_20_0 -> Target("\u0919", "\u0455", "\u0281", "\u09A2", "\u0681", "\u0D2D")
            NativeTrackProfile.SPW_1_21_0 -> Target("\u0A28", "\u0E99", "\u0C8F", "\u10B9", "\u03DB", "\u0168")
        }
        val ui = NativeTrackContext::ui
        val listType = ui(target.renderer)
        val groupType = ui(target.group)
        val noGroupType = ui("${target.groupKey}\$\u0528")
        val trackType = NativeTrackContext.type(NativeTrackContext.TRACK)
        val render = listType.getDeclaredMethod("\u037F", List::class.java, Modifier::class.java,
            ui(target.state), Boolean::class.javaPrimitiveType, Boolean::class.javaPrimitiveType,
            Boolean::class.javaPrimitiveType, ui(target.rowConfig), Function2::class.java, ui(target.columns),
            ui(profile.menuOptions), PaddingValues::class.java, Composer::class.java,
            Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
        require(JavaModifier.isPublic(render.modifiers) && JavaModifier.isStatic(render.modifiers) &&
            render.returnType == Void.TYPE)
        val group = groupType.getConstructor(Any::class.java, List::class.java)
        val singleton = noGroupType.getField("\u037F")
        require(JavaModifier.isStatic(singleton.modifiers) && singleton.type == noGroupType &&
            ui(target.groupKey).isAssignableFrom(noGroupType))
        val noGroup = checkNotNull(singleton.get(null))
        val display = listOf("getId", "getTitle", "getArtist", "getAlbum", "getAlbumArtist", "getDuration")
            .mapIndexed { index, name ->
                trackType.getMethod(name).also {
                    require(!JavaModifier.isStatic(it.modifiers) && it.returnType ==
                        if (index == 5) Long::class.javaPrimitiveType else String::class.java)
                }
            }
        val locals = NativeTrackContext.locals(profile).toMutableList()
        profile.wallpaperGlass?.let { owner ->
            locals += NativeTrackContext.getter(ui(owner), "\u037F", "com.moriafly.salt.ui.material.GlassSource")
        }
        return Access(render, trackType, group, noGroup, display, locals)
    }

    private companion object {
        // Parameters 2..9 use native defaults; list, modifier and padding remain
        // explicit. Native defaults create remembered state and honor AppConfig.
        const val DEFAULTS = 1020
    }
}

/** Complete, ordered originals only; never replace edited display metadata. */
internal fun matchingNativeTracks(
    tracks: List<ArtistTrack>,
    originals: Map<String, Any>,
    type: Class<*>,
    matchesDisplay: (ArtistTrack, Any) -> Boolean,
): List<Any>? {
    if (tracks.isEmpty() || tracks.any { it.id.isBlank() } || tracks.map { it.id }.toSet().size != tracks.size) return null
    val result = ArrayList<Any>(tracks.size)
    for (track in tracks) {
        val original = originals[track.id] ?: return null
        if (!type.isInstance(original) || !matchesDisplay(track, original)) return null
        result += original
    }
    return result
}
