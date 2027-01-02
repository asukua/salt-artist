package dev.saltartist.bridge

import androidx.compose.foundation.Indication
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionLocal
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import dev.saltartist.PluginLog
import java.lang.reflect.Constructor
import java.lang.reflect.Method
import java.lang.reflect.Modifier as JavaModifier

/**
 * Resolve SPW's SaltUI Liquid Glass runtime shaders only after hook registration.
 * Uses SaltUI's refractive Clear glass optics (real curved SDF bevel refraction, chromatic
 * dispersion and Fresnel specular rim) instead of GlassStyles.base's zeroed-out flat lens.
 */
internal object HostGlassBridge {
    private const val MATERIAL = "com.moriafly.salt.ui.material"
    private const val HAZE = "dev.chrisbanes.haze"
    private const val OPTICS = "com.moriafly.salt.ui.internal.glass"

    /** 紧急开关：-Dsaltartist.nativeGlass=false 时完全使用插件自绘玻璃。 */
    private const val DISABLE_PROPERTY = "saltartist.nativeGlass"

    // Bitmask for GlassOptics.copy-osbwsH8$default keeping depth(8), progressive(32),
    // refractionFoldStrength(64), and refractionProfile(256) from GlassOptics.clear.
    private const val KEEP_CLEAR_PROFILE_MASK = 8 or 32 or 64 or 256

    class RefractiveStyleFactory(
        private val clearStyle: Any,
        private val styleThen: Method,
        private val clearOptics: Any,
        private val opticsCopyDefault: Method,
        private val fixedCtor: Method,
        private val fixedBox: Method,
        private val setShape: Method,
        private val setOptics: Method,
        private val setTint: Method,
        private val setBackgroundColor: Method,
        private val setFallbackColor: Method,
        private val setSpecularIntensity: Method,
        private val setRimHighlight: Method,
        private val setEdgeOutline: Method,
        private val setEdgeShadow: Method,
        private val setContrast: Method,
        private val setWhitePoint: Method,
        private val setChromaticAberration: Method?,
        private val setChromaMultiplier: Method?,
    ) {
        private fun fixedDp(dp: Float): Any {
            val boxedDp: Any = Dp(dp)
            return fixedBox.invoke(null, fixedCtor.invoke(null, boxedDp))
        }

        private fun buildOptics(
            refractionStrength: Float,
            refractionHeightFraction: Float,
            displacementDp: Float,
            blurRadiusDp: Float,
            detailIntensity: Float,
        ): Any = opticsCopyDefault.invoke(
            null,
            clearOptics,
            refractionStrength,
            refractionHeightFraction,
            displacementDp,
            null,
            fixedDp(blurRadiusDp),
            null,
            0f,
            detailIntensity,
            null,
            KEEP_CLEAR_PROFILE_MASK,
            null,
        )

        fun controlStyle(
            shape: RoundedCornerShape,
            tint: Color,
            hovered: Boolean,
            accented: Boolean,
        ): Any {
            val optics = buildOptics(
                refractionStrength = if (accented) 0.92f else 0.94f,
                refractionHeightFraction = if (accented) 0.38f else 0.42f,
                displacementDp = if (accented) 50f else 56f,
                blurRadiusDp = if (accented) 2.8f else 4.2f,
                detailIntensity = 0.84f,
            )
            val specular = when {
                accented && hovered -> 0.78f
                accented -> 0.68f
                hovered -> 0.74f
                else -> 0.62f
            }
            val rimFront = when {
                accented && hovered -> 0.62f
                accented -> 0.50f
                hovered -> 0.58f
                else -> 0.44f
            }
            val rimBack = if (hovered) 0.22f else 0.15f
            val shadowColor = Color.Black.copy(alpha = if (accented) 0.26f else 0.20f)
            val configure: (Any?) -> Unit = { rawScope ->
                val scope = checkNotNull(rawScope)
                setShape.invoke(scope, shape)
                setOptics.invoke(scope, optics)
                setBackgroundColor.invoke(scope, Color.Transparent.value.toLong())
                setFallbackColor.invoke(scope, Color.Transparent.value.toLong())
                setTint.invoke(scope, tint.value.toLong())
                setSpecularIntensity.invoke(scope, specular)
                setRimHighlight.invoke(scope, rimFront, 0.95f, rimBack)
                setEdgeOutline.invoke(scope, Color.Transparent.value.toLong(), 0f, 0f)
                setEdgeShadow.invoke(scope, shadowColor.value.toLong())
                setContrast.invoke(scope, if (accented) 0.04f else 0.08f)
                setWhitePoint.invoke(scope, if (accented) -0.02f else -0.08f)
                setChromaticAberration?.invoke(scope, if (accented) 0.035f else 0.055f)
                setChromaMultiplier?.invoke(scope, if (accented) 1.18f else 1.14f)
            }
            return styleThen.invoke(clearStyle, configure)
        }

        fun heroBandStyle(): Any {
            val optics = buildOptics(
                refractionStrength = 0.82f,
                refractionHeightFraction = 0.40f,
                displacementDp = 44f,
                blurRadiusDp = 3.2f,
                detailIntensity = 0.76f,
            )
            val zeroShape = RoundedCornerShape(Dp(0f))
            val configure: (Any?) -> Unit = { rawScope ->
                val scope = checkNotNull(rawScope)
                setShape.invoke(scope, zeroShape)
                setOptics.invoke(scope, optics)
                setBackgroundColor.invoke(scope, Color.Transparent.value.toLong())
                setFallbackColor.invoke(scope, Color.Transparent.value.toLong())
                setTint.invoke(scope, Color.Transparent.value.toLong())
                setSpecularIntensity.invoke(scope, 0.16f)
                setRimHighlight.invoke(scope, 0f, 0f, 0f)
                setEdgeOutline.invoke(scope, Color.Transparent.value.toLong(), 0f, 0f)
                setEdgeShadow.invoke(scope, Color.Transparent.value.toLong())
                setContrast.invoke(scope, 0.04f)
                setWhitePoint.invoke(scope, -0.06f)
                setChromaticAberration?.invoke(scope, 0.035f)
                setChromaMultiplier?.invoke(scope, 1.08f)
            }
            return styleThen.invoke(clearStyle, configure)
        }
    }

