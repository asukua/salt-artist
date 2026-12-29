package dev.saltartist.hook

/**
 * 逐版核对字节码后登记的 Hook 目标。升级宿主不能只扩大版本范围：
 * 1.19.1 的旧混淆类仍存在，但已不再承担 1.19.0 的艺人页职责。
 * 核查依据与复核入口见 docs/host-compatibility.md。
 *
 * 这里只存类名字符串；注册 Hook 之前不得用反射预加载转换目标。
 */
object HookTargets {
    enum class NativeTrackProfile(
        val menu: String,
        val menuOptions: String,
        val wallpaperGlass: String? = null,
    ) {
        SPW_1_19_3("\u0E09", "\u066F"),
        SPW_1_20_0("\u057B", "\u017B", "\u0AA4"),
        SPW_1_21_0("\u0236", "\u10BF", "\u01E9"),
    }

    data class HostTargets(
        val artistPageClass: String,
        val artistViewModelClass: String,
        val artistAvatarClass: String,
        val directory: DirectoryTargets? = null,
        val nativeTrackProfile: NativeTrackProfile? = null,
    ) {
        val artistPageParams: List<String> = listOf(ARTIST_ROUTE_PARAM, artistViewModelClass)
        val artistAvatarParams: List<String> = listOf(
            directory?.artistWrapperClass ?: ARTIST_ENTITY,
            "androidx.compose.ui.Modifier",
        )
    }

    /** Optional directory hooks are verified independently from the artist detail page. */
    data class DirectoryTargets(
        val screenClass: String,
        val itemClass: String,
        val scaffoldClass: String = "androidx.compose.ui.\u0396",
        val scaffoldOptionsClass: String = "androidx.compose.ui.\u0585",
        val artistRepositoryClass: String = "androidx.compose.ui.\u04F0",
        val viewModelClass: String = "androidx.compose.ui.\u05E1",
        val readyStateClass: String = "androidx.compose.ui.\u04DB\$\u0528",
        val stateFlowMethod: String = "\u052A",
        val navigationTintClass: String? = null,
        val gridParams: List<String> = DIRECTORY_GRID_PARAMS,
        val artistWrapperClass: String? = null,
    )

    const val ARTIST_PAGE_METHOD = "\u037F"
    const val ARTIST_PAGE_CALLSITE =
        "com.xuncorp.voxzen.ui.navigation.ComposableSingletons\$AppNavigation_desktopKt"
    const val ARTIST_ROUTE_PARAM = "com.xuncorp.voxzen.ui.navigation.ScreenRoute\$ArtistContent"
    const val ARTIST_AVATAR_METHOD = "\u037F"
    const val ARTIST_ENTITY = "com.xuncorp.voxzen.data.entity.Artist"
    const val DIRECTORY_GRID_CLASS = "androidx.compose.foundation.lazy.grid.LazyGridDslKt"
    const val DIRECTORY_GRID_METHOD = "LazyVerticalGrid"
    val DIRECTORY_GRID_PARAMS = listOf(
        "androidx.compose.foundation.lazy.grid.GridCells",
        "androidx.compose.ui.Modifier",
        "androidx.compose.foundation.lazy.grid.LazyGridState",
        "androidx.compose.foundation.layout.PaddingValues",
        "boolean",
        "androidx.compose.foundation.layout.Arrangement\$Vertical",
        "androidx.compose.foundation.layout.Arrangement\$Horizontal",
        "androidx.compose.foundation.gestures.FlingBehavior",
        "boolean",
        "androidx.compose.foundation.OverscrollEffect",
        "kotlin.jvm.functions.Function1",
    )
    private val gridParamsWithCacheWindow = DIRECTORY_GRID_PARAMS.dropLast(1) + listOf(
        "androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow",
        DIRECTORY_GRID_PARAMS.last(),
    )

