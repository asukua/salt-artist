package dev.saltartist.ui

/** Scroll fraction where the artist title leaves the top edge and the hero/video fully dissolves. */
internal const val HERO_VIDEO_STOP_PROGRESS = 0.74f

private fun smoothProgress(value: Float, start: Float, end: Float): Float {
    val t = ((value - start) / (end - start)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

// Match Apple Music's slow, continuous scroll melt: keep faces clear near the top,
// then progressively blur the full hero across mid-scroll before dissolving completely
// as the artist title scrolls off the top edge.
internal fun heroBlurProgress(scrollProgress: Float, enabled: Boolean): Float =
    if (enabled) smoothProgress(scrollProgress, 0.10f, 0.56f) else 0f

internal fun heroOpacity(scrollProgress: Float): Float =
    1f - smoothProgress(scrollProgress, 0.16f, HERO_VIDEO_STOP_PROGRESS)

// Reveal the compact toolbar title as the hero title scrolls up to the top bar.
internal fun heroToolbarReveal(scrollProgress: Float, heightDp: Float): Float =
    1f - smoothProgress((1f - scrollProgress) * heightDp, 118f, 192f)

// Keep hero controls visible as they travel up with the page, softening only right before exiting.
internal fun heroControlsAlpha(scrollProgress: Float, heightDp: Float): Float =
    smoothProgress((1f - scrollProgress) * heightDp, 32f, 92f)

internal data class HeroBlurBlend(val first: Int, val second: Int, val alpha: Float)
internal fun heroBlurBlend(progress: Float, imageCount: Int): HeroBlurBlend {
    val last = (imageCount - 1).coerceAtLeast(0)
    val position = progress.coerceIn(0f, 1f) * last
    val first = position.toInt().coerceIn(0, last)
    return HeroBlurBlend(first, (first + 1).coerceAtMost(last), position - first)
}
