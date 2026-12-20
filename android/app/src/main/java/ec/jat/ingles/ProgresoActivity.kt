package ec.jat.ingles

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout

/** Mi progreso + ajustes (clave de Gemini, voz, meta, respaldo, actualizar). */
class ProgresoActivity : Pantalla() {

    override val pestana = 3

    private val elegirRespaldo = registerForActivityResult(ElegirRespaldo()) { uri ->
        if (uri != null) aviso(if (Datos.recuperar(this, uri)) "✔ Progreso recuperado" else "Ese archivo no es un respaldo de Inglés JAT")
        dibujar()
    }

    override fun onResume() { super.onResume(); dibujar() }

    private fun dibujar() {
        val col = columna()
        val meta = Ajustes.meta(this)

        // ----- Progreso -----
        val t = tarjeta(AZUL_CLARO)
        t.poner(texto("🔥 Racha: ${Datos.racha(this)} días", 24f, TEXTO, true), 10)
        t.poner(texto("Últimos 7 días (meta: $meta min)", 17f, GRIS, true), 8)
        val semana = fila().apply { gravity = Gravity.BOTTOM }
        val dias = listOf("D", "L", "M", "X", "J", "V", "S")
        for (k in 6 downTo 0) {
            val d = Datos.hoy() - k
            val min = Datos.minutosDe(this, d)
            val c = columna().apply { setPadding(dp(3), 0, dp(3), 0); gravity = Gravity.CENTER_HORIZONTAL }
            val alto = dp(8) + (dp(70) * minOf(1.0, min / maxOf(1, meta))).toInt()
            c.addView(texto("${min.toInt()}", 14f, TEXTO, true).apply { gravity = Gravity.CENTER })
            c.addView(android.view.View(this).apply {
                background = fondoRedondo(if (min >= meta) VERDE else AZUL, dp(6).toFloat())
            }, LinearLayout.LayoutParams(-1, alto))
            // 1970-01-01 fue jueves
            c.addView(texto(dias[((d + 4) % 7).toInt()], 15f, GRIS, true).apply { gravity = Gravity.CENTER })
            semana.addView(c, LinearLayout.LayoutParams(0, -2, 1f))
        }
        t.poner(semana, 12)
        val sup = Datos.superados(this).count { it }
        val todas = Contenido.peldanos.flatMap { it.frases }
        val dom = todas.count { Datos.aciertos(this, it.id) >= Logica.ACIERTOS_DOMINIO }
        val pares = Contenido.pares.flatten().mapNotNull { Datos.parPct(this, it.en) }
        t.poner(texto("🪜 Peldaños superados: $sup de ${Contenido.peldanos.size}", 19f, TEXTO, true), 4)
        t.poner(texto("💬 Frases dominadas: $dom de ${todas.size}", 19f, TEXTO, true), 4)
        t.poner(texto("🐝 Pares parecidos: " + (if (pares.isEmpty()) "sin practicar" else "${pares.average().toInt()} % de aciertos"), 19f, TEXTO, true), 4)
        t.poner(texto("🔁 En repaso: ${Datos.repasoTotal(this)} (hoy: ${Datos.repasoPendientes(this).size})", 19f, TEXTO, true), 4)
        t.poner(texto("🤖 Gemini usado hoy: ${Ajustes.usosHoy(this)} veces", 19f, TEXTO, true), 0)
        col.poner(t, 18)

        // ----- Ajustes -----
        col.poner(texto("Ajustes", 23f, TEXTO, true), 10)

        val a1 = tarjeta()
        a1.poner(texto("Meta diaria", 19f, TEXTO, true), 8)
        val metas = listOf(10, 15, 20)
        val chipsMeta = metas.map { m -> chip("$m min") { Ajustes.setMeta(this, m); dibujar() } }
        chipsMeta.forEachIndexed { i, c -> pintarChip(c, metas[i] == meta) }
        a1.poner(filaBotones(*chipsMeta.toTypedArray()), 14)
        a1.poner(texto("Velocidad de la voz", 19f, TEXTO, true), 8)
        val vel = listOf("Lenta", "Normal", "Rápida")
        val chipsVel = vel.mapIndexed { i, v -> chip(v) { Ajustes.setVelocidad(this, i); dibujar() } }
        chipsVel.forEachIndexed { i, c -> pintarChip(c, i == Ajustes.velocidad(this)) }
        a1.poner(filaBotones(*chipsVel.toTypedArray()), 0)
        col.poner(a1, 12)

        // Clave de Gemini
        val a2 = tarjeta()
        a2.poner(texto("🤖 Clave gratis de Gemini", 19f, TEXTO, true), 4)
        a2.poner(texto("Solo se usa para corregir cuando hablas libre, para revisar respuestas distintas en el reto y para explicar canciones. Lo demás funciona sin ella. Crea la clave SIN poner tarjeta: así nunca te pueden cobrar.", 16f, GRIS), 10)
        val campo = EditText(this).apply {
            setText(Ajustes.clave(this@ProgresoActivity))
            hint = "Pega aquí tu clave (empieza con AIza…)"
            textSize = 18f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            isSingleLine = true
        }
        a2.poner(campo, 8)
        val estado = texto(if (Ajustes.clave(this).isEmpty()) "Sin clave" else "Clave guardada", 17f, GRIS, true)
        a2.poner(filaBotones(
            boton("Guardar y probar", AZUL) {
                Ajustes.setClave(this, campo.text.toString())
                estado.text = "Probando…"; estado.setTextColor(GRIS)
                Gemini.probar(this) { ok, msg -> estado.text = msg; estado.setTextColor(if (ok) VERDE else ROJO) }
            },
            boton("Sacar clave") {
                try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey"))) } catch (_: Exception) {}
            }
        ), 8)
        a2.poner(estado, 0)
        col.poner(a2, 12)

        // Respaldo
        val a3 = tarjeta()
        a3.poner(texto("💾 Respaldo", 19f, TEXTO, true), 4)
        a3.poner(texto("Tu progreso se guarda solo en Descargas/Ingles JAT/InglesJAT_respaldo.json. Si reinstalas la app, recupéralo aquí.", 16f, GRIS), 10)
        a3.poner(boton("Recuperar progreso desde el respaldo") { elegirRespaldo.launch(arrayOf("application/json", "*/*")) }, 0)
        col.poner(a3, 12)

        // Actualizar
        val a4 = tarjeta()
        a4.poner(texto("Versión ${versionApp()}", 19f, TEXTO, true), 8)
        val est = texto("", 16f, GRIS)
        a4.poner(boton("Buscar actualización") { ActualizarUI.revisar(this, false) { est.text = it } }, 6)
        a4.poner(est, 0)
        col.poner(a4, 18)

        col.poner(firma(), 8)
        armar("Mi progreso", desplazable(col))
    }
}
