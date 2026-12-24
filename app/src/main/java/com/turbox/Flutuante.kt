package com.turbox

import android.app.*
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.hardware.display.DisplayManager
import android.graphics.drawable.GradientDrawable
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

    private val ligados = mutableSetOf<String>()
    private lateinit var conteudo: LinearLayout
    private val abas = mutableListOf<TextView>()
    private var aba = 0

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun fundo(vararg c: Int) = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, c)
        .apply { cornerRadius = dp(8).toFloat() }
    private fun texto(t: String, tam: Float = 14f) = TextView(this).apply {
        text = t; textSize = tam; setTextColor(Color.WHITE); setPadding(dp(8), dp(8), dp(8), dp(8))
    }

    private fun criar() {
        wm = getSystemService(WindowManager::class.java)
        val caixa = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val painel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = fundo(Color.argb(225, 16, 8, 26), Color.argb(225, 16, 8, 26))
            setPadding(dp(6), dp(4), dp(6), dp(6))
        }
        val bolha = texto("TX", 16f).apply {
            background = fundo(ROXO, Color.parseColor("#FF2D87")); visibility = View.GONE
        }
        fun minimizar(sim: Boolean) {
            painel.visibility = if (sim) View.GONE else View.VISIBLE
            bolha.visibility = if (sim) View.VISIBLE else View.GONE
            wm.updateViewLayout(caixa, params(!sim, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        }
        bolha.setOnClickListener { minimizar(false) }

        val topo = LinearLayout(this)
        topo.addView(texto("TURBO X MENU"), LinearLayout.LayoutParams(0, -2, 1f))
        topo.addView(texto("  —  ").apply { setOnClickListener { minimizar(true) } })
        topo.addView(texto("  ✕  ").apply { setTextColor(NEON); setOnClickListener { stopSelf() } })

        val lateral = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        abas.clear()
        listOf("MENU", "RESOLUÇÃO", "SENSI").forEachIndexed { i, nome ->
            val t = texto(nome, 12f)
            t.setOnClickListener { aba = i; mostrar() }
            abas.add(t); lateral.addView(t, LinearLayout.LayoutParams(-1, -2))
        }
        conteudo = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val corpo = LinearLayout(this)
        corpo.addView(lateral, LinearLayout.LayoutParams(dp(100), -1))
        corpo.addView(ScrollView(this).apply { addView(conteudo) }, LinearLayout.LayoutParams(0, -1, 1f))

        painel.addView(topo)
        painel.addView(corpo, LinearLayout.LayoutParams(-1, dp(220)))
        caixa.addView(painel, LinearLayout.LayoutParams(dp(340), -2))
        caixa.addView(bolha)
        raiz = caixa
        mostrar()
        wm.addView(caixa, params(true, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
    }

    private fun chave(nome: String, shizuku: Boolean = true, mudou: (Boolean) -> Unit) {
        conteudo.addView(Switch(this).apply {
            text = nome; setTextColor(Color.WHITE); setPadding(dp(8), dp(10), dp(8), dp(10))
            thumbTintList = ColorStateList.valueOf(Color.WHITE)
            trackTintList = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(ROXO, Color.GRAY))
            isChecked = nome in ligados
            setOnCheckedChangeListener { _, on ->
                if (shizuku && !shizukuOk()) aviso("Ative o Shizuku primeiro")
                else {
                    if (on) ligados.add(nome) else ligados.remove(nome)
                    mudou(on)
                }
                h.post { mostrar() }
            }
        })
    }

    private fun mostrar() {
        abas.forEachIndexed { i, t ->
            t.background = if (i == aba) fundo(ROXO, Color.parseColor("#FF2D87")) else null
        }
        conteudo.removeAllViews()
        when (aba) {
            0 -> {
                chave("Mais FPS") { on ->
                    if (on) { ligados.remove("Esfriar CPU"); maisFps(pkg) } else normal()
                }
                chave("Esfriar CPU") { on ->
                    if (on) {
                        if (ligados.remove("Mais FPS")) animacoes(1)
                        esfriarCpu(pkg)
                    } else normal()
                }
                chave("Colocar HUD", false) { alternarHud() }
                chave("Esfriar celular") { on ->
                    if (on) {
                        if (ligados.remove("Menos atraso na tela")) rodar("Atraso desligado", "settings delete system min_refresh_rate")
                        esfriarCel()
                    } else rodar("Desativado",
                        "settings delete system peak_refresh_rate",
                        "settings put system screen_brightness_mode 1")
                }
            }
            1 -> resolucao()
            else -> sensi()
        }
    }

    private fun animacoes(v: Int) = rodar("Animações normais",
        "settings put global window_animation_scale $v",
        "settings put global transition_animation_scale $v",
        "settings put global animator_duration_scale $v")

    private fun normal() {
        rodar("Desativado", "cmd game mode standard $pkg")
        animacoes(1)
    }

    private var digitada = ""

    private fun resolucao() {
        val campo = EditText(this).apply {
            hint = "720x1600"; setText(digitada)
            setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
        }
        fun valida(): String? {
            digitada = campo.text.toString().trim().lowercase()
            val n = digitada.split("x").mapNotNull { it.toIntOrNull() }
            if (n.size == 2 && n[0] in 480..1600 && n[1] in 800..3200) return "${n[0]}x${n[1]}"
            aviso("Use largura x altura, ex: 720x1600"); return null
        }
        conteudo.addView(campo)
        conteudo.addView(botao("Testar 5s", ROXO) {
            valida()?.let {
                h.removeCallbacks(reverter)
                rodar("Testando $it", "wm size $it")
                h.postDelayed(reverter, 5000)
            }
        })
        chave("Aplicar resolução") { on ->
            h.removeCallbacks(reverter)
            val r = if (on) valida() else null
            aplicada = r
            if (r == null) ligados.remove("Aplicar resolução")
            rodar(if (r == null) "Resolução original" else "Aplicado", "wm size ${r ?: "reset"}")
        }
    }

    private var mouse = 3

    private fun sensi() {
        chave("Menos atraso na tela") { on ->
            if (on) {
                ligados.remove("Esfriar celular")
                val hz = getSystemService(DisplayManager::class.java).getDisplay(0)
                    .supportedModes.maxOf { it.refreshRate }
                rodar("Tela em ${hz.toInt()} Hz",
                    "settings put system min_refresh_rate $hz",
                    "settings put system peak_refresh_rate $hz")
            } else rodar("Taxa de tela padrão",
                "settings delete system min_refresh_rate",
                "settings delete system peak_refresh_rate")
        }
        chave("Ativar sensi (só mouse)") { on ->
            rodar("Sensi do mouse", "settings put system pointer_speed ${if (on) mouse else 0}")
        }
        if ("Ativar sensi (só mouse)" in ligados) {
            val valor = texto("Velocidade do mouse: $mouse de 7")
            conteudo.addView(valor)
            conteudo.addView(SeekBar(this).apply {
                max = 7; progress = mouse
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar, p: Int, u: Boolean) {
                        mouse = p; valor.text = "Velocidade do mouse: $p de 7"
                    }
                    override fun onStartTrackingTouch(s: SeekBar) {}
                    override fun onStopTrackingTouch(s: SeekBar) {
                        rodar("Ajustado", "settings put system pointer_speed $mouse")
                    }
                })
            })
        }
        conteudo.addView(texto("Sensi do toque (cima, lados, diagonal) não funciona sem root.", 12f))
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
        if (shizukuOk()) thread {
            shell("wm size reset; dumpsys SurfaceFlinger --timestats -disable")
            if ("Mais FPS" in ligados) shell("settings put global window_animation_scale 1; settings put global transition_animation_scale 1; settings put global animator_duration_scale 1")
            if ("Mais FPS" in ligados || "Esfriar CPU" in ligados) shell("cmd game mode standard $pkg")
            if ("Esfriar celular" in ligados) shell("settings delete system peak_refresh_rate; settings put system screen_brightness_mode 1")
            if ("Menos atraso na tela" in ligados) shell("settings delete system min_refresh_rate; settings delete system peak_refresh_rate")
            if ("Ativar sensi (só mouse)" in ligados) shell("settings put system pointer_speed 0")
        }
        hud?.let { wm.removeView(it) }; hud = null
        raiz?.let { wm.removeView(it) }; raiz = null
    }
}
