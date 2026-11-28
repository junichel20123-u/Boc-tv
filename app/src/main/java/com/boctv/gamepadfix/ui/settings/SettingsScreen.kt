package com.boctv.gamepadfix.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.tooling.preview.Preview
import androidx.tv.material3.Text
import com.boctv.gamepadfix.ui.components.BocIcons
import com.boctv.gamepadfix.ui.components.BocToggle
import com.boctv.gamepadfix.ui.components.ConfirmCheck
import com.boctv.gamepadfix.ui.components.ListButton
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

@Immutable
data class SettingsUiState(
    val reducedMotion: Boolean = false,
    /** true = o usuário não escolheu; vale o automático (pouca RAM). */
    val reducedIsAuto: Boolean = true,
    val systemScale: Float = 1f,
    val reportUrl: String = "http://IP-da-TV:8080",
)

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    focusedIndex: Int,
    onFocusIndex: (Int) -> Unit,
    onReducedMotion: (Boolean) -> Unit,
    onOpenAdvanced: () -> Unit,
) {
    val motion = LocalMotion.current
    val requesters = remember { List(2) { FocusRequester() } }
    LaunchedEffect(Unit) { requesters[focusedIndex.coerceIn(0, 1)].requestFocusSafely() }
    var savedTick by remember { mutableIntStateOf(0) }

    Column(
        Modifier
            .fillMaxSize()
            .background(BocColors.Background)
            .padding(horizontal = BocSpace.SafeHorizontal, vertical = BocSpace.SafeVertical),
    ) {
        ScreenHeader(Dest.Settings.icon, "Configurar", "Ajustes do app e ferramentas", sharedKey = "icon-${Dest.Settings.name}")
        Spacer(Modifier.height(BocSpace.XL))
        Column(Modifier.fillMaxWidth(0.78f), verticalArrangement = Arrangement.spacedBy(BocSpace.M)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BocToggle(
                    label = "Animações reduzidas",
                    description = if (state.reducedIsAuto) "Para TVs e boxes mais lentos. Agora: automático."
                    else "Para TVs e boxes mais lentos.",
                    checked = state.reducedMotion,
                    onToggle = {
                        onReducedMotion(it)
                        savedTick++
                    },
                    onFocused = { onFocusIndex(0) },
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(requesters[0]),
                )
                Spacer(Modifier.width(BocSpace.M))
                // confirmação curta "Salvo" ao mudar
                var visible by remember { mutableIntStateOf(0) }
                LaunchedEffect(savedTick) {
                    if (savedTick > 0) {
                        visible = savedTick
                        delay(1600)
                        visible = 0
                    }
                }
                AnimatedVisibility(
                    visible = visible > 0,
                    enter = fadeIn(motion.tween(BocDurations.FAST)) + scaleIn(motion.spring()),
                    exit = fadeOut(motion.tween(BocDurations.SCREEN)),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ConfirmCheck(key = savedTick)
                        Spacer(Modifier.width(BocSpace.S))
                        Text("Salvo", style = BocType.Label.copy(color = BocColors.Accent))
                    }
                }
            }
            ListButton(
                icon = BocIcons.Tools,
                title = "Ferramentas avançadas",
                description = "Diagnóstico completo, relatório e testes técnicos.",
                onClick = onOpenAdvanced,
                onFocused = { onFocusIndex(1) },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(requesters[1]),
            )
        }
        Spacer(Modifier.height(BocSpace.L))
        Text("Relatório no celular (mesma Wi-Fi): ${state.reportUrl}", style = BocType.Body)
        Text(
            "Velocidade das animações do sistema: " + when (state.systemScale) {
                0f -> "desligadas"
                1f -> "normal"
                else -> "${state.systemScale.toString().replace('.', ',')}x"
            },
            style = BocType.Caption,
        )
        Spacer(Modifier.weight(1f))
        NavHint("OK para escolher  ·  VOLTAR para o início")
    }
}

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun SettingsPreview() = BocTheme {
    SettingsScreen(SettingsUiState(reportUrl = "http://192.168.0.20:8080"), 0, {}, {}, {})
}
