package dev.saltartist.ui

import kotlin.test.*

class ArtistHeroBlurTest {
    @Test fun beginsClearIncreasesContinuouslyAndCanBeDisabled() {
        assertEquals(0f, heroBlurProgress(0f, true))
        val samples = (0..100).map { heroBlurProgress(it / 100f, true) }
        assertTrue(samples.zipWithNext().all { (a, b) -> b >= a && b - a < 0.04f })
        assertEquals(1f, samples.last())
        assertEquals(0f, heroBlurProgress(0.9f, false))
    }
    @Test fun motionMeltsSlowlyAcrossMidScrollAndStopsWhenTitleExits() {
        assertEquals(0f, heroBlurProgress(0f, true))
        assertEquals(0f, heroBlurProgress(0.10f, true))
        assertEquals(1f, heroOpacity(0f))
        assertEquals(1f, heroOpacity(0.16f))
        assertTrue(heroBlurProgress(0.32f, true) in 0.35f..0.60f)
        assertEquals(1f, heroBlurProgress(0.56f, true))
        assertTrue(heroOpacity(0.45f) in 0.35f..0.65f)
        assertTrue(heroOpacity(0.68f) > 0f)
        assertEquals(0f, heroOpacity(HERO_VIDEO_STOP_PROGRESS))
        assertEquals(0f, heroOpacity(1f))
        assertEquals(0f, heroOpacity(1.5f))
        val levels = (0..100).map { heroOpacity(it / 100f) }
        assertTrue(levels.zipWithNext().all { (a, b) -> a >= b && a - b < 0.04f })
    }

    @Test fun titleHandoffFollowsTheDistanceFromTheListToTheToolbar() {
        for (height in listOf(370f, 480f, 622f, 900f)) {
            fun reveal(remaining: Float) = heroToolbarReveal(1f - remaining / height, height)
            assertEquals(0f, reveal(200f))
            assertEquals(0.5f, reveal(155f), 0.0001f)
            assertEquals(1f, reveal(110f))
            assertEquals(1f, heroControlsAlpha(1f - 120f / height, height))
            assertEquals(0.5f, heroControlsAlpha(1f - 62f / height, height), 0.0001f)
            assertEquals(0f, heroControlsAlpha(1f - 24f / height, height))
        }
    }

    @Test fun adjacentBakedImagesBlendWithoutStepsAndMissingBlurStaysUsable() {
        assertEquals(HeroBlurBlend(2, 3, 0.5f), heroBlurBlend(0.5f, 6))
        assertEquals(HeroBlurBlend(5, 5, 0f), heroBlurBlend(1f, 6))
        assertEquals(HeroBlurBlend(0, 0, 0f), heroBlurBlend(0.7f, 1))
    }
}
