package dev.saltartist.artwork

import dev.saltartist.PluginLog
import dev.saltartist.am.AmArtist
import dev.saltartist.am.AmArtistDetails
import dev.saltartist.am.AppleMusicCache
import dev.saltartist.am.AppleMusicCatalog
import dev.saltartist.am.ArtistIdentityPolicy
import dev.saltartist.am.ArtistLanguagePolicy
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CacheAutoPruneTest {
    @Test
    fun pruneRemovesOnlyExpiredCachesAndProtectsFreshAndUserFiles() {
        val dir = Files.createTempDirectory("salt-artist-prune-test").toFile()
        val now = 1_800_000_000_000L
        val maxAge = ArtworkStore.AUTO_CLEAR_CACHE_MAX_AGE_MS
        val expiredTime = now - maxAge - 60_000L
        val freshTime = now - 5L * 86_400_000L

        val appleDir = File(dir, "apple-music").apply { mkdirs() }
        val coversDir = File(dir, "library-covers").apply { mkdirs() }
        val userPhotosDir = File(dir, "artist-photos").apply { mkdirs() }

        val oldCover = File(coversDir, "old-96.png").apply { writeBytes(byteArrayOf(1, 2, 3)); setLastModified(expiredTime) }
        val freshCover = File(coversDir, "fresh-96.png").apply { writeBytes(byteArrayOf(4, 5, 6)); setLastModified(freshTime) }
        val oldHero = File(appleDir, "old-hero.jpg").apply { writeBytes(byteArrayOf(1, 2)); setLastModified(expiredTime) }
        val freshHero = File(appleDir, "fresh-hero.jpg").apply { writeBytes(byteArrayOf(3, 4)); setLastModified(freshTime) }
        val oldMotion = File(appleDir, "motion-abc.mp4").apply { writeBytes(byteArrayOf(1, 2, 3, 4)); setLastModified(expiredTime) }
        val freshMotion = File(appleDir, "motion-def.mp4").apply { writeBytes(byteArrayOf(5, 6, 7, 8)); setLastModified(freshTime) }
        val activePart = File(appleDir, "motion-ghi.part").apply { writeBytes(byteArrayOf(9)); setLastModified(expiredTime) }
        val userPhoto = File(userPhotosDir, "Adele.jpg").apply { writeBytes(byteArrayOf(7, 8, 9)); setLastModified(expiredTime) }
        val userProfiles = File(dir, "artist-profiles.ini").apply { writeText("[adele]\nname=Adele\n"); setLastModified(expiredTime) }

        val identity = ArtistIdentityPolicy(enabled = false)
        val policy = ArtistLanguagePolicy(showOtherLanguages = false)
        val oldMeta = AmArtist(
            "101", null, "bb", false, null, "bb", expiredTime,
            details = AmArtistDetails(biography = "过期艺人简介，应当被 30 天自动清理移除。", languageCode = "zh-Hans"),
            detailsFetchedAt = expiredTime, motionCheckedAt = expiredTime,
        )
        val freshMeta = AmArtist(
            "202", null, "bb", false, null, "bb", freshTime,
            details = AmArtistDetails(biography = "近期艺人简介，应当在 30 天自动清理中保留。", languageCode = "zh-Hans"),
            detailsFetchedAt = freshTime, motionCheckedAt = freshTime,
        )
        File(dir, "apple-music-cache.tsv").writeText(
            AppleMusicCache.encode(identity.artistCacheKey("OldArtist") + "|zh-Hans", oldMeta) + "\n" +
                AppleMusicCache.encode(identity.artistCacheKey("FreshArtist") + "|zh-Hans", freshMeta) + "\n",
        )

        val catalog = AppleMusicCatalog(dir, PluginLog(null), { error("Must stay offline") })
        val store = ArtworkStore(dir, PluginLog(null), catalog) { true }
        try {
            val removed = store.pruneExpiredCache(maxAgeMs = maxAge, now = now).get(5, TimeUnit.SECONDS)
            assertTrue(removed >= 4, "Expected expired cover, hero, motion and metadata entries to be removed, got $removed")
            assertFalse(oldCover.exists())
            assertFalse(oldHero.exists())
            assertFalse(oldMotion.exists())
            assertTrue(freshCover.exists())
            assertTrue(freshHero.exists())
            assertTrue(freshMotion.exists())
            assertTrue(activePart.exists(), "In-progress .part downloads must never be deleted")
            assertTrue(userPhoto.exists(), "User custom photos must never be deleted")
            assertTrue(userProfiles.exists(), "User artist profiles must never be deleted")
            assertNull(catalog.cached("OldArtist", policy, identity))
            assertNotNull(catalog.cached("FreshArtist", policy, identity))
        } finally {
            store.shutdown()
            dir.deleteRecursively()
        }
    }

    @Test
    fun motionCachePruneRespectsAgeAndPartFiles() {
        val dir = Files.createTempDirectory("salt-motion-prune-test").toFile()
        val appleDir = File(dir, "apple-music").apply { mkdirs() }
        val now = 1_800_000_000_000L
        val maxAge = ArtworkStore.AUTO_CLEAR_CACHE_MAX_AGE_MS
        val expired = File(appleDir, "motion-old.stream").apply { writeText("https://mvod.itunes.apple.com/a.m3u8"); setLastModified(now - maxAge - 1000L) }
        val fresh = File(appleDir, "motion-new.stream").apply { writeText("https://mvod.itunes.apple.com/b.m3u8"); setLastModified(now - 1000L) }
        val staging = File(appleDir, "motion-wip.part").apply { writeText("partial"); setLastModified(now - maxAge - 1000L) }
        val cache = MotionVideoCache(dir, PluginLog(null))
        try {
            assertEquals(1, cache.pruneExpired(maxAge, now))
            assertFalse(expired.exists())
            assertTrue(fresh.exists())
            assertTrue(staging.exists())
        } finally {
            cache.close()
            dir.deleteRecursively()
        }
    }
}
