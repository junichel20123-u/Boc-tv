package com.boctv.gamepadfix.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Ícones vetoriais próprios (24x24), sem depender de biblioteca de ícones. Sempre usados com texto ao lado. */
object BocIcons {
    private fun icon(name: String, vararg paths: String, evenOdd: Boolean = true): ImageVector {
        val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        for (p in paths) {
            b.addPath(
                pathData = addPathNodes(p),
                pathFillType = if (evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
                fill = SolidColor(Color.White),
            )
        }
        return b.build()
    }

    val Gamepad = icon(
        "gamepad",
        "M6 7h12a4 4 0 0 1 4 4v3.5a3.5 3.5 0 0 1-6.3 2.1L14.5 15h-5l-1.2 1.6A3.5 3.5 0 0 1 2 14.5V11a4 4 0 0 1 4-4z" +
            "M6.25 9.25h1.5v1.5h1.5v1.5h-1.5v1.5h-1.5v-1.5h-1.5v-1.5h1.5z" +
            "M15 10.25a1 1 0 1 0 2 0a1 1 0 1 0-2 0z" +
            "M17 12.75a1 1 0 1 0 2 0a1 1 0 1 0-2 0z",
    )
    val Apps = icon("apps", "M4 4h7v7H4z", "M13 4h7v7h-7z", "M4 13h7v7H4z", "M13 13h7v7h-7z")
    val Sliders = icon(
        "sliders",
        "M3 6.5h18v2H3z", "M3 15.5h18v2H3z", "M14 4h3.5v7H14z", "M6.5 13H10v7H6.5z",
        evenOdd = false,
    )
    /** Engrenagem de 8 dentes gerada por pontos (furo central por even-odd). */
    val Gear = icon("gear", gearPath() + "M12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6z")

    private fun gearPath(): String {
        val sb = StringBuilder()
        for (k in 0 until 8) {
            val base = k * 45.0
            for ((r, da) in listOf(7.6 to -17.0, 10.4 to -9.0, 10.4 to 9.0, 7.6 to 17.0)) {
                val a = Math.toRadians(base + da)
                val x = 12 + r * Math.cos(a)
                val y = 12 + r * Math.sin(a)
                sb.append(if (sb.isEmpty()) "M" else "L").append("%.2f %.2f".format(java.util.Locale.US, x, y))
            }
        }
        return sb.append("Z").toString()
    }
    val Check = icon("check", "M9 16.2L4.8 12l-1.4 1.4L9 19 21 7l-1.4-1.4z")
    val Warning = icon("warning", "M1 21h22L12 2 1 21z" + "M13 18h-2v-2h2v2z" + "M13 14h-2v-4h2v4z")
    val Close = icon(
        "close",
        "M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z",
    )
    val Code = icon(
        "code",
        "M9.4 16.6L4.8 12l4.6-4.6L8 6l-6 6 6 6z" + "M14.6 16.6l4.6-4.6-4.6-4.6L16 6l6 6-6 6z",
        evenOdd = false,
    )
    val Star = icon(
        "star",
        "M12 17.27L18.18 21l-1.64-7.03L22 9.24l-7.19-.61L12 2 9.19 8.63 2 9.24l5.46 4.73L5.82 21z",
    )
    val Back = icon("back", "M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z")
    val Tools = icon(
        "tools",
        "M22.7 19l-9.1-9.1c.9-2.3.4-5-1.5-6.9-2-2-5-2.4-7.4-1.3L9 6 6 9 1.6 4.7C.4 7.1.9 10.1 2.9 12.1c1.9 1.9 4.6 2.4 6.9 1.5l9.1 9.1c.4.4 1 .4 1.4 0l2.3-2.3c.5-.4.5-1.1.1-1.4z",
    )
}
