package dev.saltartist.hook

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HookTargetsTest {
    @Test
    fun acceptsVerifiedHostVersions() {
        listOf("1.19.0", "1.19.1", "1.19.2", "1.19.3", "1.20.0", "1.21.0").forEach { version ->
            assertTrue(HookTargets.isCompatibleHost(version), version)
        }
    }

    @Test
    fun acceptsExistingHyphenatedVersionSuffixes() {
        listOf("1.19.0-Steam", "1.19.1-Steam", "1.19.1-dev-build", "1.19.2-Steam", "1.19.2-dev-build",
            "1.19.3-Steam", "1.20.0-Steam", "1.21.0-Steam").forEach { version ->
            assertTrue(HookTargets.isCompatibleHost(version), version)
            assertEquals(HookTargets.forHost(version.substringBefore('-')), HookTargets.forHost(version), version)
        }
    }

    @Test
    fun rejectsUnverifiedVersionsAndMalformedValues() {
        listOf(
            "1.18.9", "1.19.4", "1.20.1", "1.21.1", "2.0.0", "", "1.19", "1.19.2foo",
            "v1.19.2", " 1.19.2", "1.19.2 ",
        ).forEach { version ->
            assertFalse(HookTargets.isCompatibleHost(version), version)
            assertNull(HookTargets.forHost(version), version)
        }
    }

    @Test
    fun selectsVerifiedTargetsForEachHostVersion() {
        val oldHost = assertNotNull(HookTargets.forHost("1.19.0"))
        val currentHost = assertNotNull(HookTargets.forHost("1.19.2"))

        assertEquals("androidx.compose.ui.\u0137", oldHost.artistPageClass)
        assertEquals("androidx.compose.ui.\u0179", oldHost.artistViewModelClass)
        assertEquals("androidx.compose.ui.\u0219", oldHost.artistAvatarClass)
        assertEquals("androidx.compose.ui.\u03B8", currentHost.artistPageClass)
        assertEquals("androidx.compose.ui.\u10A9", currentHost.artistViewModelClass)
        assertEquals("androidx.compose.ui.\u0843", currentHost.artistAvatarClass)
        assertNotEquals(oldHost.artistPageClass, currentHost.artistPageClass)
        assertNotEquals(oldHost.artistViewModelClass, currentHost.artistViewModelClass)
        assertNotEquals(oldHost.artistAvatarClass, currentHost.artistAvatarClass)
        assertEquals(HookTargets.forHost("1.19.1"), currentHost)
    }

    @Test
    fun selectsNewHostTargetsIncludingEnhancedDirectory() {
        val targets = assertNotNull(HookTargets.forHost("1.19.3"))
        assertEquals("androidx.compose.ui.\u011A", targets.artistPageClass)
        assertEquals("androidx.compose.ui.\u0AA2", targets.artistViewModelClass)
        assertEquals("androidx.compose.ui.\u097E", targets.artistAvatarClass)
        val directory = assertNotNull(targets.directory)
        assertEquals("androidx.compose.ui.\u0998", directory.screenClass)
        assertEquals("androidx.compose.ui.\u0769", directory.itemClass)
        assertEquals("androidx.compose.ui.\u05E6", directory.viewModelClass)
        assertEquals("androidx.compose.ui.\u0C36\$\u0528", directory.readyStateClass)
        assertEquals("\u052A", directory.stateFlowMethod)
        assertEquals(HookTargets.NativeTrackProfile.SPW_1_19_3, targets.nativeTrackProfile)
    }

    @Test
    fun selectsUpdatedHooksAndNativeTrackProfileFor120() {
        val targets = assertNotNull(HookTargets.forHost("1.20.0"))
        assertEquals("androidx.compose.ui.\u021D", targets.artistPageClass)
        assertEquals(listOf(HookTargets.ARTIST_ROUTE_PARAM, "androidx.compose.ui.\u1027"), targets.artistPageParams)
        assertEquals("androidx.compose.ui.\u025F", targets.artistAvatarClass)
        assertEquals(HookTargets.NativeTrackProfile.SPW_1_20_0, targets.nativeTrackProfile)
        val directory = assertNotNull(targets.directory)
        assertEquals("androidx.compose.ui.\u0116", directory.screenClass)
        assertEquals("androidx.compose.ui.\u03A3", directory.itemClass)
        assertEquals("androidx.compose.ui.\u10B6", directory.viewModelClass)
        assertEquals("androidx.compose.ui.\u0258\$\u0528", directory.readyStateClass)
        assertEquals("\u052A", directory.stateFlowMethod)
        assertEquals("androidx.compose.ui.\u067A", directory.navigationTintClass)
        assertEquals(HookTargets.DIRECTORY_GRID_PARAMS.dropLast(1), directory.gridParams.dropLast(2))
        assertEquals(listOf("androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow",
            "kotlin.jvm.functions.Function1"), directory.gridParams.takeLast(2))
    }

    @Test
    fun selectsWrappedArtistsFor121Only() {
        val host = assertNotNull(HookTargets.forHost("1.21.0-Steam"))
        assertEquals("androidx.compose.ui.\u0B24", host.artistPageClass)
        assertEquals(listOf(HookTargets.ARTIST_ROUTE_PARAM, "androidx.compose.ui.\u0F00"), host.artistPageParams)
        assertEquals("androidx.compose.ui.\u054C", host.artistAvatarClass)
        assertEquals(listOf("com.xuncorp.voxzen.data.\u052B", "androidx.compose.ui.Modifier"), host.artistAvatarParams)
        assertEquals(HookTargets.NativeTrackProfile.SPW_1_21_0, host.nativeTrackProfile)
        val directory = assertNotNull(host.directory)
        assertEquals("androidx.compose.ui.\u022F", directory.screenClass)
        assertEquals("androidx.compose.ui.\u0844", directory.itemClass)
        assertEquals("androidx.compose.ui.\u01AA", directory.viewModelClass)
        assertEquals("androidx.compose.ui.\u0725\$\u0528", directory.readyStateClass)
        assertEquals("androidx.compose.ui.\u06C7", directory.artistRepositoryClass)
        assertEquals("androidx.compose.ui.\u06B7", directory.navigationTintClass)
        val previous = assertNotNull(HookTargets.forHost("1.20.0"))
        assertNull(previous.directory?.artistWrapperClass)
        assertEquals(previous.directory?.gridParams, directory.gridParams)
    }

    @Test
    fun unknownVersionRequiresAnIdenticalVerifiedArchive() {
        val hash = "75eb9f7185acbbb2302fbcf3356d70f08958a410d2eaf32443abedddafa0e9a0"
        assertEquals(HookTargets.forHost("1.19.3"), HookTargets.forHostOrIdenticalArchive("1.19.4-Steam") { hash })
        assertNull(HookTargets.forHostOrIdenticalArchive("1.19.4") { "different" })
        assertNull(HookTargets.forHostOrIdenticalArchive("1.19.4") { null })
        assertNull(HookTargets.forHostOrIdenticalArchive("invalid") { hash })
        assertEquals(HookTargets.forHost("1.19.3"), HookTargets.forHostOrIdenticalArchive("1.19.3") { error("unnecessary hash") })
        val hash120 = "b84d89e497ad379bdb4649b789cf384ced44cd3253cc69815239150f388fd9ac"
        assertEquals(HookTargets.forHost("1.20.0"), HookTargets.forHostOrIdenticalArchive("1.20.1") { hash120 })
        val hash121 = "a091b9f0abcb58b4a12cd4d86c459024c6eb9ad77328989b05163b4063a3e9d3"
        assertEquals(HookTargets.forHost("1.21.0"), HookTargets.forHostOrIdenticalArchive("1.21.1") { hash121 })
        assertNull(HookTargets.forHostOrIdenticalArchive("1.21.1") { "different" })
    }

    @Test
    fun usesTheMatchingViewModelInEachArtistPageSignature() {
        val route = "com.xuncorp.voxzen.ui.navigation.ScreenRoute\$ArtistContent"
        assertEquals(
            listOf(route, "androidx.compose.ui.\u0179"),
            assertNotNull(HookTargets.forHost("1.19.0")).artistPageParams,
        )
        listOf("1.19.1", "1.19.2").forEach { version ->
            assertEquals(
                listOf(route, "androidx.compose.ui.\u10A9"),
                assertNotNull(HookTargets.forHost(version)).artistPageParams,
                version,
            )
        }
        assertEquals(
            listOf("com.xuncorp.voxzen.data.entity.Artist", "androidx.compose.ui.Modifier"),
            assertNotNull(HookTargets.forHost("1.20.0")).artistAvatarParams,
        )
    }

    @Test
    fun directoryHooksAreEnabledOnlyForTheSeparatelyVerifiedHosts() {
        assertNull(assertNotNull(HookTargets.forHost("1.19.0")).directory)
        listOf("1.19.1-Steam", "1.19.2-Steam").forEach { version ->
            val directory = assertNotNull(assertNotNull(HookTargets.forHost(version)).directory)
            assertEquals("androidx.compose.ui.\u0417", directory.screenClass, version)
            assertEquals("androidx.compose.ui.\u10A5", directory.itemClass, version)
            assertEquals("\u052A", directory.stateFlowMethod)
        }
        assertEquals("kotlin.jvm.functions.Function1", HookTargets.DIRECTORY_GRID_PARAMS.last())
        assertEquals(11, HookTargets.DIRECTORY_GRID_PARAMS.size)
    }
}
