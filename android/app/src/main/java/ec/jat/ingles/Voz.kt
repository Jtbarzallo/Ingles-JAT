package ec.jat.ingles

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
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

    fun reconocimientoDisponible() = SpeechRecognizer.isRecognitionAvailable(a)

    /**
     * Escucha en inglés. alEmpezar: cuando Jorge empieza a hablar.
     * resultado: lista de lo que entendió el celular (la más probable primero).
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
        val r = SpeechRecognizer.createSpeechRecognizer(a)
        rec = r
        escuchando = true
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(p: Bundle?) {}
            override fun onBeginningOfSpeech() { alEmpezar() }
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(t: Int, p: Bundle?) {}
            override fun onPartialResults(p: Bundle?) {
                p?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { if (it.isNotBlank()) parcial(it) }
            }
            override fun onResults(p: Bundle?) {
                escuchando = false
                val l = p?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.filter { it.isNotBlank() } ?: emptyList()
                if (l.isEmpty()) error("No te escuché. Toca el micrófono y habla otra vez.") else resultado(l)
            }
            override fun onError(code: Int) {
                escuchando = false
                error(when (code) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No te escuché bien. Toca el micrófono y habla otra vez."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Sin internet para reconocer la voz. Conéctate o descarga el inglés sin conexión en Google."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Falta el permiso del micrófono."
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "El micrófono está ocupado. Intenta otra vez."
                    else -> "No se pudo escuchar (código $code). Intenta otra vez."
                })
            }
        })
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "en-US")
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, a.packageName)
        }
        try { r.startListening(i) } catch (e: Exception) {
            escuchando = false
            error("No se pudo abrir el micrófono.")
        }
    }

    fun cancelarEscucha() {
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