    class InteractiveLens(
        private val selectionCtor: Constructor<*>,
        private val trackAncestors: Method,
        private val cutout: Method,
        private val selectionInput: Method,
        private val rememberInteraction: Method,
        private val pointerInputDefault: Method,
        private val interactionLightDefault: Method,
        private val getScale: Method,
        private val getTranslation: Method,
        private val getTransformOrigin: Method,
        private val glassShadow: Method,
        private val saltGlass: Method,
        val styles: RefractiveStyleFactory,
    ) {
        fun createSelection(source: Any): Any = selectionCtor.newInstance(source, null)

        fun rememberState(composer: Composer): Any = rememberInteraction.invoke(null, composer, 0)

        fun decorate(
            sourceSelection: Any,
            interactionState: Any,
            shape: RoundedCornerShape,
            style: Any,
            shadowToken: Any,
            interactive: Boolean,
            composer: Composer,
        ): Modifier {
            val pointer = pointerInputDefault.invoke(
                null, Modifier, interactionState, null, !interactive, 2, null,
            ) as Modifier
            val animated = if (interactive) {
                Modifier.graphicsLayer {
                    val s = getScale.invoke(interactionState) as Float
                    val packedOffset = getTranslation.invoke(interactionState) as Long
                    val packedSize = packFloats(size.width, size.height)
                    val packedOrigin = getTransformOrigin.invoke(interactionState, packedSize) as Long
                    scaleX = s
                    scaleY = s
                    transformOrigin = TransformOrigin(unpackFirst(packedOrigin), unpackSecond(packedOrigin))
                    translationX = unpackFirst(packedOffset)
                    translationY = unpackSecond(packedOffset)
                }
            } else Modifier
            val shadowMod = glassShadow.invoke(null, Modifier, shape, shadowToken, composer, 0) as Modifier
            val ancestorsMod = trackAncestors.invoke(sourceSelection) as Modifier
            val cutoutMod = cutout.invoke(sourceSelection, shape, composer, 0) as Modifier
            val input = selectionInput.invoke(sourceSelection)
            val glassMod = saltGlass.invoke(null, Modifier, input, style, null) as Modifier
            val lightMod = if (interactive) {
                interactionLightDefault.invoke(
                    null, Modifier, interactionState, shape, true, 0f, 8, null,
                ) as Modifier
            } else Modifier
            return pointer
                .then(animated)
                .then(shadowMod)
                .then(ancestorsMod)
                .then(cutoutMod)
                .then(glassMod)
                .then(lightMod)
        }
    }

