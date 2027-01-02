package dev.saltartist.ui

import androidx.compose.foundation.Indication
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composer
import androidx.compose.runtime.InternalComposeApi
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.currentComposer
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import dev.saltartist.bridge.ArtistDirectoryThemeBridge
import dev.saltartist.bridge.HostTypography
import dev.saltartist.bridge.NavigationBridge
import dev.saltartist.PluginLog
import dev.saltartist.hook.HookTargets
import dev.saltartist.settings.DirectoryBackgroundMode
import dev.saltartist.settings.DirectoryStyle
import dev.saltartist.settings.directoryUsesHostBackdrop
import java.lang.reflect.Proxy
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

@OptIn(ExperimentalComposeUiApi::class)
class HostNavigationTintRuntimeTest {
    private val latestTheme = System.getProperty("host.version") in setOf("1.20.0", "1.21.0")
    private val directoryTargets = requireNotNull(HookTargets.forHost(System.getProperty("host.version", "1.19.3"))?.directory)
    private val tintType = Class.forName(requireNotNull(directoryTargets.navigationTintClass))
    private val configType = Class.forName(if (latestTheme) "com.moriafly.salt.ui.SaltConfigs" else "androidx.compose.ui.\u02E4")
    private val expectedArchive = File(System.getProperty("host.archive")).canonicalFile

    private fun assertFromHost(type: Class<*>) {
        assertEquals(expectedArchive, File(type.protectionDomain.codeSource.location.toURI()).canonicalFile)
    }

    private fun config(dark: Boolean): Any {
        val indication = Proxy.newProxyInstance(Indication::class.java.classLoader, arrayOf(Indication::class.java)) { _, _, _ -> null }
        return configType.getConstructor(Boolean::class.javaPrimitiveType, Indication::class.java).newInstance(dark, indication)
    }

