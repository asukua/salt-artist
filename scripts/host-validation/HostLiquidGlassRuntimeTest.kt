package dev.saltartist.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.dp
import dev.saltartist.PluginLog
import dev.saltartist.artwork.Artwork
import dev.saltartist.artwork.ArtworkPalette
import dev.saltartist.bridge.HostGlassBridge
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Exercise the actual hero, live source, display settings and pointer input against local SPW. */
@OptIn(ExperimentalComposeUiApi::class)
class HostLiquidGlassRuntimeTest {
    @Test fun videoAdvancesUntilTheListReachesTheTopAndResumesOnReturn() {
        val scroll = mutableStateOf(0f)
        val frame = mutableStateOf(Color.Red)
        var starts = 0
        var stops = 0
        val scene = ImageComposeScene(800, 480) {
            val art = remember { Artwork(ImageBitmap(800, 400), ArtworkPalette.Fallback) }
            Box(Modifier.fillMaxSize().artistCatalogueBackdrop(art.palette, 480f, scroll)) {
                ArtistHeroBackdrop(art.palette, art, scroll, 480.dp, 480.dp, immersive = true) { modifier, _, _ ->
                    DisposableEffect(Unit) {
                        starts++
                        onDispose { stops++ }
                    }
                    Canvas(modifier) { drawRect(frame.value) }
                }
            }
        }
        var time = 0L
        fun sample(color: Color): Int {
            frame.value = color
            Snapshot.sendApplyNotifications()
            scene.render(++time * 16_666_667L).close()
            return scene.render(++time * 16_666_667L).use { image ->
                image.encodeToData(EncodedImageFormat.PNG)!!.use { ImageIO.read(it.bytes.inputStream()).getRGB(400, 28) }
            }
        }
        try {
            // Video keeps advancing through the slow mid-scroll melt while the artist title is visible.
            for (offset in listOf(0f, 100f, 190f, 270f, 336f, 210f)) {
                scroll.value = offset
                assertTrue(sample(Color.Red) != sample(Color.Blue), "Frame stopped prematurely at offset=$offset")
                assertEquals(1, starts)
                assertEquals(0, stops)
            }
            // Stops cleanly right as the artist title leaves the top edge (HERO_VIDEO_STOP_PROGRESS = 0.74f -> 355.2f).
            scroll.value = 356f
            assertEquals(sample(Color.Red), sample(Color.Blue))
            assertEquals(1, stops)
            // Resumes cleanly if the user scrolls back up.
            scroll.value = 220f
            assertTrue(sample(Color.Red) != sample(Color.Blue))
            assertEquals(2, starts)
        } finally { scene.close() }
        assertEquals(starts, stops)
    }

    @Test fun clearGlassPreservesDetailAndRespondsToHostChanges() {
        val log = PluginLog(null)
        val contract = assertNotNull(HostGlassBridge.contract(log))
        assertNotNull(contract.lens, "Refractive InteractiveLens must resolve against real SPW SaltUI")
        assertNotNull(contract.backdrop, "Refractive Backdrop must resolve against real SPW SaltUI")
        assertEquals(File(System.getProperty("host.archive")).canonicalFile,
            File(contract.glass.declaringClass.protectionDomain.codeSource.location.toURI()).canonicalFile)
        val local = contract.localGlassEffect as ProvidableCompositionLocal<Any?>
        val effect = mutableStateOf(contract.clearEffect)
        val scroll = mutableStateOf(0f)
        var scope: HostGlassScope? = null
        var plays = 0
        val scene = ImageComposeScene(800, 600) {
            CompositionLocalProvider(local provides effect.value) {
                val glass = rememberHostGlassScope(log)
                scope = glass
                Box(Modifier.fillMaxSize()) {
                    Canvas(Modifier.fillMaxSize().hostGlassSource(glass)) {
                        drawRect(Color(0xFF292A3D))
                        repeat(20) { x ->
                            drawRect(Color(0xFFF4D9AA), Offset(x * 40f, 0f), Size(20f, size.height))
                        }
                    }
                    if (glass != null) ArtistHeroGlassBand(glass, scroll, 600.dp, 460.dp)
                    WithHostDarkGlass(glass) {
                        ArtistHero("Salt Artist", "", ArtworkPalette.Fallback, null, null, scroll, true, 460.dp,
                            false, true, {}, { plays++ }, {}, glass)
                    }
                }
            }
        }
        var frame = 0L
        fun render(): ByteArray {
            Snapshot.sendApplyNotifications()
            repeat(3) { scene.render(++frame * 16_666_667L).close() }
            return scene.render(++frame * 16_666_667L).use { image ->
                image.encodeToData(EncodedImageFormat.PNG)!!.use { it.bytes }
            }
        }
        try {
            val clear = render()
            val original = assertNotNull(scope)
            assertNotNull(original.backdrop)
            val output = File(System.getProperty("glass.output"))
            output.parentFile.mkdirs()
            output.writeBytes(clear)
            val pixels = ImageIO.read(clear.inputStream())
            // The old 22 dp frosted strip washes out these alternating 20 px bars.
            fun red(x: Int, y: Int) = pixels.getRGB(x, y) shr 16 and 255
            assertTrue(abs(red(90, 490) - red(110, 490)) > 90)
            val play = Offset(400f, 405f)
            scene.sendPointerEvent(PointerEventType.Press, play, button = PointerButton.Primary)
            scene.sendPointerEvent(PointerEventType.Release, play, button = PointerButton.Primary)
            render()
            assertEquals(1, plays)
            scroll.value = 460f
            render()
            scroll.value = 0f
            effect.value = contract.solidEffect.getConstructor().newInstance()
            val solid = ImageIO.read(render().inputStream())
            assertNull(scope)
            assertEquals(solid.getRGB(90, 100), pixels.getRGB(90, 100))
            assertTrue((304..356).any { x -> pixels.getRGB(x, 394) != solid.getRGB(x, 394) })
            effect.value = contract.clearEffect
            render()
            assertNotNull(scope?.backdrop)
            val theme = assertNotNull(contract.themeConfigs)
            val indication = java.lang.reflect.Proxy.newProxyInstance(
                androidx.compose.foundation.Indication::class.java.classLoader,
                arrayOf(androidx.compose.foundation.Indication::class.java),
            ) { _, _, _ -> null }
            val lightConfig = Class.forName("com.moriafly.salt.ui.SaltConfigs")
                .getConstructor(Boolean::class.javaPrimitiveType, androidx.compose.foundation.Indication::class.java)
                .newInstance(false, indication)
            val converted = assertNotNull(theme.asDark(lightConfig))
            assertTrue(
                Class.forName("com.moriafly.salt.ui.SaltConfigs").getMethod("isDarkTheme").invoke(converted) == true,
                "Light host theme config must convert to dark for immersive artist glass",
            )
            assertSame(
                indication,
                Class.forName("com.moriafly.salt.ui.SaltConfigs").getMethod("getIndication").invoke(converted),
                "Host indication must be preserved when switching glass theme config",
            )
        } finally {
            scene.close()
        }
    }
}
