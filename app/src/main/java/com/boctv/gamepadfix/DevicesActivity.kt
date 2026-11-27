package com.boctv.gamepadfix

import android.app.Activity
import android.hardware.input.InputManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Lista os InputDevice e atualiza quando um controle conecta/desconecta. */
class DevicesActivity : Activity(), InputManager.InputDeviceListener {

    private lateinit var alerts: TextView
    private lateinit var body: TextView
    private lateinit var im: InputManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        im = getSystemService(InputManager::class.java)
        val pad = Ui.dp(this, 24)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        col.addView(Ui.title(this, "Dispositivos de entrada"))
        col.addView(Ui.text(this, "Atualiza sozinho ao ligar/desligar o controle. Use ↑/↓ para rolar.", 15f, Ui.MUTED))
        alerts = Ui.text(this, "", 17f, Ui.WARN)
        col.addView(alerts)
        body = Ui.mono(this, 13f)
        col.addView(body)
        setContentView(ScrollView(this).apply {
            setBackgroundColor(Ui.BG)
            isFocusable = true
            isFocusableInTouchMode = true
            addView(col)
            requestFocus()
        })
        render()
    }

    override fun onResume() {
        super.onResume()
        im.registerInputDeviceListener(this, Handler(Looper.getMainLooper()))
        render()
    }

    override fun onPause() {
        super.onPause()
        im.unregisterInputDeviceListener(this)
    }

    private fun render() {
        alerts.text = "\n" + DeviceInfo.alerts().joinToString("\n") + "\n"
        body.text = DeviceInfo.describeAll()
    }

    override fun onInputDeviceAdded(deviceId: Int) = render()
    override fun onInputDeviceRemoved(deviceId: Int) = render()
    override fun onInputDeviceChanged(deviceId: Int) = render()
}
