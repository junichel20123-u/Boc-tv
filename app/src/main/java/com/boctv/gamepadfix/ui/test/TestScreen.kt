package com.boctv.gamepadfix.ui.test

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.activity.compose.BackHandler
import com.boctv.gamepadfix.ui.components.ConfirmCheck
import kotlinx.coroutines.delay
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.boctv.gamepadfix.ui.components.ActionChip
import com.boctv.gamepadfix.ui.components.BocIcons
import com.boctv.gamepadfix.ui.components.NavHint
import com.boctv.gamepadfix.ui.components.ScreenHeader
import com.boctv.gamepadfix.ui.input.PadButton
import com.boctv.gamepadfix.ui.nav.Dest
import com.boctv.gamepadfix.ui.nav.requestFocusSafely
import com.boctv.gamepadfix.ui.theme.BocColors
import com.boctv.gamepadfix.ui.theme.BocDurations
import com.boctv.gamepadfix.ui.theme.BocSpace
import com.boctv.gamepadfix.ui.theme.BocTheme
import com.boctv.gamepadfix.ui.theme.BocType
import com.boctv.gamepadfix.ui.theme.LocalMotion

/**
 * Testar controle: desenho que acende ao vivo, barras de L2/R2 e detalhes técnicos recolhidos.
 * Os botões do controle de videogame são capturados nesta tela (a Activity cuida disso);
 * o controle remoto navega entre "Detalhes avançados" e "Corrigir L2/R2".
 */
@Composable
fun TestScreen(
    state: TestUiState,
    focusedIndex: Int,
    onFocusIndex: (Int) -> Unit,
    onFix: () -> Unit,
    initialDetails: Boolean = false,
    onLearn: () -> Unit = {},
    onCancelLearn: () -> Unit = {},
    initialBack: Boolean = false,
) {
    val motion = LocalMotion.current
    var details by remember { mutableStateOf(initialDetails) }
    var manualBack by remember { mutableStateOf(initialBack) }
    val requesters = remember { List(4) { FocusRequester() } }
    LaunchedEffect(Unit) { requesters[focusedIndex.coerceIn(0, 3)].requestFocusSafely() }

    // Botão extra apertado: mostra a traseira (e mantém 1,5 s depois de soltar)
    var extraRecent by remember { mutableStateOf(false) }
    val extraDown = state.extrasPressed.isNotEmpty() || state.leftPaddleDown || state.rightPaddleDown
    LaunchedEffect(extraDown) {
        if (extraDown) extraRecent = true else { delay(1500); extraRecent = false }
    }
    val showBack = manualBack || state.learning in 1..3 || extraRecent
    // VOLTAR durante "Identificar pás" cancela a identificação, sem sair da tela
    BackHandler(enabled = state.learning in 1..2) { onCancelLearn() }

    Column(
        Modifier
            .fillMaxSize()
            .background(BocColors.Background)
            .padding(horizontal = BocSpace.SafeHorizontal, vertical = BocSpace.SafeVertical),
    ) {
        ScreenHeader(
            Dest.Test.icon, "Testar controle",
            if (state.connected) state.name else "Nenhum controle de videogame encontrado",
            sharedKey = "icon-${Dest.Test.name}",
        )
        Spacer(Modifier.height(BocSpace.M))
        Row(
            Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TriggerBar("Gatilho L2", state.l2, state.l2Analog, state.connected)
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = BocSpace.L),
                contentAlignment = Alignment.Center,
            ) {
                FlipView(showBack, state)
                if (!state.connected) EmptyState()
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) { LearnBanner(state.learning, state) }
                DetailsOverlay(details, state)
            }
            TriggerBar("Gatilho R2", state.r2, state.r2Analog, state.connected)
        }
        Spacer(Modifier.height(BocSpace.S))
        PressedLine(state.pressed, state.extrasPressed)
        ExtrasLine(state.extrasSeen, state.extrasPressed)
        Spacer(Modifier.height(BocSpace.M))
        Row(horizontalArrangement = Arrangement.spacedBy(BocSpace.M), verticalAlignment = Alignment.CenterVertically) {
            ActionChip(
                icon = BocIcons.Code,
                text = if (details) "Esconder detalhes" else "Detalhes",
                onClick = { details = !details },
                onFocused = { onFocusIndex(0) },
                modifier = Modifier.focusRequester(requesters[0]),
            )
            ActionChip(
                icon = BocIcons.Sliders,
                text = "Corrigir L2/R2",
                onClick = onFix,
                onFocused = { onFocusIndex(1) },
                modifier = Modifier.focusRequester(requesters[1]),
            )
            ActionChip(
                icon = BocIcons.Back,
                text = if (showBack) "Ver frente" else "Ver trás",
                onClick = { manualBack = !showBack },
                onFocused = { onFocusIndex(2) },
                modifier = Modifier.focusRequester(requesters[2]),
            )
            ActionChip(
                icon = BocIcons.Gamepad,
                text = if (state.paddleLeft == null) "Identificar pás" else "Identificar de novo",
                onClick = {
                    manualBack = true
                    onLearn()
                },
                onFocused = { onFocusIndex(3) },
                modifier = Modifier.focusRequester(requesters[3]),
            )
        }
        Spacer(Modifier.height(BocSpace.S))
        ExitHint(state.exitHolding, state.suggestNintendo)
    }
}

