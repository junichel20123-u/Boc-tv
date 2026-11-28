package com.boctv.gamepadfix

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Mínimo/máximo/último valor de um eixo durante uma etapa. */
class AxisStat {
    var min = Float.POSITIVE_INFINITY
    var max = Float.NEGATIVE_INFINITY
    var last = 0f
    var count = 0
    fun add(v: Float) {
        min = min(min, v); max = max(max, v); last = v; count++
    }
    val range get() = if (count == 0) 0f else max - min
}

/** Tudo o que aconteceu durante uma etapa do assistente. */
class StepRecorder(val id: String) {
    val keyCounts = LinkedHashMap<String, Int>()
    val keyCodes = HashSet<Int>()
    val axes = HashMap<Long, AxisStat>()
    val deviceEvents = HashMap<Int, Int>()
    var pointerEvents = 0

    fun onKey(e: KeyEvent) {
        deviceEvents.merge(e.deviceId, 1, Int::plus)
        if (e.action != KeyEvent.ACTION_DOWN || e.repeatCount != 0) return
        keyCodes += e.keyCode
        val k = "${DeviceInfo.keyName(e.keyCode)} (scan ${e.scanCode}, #${e.deviceId})"
        keyCounts.merge(k, 1, Int::plus)
    }

    fun onAxis(deviceId: Int, axis: Int, v: Float) {
        axes.getOrPut(key(deviceId, axis)) { AxisStat() }.add(v)
    }

    fun countMotion(deviceId: Int) = deviceEvents.merge(deviceId, 1, Int::plus)

    /** Eixos que realmente se moveram (variação > 0,25). */
    fun moved(): List<Pair<Int, Int>> = axes.filter { it.value.range > 0.25f }
        .keys.map { (it ushr 32).toInt() to (it and 0xffffffffL).toInt() }

    fun stat(deviceId: Int, axis: Int) = axes[key(deviceId, axis)]

    companion object {
        fun key(deviceId: Int, axis: Int): Long = (deviceId.toLong() shl 32) or (axis.toLong() and 0xffffffffL)
    }
}

class LiveTestActivity : Activity() {

    private data class Step(val id: String, val text: String, val seconds: Int)

    private val steps = listOf(
        Step("repouso", "Solte TODOS os botões e não mexa no controle (medindo repouso)…", 3),
        Step("l2", "Aperte L2 DEVAGAR até o fim e solte. Repita 3 vezes.", 9),
        Step("r2", "Aperte R2 DEVAGAR até o fim e solte. Repita 3 vezes.", 9),
        Step("rs", "Gire o analógico DIREITO em círculos.", 6),
    )

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var backExit: BackExit
    private lateinit var instruction: TextView
    private lateinit var logView: TextView
    private lateinit var axisView: AxisView
    private val log = ArrayDeque<String>()
    private val lastValues = HashMap<Long, Float>()
    private val lastLogged = HashMap<Long, Float>()
    private val pressed = LinkedHashSet<String>()

