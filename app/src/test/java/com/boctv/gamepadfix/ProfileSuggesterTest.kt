package com.boctv.gamepadfix

import android.view.MotionEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProfileSuggesterTest {
    private fun stat(min: Float, max: Float) = AxisStat().apply { add(min); add(max) }

    private fun analysis(l2: String, r2: String, l2Axes: Map<Int, AxisStat> = emptyMap(), r2Axes: Map<Int, AxisStat> = emptyMap()) =
        TriggerAnalysis(1, "8BitDo (2dc8:6012)", l2, "", r2, "", "RX, RY", "", l2Axes, r2Axes, emptyList())

    @Test fun eixosPadrao_sugerePadrao() {
        val s = ProfileSuggester.suggest(analysis("EIXO_GATILHO", "EIXO_GATILHO",
            mapOf(MotionEvent.AXIS_BRAKE to stat(0f, 1f)), mapOf(MotionEvent.AXIS_GAS to stat(0f, 1f))))
        assertEquals("padrao", s.profileId)
    }

    @Test fun zRzRepousoMenos1() {
        val s = ProfileSuggester.suggest(analysis("EIXO_FORA_PADRAO", "EIXO_FORA_PADRAO",
            mapOf(MotionEvent.AXIS_Z to stat(-1f, 1f)), mapOf(MotionEvent.AXIS_RZ to stat(-1f, 1f))))
        assertEquals("z-rz-menos1", s.profileId)
        assertEquals("Analógico (eixo Z, de −1 a 1)", s.l2Text)
    }

    @Test fun zRz0a1() {
        val s = ProfileSuggester.suggest(analysis("EIXO_FORA_PADRAO", "EIXO_FORA_PADRAO",
            mapOf(MotionEvent.AXIS_Z to stat(0f, 1f)), mapOf(MotionEvent.AXIS_RZ to stat(0f, 1f))))
        assertEquals("z-rz-0a1", s.profileId)
    }

    @Test fun rxRyComoGatilho() {
        val s = ProfileSuggester.suggest(analysis("EIXO_FORA_PADRAO", "EIXO_FORA_PADRAO",
            mapOf(MotionEvent.AXIS_RX to stat(-1f, 1f)), mapOf(MotionEvent.AXIS_RY to stat(-1f, 1f))))
        assertEquals("rx-ry-gatilho", s.profileId)
    }

    @Test fun soTecla() {
        assertEquals("so-botao", ProfileSuggester.suggest(analysis("SO_TECLA", "SO_TECLA")).profileId)
    }

    @Test fun misto_sugereAuto() {
        assertEquals("auto", ProfileSuggester.suggest(analysis("EIXO_GATILHO", "SO_TECLA",
            mapOf(MotionEvent.AXIS_LTRIGGER to stat(0f, 1f)))).profileId)
    }

    @Test fun umForaDoPadraoOutroPadrao_usaOForaDoPadrao() {
        val s = ProfileSuggester.suggest(analysis("EIXO_GATILHO", "EIXO_FORA_PADRAO",
            mapOf(MotionEvent.AXIS_LTRIGGER to stat(0f, 1f)), mapOf(MotionEvent.AXIS_RZ to stat(-1f, 1f))))
        assertEquals("z-rz-menos1", s.profileId)
    }

    @Test fun nadaChegou_semPerfil() {
        val s = ProfileSuggester.suggest(analysis("NENHUM", "NENHUM"))
        assertNull(s.profileId)
        assertEquals("Não chegou nada", s.l2Text)
    }

    @Test fun teclaErrada_semPerfil() {
        assertNull(ProfileSuggester.suggest(analysis("TECLA_ERRADA", "SO_TECLA")).profileId)
    }
}
