package com.boctv.gamepadfix.ui.test

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.boctv.gamepadfix.ui.input.PadButton
import com.boctv.gamepadfix.ui.theme.BocColors
import com.boctv.gamepadfix.ui.theme.BocDurations
import com.boctv.gamepadfix.ui.theme.LocalMotion

/** Coordenadas do desenho num espaço de 400 x 250 unidades (escalado para o tamanho real). */
private const val W = 400f
private const val H = 250f

private val FACE = mapOf(
    PadButton.Y to Offset(292f, 78f),
    PadButton.A to Offset(292f, 132f),
    PadButton.X to Offset(265f, 105f),
    PadButton.B to Offset(319f, 105f),
)
private val FACE_COLORS = mapOf(
    PadButton.A to Color(0xFF5BD46A), PadButton.B to Color(0xFFFF6B6B),
    PadButton.X to Color(0xFF5AA9FF), PadButton.Y to Color(0xFFFFC857),
)
private val LEFT_STICK = Offset(108f, 105f)
private val RIGHT_STICK = Offset(256f, 166f)
private val DPAD = Offset(146f, 160f)

/**
 * Controle desenhado em Canvas. Cada botão acende (verde + leve aumento) quando apertado;
 * os analógicos se movem e os valores são interpolados com mola.
 */
@Composable
fun GamepadCanvas(state: TestUiState, modifier: Modifier = Modifier, dimmed: Boolean = false) {
    val motion = LocalMotion.current
    // um valor animado 0..1 por botão (lista fixa → ordem estável de composables)
    val press = PadButton.entries.associateWith { b ->
        val v by animateFloatAsState(if (b in state.pressed) 1f else 0f, motion.tween(BocDurations.FAST), label = b.name)
        v
    }
    val lx by animateFloatAsState(state.lx, motion.spring(), label = "lx")
    val ly by animateFloatAsState(state.ly, motion.spring(), label = "ly")
    val rx by animateFloatAsState(state.rx, motion.spring(), label = "rx")
    val ry by animateFloatAsState(state.ry, motion.spring(), label = "ry")

    val measurer = rememberTextMeasurer()
    val letterStyle = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold)
    val letters = remember(measurer) {
        PadButton.entries.associateWith { measurer.measure(it.label, letterStyle) }
    }
    val smallLetters = remember(measurer) {
        listOf("LB", "RB", "View", "Menu").associateWith {
            measurer.measure(it, TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold))
        }
    }

    Canvas(modifier) {
        val s = minOf(size.width / W, size.height / H)
        val ox = (size.width - W * s) / 2
        val oy = (size.height - H * s) / 2
        fun p(x: Float, y: Float) = Offset(ox + x * s, oy + y * s)
        fun d(v: Float) = v * s
        val alpha = if (dimmed) 0.35f else 1f

        // --- ombros (atrás do corpo) ---
        for ((b, x) in listOf(PadButton.LB to 62f, PadButton.RB to 258f)) {
            val k = press.getValue(b)
            drawRoundRect(
                color = lerpColor(BocColors.Surface, BocColors.Accent, k).copy(alpha = alpha),
                topLeft = p(x, 22f - 4f * k), size = Size(d(80f), d(26f)), cornerRadius = CornerRadius(d(12f)),
            )
            drawRoundRect(BocColors.Outline.copy(alpha = alpha), p(x, 22f - 4f * k), Size(d(80f), d(26f)), CornerRadius(d(12f)), style = Stroke(d(1.5f)))
            val t = smallLetters.getValue(b.label)
            drawCentered(t, p(x + 40f, 33f - 4f * k), if (k > 0.5f) BocColors.OnAccent else BocColors.TextMuted)
        }

        // --- corpo com alças (união de formas, contorno único) ---
        val body = Path().apply {
            addRoundRect(RoundRect(Rect(p(52f, 40f), p(348f, 204f)), CornerRadius(d(64f))))
        }
        val grips = Path().apply {
            addOval(Rect(center = p(98f, 192f), radius = d(52f)))
            addOval(Rect(center = p(302f, 192f), radius = d(52f)))
        }
        val shape = Path().apply { op(body, grips, PathOperation.Union) }
        drawPath(shape, BocColors.SurfaceHigh.copy(alpha = alpha))
        drawPath(shape, BocColors.Outline.copy(alpha = alpha), style = Stroke(d(2f)))

        // --- View / Menu / Home ---
        for ((b, x) in listOf(PadButton.VIEW to 172f, PadButton.MENU to 228f)) {
            val k = press.getValue(b)
            val c = p(x, 104f)
            drawRoundRect(
                lerpColor(BocColors.Surface, BocColors.Accent, k).copy(alpha = alpha),
                topLeft = Offset(c.x - d(17f), c.y - d(8f)), size = Size(d(34f), d(16f)), cornerRadius = CornerRadius(d(8f)),
            )
            drawCentered(smallLetters.getValue(b.label), p(x, 122f), if (k > 0.5f) BocColors.Accent else BocColors.TextMuted)
        }
        val hk = press.getValue(PadButton.HOME)
        drawCircle(lerpColor(BocColors.Surface, BocColors.Accent, hk).copy(alpha = alpha), d(13f + 2f * hk), p(200f, 72f))
        drawCircle(BocColors.Outline.copy(alpha = alpha), d(13f + 2f * hk), p(200f, 72f), style = Stroke(d(1.5f)))

        // --- analógicos ---
        stick(p(LEFT_STICK.x, LEFT_STICK.y), lx, ly, press.getValue(PadButton.L3), s, alpha)
        stick(p(RIGHT_STICK.x, RIGHT_STICK.y), rx, ry, press.getValue(PadButton.R3), s, alpha)

        // --- D-pad ---
        val dc = p(DPAD.x, DPAD.y)
        val arm = d(15f)
        val len = d(20f)
        drawRoundRect(BocColors.Surface.copy(alpha = alpha), Offset(dc.x - arm / 2, dc.y - len - arm / 2), Size(arm, 2 * len + arm), CornerRadius(d(4f)))
        drawRoundRect(BocColors.Surface.copy(alpha = alpha), Offset(dc.x - len - arm / 2, dc.y - arm / 2), Size(2 * len + arm, arm), CornerRadius(d(4f)))
        val dirs = listOf(
            PadButton.UP to Offset(0f, -1f), PadButton.DOWN to Offset(0f, 1f),
            PadButton.LEFT to Offset(-1f, 0f), PadButton.RIGHT to Offset(1f, 0f),
        )
        for ((b, v) in dirs) {
            val k = press.getValue(b)
            if (k <= 0.01f) continue
            val c = Offset(dc.x + v.x * len * 0.75f, dc.y + v.y * len * 0.75f)
            drawRoundRect(
                BocColors.Accent.copy(alpha = k * alpha),
                topLeft = Offset(c.x - arm / 2, c.y - arm / 2), size = Size(arm, arm), cornerRadius = CornerRadius(d(4f)),
            )
        }

        // --- A B X Y ---
        for ((b, pos) in FACE) {
            val k = press.getValue(b)
            val c = p(pos.x, pos.y)
            val r = d(13f) * (1f + 0.14f * k)
            drawCircle(lerpColor(BocColors.Surface, BocColors.Accent, k).copy(alpha = alpha), r, c)
            drawCircle(FACE_COLORS.getValue(b).copy(alpha = (1f - k) * alpha), r, c, style = Stroke(d(1.5f)))
            drawCentered(letters.getValue(b), c, if (k > 0.5f) BocColors.OnAccent else FACE_COLORS.getValue(b).copy(alpha = alpha))
        }
    }
}

