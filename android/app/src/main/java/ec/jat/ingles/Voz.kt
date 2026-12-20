package ec.jat.ingles

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/**
 * Voz del celular (gratis, sin descargar nada extra):
 * - hablar(): lee en inglés con la voz de Android.
 * - escuchar(): reconoce lo que dice Jorge en inglés.
 */
class Voz(private val a: Activity) {

    companion object {
        /** Reconocedor que ya funcionó (se prueba primero la próxima vez). */
        private var bueno: ComponentName? = null
    }

    private val h = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var listo = false
    private var pendiente: (() -> Unit)? = null
    private val finales = HashMap<String, () -> Unit>()
    private var rec: SpeechRecognizer? = null
    var escuchando = false; private set

    init {
        tts = TextToSpeech(a.applicationContext) { st ->
            if (st == TextToSpeech.SUCCESS) {
                val r = tts?.setLanguage(Locale.US) ?: TextToSpeech.LANG_NOT_SUPPORTED
                listo = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) { fin(id) }
                    @Deprecated("") override fun onError(id: String?) { fin(id) }
                })
                if (listo) { pendiente?.invoke(); pendiente = null }
            }
        }
    }

    private fun fin(id: String?) {
        val f = synchronized(finales) { finales.remove(id ?: "") } ?: return
        h.post { f() }
    }

    fun vozLista() = listo

    private fun rapidez(lento: Boolean): Float =
        if (lento) 0.6f else when (Ajustes.velocidad(a)) { 0 -> 0.75f; 2 -> 1.15f; else -> 0.95f }

    /** Lee una frase. tono < 1 = voz más grave (para la segunda persona del diálogo). */
    fun hablar(t: String, lento: Boolean = false, tono: Float = 1f, alTerminar: (() -> Unit)? = null) {
        val accion = {
            parar()
            tts?.setSpeechRate(rapidez(lento))
            tts?.setPitch(tono)
            val id = "u" + System.nanoTime()
            if (alTerminar != null) synchronized(finales) { finales[id] = alTerminar }
            tts?.speak(t, TextToSpeech.QUEUE_FLUSH, null, id)
            Unit
        }
        if (listo) accion() else pendiente = accion
    }

    /** Lee varias líneas seguidas alternando dos voces. */
    fun hablarLineas(lineas: List<String>, lento: Boolean = false, alTerminar: (() -> Unit)? = null) {
        fun siguiente(i: Int) {
            if (i >= lineas.size) { alTerminar?.invoke(); return }
            hablar(lineas[i], lento, if (i % 2 == 0) 1.05f else 0.8f) { h.postDelayed({ siguiente(i + 1) }, 250) }
        }
        siguiente(0)
    }

    fun parar() {
        synchronized(finales) { finales.clear() }
        try { tts?.stop() } catch (_: Exception) {}
    }

    fun reconocimientoDisponible() = SpeechRecognizer.isRecognitionAvailable(a) || motores().isNotEmpty()

    /** Reconocedores instalados; el de Google primero (el de Xiaomi da "código 5" en inglés). */
    private fun motores(): List<ComponentName?> {
        val l = try {
            a.packageManager.queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE), 0)
                .map { ComponentName(it.serviceInfo.packageName, it.serviceInfo.name) }
        } catch (_: Exception) { emptyList() }
        val g = l.filter { it.packageName.contains("google") }
        return (g + listOf<ComponentName?>(null) + (l - g.toSet())).distinct()
    }

    private var tanda = 0

    /**
     * Escucha en inglés. alEmpezar: cuando Jorge empieza a hablar.
     * resultado: lista de lo que entendió el celular (la más probable primero).
     * Si un reconocedor falla antes de que Jorge hable, prueba solo con el siguiente.
     */
    fun escuchar(
        alEmpezar: () -> Unit = {},
        parcial: (String) -> Unit = {},
        error: (String) -> Unit,
        resultado: (List<String>) -> Unit
    ) {
        parar()
        cancelarEscucha()
        if (!reconocimientoDisponible()) {
            error("Este celular no tiene el reconocimiento de voz activo. Instala o activa la app \"Google\".")
            return
        }
        val lista = motores().let { m -> bueno?.let { b -> listOf(b) + (m - b) } ?: m }
        val mia = ++tanda
        escuchando = true
        // Pausa corta: abrir el micrófono justo después de cerrar el anterior da "código 5".
        h.postDelayed({ if (mia == tanda) intentar(lista, 0, mia, alEmpezar, parcial, error, resultado) }, 250)
    }

    private fun intentar(
        lista: List<ComponentName?>, k: Int, mia: Int,
        alEmpezar: () -> Unit, parcial: (String) -> Unit,
        error: (String) -> Unit, resultado: (List<String>) -> Unit
    ) {
        val comp = lista.getOrNull(k)
        val r = try {
            if (comp != null) SpeechRecognizer.createSpeechRecognizer(a, comp) else SpeechRecognizer.createSpeechRecognizer(a)
        } catch (_: Exception) { null }
        if (r == null) {
            if (k + 1 < lista.size) intentar(lista, k + 1, mia, alEmpezar, parcial, error, resultado)
            else { escuchando = false; error("No se pudo abrir el micrófono.") }
            return
        }
        rec = r
        var hablo = false
        var hecho = false
        fun vigente() = mia == tanda && rec === r && !hecho
        fun siguiente(): Boolean {
            if (hablo || k + 1 >= lista.size) return false
            hecho = true
            try { r.destroy() } catch (_: Exception) {}
            rec = null
            h.postDelayed({ if (mia == tanda) intentar(lista, k + 1, mia, alEmpezar, parcial, error, resultado) }, 300)
            return true
        }
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(p: Bundle?) {}
            override fun onBeginningOfSpeech() { if (vigente()) { hablo = true; alEmpezar() } }
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(t: Int, p: Bundle?) {}
            override fun onPartialResults(p: Bundle?) {
                if (!vigente()) return
                p?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { if (it.isNotBlank()) { hablo = true; parcial(it) } }
            }
            override fun onResults(p: Bundle?) {
                if (!vigente()) return
                hecho = true; escuchando = false
                bueno = comp
                val l = p?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.filter { it.isNotBlank() } ?: emptyList()
                if (l.isEmpty()) error("No te escuché. Toca el micrófono y habla otra vez.") else resultado(l)
            }
            override fun onError(code: Int) {
                if (!vigente()) return
                // 5 cliente, 8 ocupado, 11 desconectado, 12/13 idioma: probar otro reconocedor.
                if (code in setOf(5, 8, 11, 12, 13) && siguiente()) return
                hecho = true; escuchando = false
                if (code == SpeechRecognizer.ERROR_NO_MATCH || code == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) bueno = comp
                error(when (code) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No te escuché bien. Toca el micrófono y habla otra vez."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Sin internet para reconocer la voz. Conéctate o descarga el inglés sin conexión en Google."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Falta el permiso del micrófono."
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "El micrófono está ocupado. Intenta otra vez."
                    12, 13 -> "Falta el inglés en el reconocimiento de voz. En la app Google: Ajustes › Voz › Reconocimiento sin conexión › English (US)."
                    else -> "No se pudo escuchar (código $code). Revisa que la app \"Google\" esté activa y vuelve a intentar."
                })
            }
        })
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "en-US")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, a.packageName)
        }
        try { r.startListening(i) } catch (_: Exception) {
            if (!siguiente()) { hecho = true; escuchando = false; error("No se pudo abrir el micrófono.") }
        }
    }

    fun cancelarEscucha() {
        tanda++
        escuchando = false
        try { rec?.cancel(); rec?.destroy() } catch (_: Exception) {}
        rec = null
    }

    fun cerrar() {
        cancelarEscucha()
        try { tts?.stop(); tts?.shutdown() } catch (_: Exception) {}
        tts = null
    }
}
