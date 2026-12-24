package com.turbox

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.widget.Button
import android.widget.Toast
import rikka.shizuku.Shizuku
import kotlin.concurrent.thread

val NEON = Color.parseColor("#FF1744")
val ROXO = Color.parseColor("#9C27FF")

fun Context.botao(texto: String, cor: Int, acao: () -> Unit) = Button(this).apply {
    text = texto
    setTextColor(Color.WHITE)
    background = GradientDrawable().apply {
        setColor(Color.argb(200, 10, 0, 10)); setStroke(4, cor); cornerRadius = 30f
    }
    setOnClickListener { acao() }
}

fun Context.aviso(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

fun shizukuOk() = Shizuku.pingBinder() &&
    Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED

fun shell(cmd: String): String = try {
    val m = Shizuku::class.java.getDeclaredMethod("newProcess",
        Array<String>::class.java, Array<String>::class.java, String::class.java)
    m.isAccessible = true
    val p = m.invoke(null, arrayOf("sh", "-c", "$cmd 2>&1"), null, null) as Process
    val saida = p.inputStream.bufferedReader().readText()
    p.waitFor()
    saida.trim()
} catch (e: Exception) { "" }

fun Context.rodar(msg: String, vararg cmds: String) {
    if (!shizukuOk()) return aviso("Ative o Shizuku primeiro")
    thread { cmds.forEach { shell(it) } }
    aviso(msg)
}

fun Context.maisFps(pkg: String) = rodar("Modo FPS ativado",
    "cmd game mode performance $pkg", "am kill-all",
    "settings put global window_animation_scale 0",
    "settings put global transition_animation_scale 0",
    "settings put global animator_duration_scale 0")

fun Context.esfriarCpu(pkg: String) = rodar("Reduzindo carga da CPU",
    "cmd game mode battery $pkg", "am kill-all")

fun Context.esfriarCel() = rodar("Reduzindo aquecimento",
    "am kill-all",
    "settings put system peak_refresh_rate 60",
    "settings put system screen_brightness_mode 0",
    "settings put system screen_brightness 70")

fun Context.restaurar(pkg: String) = rodar("Tudo restaurado",
    "wm size reset", "cmd game mode standard $pkg",
    "settings put global window_animation_scale 1",
    "settings put global transition_animation_scale 1",
    "settings put global animator_duration_scale 1",
    "settings delete system peak_refresh_rate",
    "settings put system screen_brightness_mode 1")
