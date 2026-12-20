package ec.jat.ingles

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts

/** Colorea una frase: verde lo que se escuchó, rojo lo que no. */
fun marcarColores(marcas: List<Pair<String, Boolean>>): CharSequence {
    val sb = SpannableStringBuilder()
    for ((w, ok) in marcas) {
        val ini = sb.length
        sb.append(w)
        sb.setSpan(ForegroundColorSpan(if (ok) VERDE else ROJO), ini, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(StyleSpan(Typeface.BOLD), ini, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.append(' ')
    }
    return sb
}

/** Marca en naranja las palabras que los nativos pegan (gonna, wanna, ya…). */
fun marcarReducciones(linea: String): CharSequence {
    val sb = SpannableStringBuilder()
    for (w in linea.split(' ')) {
        val ini = sb.length
        sb.append(w)
        if (Logica.esReduccion(w)) {
            sb.setSpan(ForegroundColorSpan(AMBAR), ini, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.setSpan(StyleSpan(Typeface.BOLD), ini, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        sb.append(' ')
    }
    return sb
}

/**
 * Motor de ejercicios: oído primero, sombra, reto de 5 segundos,
 * pares parecidos y repaso.
 */
class EjercicioActivity : Pantalla() {

    override val pestana = -1
    override val cuentaMinutos = true

    sealed class Tarea {
        abstract val repaso: String?
        data class Oido(val p: Int, val i: Int, override val repaso: String? = null) : Tarea()
        data class Sombra(val id: String, val en: String, val es: String, val ayuda: String, override val repaso: String? = null) : Tarea()
        data class Reto(val f: Contenido.Frase, override val repaso: String? = null) : Tarea()
        data class ParOir(val g: List<Contenido.Palabra>, val w: Contenido.Palabra, override val repaso: String? = null) : Tarea()
        data class ParDecir(val g: List<Contenido.Palabra>, val w: Contenido.Palabra, override val repaso: String? = null) : Tarea()
    }

    private val h = Handler(Looper.getMainLooper())
    private lateinit var voz: Voz
    private val cola = ArrayList<Tarea>()
    private var idx = 0
    private var bien = 0
    private var contado = false   // ya se contó el resultado de esta tarea
    private var intentos = 0
    private var modo = ""
    private var p = 0
    private var cuenta: Runnable? = null
    private var accionMic: (() -> Unit)? = null

    private val permiso = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) accionMic?.invoke() else aviso("Sin permiso del micrófono no puedo escucharte. Actívalo en Ajustes de Android.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        voz = Voz(this)
        modo = intent.getStringExtra("modo") ?: "sombra"
        p = intent.getIntExtra("p", 0).coerceIn(0, Contenido.peldanos.size - 1)
        armarCola()
        mostrar()
    }

    private var pausado = false
    private var pidiendo = false

    override fun onPause() { super.onPause(); pausado = true; pararCuenta(); voz.cancelarEscucha(); voz.parar() }

    override fun onResume() {
        super.onResume()
        if (pidiendo) { pidiendo = false; pausado = false; return }
        // Si se salió en medio del reto, el reloj se reinicia limpio
        if (pausado && !contado && cola.getOrNull(idx) is Tarea.Reto) mostrar()
        pausado = false
    }
    override fun onDestroy() { pararCuenta(); voz.cerrar(); super.onDestroy() }

    private fun armarCola() {
        cola.clear()
        val pel = Contenido.peldanos[p]
        when (modo) {
            "oido" -> pel.dialogos.indices.forEach { cola.add(Tarea.Oido(p, it)) }
            "sombra" -> pel.frases.forEach { cola.add(Tarea.Sombra(it.id, it.en, it.es, "${it.molde} = ${it.sentido}")) }
            "reto" -> pel.frases.shuffled().forEach { cola.add(Tarea.Reto(it)) }
            "pares" -> {
                val g = Contenido.pares[intent.getIntExtra("g", 0).coerceIn(0, Contenido.pares.size - 1)]
                g.shuffled().forEach { cola.add(Tarea.ParOir(g, it)) }
                g.shuffled().forEach { cola.add(Tarea.ParOir(g, it)) }
                g.shuffled().forEach { cola.add(Tarea.ParDecir(g, it)) }
            }
            "repaso" -> for (id in Datos.repasoPendientes(this).shuffled().take(20)) {
                when {
                    id.startsWith("b") -> Contenido.frase(id)?.let { cola.add(Tarea.Reto(it, id)) }
                    id.startsWith("p:") -> {
                        val w = id.removePrefix("p:")
                        val g = Contenido.grupoDe(w)
                        val pal = g?.firstOrNull { it.en == w }
                        if (g != null && pal != null) cola.add(Tarea.ParDecir(g, pal, id))
                    }
                    id.startsWith("f") -> Datos.frasePropia(this, id)?.let {
                        cola.add(Tarea.Sombra(id, it.optString("en"), it.optString("es"), "Frase guardada", id))
                    }
                }
            }
        }
    }

    private fun titulo(): String = when (modo) {
        "oido" -> "① Oído primero"
        "sombra" -> "② Bloques y sombra"
        "reto" -> "③ Reto de 5 segundos"
        "pares" -> "Pares parecidos"
        else -> "Repaso de hoy"
    }

    // ---------- Armado de cada pantalla ----------

    private fun mostrar() {
        pararCuenta(); voz.cancelarEscucha(); voz.parar()
        contado = false; intentos = 0
        if (idx >= cola.size) { final(); return }
        val col = columna()
        col.poner(texto("${idx + 1} de ${cola.size}", 17f, GRIS, true), 4)
        col.poner(barra(idx * 100 / cola.size, AZUL), 16)
        when (val t = cola[idx]) {
            is Tarea.Oido -> oido(col, t)
            is Tarea.Sombra -> sombra(col, t)
            is Tarea.Reto -> reto(col, t)
            is Tarea.ParOir -> parOir(col, t)
            is Tarea.ParDecir -> parDecir(col, t)
        }
        armar(titulo(), desplazable(col))
    }

    private fun resultado(): TextView = texto("", 20f, TEXTO, true).apply { setPadding(dp(4), dp(8), dp(4), dp(8)) }

    private fun siguienteBoton(): TextView = boton("Siguiente →", AZUL) { idx++; mostrar() }

    private fun contar(ok: Boolean, t: Tarea, idFallo: String?) {
        if (contado) return
        contado = true
        if (ok) bien++
        val rep = t.repaso
        if (rep != null) { if (ok) Datos.repasoAcierto(this, rep) else Datos.repasoFallo(this, rep) }
        else if (!ok && idFallo != null) Datos.repasoFallo(this, idFallo)
    }

    private fun conMicrofono(accion: () -> Unit) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) accion()
        else { accionMic = accion; pidiendo = true; permiso.launch(Manifest.permission.RECORD_AUDIO) }
    }

    // ---------- ① Oído primero ----------

    private fun oido(col: LinearLayout, t: Tarea.Oido) {
        val d = Contenido.peldanos[t.p].dialogos[t.i]
        val card = tarjeta(0xFFFFFFFF.toInt()).apply { elevation = dp(2).toFloat() }
        card.poner(texto("🎧 Escucha la conversación SIN leer", 21f, TEXTO, true), 12)
        card.poner(filaBotones(
            boton("▶ Escuchar", AZUL) { voz.hablarLineas(d.lineas) },
            boton("🐢 Lento") { voz.hablarLineas(d.lineas, lento = true) }
        ), 16)
        card.poner(texto(d.pregunta, 22f, TEXTO, true), 12)
        val res = resultado()
        val transcripcion = columna().apply { setPadding(0, 0, 0, 0); visibility = View.GONE }
        val sig = siguienteBoton().apply { visibility = View.GONE }
        val opciones = d.opciones.mapIndexed { i, o -> Pair(i, o) }.shuffled()
        val botones = ArrayList<TextView>()
        for ((i, o) in opciones) {
            val b = boton(o) {}
            b.setOnClickListener {
                if (contado) return@setOnClickListener
                val ok = i == 0
                for ((k, bb) in botones.withIndex()) {
                    val esCorrecta = opciones[k].first == 0
                    if (esCorrecta) { bb.background = fondoRedondo(VERDE_CLARO, dp(14).toFloat()) }
                }
                if (!ok) b.background = fondoRedondo(ROJO_CLARO, dp(14).toFloat())
                contar(ok, t, null)
                if (ok) Datos.setDialogoHecho(this, t.p, t.i)
                else if (cola.count { it == t } < 2) cola.add(t) // vuelve al final una vez
                res.text = if (ok) "✔ ¡Correcto! Entendiste sin leer." else "✘ No era esa. Lee la conversación y escúchala otra vez."
                res.setTextColor(if (ok) VERDE else ROJO)
                transcripcion.visibility = View.VISIBLE
                sig.visibility = View.VISIBLE
            }
            botones.add(b)
            card.poner(b, 10)
        }
        col.poner(card, 12)
        col.poner(res, 8)
        transcripcion.poner(texto("Lo que dijeron (toca una línea para escucharla):", 18f, GRIS, true), 8)
        for ((k, l) in d.lineas.withIndex()) {
            val tl = texto(marcarReducciones(l), 21f, TEXTO).apply {
                background = fondoRedondo(TARJETA, dp(12).toFloat())
                setPadding(dp(14), dp(12), dp(14), dp(12))
                setOnClickListener { voz.hablar(l, tono = if (k % 2 == 0) 1.05f else 0.8f) }
            }
            transcripcion.poner(tl, 8)
        }
        transcripcion.poner(texto("En naranja: palabras que los nativos pegan al hablar (gonna = going to, wanna = want to, ya = you, kinda = kind of, lemme = let me).", 16f, AMBAR), 8)
        col.poner(transcripcion, 8)
        col.poner(sig, 8)
        h.postDelayed({ voz.hablarLineas(d.lineas) }, 500)
    }

    // ---------- ② Sombra ----------

    private fun sombra(col: LinearLayout, t: Tarea.Sombra) {
        val card = tarjeta(0xFFFFFFFF.toInt()).apply { elevation = dp(2).toFloat() }
        card.poner(texto(t.ayuda, 17f, AZUL, true), 8)
        card.poner(texto(t.en, 28f, TEXTO, true), 6)
        card.poner(texto(t.es, 18f, GRIS), 14)
        card.poner(filaBotones(
            boton("▶ Escuchar") { voz.hablar(t.en) },
            boton("🐢 Lento") { voz.hablar(t.en, lento = true) }
        ), 0)
        col.poner(card, 14)
        col.poner(texto("Escucha y repítela igual, de un solo golpe, con el mismo ritmo.", 17f, GRIS), 10)
        val res = resultado()
        val sig = siguienteBoton().apply { visibility = View.GONE }
        lateinit var mic: TextView
        mic = boton("🎤 Repite la frase", AZUL) {
            conMicrofono {
                mic.text = "🎤 Te escucho…"
                res.text = ""
                voz.escuchar(
                    parcial = { res.text = it; res.setTextColor(GRIS) },
                    error = { msg -> mic.text = "🎤 Repite la frase"; res.text = msg; res.setTextColor(ROJO) }
                ) { dichos ->
                    mic.text = "🎤 Otra vez"
                    intentos++
                    val (dicho, pts) = Logica.puntajeMejor(dichos, t.en)
                    val ok = pts >= 80
                    val sb = SpannableStringBuilder(marcarColores(Logica.marcar(dicho, t.en)))
                    sb.append("\n")
                    sb.append(if (ok) "✔ $pts % — ¡Muy bien!" else "$pts % — Te escuché: “$dicho”. Lo rojo no se entendió.")
                    res.text = sb
                    res.setTextColor(if (ok) VERDE else TEXTO)
                    if (ok) {
                        if (t.id.startsWith("b")) Datos.setSombraHecha(this, t.id)
                        contar(true, t, null)
                        sig.visibility = View.VISIBLE
                        h.postDelayed({ if (!isFinishing && cola.getOrNull(idx) === t) { idx++; mostrar() } }, 1600)
                    } else if (intentos >= 3) {
                        contar(false, t, if (t.id.startsWith("b")) t.id else null)
                        sig.visibility = View.VISIBLE
                        res.append("\nLa mandé a tu repaso. Puedes seguir.")
                    } else {
                        voz.hablar(t.en, lento = intentos >= 2)
                    }
                }
            }
        }
        col.poner(mic, 12)
        col.poner(res, 8)
        col.poner(filaBotones(boton("Saltar") { contar(false, t, null); idx++; mostrar() }, sig), 8)
        h.postDelayed({ voz.hablar(t.en) }, 400)
    }

    // ---------- ③ Reto de 5 segundos ----------

    private fun pararCuenta() { cuenta?.let { h.removeCallbacks(it) }; cuenta = null }

    private fun reto(col: LinearLayout, t: Tarea.Reto) {
        val f = t.f
        val card = tarjeta(0xFFFFFFFF.toInt()).apply { elevation = dp(2).toFloat() }
        card.poner(texto("Dilo en inglés, sin pensar:", 18f, GRIS, true), 8)
        card.poner(texto(f.es, 26f, TEXTO, true), 10)
        val reloj = texto("", 44f, AZUL, true).apply { gravity = Gravity.CENTER }
        card.poner(reloj, 0)
        col.poner(card, 14)
        val res = resultado()
        val ayuda = texto("", 17f, GRIS)
        val sig = siguienteBoton().apply { visibility = View.GONE }
        lateinit var otra: TextView

        fun fallar(msg: String) {
            contar(false, t, f.id)
            res.text = "$msg\nRespuesta: ${f.en}"
            res.setTextColor(ROJO)
            voz.hablar(f.en)
            sig.visibility = View.VISIBLE; otra.visibility = View.VISIBLE
        }

        fun acertar(msg: String) {
            if (!contado) Datos.sumarAcierto(this, f.id)
            contar(true, t, null)
            res.text = msg
            res.setTextColor(VERDE)
            sig.visibility = View.VISIBLE; otra.visibility = View.GONE
            h.postDelayed({ if (!isFinishing && cola.getOrNull(idx) === t) { idx++; mostrar() } }, 1800)
        }

        fun empezar() {
            res.text = ""; ayuda.text = ""
            sig.visibility = View.GONE; otra.visibility = View.GONE
            var seg = 5
            reloj.text = "$seg"; reloj.setTextColor(AZUL)
            conMicrofono {
                voz.escuchar(
                    alEmpezar = { pararCuenta(); reloj.text = "🎤"; reloj.setTextColor(VERDE) },
                    parcial = { ayuda.text = it },
                    error = { msg -> pararCuenta(); reloj.text = ""; res.text = msg; res.setTextColor(ROJO); otra.visibility = View.VISIBLE }
                ) { dichos ->
                    pararCuenta(); reloj.text = ""
                    val nota = Logica.mejor(dichos, f.validas)
                    ayuda.text = "Te escuché: “${dichos[0]}”"
                    when {
                        nota >= 0.8 -> acertar("✔ ¡Bien dicho, de un solo golpe!" + if (nota < 1.0) "\nTambién se dice: ${f.en}" else "")
                        nota >= 0.3 && Ajustes.clave(this).isNotEmpty() -> {
                            res.text = "Revisando con Gemini…"; res.setTextColor(GRIS)
                            Gemini.corregir(this, dichos[0], f.es, f.en) { r, err ->
                                if (isFinishing || cola.getOrNull(idx) !== t) return@corregir
                                when {
                                    r == null -> fallar(err ?: "No se pudo revisar.")
                                    r.bien -> acertar("✔ Gemini dice que tu frase también es correcta.\nModelo: ${f.en}")
                                    else -> fallar("✘ ${r.explicacion.ifBlank { "Casi." }}\nMejor: ${r.corregida.ifBlank { f.en }}")
                                }
                            }
                        }
                        else -> fallar("✘ No era eso.")
                    }
                }
                cuenta = object : Runnable {
                    override fun run() {
                        seg--
                        if (seg <= 0) {
                            voz.cancelarEscucha(); reloj.text = "⏱"; reloj.setTextColor(ROJO)
                            fallar("⏱ Se acabó el tiempo. ¡La próxima sale!")
                        } else { reloj.text = "$seg"; h.postDelayed(this, 1000) }
                    }
                }.also { h.postDelayed(it, 1000) }
            }
        }

        otra = boton("🔁 Intentar otra vez") { empezar() }.apply { visibility = View.GONE }
        col.poner(res, 4)
        col.poner(ayuda, 12)
        col.poner(filaBotones(otra, sig), 8)
        col.poner(texto("Idea: si empiezas a hablar antes de 5 segundos, el reloj se detiene.", 15f, GRIS), 8)
        h.postDelayed({ if (cola.getOrNull(idx) === t) empezar() }, 900)
    }

    // ---------- Pares parecidos ----------

    private fun nombre(w: Contenido.Palabra) = "${w.emoji}  ${w.en}  (${w.es})"

    private fun parOir(col: LinearLayout, t: Tarea.ParOir) {
        val card = tarjeta(0xFFFFFFFF.toInt()).apply { elevation = dp(2).toFloat() }
        card.poner(texto("👂 ¿Cuál palabra escuchaste?", 22f, TEXTO, true), 12)
        card.poner(filaBotones(
            boton("▶ Otra vez", AZUL) { voz.hablar(t.w.en) },
            boton("🐢 Lento") { voz.hablar(t.w.en, lento = true) }
        ), 0)
        col.poner(card, 14)
        val res = resultado()
        val sig = siguienteBoton().apply { visibility = View.GONE }
        val botones = ArrayList<Pair<Contenido.Palabra, TextView>>()
        for (w in t.g) {
            val b = boton(nombre(w)) {}
            b.textSize = 24f
            b.setOnClickListener {
                if (contado) { voz.hablar(w.en); return@setOnClickListener }
                val ok = w.en == t.w.en
                botones.forEach { (pw, bb) -> if (pw.en == t.w.en) bb.background = fondoRedondo(VERDE_CLARO, dp(14).toFloat()) }
                if (!ok) b.background = fondoRedondo(ROJO_CLARO, dp(14).toFloat())
                contar(ok, t, null)
                Datos.parResultado(this, t.w.en, ok)
                res.text = (if (ok) "✔ ¡Exacto! Era ${t.w.en}." else "✘ Era ${t.w.en} (${t.w.es}), no ${w.en}.") +
                    "\n${t.w.en}: ${t.w.tip}" + (if (!ok) "\n${w.en}: ${w.tip}" else "") +
                    "\n(Toca las palabras para comparar cómo suenan)"
                res.setTextColor(if (ok) VERDE else TEXTO)
                sig.visibility = View.VISIBLE
            }
            botones.add(Pair(w, b))
            col.poner(b, 10)
        }
        col.poner(res, 8)
        col.poner(sig, 8)
        h.postDelayed({ voz.hablar(t.w.en) }, 500)
    }

    private fun parDecir(col: LinearLayout, t: Tarea.ParDecir) {
        val card = tarjeta(0xFFFFFFFF.toInt()).apply { elevation = dp(2).toFloat() }
        card.poner(texto("🗣️ Di en inglés:", 19f, GRIS, true), 6)
        card.poner(texto("${t.w.emoji}  ${t.w.es}", 34f, TEXTO, true), 8)
        card.poner(texto("Cómo: ${t.w.tip}", 18f, AZUL), 12)
        card.poner(boton("▶ Escuchar el modelo") { voz.hablar(t.w.en, lento = true) }, 0)
        col.poner(card, 14)
        val res = resultado()
        val sig = siguienteBoton().apply { visibility = View.GONE }
        lateinit var mic: TextView
        mic = boton("🎤 Decirla", AZUL) {
            conMicrofono {
                mic.text = "🎤 Te escucho…"; res.text = ""
                voz.escuchar(error = { msg -> mic.text = "🎤 Decirla"; res.text = msg; res.setTextColor(ROJO) }) { dichos ->
                    mic.text = "🎤 Otra vez"
                    val oida = Logica.palabraOida(dichos, t.g.map { it.en })
                    val ok = oida == t.w.en
                    if (!contado) Datos.parResultado(this, t.w.en, ok)
                    contar(ok, t, null)
                    res.text = when {
                        ok -> "✔ ¡El celular entendió ${t.w.en}! Lo dijiste bien."
                        oida != null -> {
                            val otra = t.g.first { it.en == oida }
                            "✘ El celular entendió: ${nombre(otra)}\nPara ${t.w.en}: ${t.w.tip}\nPara ${otra.en}: ${otra.tip}"
                        }
                        else -> "✘ Te escuché: “${dichos[0]}”. No sonó a ninguna de estas palabras.\n${t.w.tip}"
                    }
                    res.setTextColor(if (ok) VERDE else TEXTO)
                    sig.visibility = View.VISIBLE
                    if (ok) h.postDelayed({ if (!isFinishing && cola.getOrNull(idx) === t) { idx++; mostrar() } }, 1500)
                }
            }
        }
        col.poner(mic, 12)
        col.poner(res, 8)
        col.poner(sig, 8)
    }

    // ---------- Final ----------

    private fun final() {
        val col = columna()
        if (cola.isEmpty()) {
            col.poner(texto(if (modo == "repaso") "🎉 No tienes nada que repasar hoy." else "No hay ejercicios aquí.", 22f, TEXTO, true), 16)
            col.poner(boton("Volver", AZUL) { finish() })
            armar(titulo(), desplazable(col)); return
        }
        col.poner(texto("🎉 ¡Terminaste!", 30f, TEXTO, true), 10)
        col.poner(texto("$bien bien de ${cola.size}", 24f, if (bien * 10 >= cola.size * 8) VERDE else AZUL, true), 14)
        if (modo == "reto") {
            val pel = Contenido.peldanos[p]
            val sup = Logica.superado(pel.frases.map { Datos.aciertos(this, it.id) })
            col.poner(texto(
                if (sup) "🏆 ¡Peldaño superado!" + (if (p < Contenido.peldanos.size - 1) " Se abrió el peldaño ${p + 2}." else " ¡Completaste la escalera!")
                else "Avance del peldaño: ${Logica.avance(pel.frases.map { Datos.aciertos(this, it.id) })} %. Cada frase se domina diciéndola bien 2 veces.",
                20f, if (sup) VERDE else TEXTO, true), 16)
        }
        col.poner(texto("Lo que fallaste volverá en tu repaso (1, 3 y 7 días).", 17f, GRIS), 16)
        col.poner(filaBotones(
            boton("🔁 Repetir") { idx = 0; bien = 0; armarCola(); mostrar() },
            boton("Volver", AZUL) { finish() }
        ))
        armar(titulo(), desplazable(col))
    }
}