    private var stepIndex = -1
    private var current: StepRecorder? = null
    private val recorders = LinkedHashMap<String, StepRecorder>()
    private var restSnapshot: Map<Long, Float> = emptyMap()
    private var lastPointerLog = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        backExit = BackExit(this)
        val pad = Ui.dp(this, 20)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            setBackgroundColor(Ui.BG)
        }
        root.addView(Ui.title(this, "Teste ao vivo — Android"))
        instruction = Ui.text(this, "", 22f, Ui.WARN)
        root.addView(instruction)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        axisView = AxisView(this)
        logView = Ui.mono(this, 12f)
        row.addView(axisView, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
        row.addView(logView, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
            leftMargin = Ui.dp(this@LiveTestActivity, 16)
        })
        root.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(Ui.text(this, "Sair: segure VOLTAR 2 s (ou aperte VOLTAR 3 vezes). Todos os outros botões são capturados.", 14f, Ui.MUTED))
        setContentView(root)
        showIdle()
    }

    private fun showIdle(extra: String = "") {
        instruction.text = (if (extra.isNotEmpty()) "$extra\n" else "") +
            "Aperte A (ou OK no controle remoto) para iniciar o assistente de L2/R2. Enquanto isso, tudo aparece no log."
    }

    // ---------- captura ----------

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (e.keyCode == KeyEvent.KEYCODE_VOLUME_UP || e.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
            e.keyCode == KeyEvent.KEYCODE_VOLUME_MUTE
        ) return super.dispatchKeyEvent(e)

        current?.onKey(e)
        val name = DeviceInfo.keyName(e.keyCode)
        if (e.repeatCount == 0) {
            val arrow = if (e.action == KeyEvent.ACTION_DOWN) "↓" else "↑"
            addLog("KEY $arrow $name scan=${e.scanCode} #${e.deviceId} [${DeviceInfo.sourcesToString(e.source)}]")
            if (e.action == KeyEvent.ACTION_DOWN) pressed += name else pressed -= name
            axisView.update(e.deviceId)
        }
        if (backExit.handle(e)) return true

        val startKeys = setOf(
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
        )
        if (stepIndex < 0 && e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0 && e.keyCode in startKeys) {
            startWizard()
        }
        return true
    }

    override fun dispatchGenericMotionEvent(e: MotionEvent): Boolean {
        if (e.isFromSource(InputDevice.SOURCE_CLASS_JOYSTICK)) {
            onJoystick(e)
        } else {
            onPointer(e, "genérico")
        }
        return true
    }

    override fun dispatchTouchEvent(e: MotionEvent): Boolean {
        onPointer(e, "toque/clique")
        return true
    }

    private fun onPointer(e: MotionEvent, kind: String) {
        current?.let { it.pointerEvents++; it.countMotion(e.deviceId) }
        val now = e.eventTime
        if (e.actionMasked != MotionEvent.ACTION_HOVER_MOVE || now - lastPointerLog > 400) {
            lastPointerLog = now
            addLog("PONTEIRO $kind ${MotionEvent.actionToString(e.actionMasked)} x=%.0f y=%.0f #${e.deviceId} [${DeviceInfo.sourcesToString(e.source)}]".format(e.x, e.y))
        }
    }

    private fun onJoystick(e: MotionEvent) {
        val dev = e.device ?: return
        val rec = current
        rec?.countMotion(e.deviceId)
        val changed = StringBuilder()
        for (r in DeviceInfo.axesOf(dev)) {
            val k = StepRecorder.key(e.deviceId, r.axis)
            if (rec != null) {
                for (h in 0 until e.historySize) rec.onAxis(e.deviceId, r.axis, e.getHistoricalAxisValue(r.axis, h))
            }
            val v = e.getAxisValue(r.axis)
            rec?.onAxis(e.deviceId, r.axis, v)
            lastValues[k] = v
            if (abs(v - (lastLogged[k] ?: Float.NaN)).let { it.isNaN() || it > 0.04f }) {
                lastLogged[k] = v
                changed.append(" ${DeviceInfo.axisName(r.axis)}=%.2f".format(v))
            }
        }
        if (changed.isNotEmpty()) addLog("MOV #${e.deviceId}$changed")
        axisView.update(e.deviceId)
    }

    private fun addLog(line: String) {
        log.addLast(line)
        while (log.size > 40) log.removeFirst()
        logView.text = log.joinToString("\n")
    }

    // ---------- assistente ----------

    private fun startWizard() {
        recorders.clear()
        stepIndex = 0
        runStep()
    }

    private fun runStep() {
        val step = steps[stepIndex]
        val rec = StepRecorder(step.id)
        recorders[step.id] = rec
        current = rec
        var remaining = step.seconds
        val tick = object : Runnable {
            override fun run() {
                if (isFinishing) return
                if (remaining > 0) {
                    instruction.text = "Etapa ${stepIndex + 1}/${steps.size}: ${step.text}  [$remaining s]"
                    remaining--
                    handler.postDelayed(this, 1000)
                } else {
                    if (step.id == "repouso") restSnapshot = HashMap(lastValues)
                    current = null
                    stepIndex++
                    if (stepIndex < steps.size) runStep() else finishWizard()
                }
            }
        }
        handler.post(tick)
    }

    private fun finishWizard() {
        stepIndex = -1
        val a = TriggerAnalyzer.analyze(recorders["l2"]!!, recorders["r2"]!!, recorders["rs"]!!, restSnapshot)
        TriggerAnalyzer.save(a)
        addLog("---- resultado salvo ----")
        a.block.lines().forEach { if (it.isNotBlank()) addLog(it) }
        showIdle("✔ Resultado salvo. L2: ${a.l2code} | R2: ${a.r2code} | direito: ${a.rsDet}")
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    /** Barras ao vivo de todos os eixos do último dispositivo usado + teclas pressionadas. */
    inner class AxisView(ctx: Context) : View(ctx) {
        private var deviceId = -1
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = Ui.dp(ctx, 13).toFloat()
            typeface = Typeface.MONOSPACE
        }
        private val highlight = DeviceInfo.TRIGGER_AXES + setOf(MotionEvent.AXIS_Z, MotionEvent.AXIS_RZ)

        fun update(id: Int) {
            deviceId = id
            invalidate()
        }

        override fun onDraw(c: Canvas) {
            val dev = InputDevice.getDevice(deviceId)
            val lineH = paint.textSize * 1.6f
            var y = lineH
            paint.color = Ui.TEXT
            if (dev == null) {
                c.drawText("Mexa no controle…", 0f, y, paint)
                return
            }
            c.drawText(dev.name.take(40), 0f, y, paint); y += lineH
            paint.color = Ui.MUTED
            c.drawText("[${DeviceInfo.sourcesToString(dev.sources)}]".take(48), 0f, y, paint); y += lineH
            val labelW = paint.measureText("LTRIGGER  ")
            val barW = width - labelW - paint.measureText(" -0.00 ")
            for (r in DeviceInfo.axesOf(dev)) {
                val v = lastValues[StepRecorder.key(deviceId, r.axis)] ?: 0f
                paint.color = if (r.axis in highlight) Ui.WARN else Ui.TEXT
                c.drawText(DeviceInfo.axisName(r.axis), 0f, y, paint)
                paint.color = Ui.PANEL
                c.drawRect(labelW, y - paint.textSize, labelW + barW, y, paint)
                val span = (r.max - r.min).takeIf { it > 0f } ?: 1f
                val frac = ((v - r.min) / span).coerceIn(0f, 1f)
                paint.color = if (r.axis in highlight) Ui.WARN else Ui.FOCUS
                c.drawRect(labelW, y - paint.textSize, labelW + barW * frac, y, paint)
                paint.color = Ui.TEXT
                c.drawText("%.2f".format(v), labelW + barW + 6f, y, paint)
                y += lineH
            }
            paint.color = Ui.OK
            c.drawText("Pressionado: " + pressed.joinToString(" ").ifEmpty { "-" }, 0f, y, paint)
        }
    }
}
