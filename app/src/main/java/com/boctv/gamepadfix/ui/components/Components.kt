package com.boctv.gamepadfix.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.boctv.gamepadfix.ui.theme.BocColors
import com.boctv.gamepadfix.ui.theme.BocDurations
import com.boctv.gamepadfix.ui.theme.BocSpace
import com.boctv.gamepadfix.ui.theme.BocType
import com.boctv.gamepadfix.ui.theme.LocalMotion

/**
 * Base de tudo que recebe foco: cresce (1,08), sobe um pouco, ganha borda verde e brilho.
 * Funciona com D-pad (OK/Enter) e também com clique de mouse (controle visto como mouse).
 */
@Composable
fun FocusSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(BocSpace.CardRadius),
    radius: Dp = BocSpace.CardRadius,
    onFocused: () -> Unit = {},
    content: @Composable BoxScope.(focused: Boolean) -> Unit,
) {
    val motion = LocalMotion.current
    val interaction = remember { MutableInteractionSource() }
    var focused by remember { mutableStateOf(false) }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        when {
            pressed -> 0.97f
            focused -> motion.focusScale
            else -> 1f
        },
        motion.tween(BocDurations.FOCUS), label = "scale",
    )
    val lift by animateDpAsState(if (focused && !motion.off) -BocSpace.FocusLift else 0.dp, motion.tween(BocDurations.FOCUS), label = "lift")
    val border by animateColorAsState(if (focused) BocColors.Accent else BocColors.Outline.copy(alpha = 0.6f), motion.tween(BocDurations.FOCUS), label = "border")
    val bg by animateColorAsState(if (focused) BocColors.SurfaceHigh else BocColors.Surface, motion.tween(BocDurations.FOCUS), label = "bg")
    val glow by animateFloatAsState(if (focused) 1f else 0f, motion.tween(BocDurations.SLOW), label = "glow")

    Box(
        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = lift.toPx()
            }
            .drawBehind {
                if (glow > 0f) {
                    // brilho: dois anéis translúcidos (barato, sem blur)
                    for ((grow, alpha) in listOf(14.dp to 0.10f, 7.dp to 0.18f)) {
                        val g = grow.toPx() * glow
                        drawRoundRect(
                            color = BocColors.Accent.copy(alpha = alpha * glow),
                            topLeft = Offset(-g, -g),
                            size = Size(size.width + 2 * g, size.height + 2 * g),
                            cornerRadius = CornerRadius(radius.toPx() + g),
                        )
                    }
                }
            }
            .clip(shape)
            .background(bg)
            .border(if (focused) BocSpace.FocusBorder else 1.dp, border, shape)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        content(focused)
    }
}

/** Cartão grande da tela inicial: ícone + título + frase curta. */
@Composable
fun BigCard(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {},
    sharedKey: String? = null,
) {
    FocusSurface(onClick = onClick, modifier = modifier, onFocused = onFocused) { focused ->
        val motion = LocalMotion.current
        val circle by animateColorAsState(if (focused) BocColors.Accent else BocColors.Accent.copy(alpha = 0.14f), motion.tween(BocDurations.FOCUS), label = "circle")
        val tint by animateColorAsState(if (focused) BocColors.OnAccent else BocColors.Accent, motion.tween(BocDurations.FOCUS), label = "tint")
        Column(Modifier.padding(BocSpace.L)) {
            Box(
                Modifier
                    .then(if (sharedKey != null) Modifier.shared(sharedKey) else Modifier)
                    .size(BocSpace.IconLarge + 16.dp)
                    .clip(CircleShape)
                    .background(circle),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(BocSpace.IconLarge - 18.dp))
            }
            Spacer(Modifier.height(BocSpace.M))
            Text(title, style = BocType.CardTitle)
            Spacer(Modifier.height(BocSpace.S))
            Text(description, style = BocType.Caption.copy(color = if (focused) BocColors.Text else BocColors.TextMuted))
        }
    }
}

enum class ChipState { OK, WARN, INFO }