private const val EXIT_BAR_MS = 1500

/**
 * Rodapé: como sair (todos os botões do controle de videogame são testados nesta tela).
 * Enquanto B ou View + Menu estão seguros, vira uma barra que enche em 1,5 s.
 * Se o controle parece estar no modo Switch, sugere o layout Nintendo → Xbox.
 */
@Composable
private fun ExitHint(holding: Boolean, suggestNintendo: Boolean) {
    val motion = LocalMotion.current
    // Mesmo tempo da Activity (TvActivity.EXIT_HOLD_MS); sem animações, a barra já aparece cheia.
    val progress by animateFloatAsState(
        if (holding) 1f else 0f,
        when {
            motion.off -> snap()
            holding -> tween(EXIT_BAR_MS, easing = LinearEasing)
            else -> motion.tween(BocDurations.FAST)
        },
        label = "sair",
    )
    if (holding) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BocSpace.M)) {
            Box(
                Modifier
                    .width(240.dp)
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(BocColors.Surface),
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress)
                        .background(BocColors.Accent),
                )
            }
            Text("Saindo do teste…  solte para continuar testando", style = BocType.Caption.copy(color = BocColors.Text))
        }
    } else if (suggestNintendo) {
        NavHint("Modo Switch? Ligue Nintendo → Xbox em Meus apps  ·  Sair: segure B ou View + Menu")
    } else {
        NavHint("Para sair: segure B ou View + Menu por 1,5 s  ·  ou VOLTAR no controle remoto")
    }
}

