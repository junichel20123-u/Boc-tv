package com.boctv.gamepadfix.ui.profiles

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.boctv.gamepadfix.Fonte
import com.boctv.gamepadfix.Store
import com.boctv.gamepadfix.ui.components.ActionChip
import com.boctv.gamepadfix.ui.components.BocIcons
import com.boctv.gamepadfix.ui.components.ConfirmCheck
import com.boctv.gamepadfix.ui.components.FocusSurface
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

class ProfilesActions(
    val select: (String) -> Unit,
    val use: (alvo: String) -> Unit,
    val duplicate: () -> Unit,
    val edit: () -> Unit,
    val delete: () -> Unit,
    val toggleTipo: (l2: Boolean) -> Unit,
    val step: (l2: Boolean, d: Int) -> Unit,
    val cycleExtra: (l2: Boolean) -> Unit,
    val cycleDireito: () -> Unit,
    val save: () -> Unit,
    val cancel: () -> Unit,
)

val NOOP_PROFILES = ProfilesActions({}, {}, {}, {}, {}, {}, { _, _ -> }, {}, {}, {}, {})

@Composable
fun ProfilesScreen(state: ProfilesUiState, focusedIndex: Int, onFocusIndex: (Int) -> Unit, actions: ProfilesActions) {
    val all = state.prontos + state.meus
    val requesters = remember(all.size) { List(all.size) { FocusRequester() } }
    LaunchedEffect(Unit) {
        val i = all.indexOfFirst { it.id == state.selected }.takeIf { it >= 0 } ?: focusedIndex
        if (requesters.isNotEmpty()) requesters[i.coerceIn(0, requesters.lastIndex)].requestFocusSafely()
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(BocColors.Background)
            .padding(horizontal = BocSpace.SafeHorizontal, vertical = BocSpace.SafeVertical),
    ) {
        ScreenHeader(Dest.Profiles.icon, "Perfis", "Como L2, R2 e o analógico direito chegam ao jogo", sharedKey = "icon-${Dest.Profiles.name}")
        Spacer(Modifier.height(BocSpace.M))
        Row(Modifier.weight(1f)) {
            LazyColumn(
                Modifier
                    .width(330.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(BocSpace.S),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = BocSpace.M, horizontal = BocSpace.S),
            ) {
                item { Section("Prontos") }
                itemsIndexed(state.prontos) { i, row ->
                    ProfileItem(row, row.id == state.selected, Modifier.focusRequester(requesters[i])) {
                        actions.select(row.id); onFocusIndex(i)
                    }
                }
                item { Section(if (state.meus.isEmpty()) "Meus perfis (nenhum ainda)" else "Meus perfis") }
                itemsIndexed(state.meus) { j, row ->
                    val i = state.prontos.size + j
                    ProfileItem(row, row.id == state.selected, Modifier.focusRequester(requesters[i])) {
                        actions.select(row.id); onFocusIndex(i)
                    }
                }
            }
            Spacer(Modifier.width(BocSpace.L))
            val motion = LocalMotion.current
            AnimatedContent(
                targetState = state.editing != null,
                transitionSpec = {
                    (fadeIn(motion.tween(BocDurations.SCREEN)) + slideInHorizontally(motion.tween(BocDurations.SCREEN)) { it / 12 }) togetherWith
                        (fadeOut(motion.tween(BocDurations.FAST)) + slideOutHorizontally(motion.tween(BocDurations.FAST)) { -it / 16 })
                },
                label = "panel",
                modifier = Modifier.weight(1f),
            ) { editingNow ->
                if (editingNow) Editor(state, actions) else Details(state, all.firstOrNull { it.id == state.selected }, actions)
            }
        }
        NavHint("Setas para escolher  ·  OK para usar  ·  VOLTAR para o início")
    }
}

@Composable
private fun Section(title: String) {
    Text(title, style = BocType.Label.copy(color = BocColors.TextMuted), modifier = Modifier.padding(top = BocSpace.S, start = BocSpace.S))
}