    // Unicode 转义固定码点，避免命令行编码或相似字形导致核对错误。
    private val verifiedHosts = mapOf(
        "1.19.0" to HostTargets(
            artistPageClass = "androidx.compose.ui.\u0137",
            artistViewModelClass = "androidx.compose.ui.\u0179",
            artistAvatarClass = "androidx.compose.ui.\u0219",
        ),
        "1.19.1" to HostTargets(
            artistPageClass = "androidx.compose.ui.\u03B8",
            artistViewModelClass = "androidx.compose.ui.\u10A9",
            artistAvatarClass = "androidx.compose.ui.\u0843",
            directory = DirectoryTargets(
                screenClass = "androidx.compose.ui.\u0417",
                itemClass = "androidx.compose.ui.\u10A5",
            ),
        ),
        "1.19.2" to HostTargets(
            artistPageClass = "androidx.compose.ui.\u03B8",
            artistViewModelClass = "androidx.compose.ui.\u10A9",
            artistAvatarClass = "androidx.compose.ui.\u0843",
            directory = DirectoryTargets(
                screenClass = "androidx.compose.ui.\u0417",
                itemClass = "androidx.compose.ui.\u10A5",
            ),
        ),
        "1.19.3" to HostTargets(
            artistPageClass = "androidx.compose.ui.\u011A",
            artistViewModelClass = "androidx.compose.ui.\u0AA2",
            artistAvatarClass = "androidx.compose.ui.\u097E",
            directory = DirectoryTargets(
                screenClass = "androidx.compose.ui.\u0998",
                itemClass = "androidx.compose.ui.\u0769",
                scaffoldClass = "androidx.compose.ui.\u0E16",
                scaffoldOptionsClass = "androidx.compose.ui.\u093D",
                artistRepositoryClass = "androidx.compose.ui.\u10B9",
                viewModelClass = "androidx.compose.ui.\u05E6",
                readyStateClass = "androidx.compose.ui.\u0C36\$\u0528",
                navigationTintClass = "androidx.compose.ui.\u06BA",
            ),
            nativeTrackProfile = NativeTrackProfile.SPW_1_19_3,
        ),
        "1.20.0" to HostTargets(
            artistPageClass = "androidx.compose.ui.\u021D",
            artistViewModelClass = "androidx.compose.ui.\u1027",
            artistAvatarClass = "androidx.compose.ui.\u025F",
            directory = DirectoryTargets(
                screenClass = "androidx.compose.ui.\u0116",
                itemClass = "androidx.compose.ui.\u03A3",
                scaffoldClass = "androidx.compose.ui.\u062B",
                scaffoldOptionsClass = "com.moriafly.salt.ui.screen.BasicScreenStyle",
                artistRepositoryClass = "androidx.compose.ui.\u068D",
                viewModelClass = "androidx.compose.ui.\u10B6",
                readyStateClass = "androidx.compose.ui.\u0258\$\u0528",
                navigationTintClass = "androidx.compose.ui.\u067A",
                gridParams = gridParamsWithCacheWindow,
            ),
            nativeTrackProfile = NativeTrackProfile.SPW_1_20_0,
        ),
        "1.21.0" to HostTargets(
            artistPageClass = "androidx.compose.ui.\u0B24",
            artistViewModelClass = "androidx.compose.ui.\u0F00",
            artistAvatarClass = "androidx.compose.ui.\u054C",
            directory = DirectoryTargets(
                screenClass = "androidx.compose.ui.\u022F",
                itemClass = "androidx.compose.ui.\u0844",
                scaffoldClass = "androidx.compose.ui.\u05E6",
                scaffoldOptionsClass = "com.moriafly.salt.ui.screen.BasicScreenStyle",
                artistRepositoryClass = "androidx.compose.ui.\u06C7",
                viewModelClass = "androidx.compose.ui.\u01AA",
                readyStateClass = "androidx.compose.ui.\u0725\$\u0528",
                navigationTintClass = "androidx.compose.ui.\u06B7",
                gridParams = gridParamsWithCacheWindow,
                artistWrapperClass = "com.xuncorp.voxzen.data.\u052B",
            ),
            nativeTrackProfile = NativeTrackProfile.SPW_1_21_0,
        ),
    )

    val supportedHostVersions: Set<String> get() = verifiedHosts.keys

    /** 保留宿主渠道/构建后缀的既有处理，未知版本保持原生页。 */
    fun forHost(version: String): HostTargets? = verifiedHosts[version.substringBefore('-')]

    /** Reuse a profile for an unknown version only when its entire archive is identical. */
    internal fun forHostOrIdenticalArchive(version: String, archiveSha256: () -> String?): HostTargets? {
        forHost(version)?.let { return it }
        if (!Regex("[0-9]+\\.[0-9]+\\.[0-9]+(?:-.+)?").matches(version)) return null
        return when (archiveSha256()) {
            "e616a7b0b297a5843695b4bfb5da9c1cc859a71682cc23674963a7b27b9032c1" -> verifiedHosts["1.19.2"]
            "75eb9f7185acbbb2302fbcf3356d70f08958a410d2eaf32443abedddafa0e9a0" -> verifiedHosts["1.19.3"]
            "b84d89e497ad379bdb4649b789cf384ced44cd3253cc69815239150f388fd9ac" -> verifiedHosts["1.20.0"]
            "a091b9f0abcb58b4a12cd4d86c459024c6eb9ad77328989b05163b4063a3e9d3" -> verifiedHosts["1.21.0"]
            else -> null
        }
    }

    fun isCompatibleHost(version: String): Boolean = forHost(version) != null
}