/** Barra vertical que enche com o gatilho; porcentagem e tipo em texto (não só cor). */
@Composable
private fun TriggerBar(label: String, value: Float, analog: Boolean, enabled: Boolean) {
    val motion = LocalMotion.current
    val v by animateFloatAsState(value, motion.spring(), label = label)
    val full = value >= 0.98f
    val border by animateColorAsState(if (full) BocColors.Accent else BocColors.Outline, motion.tween(BocDurations.FAST), label = "b")
    Column(Modifier.width(132.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = BocType.Label)
        Spacer(Modifier.height(BocSpace.S))
        Box(
            Modifier
                .size(width = 64.dp, height = 150.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(BocColors.Surface)
                .border(if (full) 3.dp else 1.5.dp, border, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(v.coerceIn(0f, 1f))
                    .background(BocColors.Accent.copy(alpha = if (enabled) 1f else 0.3f)),
            )
        }
        Spacer(Modifier.height(BocSpace.S))
        Text("${(value * 100).toInt()}%", style = BocType.CardTitle)
        Text(if (!enabled) "—" else if (analog) "Analógico" else "Só liga/desliga", style = BocType.Caption)
    }
}

@Composable
private fun PressedLine(pressed: Set<PadButton>, extras: Set<String>) {
    val names = PadButton.entries.filter { it in pressed }.map { it.label } + extras.sorted()
    val text = if (names.isEmpty()) "Aperte qualquer botão do controle"
    else "Apertado agora: " + names.joinToString(", ")
    Text(
        text,
        style = BocType.Body.copy(color = if (pressed.isEmpty()) BocColors.TextMuted else BocColors.Accent),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Botões extras detectados: cada um vira um chip que acende quando apertado (texto + cor + borda). */
@Composable
private fun ExtrasLine(seen: List<String>, pressed: Set<String>) {
    val motion = LocalMotion.current
    Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Botões extras: ", style = BocType.Caption)
        if (seen.isEmpty()) {
            Text("nenhum detectado ainda (aperte as pás traseiras ou outros botões)", style = BocType.Caption)
        }
        seen.take(6).forEach { name ->
            val on = name in pressed
            val bg by animateColorAsState(if (on) BocColors.Accent else BocColors.Surface, motion.tween(BocDurations.FAST), label = "x")
            Text(
                if (on) "● $name" else name,
                style = BocType.Label.copy(color = if (on) BocColors.OnAccent else BocColors.Text),
                maxLines = 1,
                modifier = Modifier
                    .padding(end = BocSpace.S)
                    .clip(RoundedCornerShape(BocSpace.ChipRadius))
                    .background(bg)
                    .border(1.dp, if (on) BocColors.Accent else BocColors.Outline, RoundedCornerShape(BocSpace.ChipRadius))
                    .padding(horizontal = 12.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun EmptyState() {
    Column(
        Modifier
            .clip(RoundedCornerShape(BocSpace.CardRadius))
            .background(BocColors.Background.copy(alpha = 0.85f))
            .padding(horizontal = BocSpace.XL, vertical = BocSpace.L),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(BocIcons.Gamepad, contentDescription = null, tint = BocColors.Warning, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(BocSpace.S))
        Text("Ligue ou pareie o controle", style = BocType.CardTitle)
        Text("Ele aparece aqui sozinho quando for detectado.", style = BocType.Caption)
    }
}

/**
 * Frente ↔ traseira com giro 3D (rotationY). Na metade do giro troca o desenho;
 * no modo reduzido vira um fade simples.
 */
@Composable
private fun FlipView(back: Boolean, state: TestUiState) {
    val motion = LocalMotion.current
    if (motion.reduced || motion.off) {
        AnimatedContent(
            targetState = back,
            transitionSpec = { fadeIn(motion.tween(BocDurations.FAST)) togetherWith fadeOut(motion.tween(BocDurations.FAST)) },
            label = "flip",
        ) { b -> FaceOrBack(b, state) }
        return
    }
    val rot by animateFloatAsState(if (back) 180f else 0f, motion.tween(BocDurations.SLOW + 120), label = "rot")
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                rotationY = rot
                cameraDistance = 14f * density
            },
    ) {
        if (rot <= 90f) FaceOrBack(false, state)
        else Box(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }) { FaceOrBack(true, state) }
    }
}

@Composable
private fun FaceOrBack(back: Boolean, state: TestUiState) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (back) GamepadBackCanvas(state, Modifier.fillMaxSize(), dimmed = !state.connected)
            else GamepadCanvas(state, Modifier.fillMaxSize(), dimmed = !state.connected)
        }
        Text(
            if (back) "Traseira, como você segura  ·  L4: ${state.paddleLeft ?: "?"}  ·  R4: ${state.paddleRight ?: "?"}"
            else "Frente",
            style = BocType.Caption,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Passo a passo de "Identificar pás", por cima do desenho. */
@Composable
private fun LearnBanner(step: Int, state: TestUiState) {
    val motion = LocalMotion.current
    AnimatedVisibility(
        visible = step in 1..3,
        enter = fadeIn(motion.tween(BocDurations.SCREEN)) + slideInVertically(motion.tween(BocDurations.SCREEN)) { -it / 2 },
        exit = fadeOut(motion.tween(BocDurations.FAST)),
    ) {
        Row(
            Modifier
                .clip(RoundedCornerShape(BocSpace.ChipRadius))
                .background(BocColors.Background.copy(alpha = 0.92f))
                .border(2.dp, BocColors.Accent, RoundedCornerShape(BocSpace.ChipRadius))
                .padding(horizontal = BocSpace.L, vertical = BocSpace.S + 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedContent(
                targetState = step,
                transitionSpec = { (fadeIn(motion.tween(BocDurations.SCREEN)) + slideInHorizontally(motion.spring()) { it / 4 }) togetherWith fadeOut(motion.tween(BocDurations.FAST)) },
                label = "learn",
            ) { s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    when (s) {
                        1 -> Text("1/2  Aperte a pá traseira ESQUERDA (L4)", style = BocType.Label)
                        2 -> {
                            ConfirmCheck(key = "l4", size = 28.dp)
                            Spacer(Modifier.width(BocSpace.S))
                            Text("L4 = ${state.paddleLeft}.  2/2  Agora a pá DIREITA (R4)", style = BocType.Label)
                        }
                        else -> {
                            ConfirmCheck(key = "r4", size = 28.dp)
                            Spacer(Modifier.width(BocSpace.S))
                            Text("Pronto! L4 = ${state.paddleLeft}  ·  R4 = ${state.paddleRight}", style = BocType.Label.copy(color = BocColors.Accent))
                        }
                    }
                }
            }
        }
    }
}

/** Painel deslizante (fora do RowScope para usar o AnimatedVisibility comum). */
@Composable
private fun DetailsOverlay(visible: Boolean, state: TestUiState) {
    val motion = LocalMotion.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(motion.tween(BocDurations.SCREEN)) + slideInHorizontally(motion.tween(BocDurations.SCREEN)) { it / 8 },
        exit = fadeOut(motion.tween(BocDurations.FAST)) + slideOutHorizontally(motion.tween(BocDurations.FAST)) { it / 8 },
    ) {
        DetailsPanel(state)
    }
}

@Composable
private fun DetailsPanel(state: TestUiState) {
    Column(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(BocSpace.CardRadius))
            .background(BocColors.Surface.copy(alpha = 0.97f))
            .border(1.dp, BocColors.Outline, RoundedCornerShape(BocSpace.CardRadius))
            .padding(BocSpace.L)
            .graphicsLayer { },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text("Detalhes avançados", style = BocType.CardTitle)
        if (!state.connected) {
            Text("Nenhum controle de videogame conectado.", style = BocType.Caption)
            return@Column
        }
        Detail("Identificação", state.ids)
        Detail("Tipo (sources)", state.sources)
        Detail("Gatilhos", "L2 = ${state.l2Source}  ·  R2 = ${state.r2Source}")
        Detail("Analógico direito", state.rightStickSource)
        Text("Eixos ao vivo", style = BocType.Label)
        Text(state.liveAxes, style = BocType.Caption.copy(color = BocColors.Text), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Detail(label: String, value: String) {
    Row {
        Text("$label: ", style = BocType.Caption)
        Text(value, style = BocType.Label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ---------- previews com dados falsos ----------

internal val FAKE_PRESSING = TestUiState(
    connected = true,
    name = "8BitDo Ultimate 2 Wireless",
    ids = "fabricante:produto 2dc8:6012",
    sources = "KEYBOARD|DPAD|GAMEPAD|JOYSTICK",
    pressed = setOf(PadButton.A, PadButton.LB, PadButton.RIGHT, PadButton.R2),
    lx = -0.6f, ly = 0.3f, rx = 0.7f, ry = -0.7f,
    l2 = 0.6f, r2 = 1f,
    l2Source = "eixo Z", r2Source = "eixo RZ + tecla", rightStickSource = "eixos RX/RY",
    liveAxes = "X -0.60   Y 0.30   Z 0.20   RX 0.70   RY -0.70   RZ 1.00   HAT_X 1.00   HAT_Y 0.00",
)

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TestPreview() = BocTheme { TestScreen(FAKE_PRESSING, 0, {}, {}) }
