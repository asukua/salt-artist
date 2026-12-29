package dev.saltartist.bridge

import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionLocal
import androidx.compose.runtime.InternalComposeApi
import dev.saltartist.hook.HookTargets.NativeTrackProfile
import java.lang.reflect.Modifier

internal object NativeTrackContext {
    const val TRACK = "com.xuncorp.voxzen.data.entity.Track"
    private const val SALT_UI = "com.moriafly.salt.ui"
    private const val OBFUSCATED_UI = "androidx.compose.ui"

    class Local(private val local: CompositionLocal<Any>, private val valueType: Class<*>) {
        // Missing default values can throw. No native composition group has opened yet.
        @OptIn(InternalComposeApi::class)
        fun isAvailable(composer: Composer): Boolean =
            runCatching { valueType.isInstance(composer.consume(local)) }.getOrDefault(false)
    }

    fun type(name: String): Class<*> = checkNotNull(HostReflection.classOrNull(name)) { "missing $name" }

    fun ui(suffix: String): Class<*> = type("$OBFUSCATED_UI.$suffix")

    fun getter(owner: Class<*>, methodName: String, valueType: String): Local {
        val getter = owner.getMethod(methodName)
        require(Modifier.isStatic(getter.modifiers) && CompositionLocal::class.java.isAssignableFrom(getter.returnType))
        @Suppress("UNCHECKED_CAST")
        return Local(getter.invoke(null) as CompositionLocal<Any>, type(valueType))
    }

    fun locals(profile: NativeTrackProfile): List<Local> {
        val theme = when (profile) {
            NativeTrackProfile.SPW_1_19_3 -> {
                val owner = ui("\u02B6")
                val getters = listOf("\u037F", "\u0528", "\u0529", "\u052A", "\u052B", "\u052C", "\u052D")
                val types = listOf("\u02E4", "\u02B4", "\u02B2", "\u02E1", "\u02EE", "\u07F4", "\u093D")
                getters.zip(types) { method, type -> getter(owner, method, "$OBFUSCATED_UI.$type") }
            }
            NativeTrackProfile.SPW_1_20_0, NativeTrackProfile.SPW_1_21_0 -> {
                val owner = type("$SALT_UI.SaltThemeKt")
                val types = listOf("SaltConfigs", "SaltDynamicColors", "SaltTextStyles", "SaltDimens", "SaltShapes", "SaltMaterial")
                types.map { getter(owner, "access\$getLocal${it}\$p", "$SALT_UI.$it") } + listOf(
                    getter(owner, "access\$getLocalBasicScreenStyle\$p", "$SALT_UI.screen.BasicScreenStyle"),
                    getter(type("$SALT_UI.material.GlassKt"), "getLocalGlassEffect", "$SALT_UI.material.GlassEffect"),
                )
            }
        }

        // The VM owner is exposed as a composable accessor. Read its actual Local without entering it.
        val ownerField = ui("\u052F").getDeclaredField("\u0529")
        require(Modifier.isStatic(ownerField.modifiers) && CompositionLocal::class.java.isAssignableFrom(ownerField.type))
        ownerField.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        val ownerLocal = Local(ownerField.get(null) as CompositionLocal<Any>, type("androidx.lifecycle.ViewModelStoreOwner"))
        return theme + listOf(
            getter(type("com.xuncorp.voxzen.ui.navigation.AppNavigationKt"), "getLocalNavigator",
                "com.xuncorp.voxzen.ui.navigation.Navigator"),
            getter(type("androidx.compose.ui.platform.CompositionLocalsKt"), "getLocalClipboard",
                "androidx.compose.ui.platform.Clipboard"),
            getter(ui("\u078C"), "\u037F", "androidx.savedstate.SavedStateRegistryOwner"),
            ownerLocal,
        )
    }
}