    class Backdrop(
        private val input: Method,
        private val material: Method,
        private val style: Any,
    ) {
        fun modifier(source: Any): Modifier =
            material.invoke(null, Modifier, input.invoke(source), style, null) as Modifier
    }

    class ThemeConfigs(
        val local: ProvidableCompositionLocal<Any?>,
        private val configType: Class<*>,
        private val isDark: Method,
        private val copyDefault: Method,
    ) {
        fun asDark(current: Any?): Any? {
            if (current == null || !configType.isInstance(current)) return null
            return runCatching {
                if (isDark.invoke(current) == true) current
                else copyDefault.invoke(null, current, true, null, 2, null)
            }.getOrNull()
        }
    }

    class Contract(
        val glassSourceCtor: Constructor<*>,
        val glassSourceModifier: Method,
        val glass: Method,
        val clearEffect: Any,
        val shadowLow: Any,
        val shadowNone: Any,
        val localGlassEffect: CompositionLocal<Any?>,
        val solidEffect: Class<*>,
        val lens: InteractiveLens?,
        val backdrop: Backdrop?,
        val themeConfigs: ThemeConfigs?,
    )

    @Volatile private var resolved = false
    @Volatile private var contract: Contract? = null

    fun contract(log: PluginLog?): Contract? {
        if (resolved) return contract
        synchronized(this) {
            if (!resolved) {
                contract = if (System.getProperty(DISABLE_PROPERTY) == "false") {
                    log?.log("host liquid glass disabled by -D$DISABLE_PROPERTY=false")
                    null
                } else {
                    runCatching { resolveContract() }
                        .onFailure { log?.log("host liquid glass unavailable, using plugin glass: ${log.describe(it)}") }
                        .getOrNull()
                        ?.also {
                            log?.log(
                                "host liquid glass ready (refractive lens=${it.lens != null}, backdrop=${it.backdrop != null})",
                            )
                        }
                }
                resolved = true
            }
        }
        return contract
    }

