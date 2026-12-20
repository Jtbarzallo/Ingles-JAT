package ec.jat.ingles

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/**
 * Corrección con Gemini (nivel gratis). Para gastar poco:
 * - solo se manda UNA oración, nunca el historial;
 * - se pide una respuesta cortísima en JSON;
 * - se usa el modelo más liviano (Flash-Lite).
 */
object Gemini {

    private const val BASE = "https://generativelanguage.googleapis.com/v1beta/"
    private val h = Handler(Looper.getMainLooper())

    /** Corrige lo que dijo Jorge. Si hay una situación (reto), revisa si responde a ella. */
    fun corregir(c: Context, dicho: String, situacion: String? = null, modelo: String? = null,
                 listo: (Logica.Correccion?, String?) -> Unit) {
        val tarea = if (situacion != null)
            "Task given to the student (in Spanish): \"$situacion\". A model answer: \"$modelo\". Mark ok=true if the student's sentence correctly expresses the task and sounds natural, even if different from the model."
        else "Mark ok=true if the sentence is correct and natural."
        val prompt = "You are an English tutor for a Spanish speaker (basic level). The student SAID (speech-to-text, ignore capitalization and punctuation): \"$dicho\". $tarea " +
            "Reply ONLY with JSON: {\"ok\":true|false,\"fix\":\"the natural sentence a native speaker would say\",\"es\":\"main error explained in Spanish, max 15 words, empty if ok\"}"
        pedir(c, prompt, listo)
    }

    /** Explica una línea de canción en español. */
    fun explicar(c: Context, linea: String, listo: (Logica.Correccion?, String?) -> Unit) {
        val prompt = "Explain to a basic-level Spanish speaker what this English song line means, including slang: \"$linea\". " +
            "Reply ONLY with JSON: {\"ok\":true,\"fix\":\"the same idea in simple standard English\",\"es\":\"meaning in Spanish, max 25 words\"}"
        pedir(c, prompt, listo)
    }

    /** Prueba la clave con una pregunta mínima. */
    fun probar(c: Context, listo: (Boolean, String) -> Unit) {
        corregir(c, "I am happy") { r, e -> listo(r != null, e ?: "✔ La clave funciona") }
    }

    private fun pedir(c: Context, prompt: String, listo: (Logica.Correccion?, String?) -> Unit) {
        val clave = Ajustes.clave(c)
        if (clave.isEmpty()) { listo(null, "Falta tu clave gratis de Gemini (Progreso → Ajustes)."); return }
        val app = c.applicationContext
        thread {
            var (r, err, codigo) = llamar(app, clave, Ajustes.modelo(app), prompt)
            if (codigo == 404) {
                // El modelo cambió de nombre: se busca el Flash-Lite más nuevo disponible
                val nuevo = buscarModelo(clave)
                if (nuevo != null && nuevo != Ajustes.modelo(app)) {
                    Ajustes.setModelo(app, nuevo)
                    val otra = llamar(app, clave, nuevo, prompt); r = otra.first; err = otra.second
                }
            }
            h.post { listo(r, err) }
        }
    }

    private fun llamar(c: Context, clave: String, modelo: String, prompt: String): Triple<Logica.Correccion?, String?, Int> {
        return try {
            val con = URL(BASE + "models/$modelo:generateContent").openConnection() as HttpURLConnection
            con.requestMethod = "POST"
            con.doOutput = true
            con.connectTimeout = 12000; con.readTimeout = 25000
            con.setRequestProperty("Content-Type", "application/json")
            con.setRequestProperty("x-goog-api-key", clave)
            val cuerpo = JSONObject()
                .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
                .put("generationConfig", JSONObject()
                    .put("temperature", 0.2)
                    .put("maxOutputTokens", 400)
                    .put("responseMimeType", "application/json"))
            con.outputStream.use { it.write(cuerpo.toString().toByteArray()) }
            val codigo = con.responseCode
            Ajustes.sumarUso(c)
            if (codigo != 200) {
                val msg = when (codigo) {
                    400, 401, 403 -> "La clave de Gemini no es válida. Revísala en Progreso → Ajustes."
                    404 -> "Modelo de Gemini no encontrado."
                    429 -> "Llegaste al límite gratis por minuto. Espera un minuto y vuelve a intentar."
                    else -> "Gemini no respondió (error $codigo). Intenta otra vez."
                }
                return Triple(null, msg, codigo)
            }
            val texto = con.inputStream.bufferedReader().use { it.readText() }
            val partes = JSONObject(texto).optJSONArray("candidates")?.optJSONObject(0)
                ?.optJSONObject("content")?.optJSONArray("parts")
            val sb = StringBuilder()
            if (partes != null) for (i in 0 until partes.length()) {
                val p = partes.getJSONObject(i)
                if (!p.optBoolean("thought", false)) sb.append(p.optString("text"))
            }
            val r = Logica.leerCorreccion(sb.toString())
            Triple(r, if (r == null) "Gemini respondió algo raro. Intenta otra vez." else null, 200)
        } catch (e: Exception) {
            Triple(null, "Sin internet. La corrección con Gemini necesita conexión.", -1)
        }
    }

    /** Busca el modelo Flash-Lite más nuevo que acepte generateContent. */
    private fun buscarModelo(clave: String): String? = try {
        val con = URL(BASE + "models?pageSize=200").openConnection() as HttpURLConnection
        con.setRequestProperty("x-goog-api-key", clave)
        con.connectTimeout = 12000; con.readTimeout = 20000
        val lista = JSONObject(con.inputStream.bufferedReader().use { it.readText() }).optJSONArray("models") ?: JSONArray()
        val nombres = ArrayList<String>()
        for (i in 0 until lista.length()) {
            val m = lista.getJSONObject(i)
            val metodos = m.optJSONArray("supportedGenerationMethods")?.toString() ?: ""
            val n = m.optString("name").removePrefix("models/")
            if ("generateContent" in metodos && listOf("preview", "tts", "image", "live", "audio", "exp").none { it in n }) nombres.add(n)
        }
        fun version(n: String) = Regex("(\\d+(?:\\.\\d+)?)").find(n)?.value?.toDoubleOrNull() ?: 0.0
        (nombres.filter { "flash-lite" in it } .ifEmpty { nombres.filter { "flash" in it } })
            .maxByOrNull { version(it) }
    } catch (_: Exception) { null }
}
