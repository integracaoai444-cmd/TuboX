package com.turbox

import android.app.*
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.*
import android.view.*
import android.widget.*
import kotlin.concurrent.thread

class Flutuante : Service() {
    private lateinit var wm: WindowManager
    private val h = Handler(Looper.getMainLooper())
    private var raiz: LinearLayout? = null
    private var hud: TextView? = null
    private var pkg = ""
    private var aplicada: String? = null
    private val reverter = Runnable { rodar("Resolução voltou", "wm size ${aplicada ?: "reset"}") }
    override fun onBind(i: Intent?) = null
    private fun params(focavel: Boolean, g: Int) = WindowManager.LayoutParams(
        -2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        if (focavel) WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        else WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = g }
    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        pkg = i?.getStringExtra("pkg") ?: pkg
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("t", "TurboX", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, Notification.Builder(this, "t")
            .setSmallIcon(android.R.drawable.ic_menu_manage).setContentTitle("TurboX ativo").build())
        if (raiz == null) criar()
        return START_NOT_STICKY
    }
    private fun linha() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    private fun criar() {
        wm = getSystemService(WindowManager::class.java)
        val caixa = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.argb(40, 0, 0, 0))
        }
        val barra = linha()
        val res = linha().apply { visibility = View.GONE }
        val menu = linha().apply { visibility = View.GONE }
        fun alternar(v: View) {
            val abrir = v.visibility == View.GONE
            res.visibility = View.GONE; menu.visibility = View.GONE
            if (abrir) v.visibility = View.VISIBLE
        }
        barra.addView(botao("Resolução", ROXO) { alternar(res) })
        barra.addView(botao("Sensi", ROXO) { aviso("Sensi exige root: não incluída") })
        barra.addView(botao("Menu", ROXO) { alternar(menu) })
        barra.addView(botao("X", ROXO) { stopSelf() })
        val campo = EditText(this).apply { hint = "720x1600"; setTextColor(Color.WHITE); minWidth = 280 }
        fun valida(): String? {
            val t = campo.text.toString().trim().lowercase()
            val n = t.split("x").mapNotNull { it.toIntOrNull() }
            if (n.size == 2 && n[0] in 480..1600 && n[1] in 800..3200) return "${n[0]}x${n[1]}"
            aviso("Use largura x altura, ex: 720x1600"); return null
        }
        res.addView(campo)
        res.addView(botao("Testar 5s", ROXO) {
            valida()?.let {
                h.removeCallbacks(reverter)
                rodar("Testando $it", "wm size $it")
                h.postDelayed(reverter, 5000)
            }
        })
        res.addView(botao("Aplicar", ROXO) {
            valida()?.let { h.removeCallbacks(reverter); aplicada = it; rodar("Aplicado", "wm size $it") }
        })
        menu.addView(botao("Mais FPS", ROXO) { maisFps(pkg) })
        menu.addView(botao("Esfriar CPU", ROXO) { esfriarCpu(pkg) })
        menu.addView(botao("HUD", ROXO) { alternarHud() })
        menu.addView(botao("Esfriar cel", ROXO) { esfriarCel() })
        menu.addView(botao("Restaurar", ROXO) { aplicada = null; restaurar(pkg) })
        caixa.addView(barra)
        caixa.addView(HorizontalScrollView(this).apply { addView(res) })
        caixa.addView(HorizontalScrollView(this).apply { addView(menu) })
        raiz = caixa
        wm.addView(caixa, params(true, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
    }
    private val atualizar = object : Runnable {
        override fun run() {
            thread {
                val bat = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val temp = (bat?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
                val termico = getSystemService(PowerManager::class.java).currentThermalStatus
                val fps = shell("dumpsys SurfaceFlinger --timestats -dump | awk -v p=$pkg " +
                    "'/layerName/{f=index(\$0,p)} f&&/averageFPS/{print \$3; exit}'")
                shell("dumpsys SurfaceFlinger --timestats -clear -enable")
                val cpu = shell("dumpsys cpuinfo | grep TOTAL").substringBefore("%")
                h.post {
                    hud?.text = "FPS ${fps.ifEmpty { "--" }} | CPU ${cpu.ifEmpty { "--" }}% | " +
                        "Bateria $temp°C | Térmico $termico/6"
                    if (hud != null) h.postDelayed(this, 2000)
                }
            }
        }
    }
    private fun alternarHud() {
        hud?.let { wm.removeView(it); hud = null; h.removeCallbacks(atualizar); return }
        hud = TextView(this).apply {
            setTextColor(NEON); setBackgroundColor(Color.argb(110, 0, 0, 0)); setPadding(16, 8, 16, 8)
        }
        wm.addView(hud, params(false, Gravity.BOTTOM or Gravity.START))
        h.post(atualizar)
    }
    override fun onDestroy() {
        h.removeCallbacksAndMessages(null)
        if (shizukuOk()) thread { shell("wm size reset; dumpsys SurfaceFlinger --timestats -disable") }
        hud?.let { wm.removeView(it) }; hud = null
        raiz?.let { wm.removeView(it) }; raiz = null
        super.onDestroy()
    }
}