/** Item da lista: o foco já mostra a prévia ao lado; o estado "em uso" aparece em texto. */
@Composable
private fun ProfileItem(row: ProfileRow, selected: Boolean, modifier: Modifier, onFocused: () -> Unit) {
    FocusSurface(onClick = onFocused, onFocused = onFocused, modifier = modifier.fillMaxWidth()) { focused ->
        Row(Modifier.padding(horizontal = BocSpace.M, vertical = BocSpace.S + 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(row.nome, style = BocType.Label.copy(color = if (focused || selected) BocColors.Text else BocColors.TextMuted),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (row.usadoEm.isNotEmpty()) Text("Em uso: " + row.usadoEm.joinToString(", "), style = BocType.Caption.copy(color = BocColors.Accent), maxLines = 1)
            }
        }
    }
}

@Composable
private fun Details(state: ProfilesUiState, row: ProfileRow?, actions: ProfilesActions) {
    Column(verticalArrangement = Arrangement.spacedBy(BocSpace.S)) {
        Text(row?.nome ?: "", style = BocType.CardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(row?.descricao ?: "", style = BocType.Caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { state.mapping.forEach { Text(it, style = BocType.Label) } }
        LivePreview(state)
        Row(horizontalArrangement = Arrangement.spacedBy(BocSpace.M), verticalAlignment = Alignment.CenterVertically) {
            Text("Usar em:", style = BocType.Label.copy(color = BocColors.TextMuted))
            ActionChip(BocIcons.Check, "Better xCloud", onClick = { actions.use(Store.XCLOUD) })
            ActionChip(BocIcons.Check, "TV Bro", onClick = { actions.use(Store.TVBRO) })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(BocSpace.M), verticalAlignment = Alignment.CenterVertically) {
            if (row?.custom == true) {
                ActionChip(BocIcons.Sliders, "Editar", onClick = actions.edit)
                ActionChip(BocIcons.Close, "Apagar", onClick = actions.delete)
            } else {
                ActionChip(BocIcons.Sliders, "Duplicar e editar", onClick = actions.duplicate)
            }
            Confirm(state)
        }
    }
}

@Composable
private fun Editor(state: ProfilesUiState, actions: ProfilesActions) {
    val p = state.editing ?: return
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocusSafely() }
    Column(verticalArrangement = Arrangement.spacedBy(BocSpace.S)) {
        Text((if (state.editingIsNew) "Novo: " else "Editando: ") + p.nome, style = BocType.CardTitle, maxLines = 1)
        SourceEditor("Gatilho L2", p.l2, l2 = true, actions, Modifier.focusRequester(first))
        SourceEditor("Gatilho R2", p.r2, l2 = false, actions)
        Row(verticalAlignment = Alignment.CenterVertically) {
            MiniChip(
                "Analógico direito: " + (p.direito?.let { "eixos ${it.first} e ${it.second}" } ?: "padrão (eixos 2 e 3)"),
                actions.cycleDireito,
            )
        }
        LivePreview(state, compact = true)
        Row(horizontalArrangement = Arrangement.spacedBy(BocSpace.M)) {
            ActionChip(BocIcons.Check, "Salvar", onClick = actions.save)
            ActionChip(BocIcons.Back, "Cancelar", onClick = actions.cancel)
        }
    }
}

/** Uma linha do editor: resumo em texto + botões Eixo/Botão, − / + e faixa (ou liga/desliga). */
@Composable
private fun SourceEditor(label: String, f: Fonte, l2: Boolean, actions: ProfilesActions, firstModifier: Modifier = Modifier) {
    Column {
        Text(
            "$label: " + if (f.eixo) "eixo ${f.indice}, " + when (f.repouso) { -1 -> "de −1 a 1"; 0 -> "de 0 a 1"; else -> "faixa automática" }
            else "botão ${f.indice}" + if (f.digital) ", liga/desliga" else "",
            style = BocType.Label,
        )
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(BocSpace.S)) {
            MiniChip(if (f.eixo) "Eixo" else "Botão", { actions.toggleTipo(l2) }, firstModifier)
            MiniChip("−", { actions.step(l2, -1) })
            MiniChip("+", { actions.step(l2, +1) })
            MiniChip(if (f.eixo) "Faixa" else "Liga/desliga", { actions.cycleExtra(l2) })
        }
    }
}

@Composable
private fun MiniChip(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FocusSurface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(BocSpace.ChipRadius), radius = BocSpace.ChipRadius) {
        Text(text, style = BocType.Label, modifier = Modifier.padding(horizontal = BocSpace.M + 2.dp, vertical = BocSpace.S))
    }
}

