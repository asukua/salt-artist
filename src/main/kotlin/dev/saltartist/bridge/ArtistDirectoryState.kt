package dev.saltartist.bridge

import androidx.compose.runtime.mutableStateOf
import dev.saltartist.PluginLog
import dev.saltartist.am.artistIdentityKey
import dev.saltartist.data.ArtistTrack
import dev.saltartist.data.splitArtistNames
import dev.saltartist.hook.HookTargets
import dev.saltartist.settings.ArtistDirectoryPreferences
import dev.saltartist.settings.ArtistDirectorySort
import java.lang.reflect.Modifier
import java.text.Collator
import java.util.Locale
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException

internal data class DirectoryArtist(val name: String, val coverPath: String? = null, val favorite: Boolean = false)
internal data class DirectoryStats(val tracks: Int = 0, val albums: Int = 0, val added: Long = 0, val coverId: String = "")

/** SPW 1.21 supplies the same wrapped Artist to the grid, its cover and the full repository flow. */
internal class NativeArtistRows(private val wrapperClass: String? = null) {
    // Resolve only after hook registration, on the first real row.
    private val getter by lazy {
        val type = wrapperClass?.let(HostReflection::classOrNull) ?: return@lazy null
        runCatching {
            type.getMethod("\u037F").also {
                require(!Modifier.isStatic(it.modifiers) && it.returnType.name == HookTargets.ARTIST_ENTITY)
            }
        }.getOrNull()
    }

    fun entity(row: Any?): Any? {
        if (wrapperClass == null) return row
        if (row?.javaClass?.name != wrapperClass) return null
        return HostReflection.invoke(row, getter)
    }

    fun names(rows: List<*>): List<String> = rows.map { row ->
        val artist = requireNotNull(entity(row))
        require(artist.javaClass.name == HookTargets.ARTIST_ENTITY)
        artist.javaClass.getMethod("getName").invoke(artist) as String
    }.filter(String::isNotBlank)
}

/** Read the native ready-state groups; never infer or overwrite the host artist list. */
internal class ArtistDirectoryState(
    private val log: PluginLog,
    private val rows: NativeArtistRows = NativeArtistRows(),
) {
    private val state = mutableStateOf<List<DirectoryArtist>?>(null)
    val artists: List<DirectoryArtist>? get() = state.value
    private var lastState: Any? = null
    private val failedState = mutableStateOf<Any?>(null)
    private val observed = mutableStateOf<StateFlow<*>?>(null)
    val flow: StateFlow<*>? get() = observed.value

    fun observe(value: Any?) {
        if (value is StateFlow<*>) observed.value = value
        else detach()
    }

    fun detach() { observed.value = null; reset() }

    fun isWaitingFor(ready: Any?, readyClass: String): Boolean =
        ready != null && ready.javaClass.name == readyClass && artists == null && failedState.value !== ready

    fun capture(ready: Any?) {
        if (ready == null || ready === lastState) return
        runCatching { directoryArtistsFromState(ready, rows) }.onSuccess {
            lastState = ready
            failedState.value = null
            state.value = it
            log.logOnce("directory-020-ready", "directory controls ready artists=${it.size}")
        }.onFailure { reset(); failedState.value = ready; log.logOnce("directory-020-state", "directory kept native UI: ${log.describe(it)}") }
    }

    suspend fun captureAsync(ready: Any?) {
        if (ready == null || ready === lastState) return
        try {
            val artists = withContext(Dispatchers.Default) { directoryArtistsFromState(ready, rows) }
            lastState = ready
            failedState.value = null
            state.value = artists
            log.logOnce("directory-020-ready", "directory controls ready artists=${artists.size}")
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) { reset(); failedState.value = ready; log.logOnce("directory-020-state", "directory kept native UI: ${log.describe(error)}") }
    }

    fun reset() { lastState = null; failedState.value = null; state.value = null }
}

