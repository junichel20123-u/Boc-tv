package com.boctv.gamepadfix.ui.wizard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.boctv.gamepadfix.Store
import com.boctv.gamepadfix.Suggestion
import com.boctv.gamepadfix.ui.components.ActionChip
import com.boctv.gamepadfix.ui.components.BocIcons
import com.boctv.gamepadfix.ui.components.ConfirmCheck
import com.boctv.gamepadfix.ui.components.NavHint
import com.boctv.gamepadfix.ui.components.ScreenHeader
import com.boctv.gamepadfix.ui.nav.Dest
import com.boctv.gamepadfix.ui.nav.requestFocusSafely
import com.boctv.gamepadfix.ui.theme.BocColors
import com.boctv.gamepadfix.ui.theme.BocDurations
import com.boctv.gamepadfix.ui.theme.BocSpace
import com.boctv.gamepadfix.ui.theme.BocTheme
import com.boctv.gamepadfix.ui.theme.BocType
import com.boctv.gamepadfix.ui.theme.LocalMotion
import kotlinx.coroutines.delay

/** Ações do assistente (a UI não conhece a lógica). */
class WizardActions(
    val start: () -> Unit,
    val apply: (alvo: String) -> Unit,
    val confirmInBrowser: () -> Unit,
    val openAdvanced: () -> Unit,
)

@Composable
fun WizardScreen(state: WizardUiState, actions: WizardActions) {
    val motion = LocalMotion.current
    Column(
        Modifier
            .fillMaxSize()
            .background(BocColors.Background)
            .padding(horizontal = BocSpace.SafeHorizontal, vertical = BocSpace.SafeVertical),
    ) {
        ScreenHeader(
            Dest.Wizard.icon, "Assistente de correção",
            state.deviceName ?: "Nenhum controle de videogame encontrado",
            sharedKey = "icon-${Dest.Wizard.name}",
        )
        Spacer(Modifier.height(BocSpace.L))
        Row(Modifier.weight(1f)) {
            StepRail(state)
            Spacer(Modifier.width(BocSpace.XL))
            AnimatedContent(
                targetState = state.step,
                transitionSpec = {
                    (fadeIn(motion.tween(BocDurations.SCREEN)) + slideInVertically(motion.tween(BocDurations.SCREEN)) { it / 10 }) togetherWith
                        (fadeOut(motion.tween(BocDurations.FAST)) + slideOutVertically(motion.tween(BocDurations.FAST)) { -it / 14 })
                },
                label = "step",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) { step ->
                when (step) {
                    WizardStep.INTRO -> Intro(state, actions)
                    WizardStep.REST -> Rest(state)
                    WizardStep.L2 -> TriggerStep("L2", state)
                    WizardStep.R2 -> TriggerStep("R2", state)
                    WizardStep.STICK -> StickStep(state)
                    WizardStep.RESULT -> Result(state, actions)
                }
            }
        }
        NavHint(
            if (state.step in setOf(WizardStep.REST, WizardStep.L2, WizardStep.R2, WizardStep.STICK))
                "VOLTAR no controle remoto cancela  ·  No controle de videogame, segure B ou View + Menu por 1,5 s para sair"
            else "Setas para escolher  ·  OK para confirmar  ·  VOLTAR para sair",
        )
    }
}

// ---------- régua de passos ----------

@Composable
private fun StepRail(state: WizardUiState) {
    val motion = LocalMotion.current
    val steps = listOf(WizardStep.REST, WizardStep.L2, WizardStep.R2, WizardStep.STICK, WizardStep.RESULT)
    Column(Modifier.width(250.dp), verticalArrangement = Arrangement.spacedBy(BocSpace.M)) {
        steps.forEachIndexed { i, s ->
            val done = state.step.ordinal > s.ordinal
            val active = state.step == s
            val color by animateColorAsState(
                when {
                    active -> BocColors.Accent
                    done -> BocColors.Accent.copy(alpha = 0.7f)
                    else -> BocColors.Outline
                },
                motion.tween(BocDurations.SCREEN), label = "rail",
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (active) color else BocColors.Surface),
                    contentAlignment = Alignment.Center,
                ) {
                    if (done) Icon(BocIcons.Check, contentDescription = null, tint = BocColors.Accent, modifier = Modifier.size(24.dp))
                    else Text("${i + 1}", style = BocType.Label.copy(color = if (active) BocColors.OnAccent else BocColors.TextMuted))
                }
                Spacer(Modifier.width(BocSpace.M))
                Text(
                    s.title,
                    style = if (active) BocType.CardTitle else BocType.Label.copy(color = if (done) BocColors.Text else BocColors.TextMuted),
                )
            }
        }
    }
}

