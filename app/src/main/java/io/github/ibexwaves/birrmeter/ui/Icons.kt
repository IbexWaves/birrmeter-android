package io.github.ibexwaves.birrmeter.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Simple 24x24 line icons, drawn from path data so no extra libraries or image files are needed.
 */
private fun vec(name: String, path: String, filled: Boolean = false): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(
        pathData = addPathNodes(path),
        fill = if (filled) SolidColor(Color.Black) else null,
        stroke = if (filled) null else SolidColor(Color.Black),
        strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
    ).build()

private const val SPEAKER = "M4,9.5v5h3.5L12,18.5v-13L7.5,9.5z"
private const val EYE = "M2,12s3.6,-6.5 10,-6.5S22,12 22,12s-3.6,6.5 -10,6.5S2,12 2,12z M9,12a3,3 0 1,0 6,0a3,3 0 1,0 -6,0"
private const val SUN = "M8,12a4,4 0 1,0 8,0a4,4 0 1,0 -8,0M12,3v2M12,19v2M3,12h2M19,12h2M5.6,5.6L7,7M17,17l1.4,1.4M5.6,18.4L7,17M17,7l1.4,-1.4"

object Ic {
    val clock = vec("clock", "M3,12a9,9 0 1,0 18,0a9,9 0 1,0 -18,0M12,7v5l3,2")
    val share = vec("share", "M15,6a3,3 0 1,0 6,0a3,3 0 1,0 -6,0M3,12a3,3 0 1,0 6,0a3,3 0 1,0 -6,0M15,18a3,3 0 1,0 6,0a3,3 0 1,0 -6,0M8.6,10.5L15.4,7.5M8.6,13.5L15.4,16.5")
    val sliders = vec("sliders", "M4,7h10M18,7h2M4,17h2M10,17h10M14,7a2,2 0 1,0 4,0a2,2 0 1,0 -4,0M6,17a2,2 0 1,0 4,0a2,2 0 1,0 -4,0")
    val speaker = vec("speaker", "$SPEAKER M15.5,9a4,4 0 0,1 0,6M18,6.5a8,8 0 0,1 0,11")
    val speakerOff = vec("speakerOff", "$SPEAKER M16,9l5,6M21,9l-5,6")
    val sun = vec("sun", SUN)
    val sunOff = vec("sunOff", "$SUN M4,4L20,20")
    val eye = vec("eye", EYE)
    val eyeOff = vec("eyeOff", "$EYE M4,4L20,20")
    val inn = vec("in", "M17,7L7,17M7,9v8h8")
    val out = vec("out", "M7,17L17,7M9,7h8v8")
    val stop = vec("stop", "M9.5,7h5a2.5,2.5 0 0 1 2.5,2.5v5a2.5,2.5 0 0 1 -2.5,2.5h-5a2.5,2.5 0 0 1 -2.5,-2.5v-5a2.5,2.5 0 0 1 2.5,-2.5z")
    val check = vec("check", "M5,12.5L10,17.5L19,7")
    val msg = vec("msg", "M6,5h12a3,3 0 0 1 3,3v8a3,3 0 0 1 -3,3h-12a3,3 0 0 1 -3,-3v-8a3,3 0 0 1 3,-3z M4,8l8,6l8,-6")
    val shield = vec("shield", "M12,3L4,6v6c0,5 3.5,8 8,9c4.5,-1 8,-4 8,-9V6z")
    val code = vec("code", "M8,8l-4,4l4,4M16,8l4,4l-4,4")
    val lock = vec("lock", "M7.5,11h9a2.5,2.5 0 0 1 2.5,2.5v4a2.5,2.5 0 0 1 -2.5,2.5h-9a2.5,2.5 0 0 1 -2.5,-2.5v-4a2.5,2.5 0 0 1 2.5,-2.5z M8,11V8a4,4 0 0 1 8,0v3")
    val chevron = vec("chevron", "M15,5L8,12l7,7")
    val close = vec("close", "M6,6L18,18M18,6L6,18")
    val play = vec("play", "M8,5.5v13l11,-6.5z", filled = true)
}