    @OptIn(InternalComposeApi::class)
    @Composable
    private fun hostNavigationBackground() {
        val method = remember {
            tintType.getMethod("\u037F", Float::class.javaPrimitiveType,
                Float::class.javaPrimitiveType, Boolean::class.javaPrimitiveType, Modifier::class.java,
                Composer::class.java, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
        }
        method.invoke(null, 0f, 0f, true, Modifier, currentComposer, 0, 0)
    }

    @Test fun realHostNavigationTintRestoresBothThemes() {
        assertFromHost(tintType)
        assertFromHost(configType)
        val theme = ArtistDirectoryThemeBridge()
        val local = theme.configLocal
        for ((dark, expected) in listOf(false to Color(0x64FFFFFF), true to Color(0x1E3A3A3A))) for (preserve in listOf(false, true)) for (style in DirectoryStyle.entries) {
            val config = config(dark)
            val useBackdrop = directoryUsesHostBackdrop(DirectoryBackgroundMode.SYSTEM, style)
            val scene = ImageComposeScene(120, 100) {
                CompositionLocalProvider(local provides config) {
                    val tint = theme.navigationTint(directoryTargets) ?: Color.Transparent
                    val hostSurface = theme.background(theme.colorsLocal.current, dark)
                    val base = if (style == DirectoryStyle.CLASSIC) {
                        if (hostSurface.alpha >= 0.99f) hostSurface else if (dark) Color(0xFF202020) else Color(0xFFF3F3F3)
                    } else Color(0xFF8FB1DA)
                    val classicSurface = tint.compositeOver(base)
                    // Classic mode in SPW 1.21.0 draws directly on VoxzenWindow's root canvas without an Offscreen layer.
                    Box(Modifier.fillMaxSize().background(base)) {
                        val container = if (useBackdrop) {
                            Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        } else Modifier.fillMaxSize()
                        Box(container) {
                            if (preserve) hostNavigationBackground()
                            else Box(Modifier.fillMaxSize().background(expected))
                            Box(Modifier.fillMaxSize().padding(top = 40.dp)) {
                                Box(Modifier.fillMaxSize().background(Color.Red))
                                Box(Modifier.fillMaxSize().directoryBackdrop(
                                    useBackdrop, classicSurface, if (useBackdrop) tint else Color.Transparent))
                            }
                        }
                    }
                }
            }
            try {
                scene.render(System.nanoTime()).use { image ->
                    val bitmap = image.encodeToData(EncodedImageFormat.PNG)!!.use { ImageIO.read(it.bytes.inputStream()) }
                    assertEquals(bitmap.getRGB(80, 20), bitmap.getRGB(80, 80), "Real host tint mismatch, dark=$dark preserve=$preserve style=$style")
                }
            } finally { scene.close() }
        }
    }

    @Test fun realHostColorsAndFontFollowCompositionLocals() {
        val textType = Class.forName(if (latestTheme) "com.moriafly.salt.ui.ContentStyleKt" else "androidx.compose.ui.\u10C7")
        assertFromHost(textType)
        @Suppress("UNCHECKED_CAST")
        val textLocal = textType.getMethod(if (latestTheme) "getLocalTextStyle" else "\u0528")
            .invoke(null) as ProvidableCompositionLocal<TextStyle>
        assertSame(textLocal, HostTypography.textStyleLocal)
        val theme = ArtistDirectoryThemeBridge()
        val originalConfig = config(false)
        val dark = mutableStateOf(false)
        val scene = ImageComposeScene(16, 16) {
            val currentDark = dark.value
            val config = remember(currentDark) { theme.configFor(originalConfig, currentDark) }
            val font = if (currentDark) FontFamily.Monospace else FontFamily.Serif
            CompositionLocalProvider(theme.configLocal provides config, textLocal provides TextStyle(fontFamily = font)) {
                assertEquals(currentDark, theme.isDark(theme.configLocal.current))
                assertFalse(theme.isDark(originalConfig))
                assertEquals(font, hostFontFamily())
                val backdrop = theme.background(theme.colorsLocal.current, currentDark)
                Box(Modifier.fillMaxSize().background(backdrop))
            }
        }
        try {
            fun renderPixel(time: Long): Int = scene.render(time).use { image ->
                image.encodeToData(EncodedImageFormat.PNG)!!.use { ImageIO.read(it.bytes.inputStream()).getRGB(8, 8) }
            }
            val lightPixel = renderPixel(1_000_000_000L)
            dark.value = true
            Snapshot.sendApplyNotifications()
            assertNotEquals(lightPixel, renderPixel(1_016_666_667L))
        } finally { scene.close() }
    }

    @Test fun realNavigatorBackStackIsObserved() {
        val artist = Class.forName("com.xuncorp.voxzen.ui.navigation.ScreenRoute\$Artist").getField("INSTANCE").get(null)
        val track = Class.forName("com.xuncorp.voxzen.ui.navigation.ScreenRoute\$Track").getField("INSTANCE").get(null)
        val stackType = Class.forName("androidx.navigation3.runtime.NavBackStack")
        @Suppress("UNCHECKED_CAST")
        val stack = stackType.getConstructor().newInstance() as MutableList<Any>
        stack.add(artist)
        val sheetType = Class.forName("com.xuncorp.voxzen.ui.component.PlayerSheetState")
        val sheetConstructor = sheetType.constructors.single()
        val innerType = sheetConstructor.parameterTypes.single()
        val sheetValueType = innerType.constructors.single { it.parameterCount == 4 }.parameterTypes.first()
        val inner = innerType.getConstructor(sheetValueType, Density::class.java,
            AnimationSpec::class.java, Function1::class.java).newInstance(sheetValueType.enumConstants.first(),
            Density(1f), spring<Float>(), { _: Any -> true })
        val sheet = sheetConstructor.newInstance(inner)
        val navigatorType = Class.forName("com.xuncorp.voxzen.ui.navigation.Navigator")
        val navigator = navigatorType.constructors.single().newInstance(artist, setOf(artist, track), stack, sheet)
        val bridge = NavigationBridge(PluginLog(null))
        val active = derivedStateOf { bridge.isArtistDirectoryCurrent(navigator) }
        assertTrue(active.value)
        stack.add(track)
        assertFalse(active.value)
        stack.removeAt(stack.lastIndex)
        assertTrue(active.value)
    }

    @Test fun realHostTransitionHasNoBackgroundBoxOnExit() {
        val theme = ArtistDirectoryThemeBridge()
        val themeLocal = theme.configLocal
        val transitionLocalType = Class.forName("androidx.navigation3.ui.LocalNavAnimatedContentScopeKt")
        @Suppress("UNCHECKED_CAST")
        val transitionLocal = transitionLocalType.getMethod("getLocalNavAnimatedContentScope").invoke(null) as ProvidableCompositionLocal<Any>
        assertFromHost(transitionLocalType)
        val config = config(true)

        fun frames(pop: Boolean, fixed: Boolean, stepNanos: Long): List<Pair<Int, Int>> {
            val active = mutableStateOf(true)
            val scene = ImageComposeScene(120, 100) {
                CompositionLocalProvider(themeLocal provides config) {
                    val navigation = remember { NavigationBridge(PluginLog(null)) }
                    val hostTint = theme.navigationTint(directoryTargets) ?: Color.Transparent
                    Box(Modifier.fillMaxSize().background(Color(0xFF202020))) {
                        Box(Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
                            hostNavigationBackground()
                            AnimatedContent(active.value, modifier = Modifier.fillMaxSize().padding(top = 40.dp), transitionSpec = {
                                if (pop) fadeIn(spring(stiffness = 500f)) togetherWith
                                    (slideOutVertically(spring(stiffness = 500f)) { 150 } + fadeOut(spring(stiffness = 500f)))
                                else slideInVertically(spring(stiffness = 500f)) { 150 } togetherWith fadeOut(spring(stiffness = 500f))
                            }, label = "host-directory-navigation") { directory ->
                                val animatedScope = this
                                CompositionLocalProvider(transitionLocal provides animatedScope) {
                                    if (directory) {
                                        val fading = if (!active.value && fixed) navigation.isDirectoryExitFading() else false
                                        Box(Modifier.fillMaxSize()) {
                                            Box(Modifier.fillMaxSize().background(Color.Red))
                                            Box(Modifier.fillMaxSize().directoryBackdrop(true, Color.Black,
                                                directoryExitTint(active.value, fading, hostTint)))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            var time = 1_000_000_000L
            fun frame(): Pair<Int, Int> {
                Snapshot.sendApplyNotifications()
                time += stepNanos
                scene.render(time).use { image ->
                    return image.encodeToData(EncodedImageFormat.PNG)!!.use {
                        val bitmap = ImageIO.read(it.bytes.inputStream())
                        bitmap.getRGB(80, 20) to bitmap.getRGB(80, 80)
                    }
                }
            }
            return try {
                repeat(4) { frame() }
                active.value = false
                List(50) { frame() }
            } finally { scene.close() }
        }
        for (pop in listOf(false, true)) for (step in listOf(8_333_333L, 16_666_667L, 33_333_333L)) {
            assertTrue(frames(pop, false, step).any { it.first != it.second }, "Original box not reproduced")
            val actual = frames(pop, true, step)
            assertTrue(actual.all { it.first == it.second }, "Background changed: pop=$pop step=$step frames=$actual")
        }
    }
}
