package dev.saltartist.bridge

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composer
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.InternalComposeApi
import androidx.compose.runtime.currentComposer
import androidx.compose.ui.Modifier
import dev.saltartist.PluginLog
import dev.saltartist.hook.HookTargets.NativeTrackProfile
import java.lang.reflect.Constructor
import java.lang.reflect.Method
import java.lang.reflect.Modifier as JavaModifier

/**
 * The verified host TrackContextMenu for preview rows and the plugin fallback list.
 * The native TrackLazyColumn already owns its own context menu.
 */
internal class NativeTrackMenuBridge(private val log: PluginLog, private val profile: NativeTrackProfile?) {
    private data class AnchorAccess(val constructor: Constructor<*>, val bind: Method, val open: Method) {
        fun create(): Anchor {
            val instance = constructor.newInstance()
            return Anchor(instance, bind.invoke(null, Modifier, instance) as Modifier, open)
        }
    }

    internal data class Anchor(val instance: Any, val modifier: Modifier, val open: Method)

    private data class Access(
        val render: Method,
        val trackType: Class<*>,
        val state: Constructor<*>,
        val open: Method,
        val close: Method,
        val anchor: AnchorAccess?,
        val locals: List<NativeTrackContext.Local>,
    )

    private val access: Access? by lazy {
        val verifiedProfile = profile ?: return@lazy null
        runCatching { inspect(verifiedProfile) }.getOrElse {
            log.logOnce("native-track-menu-contract", "native song menu unavailable: ${log.describe(it)}")
            null
        }
    }

    /** Supply the original host Track; Workshop MediaItem does not carry its data. */
    fun prepare(rawTrack: Any): Handle? {
        val current = access ?: return null
        if (!current.trackType.isInstance(rawTrack)) return null
        return runCatching {
            Handle(current.render, current.state.newInstance(false), current.open, current.close,
                current.anchor?.create(), setOf(rawTrack), current.locals, log)
        }.getOrElse {
            log.logOnce("native-track-menu-state", "native song menu state unavailable: ${log.describe(it)}")
            null
        }
    }

    internal class Handle internal constructor(
        private val render: Method,
        private val state: Any,
        private val open: Method,
        private val close: Method,
        private val anchor: Anchor?,
        private val tracks: Set<Any>,
        private val locals: List<NativeTrackContext.Local>,
        private val log: PluginLog,
    ) {
        val anchorModifier: Modifier get() = anchor?.modifier ?: Modifier

        @Volatile
        private var contextReady = false

        /** Consume a secondary press only when the native menu can be opened. */
        fun open(): Boolean {
            if (!contextReady) return false
            return runCatching {
                if (anchor == null) {
                    open.invoke(state)
                } else {
                    val expand: () -> Unit = { open.invoke(state) }
                    anchor.open.invoke(anchor.instance, expand)
                }
                true
            }.getOrElse {
                log.logOnce("native-track-menu-open", "native song menu did not open: ${log.describe(it)}")
                false
            }
        }

        @OptIn(InternalComposeApi::class)
        @Composable
        fun Content() {
            val composer = currentComposer
            val ready = locals.all { it.isAvailable(composer) }
            DisposableEffect(this, ready) {
                contextReady = ready
                onDispose {
                    contextReady = false
                    runCatching { close.invoke(state) }
                }
            }
            if (!ready) return

            // Native menu supplies current-cursor placement, actions, dismissal,
            // nested menus and dialogs. Do not wrap it in a second animation.
            // Never catch an invocation failure and compose a fallback here:
            // the native implementation may already have opened Composer groups.
            if (anchor == null) {
                render.invoke(null, state, tracks, null, composer, 0, DEFAULT_OPTIONS)
            } else {
                render.invoke(null, state, tracks, null, anchor.instance, composer, 0, DEFAULT_OPTIONS)
            }
        }
    }

    private fun inspect(profile: NativeTrackProfile): Access {
        val trackType = NativeTrackContext.type(NativeTrackContext.TRACK)
        val ui = NativeTrackContext::ui
        val stateType: Class<*>
        val render: Method
        val openName: String
        val closeName: String
        val anchor: AnchorAccess?
        when (profile) {
            NativeTrackProfile.SPW_1_19_3 -> {
                stateType = ui("\u05DC")
                render = ui(profile.menu).getDeclaredMethod("\u037F", stateType, Set::class.java,
                    ui(profile.menuOptions), Composer::class.java, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
                openName = "\u0528"
                closeName = "\u0529"
                anchor = null
            }
            NativeTrackProfile.SPW_1_20_0, NativeTrackProfile.SPW_1_21_0 -> {
                stateType = NativeTrackContext.type("$SALT_POPUP.PopupState")
                val anchorType = NativeTrackContext.type("$SALT_POPUP.PopupMenuAnchor")
                render = ui(profile.menu).getDeclaredMethod("\u037F", stateType, Set::class.java,
                    ui(profile.menuOptions), anchorType, Composer::class.java, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
                openName = "expend"
                closeName = "dismiss"
                val bind = NativeTrackContext.type("$SALT_POPUP.PopupMenuAnchorKt")
                    .getMethod("popupMenuAnchor", Modifier::class.java, anchorType)
                val open = anchorType.getMethod("open", Function0::class.java)
                require(JavaModifier.isStatic(bind.modifiers) && bind.returnType == Modifier::class.java &&
                    !JavaModifier.isStatic(open.modifiers) && open.returnType == Void.TYPE)
                anchor = AnchorAccess(anchorType.getConstructor(), bind, open)
            }
        }
        require(JavaModifier.isPublic(render.modifiers) && JavaModifier.isStatic(render.modifiers) &&
            render.returnType == Void.TYPE)
        val state = stateType.getConstructor(Boolean::class.javaPrimitiveType)
        fun stateAction(name: String) = stateType.getMethod(name).also {
            require(JavaModifier.isPublic(it.modifiers) && !JavaModifier.isStatic(it.modifiers) &&
                it.returnType == Void.TYPE)
        }

        return Access(render, trackType, state, stateAction(openName), stateAction(closeName), anchor,
            NativeTrackContext.locals(profile))
    }

    private companion object {
        const val SALT_POPUP = "com.moriafly.salt.ui.popup"
        // Third business parameter is native TrackContextMenuOptions.
        const val DEFAULT_OPTIONS = 4
    }
}
