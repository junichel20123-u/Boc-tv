package com.boctv.gamepadfix.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import com.boctv.gamepadfix.ui.theme.BocDurations
import com.boctv.gamepadfix.ui.theme.LocalMotion

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalAnimScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * Elemento compartilhado entre telas (ex.: o ícone do cartão vira o ícone do cabeçalho).
 * Sem efeito fora da navegação (previews, testes) e no modo reduzido.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.shared(key: String): Modifier {
    val shared = LocalSharedScope.current ?: return this
    val anim = LocalAnimScope.current ?: return this
    val motion = LocalMotion.current
    if (motion.reduced || motion.off) return this
    val bounds = BoundsTransform { _, _ -> motion.tween(BocDurations.SCREEN) }
    return with(shared) {
        this@shared.sharedElement(rememberSharedContentState(key), anim, boundsTransform = bounds)
    }
}