private fun DrawScope.stick(c: Offset, x: Float, y: Float, click: Float, s: Float, alpha: Float) {
    val base = 30f * s
    val knob = 19f * s
    val travel = 14f * s
    drawCircle(BocColors.Background.copy(alpha = alpha), base, c)
    drawCircle(BocColors.Outline.copy(alpha = alpha), base, c, style = Stroke(1.5f * s))
    val k = Offset(c.x + x.coerceIn(-1f, 1f) * travel, c.y + y.coerceIn(-1f, 1f) * travel)
    val moved = (kotlin.math.abs(x) + kotlin.math.abs(y)).coerceAtMost(1f)
    drawCircle(lerpColor(BocColors.Surface, BocColors.AccentDim, moved).copy(alpha = alpha), knob, k)
    drawCircle(lerpColor(BocColors.Outline, BocColors.Accent, maxOf(moved, click)).copy(alpha = alpha), knob, k, style = Stroke(2f * s))
    if (click > 0.01f) {
        scale(1f + 0.25f * click, k) {
            drawCircle(BocColors.Accent.copy(alpha = click * alpha), knob, k, style = Stroke(3f * s))
        }
    }
}

private fun DrawScope.drawCentered(t: TextLayoutResult, center: Offset, color: Color) {
    drawText(t, color = color, topLeft = Offset(center.x - t.size.width / 2f, center.y - t.size.height / 2f))
}

private fun lerpColor(a: Color, b: Color, t: Float): Color = androidx.compose.ui.graphics.lerp(a, b, t.coerceIn(0f, 1f))

/**
 * Traseira do controle, do jeito que você segura (pá esquerda à esquerda):
 * gatilhos L2/R2 enchem conforme o aperto, LB/RB acendem e as pás L4/R4 acendem
 * quando o botão identificado para elas é apertado.
 */
