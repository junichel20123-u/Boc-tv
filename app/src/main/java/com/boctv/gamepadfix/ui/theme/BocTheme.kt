package com.boctv.gamepadfix.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

/**
 * Tema único do app: cores, tipografia, espaçamentos e animações.
 * Mudar a aparência = mudar só este arquivo.
 */
object BocColors {
    val Background = Color(0xFF0E1116)
    val Surface = Color(0xFF181D25)
    val SurfaceHigh = Color(0xFF232A35)
    val Outline = Color(0xFF3A4452)
    val Accent = Color(0xFF4CD964)          // verde do ícone
    val AccentDim = Color(0xFF2E8A3F)
    val OnAccent = Color(0xFF06210D)
    val Text = Color(0xFFF2F5F8)
    val TextMuted = Color(0xFFB4BEC9)       // contraste ~10:1 sobre o fundo
    val Warning = Color(0xFFFFC857)
    val Error = Color(0xFFFF6B6B)
}

/** Interface de 3 metros: nada abaixo de 18sp. */
object BocType {
    val Display = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.Bold, color = BocColors.Text, lineHeight = 46.sp)
    val Headline = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.SemiBold, color = BocColors.Text, lineHeight = 36.sp)
    val CardTitle = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = BocColors.Text, lineHeight = 29.sp)
    val Body = TextStyle(fontSize = 21.sp, fontWeight = FontWeight.Normal, color = BocColors.Text, lineHeight = 28.sp)
    val Label = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Medium, color = BocColors.Text, lineHeight = 24.sp)
    val Caption = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Normal, color = BocColors.TextMuted, lineHeight = 23.sp)
}

object BocSpace {
    /** Margem de segurança contra overscan (~5% de 960x540dp). */
    val SafeHorizontal = 48.dp
    val SafeVertical = 27.dp
    val XS = 4.dp
    val S = 8.dp
    val M = 16.dp
    val L = 24.dp
    val XL = 32.dp
    val CardRadius = 20.dp
    val ChipRadius = 28.dp
    val FocusBorder = 3.dp
    val FocusLift = 6.dp
    val IconLarge = 64.dp
    val IconSmall = 26.dp
}

/**
 * Marca discreta "m.jr" no canto superior esquerdo do app (não aparece no launcher).
 * Fica na faixa vazia acima dos cabeçalhos: não cobre nenhum botão e não recebe foco.
 */
object BocMark {
    const val TEXT = "m.jr"
    val Style = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 1.sp,
        color = Color.White.copy(alpha = 0.40f),
    )
    val Top = 6.dp
    val Start = 48.dp // alinhada com a margem de segurança dos cabeçalhos
}

/** Durações base (ms) e curvas. Use sempre via [Motion] para respeitar o sistema e o modo reduzido. */
object BocDurations {
    const val FAST = 150
    const val FOCUS = 180
    const val SCREEN = 260
    const val SLOW = 300
    const val FOCUS_SCALE = 1.08f
    const val FOCUS_SCALE_REDUCED = 1.04f
    val Natural = CubicBezierEasing(0.2f, 0f, 0f, 1f)          // "emphasized decelerate"
    val Exit = CubicBezierEasing(0.3f, 0f, 1f, 1f)
}

/**
 * Animações efetivas.
 * - [systemScale]: "Escala de duração do animador" das opções do desenvolvedor (0 = animações desligadas).
 *   O Compose já aplica essa escala às animações sozinho (MotionDurationScale), então [ms] NÃO multiplica
 *   por ela; só os atrasos manuais ([delayMs]) precisam.
 * - [reduced]: modo para TVs/boxes fracos (padrão ligado em aparelhos de pouca RAM).
 */
@Immutable
data class Motion(val systemScale: Float = 1f, val reduced: Boolean = false) {
    val off get() = systemScale == 0f

    fun ms(base: Int): Int = when {
        off -> 0
        reduced -> (base * 0.6f).toInt()
        else -> base
    }

    /** Para delay() em corrotinas, que o Compose não escala. */
    fun delayMs(base: Int): Long = (ms(base) * systemScale).toLong()

    fun <T> tween(base: Int = BocDurations.FOCUS): FiniteAnimationSpec<T> =
        if (off) snap() else androidx.compose.animation.core.tween(ms(base), easing = BocDurations.Natural)

    /** Mola para seletores e toggles (vira tween curto no modo reduzido). */
    fun <T> spring(): FiniteAnimationSpec<T> = when {
        off -> snap()
        reduced -> androidx.compose.animation.core.tween(ms(BocDurations.FAST), easing = BocDurations.Natural)
        else -> androidx.compose.animation.core.spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
    }

    val focusScale get() = if (reduced || off) BocDurations.FOCUS_SCALE_REDUCED else BocDurations.FOCUS_SCALE

    /** Animações contínuas (pulsar, brilho) só fora do modo reduzido. */
    val ambient get() = !reduced && !off

    companion object {
        fun from(ctx: Context, reducedPref: Boolean?): Motion {
            val scale = try {
                Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
            } catch (t: Throwable) {
                1f
            }
            val lowRam = ctx.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true
            return Motion(systemScale = scale, reduced = reducedPref ?: lowRam)
        }
    }
}

val LocalMotion = staticCompositionLocalOf { Motion() }

@Composable
fun BocTheme(motion: Motion = Motion(), content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = BocColors.Accent,
        onPrimary = BocColors.OnAccent,
        background = BocColors.Background,
        onBackground = BocColors.Text,
        surface = BocColors.Surface,
        onSurface = BocColors.Text,
        surfaceVariant = BocColors.SurfaceHigh,
        onSurfaceVariant = BocColors.TextMuted,
        error = BocColors.Error,
        border = BocColors.Outline,
    )
    CompositionLocalProvider(LocalMotion provides motion) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
