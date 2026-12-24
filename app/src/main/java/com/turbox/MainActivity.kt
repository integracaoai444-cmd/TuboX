package com.turbox

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.widget.*
import rikka.shizuku.Shizuku

class MainActivity : Activity() {
    private var pkg: String? = null

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val tela = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            setPadding(40, 100, 40, 40)
        }
        val titulo = TextView(this).apply {
            text = "TURBO X"; textSize = 34f; setTextColor(NEON)
            setShadowLayer(30f, 0f, 0f, NEON)
        }
        val escolhido = TextView(this).apply { text = "Nenhum app escolhido"; setTextColor(Color.WHITE) }
        val busca = EditText(this).apply {
            hint = "Pesquisar app"; setTextColor(Color.WHITE); setHintTextColor(NEON)
        }
        val apps = packageManager.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0
        ).map { it.loadLabel(packageManager).toString() to it.activityInfo.packageName }
            .filter { it.second != packageName }.sortedBy { it.first.lowercase() }
        var filtrados = apps
        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1,
            apps.map { it.first }.toMutableList())
        val lista = ListView(this).apply { this.adapter = adapter }
        lista.setOnItemClickListener { _, _, i, _ ->
            pkg = filtrados[i].second
            escolhido.text = "Selecionado: ${filtrados[i].first}"
        }
        busca.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable) {
                filtrados = apps.filter { it.first.contains(s, true) }
                adapter.clear(); adapter.addAll(filtrados.map { it.first })
            }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        tela.addView(titulo)
        tela.addView(botao("MELHORAR FPS", NEON) { pkg?.let { maisFps(it) } ?: aviso("Escolha um app") })
        tela.addView(botao("ESFRIAR CPU", NEON) { pkg?.let { esfriarCpu(it) } ?: aviso("Escolha um app") })
        tela.addView(escolhido)
        tela.addView(busca)
        tela.addView(lista, LinearLayout.LayoutParams(-1, 0, 1f))
        tela.addView(botao("ABRIR COM FLUTUANTE", NEON) { abrir() })
        setContentView(tela)
        if (Shizuku.pingBinder() && !shizukuOk()) Shizuku.requestPermission(1)
    }
    private fun abrir() {
        val p = pkg ?: return aviso("Escolha um app")
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        startForegroundService(Intent(this, Flutuante::class.java).putExtra("pkg", p))
        packageManager.getLaunchIntentForPackage(p)?.let { startActivity(it) }
    }
}
