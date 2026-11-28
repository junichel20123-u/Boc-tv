package com.boctv.gamepadfix.ui.test

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
) {
    val motion = LocalMotion.current
    var details by remember { mutableStateOf(initialDetails) }
    val requesters = remember { List(2) { FocusRequester() } }
    LaunchedEffect(Unit) { requesters[focusedIndex.coerceIn(0, 1)].requestFocusSafely() }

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
                GamepadCanvas(state, Modifier.fillMaxSize(), dimmed = !state.connected)
                if (!state.connected) EmptyState()
                DetailsOverlay(details, state)
            }
            TriggerBar("Gatilho R2", state.r2, state.r2Analog, state.connected)
        }
        Spacer(Modifier.height(BocSpace.S))
        PressedLine(state.pressed, state.extrasPressed)
        ExtrasLine(state.extrasSeen, state.extrasPressed)
        Spacer(Modifier.height(BocSpace.M))
        Row(horizontalArrangement = Arrangement.spacedBy(BocSpace.L), verticalAlignment = Alignment.CenterVertically) {
            ActionChip(
                icon = BocIcons.Code,
                text = if (details) "Esconder detalhes avançados" else "Detalhes avançados",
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
        }
        Spacer(Modifier.height(BocSpace.S))
        NavHint("Controle remoto: setas e OK, VOLTAR sai  ·  Controle de videogame: segure B por 2 s para sair")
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
