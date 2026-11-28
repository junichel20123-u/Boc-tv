package com.boctv.gamepadfix.ui.home

import android.app.Application
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import com.boctv.gamepadfix.DeviceInfo
import com.boctv.gamepadfix.ScriptBuilder
import com.boctv.gamepadfix.Store
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** O que a faixa de status mostra. Só lê o que já existe (InputDevice, perfis salvos). */
@Immutable
data class HomeUiState(
    /** Nome do controle reconhecido como gamepad, ou null. */
    val controllerName: String? = null,
    /** O controle também aparece como mouse (o que confunde navegadores). */
    val controllerAsMouse: Boolean = false,
    /** Hoje a correção é por script, dentro de cada app (não há serviço Shizuku/root). */
    val correctionLabel: String = "por script",
    val profileXcloud: String = "Automático",
    val profileTvBro: String = "Automático",
)

class HomeViewModel(app: Application) : AndroidViewModel(app), InputManager.InputDeviceListener {
    private val im = app.getSystemService(InputManager::class.java)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        im.registerInputDeviceListener(this, Handler(Looper.getMainLooper()))
    }

    fun refresh() {
        _state.value = read()
    }

    private fun read(): HomeUiState {
        val devs = DeviceInfo.allDevices().filter { !it.isVirtual }
        val pad = devs.firstOrNull { DeviceInfo.isGamepadLike(it) && it.isExternalOrUnknown() }
            ?: devs.firstOrNull { DeviceInfo.isGamepadLike(it) }
        val mouse = devs.any { m ->
            DeviceInfo.isMouse(m) && (
                m.name.contains("8bitdo", ignoreCase = true) ||
                    (pad != null && m.vendorId != 0 && m.vendorId == pad.vendorId && m.productId == pad.productId)
                )
        }
        return HomeUiState(
            controllerName = pad?.name,
            controllerAsMouse = mouse,
            profileXcloud = shortName(Store.perfil(Store.XCLOUD)),
            profileTvBro = shortName(Store.perfil(Store.TVBRO)),
        )
    }

    private fun InputDevice.isExternalOrUnknown() =
        if (android.os.Build.VERSION.SDK_INT >= 29) isExternal else true

    override fun onInputDeviceAdded(deviceId: Int) = refresh()
    override fun onInputDeviceRemoved(deviceId: Int) = refresh()
    override fun onInputDeviceChanged(deviceId: Int) = refresh()

    override fun onCleared() {
        im.unregisterInputDeviceListener(this)
    }

    companion object {
        /** Nome curto do perfil para caber no chip. */
        fun shortName(id: String) = when (id) {
            "auto" -> "Automático"
            "padrao" -> "Padrão"
            "z-rz-menos1" -> "Z/RZ (−1)"
            "z-rz-0a1" -> "Z/RZ (0 a 1)"
            "rx-ry-gatilho" -> "RX/RY"
            "so-botao" -> "Só botão"
            "calibrado" -> "Calibrado"
            "desligado" -> "Desligado"
            else -> ScriptBuilder.nome(id)
        }
    }
}