// ---------- etapas ----------

@Composable
private fun Intro(state: WizardUiState, actions: WizardActions) {
    val start = remember { FocusRequester() }
    LaunchedEffect(Unit) { start.requestFocusSafely() }
    Column {
        Text("Vamos corrigir L2 e R2", style = BocType.Headline)
        Spacer(Modifier.height(BocSpace.S))
        Text("Vou pedir para você apertar os gatilhos. Leva uns 20 segundos e no fim eu sugiro o perfil certo.", style = BocType.Body)
        Spacer(Modifier.height(BocSpace.S))
        Text("Use o controle de videogame que você quer corrigir.", style = BocType.Caption)
        if (state.deviceName == null) {
            Spacer(Modifier.height(BocSpace.M))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(BocIcons.Warning, contentDescription = null, tint = BocColors.Warning, modifier = Modifier.size(BocSpace.IconSmall))
                Spacer(Modifier.width(BocSpace.S))
                Text("Nenhum controle encontrado. Ligue ou pareie antes de começar.", style = BocType.Label.copy(color = BocColors.Warning))
            }
        }
        Spacer(Modifier.height(BocSpace.XL))
        ActionChip(BocIcons.Check, "Começar", onClick = actions.start, modifier = Modifier.focusRequester(start))
    }
}

@Composable
private fun Rest(state: WizardUiState) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CountdownRing(state.progress, state.secondsLeft, 150.dp)
        Spacer(Modifier.width(BocSpace.XL))
        Column {
            Text("Solte todos os botões", style = BocType.Headline)
            Spacer(Modifier.height(BocSpace.S))
            Text("Estou medindo o controle parado.", style = BocType.Body)
        }
    }
}

@Composable
private fun TriggerStep(label: String, state: WizardUiState) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TriggerGlyph(label, state.progress, state.detected, Modifier.size(width = 150.dp, height = 210.dp))
        Spacer(Modifier.width(BocSpace.XL))
        Column {
            Text("Aperte $label até o fim e solte", style = BocType.Headline)
            Spacer(Modifier.height(BocSpace.M))
            DetectStatus(state)
        }
    }
}

@Composable
private fun StickStep(state: WizardUiState) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        StickGlyph(state.detected, Modifier.size(170.dp))
        Spacer(Modifier.width(BocSpace.XL))
        Column {
            Text("Gire o analógico direito", style = BocType.Headline)
            Spacer(Modifier.height(BocSpace.M))
            DetectStatus(state)
        }
    }
}

/** Barra "detectando", e depois "Detectado!" com check, ou o aviso de tempo esgotado. */
@Composable
private fun DetectStatus(state: WizardUiState) {
    val motion = LocalMotion.current
    val p by animateFloatAsState(state.progress, motion.spring(), label = "detect")
    Box(
        Modifier
            .size(width = 420.dp, height = 22.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(BocColors.Surface),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(p.coerceIn(0f, 1f))
                .background(if (state.timedOut) BocColors.Warning else BocColors.Accent),
        )
    }
    Spacer(Modifier.height(BocSpace.M))
    AnimatedContent(
        targetState = when {
            state.detected -> 1
            state.timedOut -> 2
            else -> 0
        },
        transitionSpec = { fadeIn(motion.tween(BocDurations.FAST)) togetherWith fadeOut(motion.tween(BocDurations.FAST)) },
        label = "status",
    ) { s ->
        when (s) {
            1 -> Row(verticalAlignment = Alignment.CenterVertically) {
                ConfirmCheck(key = "ok")
                Spacer(Modifier.width(BocSpace.S))
                Text("Detectado!", style = BocType.CardTitle.copy(color = BocColors.Accent))
            }
            2 -> Row(verticalAlignment = Alignment.CenterVertically) {
                Shake { Icon(BocIcons.Warning, contentDescription = null, tint = BocColors.Warning, modifier = Modifier.size(36.dp)) }
                Spacer(Modifier.width(BocSpace.S))
                Text("Não detectei nada. Seguindo assim mesmo.", style = BocType.Label.copy(color = BocColors.Warning))
            }
            else -> Text("Detectando…  ${state.secondsLeft} s", style = BocType.Label.copy(color = BocColors.TextMuted))
        }
    }
}

