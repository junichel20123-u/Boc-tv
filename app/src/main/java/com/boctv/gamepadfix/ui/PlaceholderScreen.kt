package com.boctv.gamepadfix.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.tv.material3.Text
import com.boctv.gamepadfix.ui.components.ListButton
import com.boctv.gamepadfix.ui.components.NavHint
import com.boctv.gamepadfix.ui.components.ScreenHeader
import com.boctv.gamepadfix.ui.nav.Dest
import com.boctv.gamepadfix.ui.nav.requestFocusSafely
import com.boctv.gamepadfix.ui.theme.BocColors
import com.boctv.gamepadfix.ui.theme.BocSpace
import com.boctv.gamepadfix.ui.theme.BocType

/** Ação temporária: abre a tela da versão atual enquanto a nova não fica pronta. */
data class LegacyAction(val title: String, val description: String, val run: () -> Unit)

/** Telas ainda não redesenhadas: mantêm o app 100% usável apontando para as telas atuais. */
@Composable
fun PlaceholderScreen(
    dest: Dest,
    actions: List<LegacyAction>,
    focusedIndex: Int,
    onFocusIndex: (Int) -> Unit,
) {
    val requesters = remember(actions.size) { List(actions.size) { FocusRequester() } }
    LaunchedEffect(Unit) { if (requesters.isNotEmpty()) requesters[focusedIndex.coerceIn(0, requesters.lastIndex)].requestFocusSafely() }
    Column(
        Modifier
            .fillMaxSize()
            .background(BocColors.Background)
            .padding(horizontal = BocSpace.SafeHorizontal, vertical = BocSpace.SafeVertical),
    ) {
        ScreenHeader(dest.icon, dest.title, "Visual novo na próxima etapa", sharedKey = "icon-${dest.name}")
        Spacer(Modifier.height(BocSpace.L))
        Text("Enquanto isso, use a versão atual:", style = BocType.Body)
        Spacer(Modifier.height(BocSpace.M))
        Column(Modifier.fillMaxWidth(0.7f), verticalArrangement = Arrangement.spacedBy(BocSpace.M)) {
            actions.forEachIndexed { i, a ->
                ListButton(
                    icon = dest.icon,
                    title = a.title,
                    description = a.description,
                    onClick = a.run,
                    onFocused = { onFocusIndex(i) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(requesters[i]),
                )
            }
        }
        Spacer(Modifier.weight(1f))
        NavHint("OK para abrir  ·  VOLTAR para o início")
    }
}
