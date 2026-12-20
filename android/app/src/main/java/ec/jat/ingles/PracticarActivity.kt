package ec.jat.ingles

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts

/** Repaso de hoy, hablar libre con corrección de Gemini y pares parecidos. */
class PracticarActivity : Pantalla() {

    override val pestana = 1
    override val cuentaMinutos = true
    private lateinit var voz: Voz
    private var accionMic: (() -> Unit)? = null

    private val permiso = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) accionMic?.invoke() else aviso("Sin permiso del micrófono no puedo escucharte.")
    }

    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); voz = Voz(this) }
    private var pidiendo = false
    override fun onResume() { super.onResume(); if (pidiendo) pidiendo = false else dibujar() }
    override fun onPause() { super.onPause(); voz.cancelarEscucha(); voz.parar() }
    override fun onDestroy() { voz.cerrar(); super.onDestroy() }

    private fun dibujar() {
        val col = columna()

        // Repaso
        val pend = Datos.repasoPendientes(this).size
        val rep = tarjeta(if (pend > 0) AMBAR_CLARO else TARJETA)
        rep.poner(texto("🔁 Repaso de hoy", 22f, TEXTO, true), 4)
        rep.poner(texto(when {
            pend > 0 -> "$pend frases que fallaste te esperan. Repasarlas a tiempo hace que no se olviden."
            Datos.repasoTotal(this) > 0 -> "Nada para hoy. Lo próximo vuelve en ${(Datos.repasoProximo(this) ?: Datos.hoy()) - Datos.hoy()} día(s)."
            else -> "Aquí volverán las frases que falles (a los 1, 3 y 7 días)."
        }, 17f, GRIS), if (pend > 0) 12 else 0)
        if (pend > 0) rep.poner(boton("Empezar repaso", AZUL) {
            startActivity(Intent(this, EjercicioActivity::class.java).putExtra("modo", "repaso"))
        }, 0)
        col.poner(rep, 16)

        // Hablar libre
        col.poner(hablarLibre(), 16)

        // Pares parecidos
        col.poner(texto("🐝 Pares parecidos", 22f, TEXTO, true), 4)
        col.poner(texto("Palabras que suenan casi igual. Primero las escuchas y eliges; luego las dices y el celular te dice cuál entendió.", 17f, GRIS), 10)
        for ((i, g) in Contenido.pares.withIndex()) {
            val t = tarjeta(0xFFFFFFFF.toInt()).apply { elevation = dp(2).toFloat() }
            t.poner(texto(g.joinToString("   ") { "${it.emoji} ${it.en}" }, 22f, TEXTO, true), 4)
            val pcts = g.mapNotNull { Datos.parPct(this, it.en) }
            t.poner(texto(g.joinToString(" · ") { it.es } + if (pcts.isNotEmpty()) "   —   aciertos ${pcts.average().toInt()} %" else "", 16f, GRIS), 0)
            t.setOnClickListener {
                startActivity(Intent(this, EjercicioActivity::class.java).putExtra("modo", "pares").putExtra("g", i))
            }
            col.poner(t, 10)
        }
        armar("Practicar", desplazable(col))
    }

    private fun hablarLibre(): View {
        val t = tarjeta(0xFFFFFFFF.toInt()).apply { elevation = dp(2).toFloat() }
        t.poner(texto("🗣️ Hablar libre", 22f, TEXTO, true), 4)
        t.poner(texto("Di cualquier oración en inglés (tu día, tu trabajo, lo que piensas). Gemini te la corrige.", 17f, GRIS), 12)
        val dicho = texto("", 21f, TEXTO, true)
        val res = texto("", 19f, TEXTO)
        val oir = boton("▶ Escuchar la frase correcta") {}.apply { visibility = View.GONE }
        if (Ajustes.clave(this).isEmpty()) {
            t.poner(texto("Para usarlo pon tu clave gratis de Gemini en Progreso → Ajustes (una sola vez).", 17f, AMBAR, true), 10)
            t.poner(boton("Ir a Ajustes") { irA(3) })
            return t
        }
        lateinit var mic: TextView
        mic = boton("🎤 Hablar", AZUL) {
            val accion = {
                mic.text = "🎤 Te escucho…"; res.text = ""; dicho.text = ""; oir.visibility = View.GONE
                voz.escuchar(
                    parcial = { dicho.text = it },
                    error = { msg -> mic.text = "🎤 Hablar"; res.text = msg; res.setTextColor(ROJO) }
                ) { lista ->
                    mic.text = "🎤 Hablar otra vez"
                    val frase = lista[0]
                    dicho.text = "Dijiste: “$frase”"
                    res.text = "Revisando con Gemini…"; res.setTextColor(GRIS)
                    Gemini.corregir(this, frase) { r, err ->
                        if (isFinishing) return@corregir
                        if (r == null) { res.text = err ?: "No se pudo revisar."; res.setTextColor(ROJO); return@corregir }
                        val correcta = r.corregida.ifBlank { frase }
                        if (r.bien) {
                            res.text = "✔ ¡Perfecto! Suena natural." + if (!correcta.equals(frase, true)) "\nTambién: $correcta" else ""
                            res.setTextColor(VERDE)
                        } else {
                            res.text = "Mejor así:\n$correcta\n\n💡 ${r.explicacion}\n\n(La guardé en tu repaso)"
                            res.setTextColor(TEXTO)
                            Datos.guardarFrase(this, correcta, r.explicacion, "hablar libre")
                        }
                        oir.setOnClickListener { voz.hablar(correcta) }
                        oir.visibility = View.VISIBLE
                        voz.hablar(correcta)
                    }
                }
            }
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) accion()
            else { accionMic = accion; pidiendo = true; permiso.launch(Manifest.permission.RECORD_AUDIO) }
        }
        t.poner(mic, 12)
        t.poner(dicho, 8)
        t.poner(res, 10)
        t.poner(oir, 4)
        t.poner(texto("Gemini usado hoy: ${Ajustes.usosHoy(this)} veces (gratis).", 14f, GRIS), 0)
        return t
    }
}