/** Prévia ao vivo: L2/R2 que o jogo receberia e o analógico direito. */
@Composable
private fun LivePreview(state: ProfilesUiState, compact: Boolean = false) {
    Column(
        Modifier
            .clip(RoundedCornerShape(BocSpace.CardRadius))
            .background(BocColors.Surface)
            .padding(horizontal = BocSpace.M, vertical = BocSpace.S + 2.dp),
    ) {
        if (!compact) {
            Text(
                if (state.connected) "Prévia ao vivo: aperte L2/R2 e mexa o analógico direito" else "Prévia ao vivo: ligue o controle",
                style = BocType.Caption,
            )
            Spacer(Modifier.height(4.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Bar("L2", state.preview.l2, Modifier.weight(1f))
            Spacer(Modifier.width(BocSpace.M))
            Bar("R2", state.preview.r2, Modifier.weight(1f))
            Spacer(Modifier.width(BocSpace.M))
            Stick(state.preview.rx, state.preview.ry)
        }
    }
}

@Composable
private fun Bar(label: String, value: Float, modifier: Modifier) {
    val motion = LocalMotion.current
    val v by animateFloatAsState(value, motion.spring(), label = label)
    val c by animateColorAsState(if (value >= 0.98f) BocColors.Accent else BocColors.Text, motion.tween(BocDurations.FAST), label = "c")
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = BocType.Label)
        Spacer(Modifier.width(BocSpace.S))
        Box(
            Modifier
                .weight(1f)
                .height(16.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(BocColors.Background),
        ) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(v.coerceIn(0f, 1f)).background(BocColors.Accent))
        }
        Spacer(Modifier.width(BocSpace.S))
        Text("${(value * 100).toInt()}%", style = BocType.Label.copy(color = c), modifier = Modifier.width(56.dp))
    }
}

@Composable
private fun Stick(x: Float, y: Float) {
    val motion = LocalMotion.current
    val ax by animateFloatAsState(x, motion.spring(), label = "sx")
    val ay by animateFloatAsState(y, motion.spring(), label = "sy")
    Canvas(Modifier.size(40.dp)) {
        val r = size.minDimension / 2
        drawCircle(BocColors.Background, r)
        drawCircle(BocColors.Outline, r, style = Stroke(2f))
        drawCircle(BocColors.Accent, r * 0.32f, Offset(center.x + ax.coerceIn(-1f, 1f) * r * 0.6f, center.y + ay.coerceIn(-1f, 1f) * r * 0.6f))
    }
}

@Composable
private fun Confirm(state: ProfilesUiState) {
    val motion = LocalMotion.current
    AnimatedVisibility(visible = state.confirmTick > 0, enter = fadeIn(motion.tween(BocDurations.FAST)) + scaleIn(motion.spring())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ConfirmCheck(key = state.confirmTick, size = 32.dp)
            Spacer(Modifier.width(BocSpace.S))
            Text(state.confirmText, style = BocType.Label.copy(color = BocColors.Accent), maxLines = 1)
        }
    }
}

internal val FAKE_PROFILES = ProfilesUiState(
    prontos = listOf(
        ProfileRow("auto", "Automático (recomendado)", "Detecta sozinho.", false, listOf("TV Bro")),
        ProfileRow("padrao", "Padrão — LTRIGGER/RTRIGGER ou BRAKE/GAS", "", false, emptyList()),
        ProfileRow("z-rz-menos1", "Z/RZ como gatilho (repouso −1)", "L2/R2 = axes[4]/[5] do WebView, convertidos de −1..1 para 0..1.", false, listOf("Better xCloud")),
        ProfileRow("z-rz-0a1", "Z/RZ como gatilho (0 a 1)", "", false, emptyList()),
        ProfileRow("rx-ry-gatilho", "RX/RY como gatilho", "", false, emptyList()),
        ProfileRow("so-botao", "Só botão (digital)", "", false, emptyList()),
        ProfileRow("calibrado", "Calibrado neste app", "", false, emptyList()),
    ),
    meus = listOf(ProfileRow("meu-1", "Meu perfil 1", "Seu perfil.", true, emptyList())),
    selected = "z-rz-menos1",
    mapping = listOf("Gatilho L2 ← eixo 4 (de −1 a 1)", "Gatilho R2 ← eixo 5 (de −1 a 1)", "Analógico direito ← eixos 2 e 3 (padrão)"),
    preview = PreviewResult(0.64f, 1f, 0.5f, -0.4f),
    connected = true,
)

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun ProfilesPreview() = BocTheme { ProfilesScreen(FAKE_PROFILES, 2, {}, NOOP_PROFILES) }