    /** 严格校验宿主 SaltUI 玻璃 API；任意一项不匹配都抛出，由 [contract] 统一降级。 */
    fun resolveContract(): Contract {
        val glassKt = type("$MATERIAL.GlassKt")
        val source = type("$MATERIAL.GlassSource")
        val effect = type("$MATERIAL.GlassEffect")
        val interaction = type("$MATERIAL.GlassInteractionState")
        val shadow = type("$MATERIAL.GlassShadow")
        val clear = type("$MATERIAL.GlassEffect\$Transparent").getField("INSTANCE").get(null)
        require(effect.isInstance(clear))
        val solid = type("$MATERIAL.GlassEffect\$Solid")

        val glassSourceModifier = glassKt.getMethod("glassSource", Modifier::class.java, source)
            .requireStatic(Modifier::class.java)
        val glass = glassKt.getMethod(
            "glass",
            Modifier::class.java, source, RoundedCornerShape::class.java, effect, interaction,
            Set::class.java, Boolean::class.javaPrimitiveType, shadow,
            Composer::class.java, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType,
        ).requireStatic(Modifier::class.java)
        val localGetter = glassKt.getMethod("getLocalGlassEffect")
        require(JavaModifier.isStatic(localGetter.modifiers) &&
            CompositionLocal::class.java.isAssignableFrom(localGetter.returnType))
        @Suppress("UNCHECKED_CAST")
        val local = localGetter.invoke(null) as CompositionLocal<Any?>

        val styleFactory = runCatching { resolveRefractiveStyleFactory() }.getOrNull()
        val lens = styleFactory?.let { factory ->
            runCatching { resolveInteractiveLens(source, interaction, shadow, factory) }.getOrNull()
        }
        val backdrop = runCatching { resolveBackdrop(source, styleFactory) }.getOrNull()
        return Contract(
            glassSourceCtor = source.getConstructor(),
            glassSourceModifier = glassSourceModifier,
            glass = glass,
            clearEffect = clear,
            shadowLow = shadow.getField("Low").get(null),
            shadowNone = shadow.getField("None").get(null),
            localGlassEffect = local,
            solidEffect = solid,
            lens = lens,
            backdrop = backdrop,
            themeConfigs = runCatching { resolveThemeConfigs() }.getOrNull(),
        )
    }

    private fun resolveRefractiveStyleFactory(): RefractiveStyleFactory {
        val styleType = type("$OPTICS.GlassStyle")
        val styleCompanion = styleType.getField("Companion").get(null)
        val clearStyle = styleCompanion.javaClass.getMethod("getClear").invoke(styleCompanion)
        require(styleType.isInstance(clearStyle))
        val styleThen = styleType.getMethod("then", Function1::class.java)
        require(styleType.isAssignableFrom(styleThen.returnType))

        val opticsType = type("$OPTICS.GlassOptics")
        val opticsCompanion = opticsType.getField("Companion").get(null)
        val clearOptics = opticsCompanion.javaClass.getMethod("getClear").invoke(opticsCompanion)
        require(opticsType.isInstance(clearOptics))

        val opticalValueType = type("$OPTICS.OpticalSizeValue")
        val fixedType = type("$OPTICS.OpticalSizeValue\$Fixed")
        val fixedCtor = fixedType.getMethod("constructor-impl", Any::class.java)
            .requireStatic(Any::class.java)
        val fixedBox = fixedType.getMethod("box-impl", Any::class.java)
            .requireStatic(opticalValueType)

        val progressiveType = type("$HAZE.HazeProgressive")
        val profileType = type("$OPTICS.RefractionProfile")
        val floatType = Float::class.javaPrimitiveType!!
        val longType = Long::class.javaPrimitiveType!!
        val intType = Int::class.javaPrimitiveType!!
        val opticsCopyDefault = opticsType.getMethod(
            "copy-osbwsH8\$default",
            opticsType,
            floatType, floatType, floatType,
            opticalValueType, opticalValueType,
            progressiveType,
            floatType, floatType,
            profileType,
            intType, Any::class.java,
        ).requireStatic(opticsType)

        val scopeType = type("$OPTICS.GlassStyleScope")
        val setShape = scopeType.getMethod("shape", RoundedCornerShape::class.java)
        val setOptics = scopeType.getMethod("optics", opticsType)
        val setTint = scopeType.getMethod("tint-8_81llA", longType)
        val setBackgroundColor = scopeType.getMethod("backgroundColor-8_81llA", longType)
        val setFallbackColor = scopeType.getMethod("fallbackColor-8_81llA", longType)
        val setSpecularIntensity = scopeType.getMethod("specularIntensity", floatType)
        val setRimHighlight = scopeType.getMethod("rimHighlight-lG28NQ4", floatType, floatType, floatType)
        val setEdgeOutline = scopeType.getMethod("edgeOutline-5DgIosw", longType, floatType, floatType)
        val setEdgeShadow = scopeType.getMethod("edgeShadow-8_81llA", longType)
        val setContrast = scopeType.getMethod("contrast", floatType)
        val setWhitePoint = scopeType.getMethod("whitePoint", floatType)
        val setChromaticAberration = runCatching {
            scopeType.getMethod("chromaticAberrationStrength\$io_github_moriafly_ui2", floatType)
        }.getOrNull()
        val setChromaMultiplier = runCatching {
            scopeType.getMethod("chromaMultiplier\$io_github_moriafly_ui2", floatType)
        }.getOrNull()

        return RefractiveStyleFactory(
            clearStyle = clearStyle,
            styleThen = styleThen,
            clearOptics = clearOptics,
            opticsCopyDefault = opticsCopyDefault,
            fixedCtor = fixedCtor,
            fixedBox = fixedBox,
            setShape = setShape,
            setOptics = setOptics,
            setTint = setTint,
            setBackgroundColor = setBackgroundColor,
            setFallbackColor = setFallbackColor,
            setSpecularIntensity = setSpecularIntensity,
            setRimHighlight = setRimHighlight,
            setEdgeOutline = setEdgeOutline,
            setEdgeShadow = setEdgeShadow,
            setContrast = setContrast,
            setWhitePoint = setWhitePoint,
            setChromaticAberration = setChromaticAberration,
            setChromaMultiplier = setChromaMultiplier,
        )
    }

