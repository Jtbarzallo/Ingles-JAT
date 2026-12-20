package ec.jat.ingles

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.SpannableStringBuilder
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import org.json.JSONObject

/** Practicar con una canción: letra oculta o brillando, repetir, explicar y guardar frases. */
class CancionActivity : Pantalla() {

    override val pestana = -1
    override val cuentaMinutos = true

    private val h = Handler(Looper.getMainLooper())
    private lateinit var voz: Voz
    private var mp: MediaPlayer? = null
    private var lineas: List<Logica.Linea> = emptyList()
    private val vistas = ArrayList<TextView>()
    private var actual = -1
    private var elegida = -1
    private var oculta = true
    private var nombre = ""
    private var pidiendo = false
    private var accionMic: (() -> Unit)? = null

    private lateinit var scroll: ScrollView
    private lateinit var play: TextView
    private lateinit var chipLetra: TextView
    private lateinit var panel: LinearLayout
    private lateinit var lineaElegida: TextView
    private lateinit var res: TextView

    private val permiso = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) accionMic?.invoke() else aviso("Sin permiso del micrófono no puedo escucharte.")
    }

    private val tic = object : Runnable {
        override fun run() {
            val m = mp
            if (m != null && m.isPlaying) {
                val i = Logica.lineaActual(lineas, m.currentPosition.toLong())
                if (i != actual) { actual = i; pintar(); seguir() }
            }
            h.postDelayed(this, 250)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        voz = Voz(this)
        nombre = intent.getStringExtra("nombre") ?: "Canción"
        lineas = try {
            val b = contentResolver.openInputStream(Uri.parse(intent.getStringExtra("lrc")))?.use { it.readBytes() } ?: ByteArray(0)
            val t = String(b, Charsets.UTF_8)
            Logica.leerLrc(if (t.contains('\uFFFD')) String(b, charset("windows-1252")) else t)
        } catch (_: Exception) { emptyList() }
        intent.getStringExtra("audio")?.let { a ->
            try {
                mp = MediaPlayer().apply {
                    setDataSource(this@CancionActivity, Uri.parse(a))
                    prepare()
                    setOnCompletionListener { play.text = "▶ Reproducir" }
                }
            } catch (_: Exception) { mp = null }
        }
        armarPantalla()
        h.post(tic)
    }

    override fun onPause() {
        super.onPause()
        if (!pidiendo) { mp?.pause(); if (::play.isInitialized) play.text = "▶ Reproducir" }
        voz.cancelarEscucha()
    }

    override fun onResume() { super.onResume(); pidiendo = false }

    override fun onDestroy() {
        h.removeCallbacksAndMessages(null)
        try { mp?.release() } catch (_: Exception) {}
        mp = null
        voz.cerrar()
        super.onDestroy()
    }

    private fun armarPantalla() {
        val raiz = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(10), dp(14), dp(10)) }

        play = boton(if (mp == null) "Sin audio" else "▶ Reproducir", AZUL) {
            val m = mp ?: run { aviso("No encontré el audio de esta canción. Puedes practicar las líneas igual."); return@boton }
            if (m.isPlaying) { m.pause(); play.text = "▶ Reproducir" } else { voz.parar(); m.start(); play.text = "⏸ Pausa" }
        }
        val atras = boton("⏪ 5 s") { mp?.let { it.seekTo(maxOf(0, it.currentPosition - 5000)) } }
        chipLetra = boton("🙈 Letra oculta") {
            oculta = !oculta
            chipLetra.text = if (oculta) "🙈 Letra oculta" else "👀 Letra visible"
            pintar()
        }
        raiz.poner(filaBotones(play, atras), 8)
        raiz.poner(chipLetra, 8)

        // Panel de la línea elegida
        panel = tarjeta(AZUL_CLARO).apply { visibility = View.GONE }
        lineaElegida = texto("", 21f, TEXTO, true)
        res = texto("", 18f, TEXTO)
        panel.poner(lineaElegida, 8)
        panel.poner(filaBotones(
            boton("🔊 Leer") { linea()?.let { voz.hablar(it, lento = true) } }.apply { textSize = 17f },
            boton("🎤 Repetir") { repetir() }.apply { textSize = 17f }
        ), 8)
        panel.poner(filaBotones(
            boton("❓ Explicar") { explicar() }.apply { textSize = 17f },
            boton("★ Guardar") { guardar() }.apply { textSize = 17f }
        ), 6)
        panel.poner(res, 0)
        raiz.poner(panel, 8)

        // Letra
        val lista = columna().apply { setPadding(0, dp(4), 0, dp(4)) }
        if (lineas.isEmpty()) lista.poner(texto("No pude leer la letra de este archivo .lrc.", 18f, ROJO, true))
        for ((i, l) in lineas.withIndex()) {
            val tv = texto(l.texto, 20f, TEXTO).apply {
                setPadding(dp(12), dp(10), dp(12), dp(10))
                setOnClickListener { elegir(i) }
            }
            vistas.add(tv)
            lista.poner(tv, 4)
        }
        scroll = desplazable(lista)
        raiz.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        // Calificación
        raiz.poner(texto("¿Cuánto entendiste?", 17f, TEXTO, true), 4)
        val notas = listOf("Poco", "La mitad", "Casi todo")
        raiz.poner(filaBotones(*notas.mapIndexed { n, t ->
            boton(t, if (n == 2) VERDE_CLARO else if (n == 0) ROJO_CLARO else SEL) { calificar(n) }.apply { textSize = 17f; setPadding(dp(6), dp(12), dp(6), dp(12)) }
        }.toTypedArray()), 0)

        pintar()
        armar(nombre, raiz)
    }

    private fun linea(): String? = lineas.getOrNull(elegida)?.texto

    private fun elegir(i: Int) {
        elegida = i
        panel.visibility = View.VISIBLE
        lineaElegida.text = lineas[i].texto
        res.text = ""
        mp?.let { it.seekTo(lineas[i].ms.toInt()); actual = i }
        pintar()
    }

    private fun pintar() {
        for ((i, tv) in vistas.withIndex()) {
            val esActual = i == actual
            tv.text = if (oculta && !esActual && i != elegida) "♪ ♪ ♪" else if (oculta && esActual && i != elegida) "🎵 ♪ ♪ ♪" else lineas[i].texto
            tv.textSize = if (esActual) 23f else 20f
            tv.setTypeface(null, if (esActual) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
            tv.setTextColor(if (esActual) AZUL else if (oculta) GRIS else TEXTO)
            tv.background = when {
                esActual -> fondoRedondo(AZUL_CLARO, dp(12).toFloat())
                i == elegida -> fondoRedondo(AMBAR_CLARO, dp(12).toFloat())
                else -> null
            }
        }
    }

    private fun seguir() {
        val v = vistas.getOrNull(actual) ?: return
        scroll.smoothScrollTo(0, maxOf(0, v.top - scroll.height / 3))
    }

    private fun repetir() {
        val l = linea() ?: return
        val accion = {
            mp?.pause(); play.text = "▶ Reproducir"
            res.text = "🎤 Te escucho… di la línea"; res.setTextColor(GRIS)
            voz.escuchar(error = { msg -> res.text = msg; res.setTextColor(ROJO) }) { dichos ->
                val (d, pts) = Logica.puntajeMejor(dichos, l)
                val sb = SpannableStringBuilder(marcarColores(Logica.marcar(d, l)))
                sb.append("\n" + if (pts >= 80) "✔ $pts % — ¡Muy bien!" else "$pts % — Lo rojo no se entendió. Toca 🔊 Leer y repite.")
                res.text = sb; res.setTextColor(if (pts >= 80) VERDE else TEXTO)
            }
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) accion()
        else { accionMic = accion; pidiendo = true; permiso.launch(Manifest.permission.RECORD_AUDIO) }
    }

    private fun explicar() {
        val l = linea() ?: return
        res.text = "Preguntando a Gemini…"; res.setTextColor(GRIS)
        Gemini.explicar(this, l) { r, err ->
            if (isFinishing) return@explicar
            if (r == null) { res.text = err ?: "No se pudo."; res.setTextColor(ROJO); return@explicar }
            res.text = "💡 ${r.explicacion}" + if (r.corregida.isNotBlank()) "\nEn inglés normal: ${r.corregida}" else ""
            res.setTextColor(TEXTO)
        }
    }

    private fun guardar() {
        val l = linea() ?: return
        Datos.guardarFrase(this, l, "De la canción: $nombre", "canción")
        res.text = "★ Guardada. Saldrá en tu repaso para practicarla."; res.setTextColor(VERDE)
    }

    private fun calificar(n: Int) {
        val c = Datos.obj(this, "canciones")
        val o = c.optJSONObject(nombre) ?: JSONObject()
        c.put(nombre, o.put("ultima", n).put("veces", o.optInt("veces") + 1).put("dia", Datos.hoy()))
        Datos.guardar(this)
        aviso(when (n) {
            2 -> "🎉 ¡Excelente! Prueba ahora con la letra oculta."
            1 -> "Bien. Escúchala con la letra visible y guarda 3 frases."
            else -> "Normal al inicio. Pon la letra visible y escúchala otra vez."
        })
    }
}