/** Chip da faixa de status: ícone + rótulo + valor (o estado nunca é só cor: ícone e texto mudam juntos). */
@Composable
fun StatusChip(
    label: String,
    value: String,
    state: ChipState,
    modifier: Modifier = Modifier,
    pulse: Boolean = false,
    infoIcon: ImageVector = BocIcons.Code,
) {
    val motion = LocalMotion.current
    val color by animateColorAsState(
        when (state) {
            ChipState.OK -> BocColors.Accent
            ChipState.WARN -> BocColors.Warning
            ChipState.INFO -> BocColors.TextMuted
        },
        motion.tween(BocDurations.SLOW), label = "chip",
    )
    Row(
        modifier
            .clip(RoundedCornerShape(BocSpace.ChipRadius))
            .background(BocColors.Surface)
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(BocSpace.ChipRadius))
            .padding(horizontal = BocSpace.M, vertical = BocSpace.S + 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (pulse && motion.ambient) {
                val t = rememberInfiniteTransition(label = "pulse")
                val a by t.animateFloat(0.55f, 0f, infiniteRepeatable(tween(1400), RepeatMode.Restart), label = "a")
                val s by t.animateFloat(1f, 1.9f, infiniteRepeatable(tween(1400), RepeatMode.Restart), label = "s")
                Box(
                    Modifier
                        .size(BocSpace.IconSmall)
                        .graphicsLayer { scaleX = s; scaleY = s; alpha = a }
                        .clip(CircleShape)
                        .background(color),
                )
            }
            val icon = when (state) {
                ChipState.OK -> BocIcons.Check
                ChipState.WARN -> BocIcons.Warning
                ChipState.INFO -> infoIcon
            }
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(BocSpace.IconSmall))
        }
        Spacer(Modifier.width(BocSpace.S + 2.dp))
        Text("$label ", style = BocType.Caption, maxLines = 1)
        AnimatedContent(
            targetState = value,
            transitionSpec = {
                (fadeIn(motion.tween(BocDurations.SCREEN)) + slideInVertically(motion.tween(BocDurations.SCREEN)) { it / 2 }) togetherWith
                    (fadeOut(motion.tween(BocDurations.FAST)) + slideOutVertically(motion.tween(BocDurations.FAST)) { -it / 2 })
            },
            label = "chipValue",
        ) { v -> Text(v, style = BocType.Label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

/** Toggle com mola. O estado aparece em texto ("Ligado"/"Desligado"), não só na cor. */
@Composable
fun BocToggle(label: String, description: String, checked: Boolean, onToggle: (Boolean) -> Unit, modifier: Modifier = Modifier, onFocused: () -> Unit = {}) {
    val motion = LocalMotion.current
    FocusSurface(onClick = { onToggle(!checked) }, modifier = modifier, onFocused = onFocused) { _ ->
        Row(Modifier.padding(horizontal = BocSpace.L, vertical = BocSpace.M), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, style = BocType.CardTitle)
                Text(description, style = BocType.Caption)
            }
            Spacer(Modifier.width(BocSpace.L))
            Text(if (checked) "Ligado" else "Desligado", style = BocType.Label.copy(color = if (checked) BocColors.Accent else BocColors.TextMuted))
            Spacer(Modifier.width(BocSpace.M))
            val track by animateColorAsState(if (checked) BocColors.Accent else BocColors.Outline, motion.tween(BocDurations.FOCUS), label = "track")
            val x by animateDpAsState(if (checked) 30.dp else 0.dp, motion.spring(), label = "thumb")
            Box(
                Modifier
                    .size(width = 68.dp, height = 38.dp)
                    .clip(CircleShape)
                    .background(track)
                    .padding(4.dp),
            ) {
                Box(
                    Modifier
                        .offset(x = x)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    if (checked) Icon(BocIcons.Check, null, tint = BocColors.AccentDim, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

/** Check desenhado em ~300 ms para confirmações ("Salvo", "Aplicado"). [key] muda = anima de novo. */
@Composable
fun ConfirmCheck(key: Any?, modifier: Modifier = Modifier, size: Dp = 40.dp, color: Color = BocColors.Accent) {
    val motion = LocalMotion.current
    val progress = remember { Animatable(0f) }
    LaunchedEffect(key) {
        progress.snapTo(0f)
        progress.animateTo(1f, motion.tween(BocDurations.SLOW))
    }
    Canvas(modifier.size(size)) {
        val w = this.size.width
        drawCircle(color.copy(alpha = 0.18f * progress.value), radius = w / 2)
        val path = Path().apply {
            moveTo(w * 0.26f, w * 0.52f)
            lineTo(w * 0.44f, w * 0.70f)
            lineTo(w * 0.76f, w * 0.34f)
        }
        val measure = PathMeasure().apply { setPath(path, false) }
        val partial = Path()
        measure.getSegment(0f, measure.length * progress.value, partial, true)
        drawPath(partial, color, style = Stroke(width = w * 0.09f, cap = StrokeCap.Round))
    }
}

/** Linha de dicas de navegação no rodapé. */
@Composable
fun NavHint(text: String, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.Start) {
        Text(text, style = BocType.Caption)
    }
}

/** Item de lista grande: ícone + título + descrição. */
@Composable
fun ListButton(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {},
) {
    FocusSurface(onClick = onClick, modifier = modifier, onFocused = onFocused) { focused ->
        val motion = LocalMotion.current
        val tint by animateColorAsState(if (focused) BocColors.Accent else BocColors.TextMuted, motion.tween(BocDurations.FOCUS), label = "tint")
        Row(Modifier.padding(horizontal = BocSpace.L, vertical = BocSpace.M), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(34.dp))
            Spacer(Modifier.width(BocSpace.M + 4.dp))
            Column {
                Text(title, style = BocType.CardTitle)
                Text(description, style = BocType.Caption.copy(color = if (focused) BocColors.Text else BocColors.TextMuted))
            }
        }
    }
}

/** Cabeçalho das telas internas: ícone (compartilhado com o cartão do Início) + título + subtítulo. */
@Composable
fun ScreenHeader(icon: ImageVector, title: String, subtitle: String, sharedKey: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .then(if (sharedKey != null) Modifier.shared(sharedKey) else Modifier)
                .size(64.dp)
                .clip(CircleShape)
                .background(BocColors.Accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = BocColors.Accent, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.width(BocSpace.M))
        Column {
            Text(title, style = BocType.Headline)
            Text(subtitle, style = BocType.Caption)
        }
    }
}

/** Botão compacto (pílula): ícone + texto. */
@Composable
fun ActionChip(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {},
) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(BocSpace.ChipRadius),
        radius = BocSpace.ChipRadius,
        onFocused = onFocused,
    ) { focused ->
        val motion = LocalMotion.current
        val tint by animateColorAsState(if (focused) BocColors.Accent else BocColors.TextMuted, motion.tween(BocDurations.FOCUS), label = "tint")
        Row(Modifier.padding(horizontal = BocSpace.L, vertical = BocSpace.S + 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(BocSpace.IconSmall))
            Spacer(Modifier.width(BocSpace.S + 2.dp))
            Text(text, style = BocType.Label)
        }
    }
}