    private fun resolveInteractiveLens(
        sourceType: Class<*>,
        interactionType: Class<*>,
        shadowType: Class<*>,
        styles: RefractiveStyleFactory,
    ): InteractiveLens {
        val inputType = type("$HAZE.HazeInput")
        val styleType = type("$OPTICS.GlassStyle")
        val perfType = type("$HAZE.HazePerformanceMode")
        val selectionType = type("$MATERIAL.GlassSource\$Selection")
        val selectionCtor = selectionType.getConstructor(sourceType, Set::class.java)
        val trackAncestors = selectionType.getMethod("trackAncestors").also {
            require(Modifier::class.java.isAssignableFrom(it.returnType))
        }
        val cutout = selectionType.getMethod(
            "cutout", Shape::class.java, Composer::class.java, Int::class.javaPrimitiveType,
        ).also { require(Modifier::class.java.isAssignableFrom(it.returnType)) }
        val selectionInput = selectionType.getMethod("getInput").also {
            require(inputType.isAssignableFrom(it.returnType))
        }

        val interactionKt = type("$MATERIAL.GlassInteractionKt")
        val rememberInteraction = interactionKt.getMethod(
            "rememberGlassInteractionState", Composer::class.java, Int::class.javaPrimitiveType,
        ).requireStatic(interactionType)
        val pointerInputDefault = interactionKt.getMethod(
            "glassPointerInput\$default",
            Modifier::class.java, interactionType, Function0::class.java,
            Boolean::class.javaPrimitiveType, Int::class.javaPrimitiveType, Any::class.java,
        ).requireStatic(Modifier::class.java)
        val interactionLightDefault = interactionKt.getMethod(
            "glassInteractionLight-M2VBTUQ\$default",
            Modifier::class.java, interactionType, Shape::class.java,
            Boolean::class.javaPrimitiveType, Float::class.javaPrimitiveType,
            Int::class.javaPrimitiveType, Any::class.java,
        ).requireStatic(Modifier::class.java)

        val getScale = interactionType.getMethod("getScale").also {
            require(it.returnType == Float::class.javaPrimitiveType)
        }
        val getTranslation = interactionType.getMethod("getTranslation-F1C5BW0").also {
            require(it.returnType == Long::class.javaPrimitiveType)
        }
        val getTransformOrigin = interactionType.getMethod(
            "transformOrigin-mJabgFs\$io_github_moriafly_ui2", Long::class.javaPrimitiveType,
        ).also { require(it.returnType == Long::class.javaPrimitiveType) }

        val shadowKt = type("$MATERIAL.GlassShadowKt")
        val glassShadow = shadowKt.getMethod(
            "glassShadow",
            Modifier::class.java, Shape::class.java, shadowType,
            Composer::class.java, Int::class.javaPrimitiveType,
        ).requireStatic(Modifier::class.java)

        val saltGlass = type("$OPTICS.SaltGlassKt").getMethod(
            "saltGlass", Modifier::class.java, inputType, styleType, perfType,
        ).requireStatic(Modifier::class.java)

        return InteractiveLens(
            selectionCtor = selectionCtor,
            trackAncestors = trackAncestors,
            cutout = cutout,
            selectionInput = selectionInput,
            rememberInteraction = rememberInteraction,
            pointerInputDefault = pointerInputDefault,
            interactionLightDefault = interactionLightDefault,
            getScale = getScale,
            getTranslation = getTranslation,
            getTransformOrigin = getTransformOrigin,
            glassShadow = glassShadow,
            saltGlass = saltGlass,
            styles = styles,
        )
    }