internal fun directoryArtistsFromState(ready: Any, rows: NativeArtistRows = NativeArtistRows()): List<DirectoryArtist> {
    fun listFrom(target: Any): List<*> {
        // Kotlin data classes expose both getter and componentN with the same
        // return type. The verified ready state and group each own one List field.
        val field = target.javaClass.declaredFields.single {
            !Modifier.isStatic(it.modifiers) && it.type == List::class.java
        }.apply { isAccessible = true }
        return field.get(target) as List<*>
    }
    val groups = listFrom(ready)
    require(groups.size <= 100_000)
    val names = groups.flatMap { listFrom(checkNotNull(it)) }.map { row ->
        val artist = requireNotNull(rows.entity(row)) { "Missing artist entity" }
        val name = HostReflection.stringProperty(artist, "getName") ?: error("Missing artist name")
        DirectoryArtist(name, HostReflection.stringProperty(artist, "getCover"),
            runCatching { artist.javaClass.getMethod("isFavorite").invoke(artist) as? Boolean }.getOrNull() == true)
    }
    require(names.size <= 100_000 && names.map { it.name }.distinct().size == names.size)
    return names
}

internal fun directoryStatistics(tracks: List<ArtistTrack>): Map<String, DirectoryStats> {
    class Accumulator(
        val trackIds: HashSet<String> = HashSet(),
        val albums: HashSet<String> = HashSet(),
        var added: Long = 0L,
        var coverId: String = "",
    )
    val grouped = HashMap<String, Accumulator>()
    val seenKeys = HashSet<String>(6)
    for (track in tracks) {
        seenKeys.clear()
        if (track.artist.isNotBlank()) {
            seenKeys.add(artistIdentityKey(track.artist))
            for (part in splitArtistNames(track.artist)) {
                if (part.isNotBlank()) seenKeys.add(artistIdentityKey(part))
            }
        }
        if (track.albumArtist.isNotBlank()) {
            seenKeys.add(artistIdentityKey(track.albumArtist))
            for (part in splitArtistNames(track.albumArtist)) {
                if (part.isNotBlank()) seenKeys.add(artistIdentityKey(part))
            }
        }
        val albumKey = "${track.album}\u0000${track.albumArtist.ifBlank { track.artist }}"
        val addedTime = track.libraryAddedTime.coerceAtLeast(0L)
        for (nameKey in seenKeys) {
            val acc = grouped.getOrPut(nameKey) { Accumulator() }
            if (acc.trackIds.add(track.id)) {
                acc.albums.add(albumKey)
                if (addedTime > acc.added) acc.added = addedTime
                if (acc.coverId.isEmpty()) acc.coverId = track.id
            } else if (addedTime > acc.added) {
                acc.added = addedTime
            }
        }
    }
    return grouped.mapValues { (_, acc) ->
        DirectoryStats(acc.trackIds.size, acc.albums.size, acc.added, acc.coverId)
    }
}

internal fun orderDirectoryArtists(
    source: List<DirectoryArtist>, preferences: ArtistDirectoryPreferences,
    stats: Map<String, DirectoryStats>, favorites: Set<String>, favoritesFirst: Boolean, query: String,
): List<DirectoryArtist> {
    val favoriteKeys = favorites.mapTo(hashSetOf(), ::artistIdentityKey)
    val collator = Collator.getInstance(Locale.SIMPLIFIED_CHINESE)
    val needle = query.trim()
    data class SortEntry(
        val artist: DirectoryArtist,
        val key: String,
        val collation: java.text.CollationKey,
        val favorite: Boolean,
        val stat: DirectoryStats?,
    )
    val entries = source.mapNotNull { artist ->
        if (preferences.isHidden(artist.name) || (needle.isNotEmpty() && !artist.name.contains(needle, ignoreCase = true))) {
            return@mapNotNull null
        }
        val key = artistIdentityKey(artist.name)
        SortEntry(
            artist = artist,
            key = key,
            collation = collator.getCollationKey(artist.name),
            favorite = artist.favorite || key in favoriteKeys,
            stat = stats[key],
        )
    }
    val names = Comparator<SortEntry> { a, b -> a.collation.compareTo(b.collation) }
    val comparator = when (preferences.sort) {
        ArtistDirectorySort.NAME -> names
        ArtistDirectorySort.NAME_DESC -> names.reversed()
        ArtistDirectorySort.ADDED -> compareByDescending<SortEntry> { it.stat?.added ?: 0L }.then(names)
        ArtistDirectorySort.TRACKS -> compareByDescending<SortEntry> { it.stat?.tracks ?: 0 }.then(names)
        ArtistDirectorySort.ALBUMS -> compareByDescending<SortEntry> { it.stat?.albums ?: 0 }.then(names)
    }
    val finalComparator = if (favoritesFirst) compareBy<SortEntry> { !it.favorite }.then(comparator) else comparator
    return entries.sortedWith(finalComparator).map { it.artist }
}
