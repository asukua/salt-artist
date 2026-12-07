package dev.saltartist.bridge

import androidx.compose.runtime.CompositionLocal
import androidx.compose.ui.text.TextStyle
import java.lang.reflect.Modifier
import java.lang.reflect.ParameterizedType

/** Read the host's live Salt UI text style; never copy or bundle its font files. */
internal object HostTypography {
    // Resolved only when text is first composed, after the page hooks are installed.
    val textStyleLocal: CompositionLocal<TextStyle>? by lazy {
        textStyleLocal("com.moriafly.salt.ui.ContentStyleKt", "getLocalTextStyle")
            ?: textStyleLocal("androidx.compose.ui.\u10C7", "\u0528")
    }

    private fun textStyleLocal(owner: String, getter: String): CompositionLocal<TextStyle>? = runCatching {
        val method = HostReflection.classOrNull(owner)?.getDeclaredMethod(getter) ?: return null
        val type = method.genericReturnType as? ParameterizedType ?: return null
        if (!Modifier.isStatic(method.modifiers) ||
            !CompositionLocal::class.java.isAssignableFrom(method.returnType) ||
            type.actualTypeArguments.singleOrNull() != TextStyle::class.java
        ) return null
        @Suppress("UNCHECKED_CAST")
        (method.invoke(null) as? CompositionLocal<TextStyle>)
    }.getOrNull()
}
