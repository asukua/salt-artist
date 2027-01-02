package dev.saltartist.bridge

import androidx.compose.foundation.Indication
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composer
import androidx.compose.runtime.InternalComposeApi
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.currentComposer
import androidx.compose.ui.graphics.Color
import dev.saltartist.hook.HookTargets
import dev.saltartist.settings.DirectoryStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import java.lang.reflect.Method
import java.lang.reflect.Modifier

/** SaltTheme ABI shared by verified directory hosts; never mutate its global config. */
internal class ArtistDirectoryThemeBridge {
    private data class ThemeAccess(
        val configs: ProvidableCompositionLocal<Any>,
        val colors: ProvidableCompositionLocal<Any>,
        val isDark: Method,
        val lightColors: Method,
        val darkColors: Method,
        val background: Method,
        val copy: Method,
        val indication: Method?,
    )

    private var tintContract: String? = null
    private var tintMethod: Method? = null

    @OptIn(InternalComposeApi::class)
    @Composable
    fun navigationTint(targets: HookTargets.DirectoryTargets?): Color? {
        val tintClass = targets?.navigationTintClass ?: return null
        if (tintClass != tintContract) {
            tintContract = tintClass
            tintMethod = runCatching {
                Class.forName(tintClass).getMethod("\u037F", Composer::class.java).also {
                    require(Modifier.isStatic(it.modifiers) && it.returnType == Long::class.javaPrimitiveType)
                }
            }.getOrNull()
        }
        val tint = tintMethod ?: return null
        val composer = currentComposer
        return runCatching { Color((tint.invoke(null, composer) as Long).toULong()) }.getOrNull()
    }

    private data class AppConfigAccess(
        val instance: Any,
        val windowStyle: Method,
        val windowTransparent: Method?,
        val wallpaperPath: Method?,
    )

    private val appConfig by lazy {
        runCatching {
            val type = Class.forName("com.xuncorp.voxzen.util.AppConfig")
            AppConfigAccess(
                instance = type.getField("INSTANCE").get(null),
                windowStyle = type.getMethod("getSpwWindowStyle"),
                windowTransparent = runCatching {
                    type.getMethod("getSpwWindowStyleTransparent").takeIf { it.returnType == Boolean::class.javaPrimitiveType }
                }.getOrNull(),
                wallpaperPath = runCatching {
                    type.getMethod("getWallpaperFilePath").takeIf { it.returnType == String::class.java }
                }.getOrNull(),
            )
        }.getOrNull()
    }

    fun windowStyle(): DirectoryStyle? = runCatching {
        val access = appConfig ?: return null
        directoryHostStyle((access.windowStyle.invoke(access.instance) as Enum<*>).name)
    }.getOrNull()

    fun windowStyleTransparent(): Boolean = runCatching {
        val access = appConfig ?: return false
        access.windowTransparent?.invoke(access.instance) as? Boolean ?: false
    }.getOrDefault(false)

    fun wallpaperFilePath(): String = runCatching {
        val access = appConfig ?: return ""
        (access.wallpaperPath?.invoke(access.instance) as? String).orEmpty()
    }.getOrDefault("")

    val configLocal: ProvidableCompositionLocal<Any> get() = theme.configs
    val colorsLocal: ProvidableCompositionLocal<Any> get() = theme.colors

    fun isDark(current: Any): Boolean = theme.isDark.invoke(current) as Boolean

    fun background(colors: Any, dark: Boolean): Color {
        val palette = (if (dark) theme.darkColors else theme.lightColors).invoke(colors)
        return Color((theme.background.invoke(palette) as Long).toULong())
    }

    fun configFor(current: Any, dark: Boolean): Any {
        val indication = theme.indication ?: return theme.copy.invoke(null, current, dark)
        return theme.copy.invoke(current, dark, indication.invoke(current))
    }

    private val theme: ThemeAccess by lazy {
        val namedTheme = HostReflection.classOrNull("com.moriafly.salt.ui.SaltThemeKt")
        val named = namedTheme != null
        val owner = namedTheme ?: Class.forName("androidx.compose.ui.\u02B6")
        val configs = owner.getMethod(if (named) "access\$getLocalSaltConfigs\$p" else "\u037F")
        val colors = owner.getMethod(if (named) "access\$getLocalSaltDynamicColors\$p" else "\u0528")
        val configType = Class.forName(if (named) "com.moriafly.salt.ui.SaltConfigs" else "androidx.compose.ui.\u02E4")
        val colorsType = Class.forName(if (named) "com.moriafly.salt.ui.SaltDynamicColors" else "androidx.compose.ui.\u02B4")
        require(listOf(configs, colors).all { Modifier.isStatic(it.modifiers) &&
            ProvidableCompositionLocal::class.java.isAssignableFrom(it.returnType) })
        val booleanType = Boolean::class.javaPrimitiveType
        val isDark = configType.getMethod(if (named) "isDarkTheme" else "\u037F")
        val light = colorsType.getMethod(if (named) "getLight" else "\u037F")
        val dark = colorsType.getMethod(if (named) "getDark" else "\u0528")
        val background = light.returnType.getMethod(if (named) "getBackground-0d7_KjU" else "\u052A")
        require(isDark.returnType == booleanType && light.returnType == dark.returnType &&
            background.returnType == Long::class.javaPrimitiveType)
        val indication = if (named) configType.getMethod("getIndication") else null
        val copy = if (named) configType.getMethod("copy", booleanType, Indication::class.java)
            else configType.getMethod("\u037F", configType, booleanType)
        require(Modifier.isStatic(copy.modifiers) == !named && copy.returnType == configType)
        require(indication == null || indication.returnType == Indication::class.java)
        @Suppress("UNCHECKED_CAST")
        ThemeAccess(configs.invoke(null) as ProvidableCompositionLocal<Any>,
            colors.invoke(null) as ProvidableCompositionLocal<Any>, isDark, light, dark, background, copy, indication)
    }
}

internal fun directoryHostStyle(name: String): DirectoryStyle? = when (name) {
    "None" -> DirectoryStyle.CLASSIC
    "WindowsAcrylic" -> DirectoryStyle.ACRYLIC
    "WindowsMica" -> DirectoryStyle.MICA
    "WindowsMicaAlt" -> DirectoryStyle.MICA_ALT
    else -> null
}

/** The same unfiltered Artist flow consumed by the native directory ViewModel. */
internal suspend fun nativeLibraryArtistNames(
    targets: HookTargets.DirectoryTargets,
    rows: NativeArtistRows,
): List<String> = withTimeout(8_000L) {
    val type = Class.forName(targets.artistRepositoryClass)
    val getter = type.getMethod("\u0528")
    val repository = if (Modifier.isStatic(getter.modifiers)) null else {
        val companion = type.fields.single { Modifier.isStatic(it.modifiers) && it.type.name == "${type.name}\$\u037F" }.get(null)
        companion.javaClass.getMethod("\u037F").invoke(companion)
    }
    val flow = getter.invoke(repository) as? Flow<*> ?: error("Artist flow unavailable")
    val artists = flow.first() as? List<*> ?: error("Artist flow returned no list")
    rows.names(artists)
}
