package io.github.ibexwaves.birrmeter.ui

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Colour tokens. Surfaces are neutral; green marks money in and amber marks money out.
 * bg is the page, sf and sf2 are surfaces, ln is a line, tx and mu are text and muted text.
 * gn, am and er are green, amber and error; gnt, amt and ert are their tints; on and eron are
 * the text colours used on gn and er.
 */
data class BmColors(
    val bg: Color, val sf: Color, val sf2: Color, val ln: Color, val tx: Color, val mu: Color,
    val gn: Color, val gnt: Color, val am: Color, val amt: Color, val on: Color,
    val er: Color, val ert: Color, val eron: Color
)

val DarkBm = BmColors(
    bg = Color(0xFF0B0F0D), sf = Color(0xFF131A16), sf2 = Color(0xFF1A231E), ln = Color(0x17FFFFFF),
    tx = Color(0xFFF2F5F3), mu = Color(0xFF8D9A92), gn = Color(0xFF3DDC84), gnt = Color(0x213DDC84),
    am = Color(0xFFF2B24C), amt = Color(0x21F2B24C), on = Color(0xFF06210F),
    er = Color(0xFFFF8A80), ert = Color(0x24FF8A80), eron = Color(0xFF2A0A08)
)
val LightBm = BmColors(
    bg = Color(0xFFF4F6F5), sf = Color(0xFFFFFFFF), sf2 = Color(0xFFEAEFEC), ln = Color(0xFFDFE6E2),
    tx = Color(0xFF0E1512), mu = Color(0xFF56655C), gn = Color(0xFF0A7B43), gnt = Color(0x1A0A7B43),
    am = Color(0xFF9A5B00), amt = Color(0x1A9A5B00), on = Color(0xFFFFFFFF),
    er = Color(0xFFB3261E), ert = Color(0x1AB3261E), eron = Color(0xFFFFFFFF)
)

val LocalBm = staticCompositionLocalOf { DarkBm }

/** Reads the colour set of the current theme. Use these inside composables. */
object Bm {
    val bg: Color @Composable get() = LocalBm.current.bg
    val sf: Color @Composable get() = LocalBm.current.sf
    val sf2: Color @Composable get() = LocalBm.current.sf2
    val ln: Color @Composable get() = LocalBm.current.ln
    val tx: Color @Composable get() = LocalBm.current.tx
    val mu: Color @Composable get() = LocalBm.current.mu
    val gn: Color @Composable get() = LocalBm.current.gn
    val gnt: Color @Composable get() = LocalBm.current.gnt
    val am: Color @Composable get() = LocalBm.current.am
    val amt: Color @Composable get() = LocalBm.current.amt
    val on: Color @Composable get() = LocalBm.current.on
    val er: Color @Composable get() = LocalBm.current.er
    val ert: Color @Composable get() = LocalBm.current.ert
    val eron: Color @Composable get() = LocalBm.current.eron
}

/** Applies the colours of the chosen theme and matches the system bars to them. */
@Composable
fun BirrMeterTheme(dark: Boolean, content: @Composable () -> Unit) {
    val c = if (dark) DarkBm else LightBm
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = c.bg.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            if (Build.VERSION.SDK_INT >= 26) {
                window.navigationBarColor = c.bg.toArgb()
                controller.isAppearanceLightNavigationBars = !dark
            } else {
                // Before Android 8 the navigation icons are always white,
                // so the bar stays dark in the light theme.
                window.navigationBarColor = DarkBm.bg.toArgb()
            }
        }
    }
    val scheme = if (dark) darkColorScheme(primary = c.gn, onPrimary = c.on, background = c.bg, onBackground = c.tx, surface = c.sf, onSurface = c.tx)
    else lightColorScheme(primary = c.gn, onPrimary = c.on, background = c.bg, onBackground = c.tx, surface = c.sf, onSurface = c.tx)
    CompositionLocalProvider(LocalBm provides c) {
        MaterialTheme(colorScheme = scheme) {
            Surface(Modifier.fillMaxSize(), color = c.bg, contentColor = c.tx, content = content)
        }
    }
}