    private fun resolveThemeConfigs(): ThemeConfigs {
        val themeKt = type("com.moriafly.salt.ui.SaltThemeKt")
        val configs = type("com.moriafly.salt.ui.SaltConfigs")
        val getter = themeKt.getMethod("access\$getLocalSaltConfigs\$p")
            .requireStatic(ProvidableCompositionLocal::class.java)
        @Suppress("UNCHECKED_CAST")
        val local = getter.invoke(null) as ProvidableCompositionLocal<Any?>
        val isDark = configs.getMethod("isDarkTheme").also {
            require(!JavaModifier.isStatic(it.modifiers) && it.returnType == Boolean::class.javaPrimitiveType)
        }
        val copyDefault = configs.getMethod(
            "copy\$default",
            configs, Boolean::class.javaPrimitiveType, Indication::class.java,
            Int::class.javaPrimitiveType, Any::class.java,
        ).requireStatic(configs)
        return ThemeConfigs(local, configs, isDark, copyDefault)
    }

    // Non-interactive refractive liquid glass lens for the lower hero-to-catalogue transition.
    private fun resolveBackdrop(source: Class<*>, styleFactory: RefractiveStyleFactory?): Backdrop {
        val input = type("$HAZE.HazeInput")
        val inputGetter = source.getMethod("getHazeInput\$io_github_moriafly_ui2")
        require(input.isAssignableFrom(inputGetter.returnType))
        val styleType = type("$OPTICS.GlassStyle")
        val bandStyle = styleFactory?.let { runCatching { it.heroBandStyle() }.getOrNull() } ?: run {
            val styles = type("$MATERIAL.GlassStyles")
            styles.getMethod("transparent", Boolean::class.javaPrimitiveType)
                .invoke(styles.getField("INSTANCE").get(null), true)
        }
        require(styleType.isInstance(bandStyle))
        val material = type("$OPTICS.SaltGlassKt").getMethod(
            "saltGlass", Modifier::class.java, input, styleType, type("$HAZE.HazePerformanceMode"),
        ).requireStatic(Modifier::class.java)
        return Backdrop(inputGetter, material, bandStyle)
    }

    private fun packFloats(first: Float, second: Float): Long =
        (java.lang.Float.floatToRawIntBits(first).toLong() shl 32) or
            (java.lang.Float.floatToRawIntBits(second).toLong() and 0xFFFFFFFFL)

    private fun unpackFirst(packed: Long): Float =
        java.lang.Float.intBitsToFloat((packed ushr 32).toInt())

    private fun unpackSecond(packed: Long): Float =
        java.lang.Float.intBitsToFloat(packed.toInt())

    private fun type(name: String): Class<*> = checkNotNull(HostReflection.classOrNull(name)) { "missing $name" }

    private fun Method.requireStatic(returns: Class<*>): Method = apply {
        require(JavaModifier.isStatic(modifiers) && returns.isAssignableFrom(returnType)) { "unexpected $this" }
    }
}
