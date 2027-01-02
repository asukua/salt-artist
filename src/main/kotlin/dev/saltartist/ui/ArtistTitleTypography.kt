package dev.saltartist.ui

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import org.jetbrains.skia.FontMgr

/**
 * Hero names without an Apple Music or user-supplied logo.
 * Pure Latin names use Apple/Inter Display for editorial tightness, while CJK or
 * mixed-script names stay on a unified CJK-capable sans-serif to avoid mismatched
 * baselines and weights between Latin and CJK glyphs.
 */
@OptIn(ExperimentalTextApi::class)
internal object ArtistTitleTypography {
    val fontFamily: FontFamily by lazy {
        // Use SF Pro only when the host already has it; never bundle Apple fonts.
        val appleFamily = matchInstalledFamily(listOf("SF Pro Display", "SF Pro"))
        if (appleFamily != null) return@lazy appleFamily
        // Load through the plugin's class loader; the host context loader may not
        // see plugin resources. The OS supplies fallback glyphs for other scripts.
        runCatching {
            val bytes = checkNotNull(ArtistTitleTypography::class.java.classLoader
                .getResourceAsStream("fonts/InterDisplay-Bold.ttf")).use { it.readBytes() }
            FontFamily(Font("Inter Display Bold", bytes, FontWeight.Bold))
        }.getOrElse { FontFamily.SansSerif }
    }

    internal val uiFallbackFamily: FontFamily? by lazy {
        matchInstalledFamily(listOf(
            "PingFang SC",
            "MiSans",
            "HarmonyOS Sans SC",
            "Noto Sans CJK SC",
            "Source Han Sans SC",
            "Microsoft YaHei UI",
            "Segoe UI",
        ))
    }

    fun containsCjk(text: String): Boolean = text.any { ch ->
        ch in '\u3040'..'\u30ff' || // Hiragana & Katakana
            ch in '\u31f0'..'\u31ff' ||
            ch in '\u3400'..'\u9fff' || // CJK Unified Ideographs
            ch in '\uf900'..'\ufaff' ||
            ch in '\uac00'..'\ud7af' || // Hangul Syllables
            ch in '\u1100'..'\u11ff'
    }

    fun fontFamilyFor(text: String, hostFamily: FontFamily?): FontFamily =
        if (containsCjk(text)) hostFamily ?: uiFallbackFamily ?: FontFamily.SansSerif
        else fontFamily

    fun titleLetterSpacing(text: String, immersive: Boolean): TextUnit =
        if (containsCjk(text)) {
            if (immersive) 0.4.sp else 0.sp
        } else {
            if (immersive) (-1.1).sp else (-0.6).sp
        }

    private fun matchInstalledFamily(candidates: List<String>): FontFamily? = runCatching {
        candidates.firstOrNull { family ->
            FontMgr.default.matchFamily(family).use { it.count() > 0 }
        }?.let { FontFamily(it) }
    }.getOrNull()
}