@Composable
private fun Result(state: WizardUiState, actions: WizardActions) {
    val r = state.result ?: return
    val ok = r.suggestion.profileId != null
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocusSafely() }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (ok) SuccessBurst(Modifier.size(96.dp))
            else Shake { Icon(BocIcons.Warning, contentDescription = null, tint = BocColors.Warning, modifier = Modifier.size(80.dp)) }
            Spacer(Modifier.width(BocSpace.L))
            Column {
                Text(r.suggestion.headline, style = BocType.Headline)
                Text(r.suggestion.reason, style = BocType.Body)
            }
        }
        Spacer(Modifier.height(BocSpace.M))
        Fact("Gatilho L2", r.suggestion.l2Text)
        Fact("Gatilho R2", r.suggestion.r2Text)
        Fact("Analógico direito", r.stickText)
        if (ok) Fact("Perfil sugerido", r.profileName ?: "", highlight = true)
        Spacer(Modifier.height(BocSpace.L))
        if (ok) {
            Row(horizontalArrangement = Arrangement.spacedBy(BocSpace.M)) {
                ApplyChip("Better xCloud", Store.XCLOUD in state.applied, { actions.apply(Store.XCLOUD) }, Modifier.focusRequester(first))
                ApplyChip("TV Bro", Store.TVBRO in state.applied, { actions.apply(Store.TVBRO) })
            }
            Spacer(Modifier.height(BocSpace.M))
            Row(horizontalArrangement = Arrangement.spacedBy(BocSpace.M)) {
                ActionChip(BocIcons.Code, "Confirmar no navegador", onClick = actions.confirmInBrowser)
                ActionChip(BocIcons.Back, "Refazer", onClick = actions.start)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(BocSpace.M)) {
                ActionChip(BocIcons.Back, "Refazer", onClick = actions.start, modifier = Modifier.focusRequester(first))
                ActionChip(BocIcons.Tools, "Diagnóstico completo", onClick = actions.openAdvanced)
            }
        }
    }
}

@Composable
private fun ApplyChip(app: String, applied: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ActionChip(BocIcons.Check, if (applied) "Aplicado no $app" else "Usar no $app", onClick = onClick, modifier = modifier)
        if (applied) {
            Spacer(Modifier.width(BocSpace.S))
            ConfirmCheck(key = app, size = 34.dp)
        }
    }
}

@Composable
private fun Fact(label: String, value: String, highlight: Boolean = false) {
    Row(Modifier.padding(vertical = 2.dp)) {
        Text("$label: ", style = BocType.Label.copy(color = BocColors.TextMuted))
        Text(value, style = BocType.Label.copy(color = if (highlight) BocColors.Accent else BocColors.Text))
    }
}

// ---------- animações ----------

/** Sucesso: círculo entra com mola, anel se expande e some, check é desenhado. */
@Composable
fun SuccessBurst(modifier: Modifier = Modifier) {
    val motion = LocalMotion.current
    val scale = remember { Animatable(if (motion.off) 1f else 0f) }
    val ring = remember { Animatable(if (motion.off) 1f else 0f) }
    LaunchedEffect(Unit) {
        scale.animateTo(1f, motion.spring())
    }
    LaunchedEffect(Unit) {
        ring.animateTo(1f, motion.tween(BocDurations.SLOW * 2))
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2
            if (!motion.reduced && ring.value < 1f) {
                drawCircle(BocColors.Accent.copy(alpha = 0.5f * (1f - ring.value)), r * (0.8f + 0.6f * ring.value), style = Stroke(r * 0.08f))
            }
            drawCircle(BocColors.Accent.copy(alpha = 0.18f), r * scale.value)
            drawCircle(BocColors.Accent, r * 0.72f * scale.value, style = Stroke(r * 0.08f))
        }
        ConfirmCheck(key = "burst", size = 64.dp)
    }
}

/** Alerta: balança rapidamente (desligado no modo reduzido). */
@Composable
fun Shake(content: @Composable () -> Unit) {
    val motion = LocalMotion.current
    val x = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (!motion.reduced && !motion.off) {
            x.animateTo(0f, keyframes {
                durationMillis = motion.ms(BocDurations.SLOW)
                -12f at durationMillis / 6
                12f at durationMillis * 2 / 6
                -8f at durationMillis * 3 / 6
                8f at durationMillis * 4 / 6
                0f at durationMillis
            })
        }
    }
    Box(Modifier.offset(x = x.value.dp)) { content() }
}