@Composable
fun GamepadBackCanvas(state: TestUiState, modifier: Modifier = Modifier, dimmed: Boolean = false) {
    val motion = LocalMotion.current
    val l2 by animateFloatAsState(state.l2, motion.spring(), label = "bl2")
    val r2 by animateFloatAsState(state.r2, motion.spring(), label = "br2")
    val lb by animateFloatAsState(if (PadButton.LB in state.pressed) 1f else 0f, motion.tween(BocDurations.FAST), label = "blb")
    val rb by animateFloatAsState(if (PadButton.RB in state.pressed) 1f else 0f, motion.tween(BocDurations.FAST), label = "brb")
    val pl by animateFloatAsState(if (state.leftPaddleDown) 1f else 0f, motion.tween(BocDurations.FAST), label = "bpl")
    val pr by animateFloatAsState(if (state.rightPaddleDown) 1f else 0f, motion.tween(BocDurations.FAST), label = "bpr")
    val measurer = rememberTextMeasurer()
    val big = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold)
    val small = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    val texts = remember(measurer) {
        mapOf(
            "L2" to measurer.measure("L2", big), "R2" to measurer.measure("R2", big),
            "LB" to measurer.measure("LB", small), "RB" to measurer.measure("RB", small),
            "L4" to measurer.measure("L4", big), "R4" to measurer.measure("R4", big),
            "tras" to measurer.measure("TRASEIRA", small),
        )
    }

    Canvas(modifier) {
        val s = minOf(size.width / W, size.height / H)
        val ox = (size.width - W * s) / 2
        val oy = (size.height - H * s) / 2
        fun p(x: Float, y: Float) = Offset(ox + x * s, oy + y * s)
        fun d(v: Float) = v * s
        val alpha = if (dimmed) 0.35f else 1f

        // gatilhos (em cima, atrás de tudo): enchem de baixo para cima
        for ((label, x, v) in listOf(Triple("L2", 70f, l2), Triple("R2", 262f, r2))) {
            val top = p(x, 0f)
            val sz = Size(d(68f), d(34f))
            drawRoundRect(BocColors.Surface.copy(alpha = alpha), top, sz, CornerRadius(d(16f)))
            if (v > 0.01f) {
                val h = sz.height * v
                drawRoundRect(BocColors.Accent.copy(alpha = alpha), Offset(top.x, top.y + sz.height - h), Size(sz.width, h), CornerRadius(d(16f)))
            }
            drawRoundRect((if (v >= 0.98f) BocColors.Accent else BocColors.Outline).copy(alpha = alpha), top, sz, CornerRadius(d(16f)), style = Stroke(d(if (v >= 0.98f) 2.5f else 1.5f)))
            drawCentered(texts.getValue(label), p(x + 34f, 17f), if (v > 0.5f) BocColors.OnAccent else BocColors.Text)
        }
        // ombros LB/RB
        for ((label, x, k) in listOf(Triple("LB", 62f, lb), Triple("RB", 258f, rb))) {
            drawRoundRect(lerpColor(BocColors.SurfaceHigh, BocColors.Accent, k).copy(alpha = alpha), p(x, 38f), Size(d(80f), d(22f)), CornerRadius(d(10f)))
            drawRoundRect(BocColors.Outline.copy(alpha = alpha), p(x, 38f), Size(d(80f), d(22f)), CornerRadius(d(10f)), style = Stroke(d(1.5f)))
            drawCentered(texts.getValue(label), p(x + 40f, 49f), if (k > 0.5f) BocColors.OnAccent else BocColors.TextMuted)
        }
        // corpo (mesmo contorno da frente)
        val body = Path().apply { addRoundRect(RoundRect(Rect(p(52f, 54f), p(348f, 206f)), CornerRadius(d(62f)))) }
        val grips = Path().apply {
            addOval(Rect(center = p(98f, 192f), radius = d(52f)))
            addOval(Rect(center = p(302f, 192f), radius = d(52f)))
        }
        val shape = Path().apply { op(body, grips, PathOperation.Union) }
        drawPath(shape, BocColors.Surface.copy(alpha = alpha))
        drawPath(shape, BocColors.Outline.copy(alpha = alpha), style = Stroke(d(2f)))
        // tampa central (detalhe da traseira)
        drawRoundRect(BocColors.SurfaceHigh.copy(alpha = alpha), p(158f, 98f), Size(d(84f), d(54f)), CornerRadius(d(14f)))
        drawCentered(texts.getValue("tras"), p(200f, 125f), BocColors.TextMuted.copy(alpha = alpha))
        // pás traseiras nas alças
        for ((label, x, k, known) in listOf(
            Quad("L4", 84f, pl, state.paddleLeft != null),
            Quad("R4", 276f, pr, state.paddleRight != null),
        )) {
            val top = p(x, 150f - 6f * k)
            val sz = Size(d(40f), d(62f))
            drawRoundRect(lerpColor(BocColors.SurfaceHigh, BocColors.Accent, k).copy(alpha = alpha), top, sz, CornerRadius(d(16f)))
            drawRoundRect(
                (if (known) lerpColor(BocColors.Outline, BocColors.Accent, k) else BocColors.Warning.copy(alpha = 0.7f)).copy(alpha = alpha),
                top, sz, CornerRadius(d(16f)), style = Stroke(d(if (k > 0.5f) 3f else 1.5f)),
            )
            drawCentered(texts.getValue(label), p(x + 20f, 181f - 6f * k), if (k > 0.5f) BocColors.OnAccent else BocColors.Text)
        }
    }
}

private data class Quad(val label: String, val x: Float, val k: Float, val known: Boolean)
