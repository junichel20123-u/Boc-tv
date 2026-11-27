package com.boctv.gamepadfix.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.size
import androidx.tv.material3.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.boctv.gamepadfix.ui.components.BigCard
import com.boctv.gamepadfix.ui.components.BocIcons
import com.boctv.gamepadfix.ui.components.ChipState
import com.boctv.gamepadfix.ui.components.NavHint
import com.boctv.gamepadfix.ui.components.StatusChip
import com.boctv.gamepadfix.ui.nav.Dest
import com.boctv.gamepadfix.ui.nav.requestFocusSafely
import com.boctv.gamepadfix.ui.theme.BocColors
import com.boctv.gamepadfix.ui.theme.BocDurations
import com.boctv.gamepadfix.ui.theme.BocSpace
import com.boctv.gamepadfix.ui.theme.BocTheme
import com.boctv.gamepadfix.ui.theme.BocType
import com.boctv.gamepadfix.ui.theme.LocalMotion
import kotlinx.coroutines.delay

private data class HomeCard(val dest: Dest, val icon: ImageVector, val title: String, val description: String)

private val CARDS = listOf(
    HomeCard(Dest.Test, BocIcons.Gamepad, "Testar controle", "Botões e gatilhos L2/R2 ao vivo."),
    HomeCard(Dest.Apps, BocIcons.Apps, "Meus apps", "Ligue a correção no Better xCloud e no TV Bro."),
    HomeCard(Dest.Profiles, BocIcons.Sliders, "Perfis", "Perfis prontos e os seus."),
    HomeCard(Dest.Settings, BocIcons.Gear, "Configurar", "Animações, relatório e ferramentas."),
)

/**
 * Tela inicial: faixa de status + 4 cartões grandes.
 * Sem estado próprio: recebe [state] e devolve ações ([onOpen]); [focusedIndex] vem da navegação
 * para voltar ao mesmo cartão.
 */
@Composable
fun HomeScreen(
    state: HomeUiState,
    focusedIndex: Int,
    onFocusIndex: (Int) -> Unit,
    onOpen: (Dest) -> Unit,
    animateEntrance: Boolean = true,
) {
    val motion = LocalMotion.current
    val requesters = remember { List(CARDS.size) { FocusRequester() } }
    LaunchedEffect(Unit) { requesters[focusedIndex.coerceIn(0, CARDS.lastIndex)].requestFocusSafely() }

    Column(
        Modifier
            .fillMaxSize()
            .background(BocColors.Background)
            .padding(horizontal = BocSpace.SafeHorizontal, vertical = BocSpace.SafeVertical),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("Boc-tv", style = BocType.Display)
            Spacer(Modifier.width(BocSpace.M))
            // O aviso de "controle visto como mouse" ocupa o lugar do subtítulo: o layout não muda de altura
            AnimatedContent(
                targetState = state.controllerAsMouse,
                transitionSpec = { fadeIn(motion.tween(BocDurations.SCREEN)) togetherWith fadeOut(motion.tween(BocDurations.FAST)) },
                label = "subtitle",
                modifier = Modifier.padding(bottom = 6.dp),
            ) { asMouse ->
                if (asMouse) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(BocIcons.Warning, contentDescription = null, tint = BocColors.Warning, modifier = Modifier.size(BocSpace.IconSmall))
                        Spacer(Modifier.width(BocSpace.S))
                        Text("O controle também aparece como mouse", style = BocType.Label.copy(color = BocColors.Warning))
                    }
                } else {
                    Text("Seu controle de videogame na TV", style = BocType.Caption)
                }
            }
        }
        Spacer(Modifier.height(BocSpace.M))
        StatusStrip(state)
        Spacer(Modifier.height(BocSpace.XL))
        Spacer(Modifier.weight(1f))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BocSpace.L),
        ) {
            CARDS.forEachIndexed { i, card ->
                // entrada em cascata (desligada no modo reduzido)
                val enter = remember { Animatable(if (animateEntrance && !motion.reduced && !motion.off) 0f else 1f) }
                LaunchedEffect(Unit) {
                    if (enter.value < 1f) {
                        delay(motion.delayMs(45) * i)
                        enter.animateTo(1f, motion.tween(BocDurations.SCREEN))
                    }
                }
                BigCard(
                    icon = card.icon,
                    title = card.title,
                    description = card.description,
                    onClick = { onOpen(card.dest) },
                    onFocused = { onFocusIndex(i) },
                    sharedKey = "icon-${card.dest.name}",
                    modifier = Modifier
                        .weight(1f)
                        .height(272.dp)
                        .graphicsLayer {
                            alpha = enter.value
                            translationY = (1f - enter.value) * 28.dp.toPx()
                        }
                        .focusRequester(requesters[i]),
                )
            }
        }
        Spacer(Modifier.weight(1f))
        NavHint("Setas para escolher  ·  OK para abrir  ·  VOLTAR para sair")
    }
}

@Composable
private fun StatusStrip(state: HomeUiState) {
    Row(horizontalArrangement = Arrangement.spacedBy(BocSpace.M), verticalAlignment = Alignment.CenterVertically) {
        val pad = state.controllerName
        StatusChip(
            label = "Controle:",
            value = pad?.let { shorten(it, 30) } ?: "não encontrado",
            modifier = Modifier.weight(1f, fill = false),
            state = when {
                pad == null || state.controllerAsMouse -> ChipState.WARN
                else -> ChipState.OK
            },
            pulse = pad != null,
        )
        StatusChip(label = "Correção:", value = state.correctionLabel, state = ChipState.INFO)
        StatusChip(label = "Perfil:", value = state.profileXcloud, state = ChipState.INFO, infoIcon = BocIcons.Sliders)
    }

}

private fun shorten(name: String, max: Int) = if (name.length > max) name.take(max - 1).trimEnd() + "…" else name

// ---------- previews com dados falsos ----------

@Preview(name = "Início – conectado", widthDp = 960, heightDp = 540)
@Composable
private fun HomePreviewConnected() = BocTheme {
    HomeScreen(HomeUiState(controllerName = "8BitDo Ultimate 2 Wireless"), 0, {}, {}, animateEntrance = false)
}

@Preview(name = "Início – sem controle", widthDp = 960, heightDp = 540)
@Composable
private fun HomePreviewMissing() = BocTheme {
    HomeScreen(HomeUiState(controllerName = null), 1, {}, {}, animateEntrance = false)
}