@Composable
private fun CountdownRing(progress: Float, seconds: Int, size: Dp) {
    val motion = LocalMotion.current
    val p by animateFloatAsState(progress, motion.tween(BocDurations.FAST), label = "ring")
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = this.size.minDimension * 0.08f
            drawCircle(BocColors.Surface, style = Stroke(stroke))
            drawArc(BocColors.Accent, -90f, 360f * p, false, style = Stroke(stroke, cap = StrokeCap.Round),
                topLeft = Offset(stroke / 2, stroke / 2), size = Size(this.size.width - stroke, this.size.height - stroke))
        }
        Text("$seconds", style = BocType.Display)
    }
}

/** Gatilho desenhado: afunda conforme o progresso; seta indica "aperte" até detectar. */
@Composable
private fun TriggerGlyph(label: String, progress: Float, detected: Boolean, modifier: Modifier) {
    val motion = LocalMotion.current
    val p by animateFloatAsState(progress, motion.spring(), label = "glyph")
    val bob = if (motion.ambient && !detected) {
        val t = rememberInfiniteTransition(label = "bob")
        t.animateFloat(0f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "b").value
    } else 0f
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // seta para baixo
            val ay = h * 0.06f + bob * h * 0.05f
            val arrow = Path().apply {
                moveTo(w * 0.5f, ay + h * 0.16f); lineTo(w * 0.36f, ay + h * 0.04f); lineTo(w * 0.64f, ay + h * 0.04f); close()
            }
            if (!detected) drawPath(arrow, BocColors.Accent.copy(alpha = 0.85f))
            // gatilho (desce com o progresso)
            val top = h * 0.30f + p * h * 0.16f
            drawRoundRect(
                if (detected) BocColors.Accent else BocColors.SurfaceHigh,
                topLeft = Offset(w * 0.18f, top), size = Size(w * 0.64f, h * 0.42f), cornerRadius = CornerRadius(w * 0.22f),
            )
            drawRoundRect(
                BocColors.Accent.copy(alpha = 0.35f + 0.65f * p),
                topLeft = Offset(w * 0.18f, top), size = Size(w * 0.64f, h * 0.42f), cornerRadius = CornerRadius(w * 0.22f),
                style = Stroke(w * 0.03f),
            )
            // corpo do controle embaixo
            drawRoundRect(BocColors.Surface, topLeft = Offset(0f, h * 0.78f), size = Size(w, h * 0.22f), cornerRadius = CornerRadius(w * 0.12f))
        }
        Text(label, style = BocType.Headline.copy(color = if (detected) BocColors.OnAccent else BocColors.Text), modifier = Modifier.offset(y = 18.dp))
    }
}

/** Analógico desenhado com um ponto girando (dica de "gire"). */
@Composable
private fun StickGlyph(detected: Boolean, modifier: Modifier) {
    val motion = LocalMotion.current
    val angle = if (motion.ambient && !detected) {
        val t = rememberInfiniteTransition(label = "spin")
        t.animateFloat(0f, 360f, infiniteRepeatable(tween(1600)), label = "a").value
    } else 45f
    Canvas(modifier) {
        val r = size.minDimension / 2
        drawCircle(BocColors.Surface, r)
        drawCircle(if (detected) BocColors.Accent else BocColors.Outline, r, style = Stroke(r * 0.05f))
        val rad = Math.toRadians(angle.toDouble())
        val c = Offset(center.x + (r * 0.42f * kotlin.math.cos(rad)).toFloat(), center.y + (r * 0.42f * kotlin.math.sin(rad)).toFloat())
        drawCircle(if (detected) BocColors.Accent else BocColors.AccentDim, r * 0.42f, c)
        drawCircle(BocColors.Accent, r * 0.42f, c, style = Stroke(r * 0.05f))
    }
}

// ---------- previews com dados falsos ----------

internal val FAKE_RESULT = WizardUiState(
    step = WizardStep.RESULT,
    deviceName = "8BitDo Ultimate 2 Wireless",
    detected = true,
    result = WizardResult(
        Suggestion(
            "z-rz-menos1", "Encontramos o problema",
            "L2/R2 chegam por um eixo fora do padrão. O perfil converte esse eixo em gatilho.",
            "Analógico (eixo Z, de −1 a 1)", "Analógico (eixo RZ, de −1 a 1)",
        ),
        "Z/RZ como gatilho (repouso −1)",
        "Eixos RX/RY",
    ),
)

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun WizardPreview() = BocTheme {
    WizardScreen(FAKE_RESULT, WizardActions({}, {}, {}, {}))
}
