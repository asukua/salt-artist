package dev.saltartist.artwork

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import java.awt.image.BufferedImage
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PaletteExtractorTest {
    @Test
    fun preservesColorInMediumBrightLowerBandInsteadOfClippingToGray() {
        // All source channels exceed the previous per-channel ceiling. A bright
        // magenta upper area also makes accidental whole-photo sampling visible.
        val image = solidImage(0xFFDC80DC.toInt())
        for (y in 64 until image.height) {
            for (x in 0 until image.width) image.setRGB(x, y, 0xFFA0D2B9.toInt())
        }

        val palette = PaletteExtractor.extract(image)

        listOf(palette.backdrop, palette.backdropDeep).forEach { color ->
            assertTrue(color.green > color.blue && color.blue > color.red, "$color lost the lower band's green hue")
            assertTrue(color.green - color.red >= 0.02f, "$color collapsed to gray")
        }
    }

    @Test
    fun deepBackgroundIsDarkerThanBackdropForDifferentPhotoTones() {
        representativeTones.forEach { rgb ->
            val palette = PaletteExtractor.extract(solidImage(rgb))
            assertTrue(
                palette.backdropDeep.luminance() < palette.backdrop.luminance(),
                "Deep background should be darker for ${rgb.toUInt().toString(16)}",
            )
        }
    }

    @Test
    fun bodyAndSeventyPercentSecondaryTextMeetContrastOnDeepBackground() {
        representativeTones.forEach { rgb ->
            val palette = PaletteExtractor.extract(solidImage(rgb))
            val background = palette.backdropDeep
            val body = palette.onBackdrop
            val secondary = body.copy(alpha = 0.70f).compositeOver(background)

            assertTrue(contrast(body, background) >= 4.5f, "Body contrast failed for $background")
            assertTrue(contrast(secondary, background) >= 4.5f, "Secondary text contrast failed for $background")
        }
    }

    @Test
    fun fullyTransparentImageUsesFallbackPalette() {
        val transparentImage = BufferedImage(96, 96, BufferedImage.TYPE_INT_ARGB)
        assertEquals(ArtworkPalette.Fallback, PaletteExtractor.extract(transparentImage))
    }

    @Test
    fun extractsVibrantAccentFromChromaticLogoAndIgnoresWhiteLogo() {
        val orangeLogo = BufferedImage(96, 96, BufferedImage.TYPE_INT_ARGB).apply {
            for (y in 24 until 72) {
                for (x in 16 until 80) setRGB(x, y, 0xFFEB5D17.toInt())
            }
        }
        val orangeAccent = PaletteExtractor.extractLogoAccent(orangeLogo)
        assertTrue(orangeAccent != null, "Expected vibrant accent from orange logo")
        assertTrue(orangeAccent.red > orangeAccent.green && orangeAccent.green > orangeAccent.blue, "Expected warm orange hue, got $orangeAccent")

        val whiteLogo = BufferedImage(96, 96, BufferedImage.TYPE_INT_ARGB).apply {
            for (y in 24 until 72) {
                for (x in 16 until 80) setRGB(x, y, 0xFFFFFFFF.toInt())
            }
        }
        assertEquals(null, PaletteExtractor.extractLogoAccent(whiteLogo))
    }

    @Test
    fun heroButtonForegroundAndGlassIconColorsMaintainStrongContrast() {
        val accents = listOf(
            Color(0xFFEB5D17), // AC/DC orange
            Color(0xFFC8E4FF), // Adele sky blue
            Color(0xFFF5C531), // Nirvana yellow
            Color(0xFF2846B8), // Deep blue
            Color(0xFF7B2CBF), // Deep violet
        )
        val glass = Color(0xFF1E1E22)
        accents.forEach { accent ->
            val primaryIcon = heroPrimaryContentColor(accent)
            val glassIcon = heroGlassIconColor(accent)
            assertTrue(contrast(primaryIcon, accent) >= 4.5f, "Primary play icon contrast failed for $accent")
            assertTrue(contrast(glassIcon, glass) >= 4.5f, "Glass button icon contrast failed for $accent -> $glassIcon")
        }
    }

    private fun solidImage(rgb: Int): BufferedImage =
        BufferedImage(96, 96, BufferedImage.TYPE_INT_ARGB).apply {
            for (y in 0 until height) {
                for (x in 0 until width) setRGB(x, y, rgb)
            }
        }

    private fun contrast(foreground: Color, background: Color): Float {
        val first = foreground.luminance()
        val second = background.luminance()
        return (max(first, second) + 0.05f) / (min(first, second) + 0.05f)
    }

    private val representativeTones = listOf(
        0xFFA0D2B9.toInt(), // Green midtones from the reproduced gray-clipping case.
        0xFFDCAE9F.toInt(), // Warm photograph.
        0xFFAAB9DC.toInt(), // Cool photograph.
        0xFFBBBBBB.toInt(), // Gray lower edge.
        0xFFFFFFFF.toInt(), // Brightest lower edge exercises the contrast limit.
    )
}
