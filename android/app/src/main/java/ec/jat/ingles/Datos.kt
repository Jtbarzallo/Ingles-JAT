package ec.jat.ingles

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.TimeZone
import kotlin.concurrent.thread

/** Ajustes (no van al respaldo: la clave de Gemini es privada). */
object Ajustes {
    private fun p(c: Context) = c.getSharedPreferences("ajustes", Context.MODE_PRIVATE)
    fun clave(c: Context) = p(c).getString("clave", "")?.trim() ?: ""
    fun setClave(c: Context, v: String) = p(c).edit().putString("clave", v.trim()).apply()
    fun modelo(c: Context) = p(c).getString("modelo", "gemini-3.5-flash-lite") ?: "gemini-3.5-flash-lite"
    fun setModelo(c: Context, v: String) = p(c).edit().putString("modelo", v).apply()
    /** 0 lenta, 1 normal, 2 rápida */
    fun velocidad(c: Context) = p(c).getInt("velocidad", 1)
    fun setVelocidad(c: Context, v: Int) = p(c).edit().putInt("velocidad", v).apply()
    fun meta(c: Context) = p(c).getInt("meta", 10)
    fun setMeta(c: Context, v: Int) = p(c).edit().putInt("meta", v).apply()
    fun carpeta(c: Context) = p(c).getString("carpeta", "") ?: ""
    fun setCarpeta(c: Context, v: String) = p(c).edit().putString("carpeta", v).apply()
    fun respaldo(c: Context) = p(c).getString("respaldo", "") ?: ""
    fun setRespaldo(c: Context, v: String) = p(c).edit().putString("respaldo", v).apply()
    fun ofrecioRecuperar(c: Context) = p(c).getBoolean("ofrecio", false)
    fun setOfrecioRecuperar(c: Context) = p(c).edit().putBoolean("ofrecio", true).apply()
    /** Usos de Gemini hoy (para saber cuánto se gasta). */
    fun usosHoy(c: Context): Int = if (p(c).getLong("usos_dia", 0) == Datos.hoy()) p(c).getInt("usos", 0) else 0
    fun sumarUso(c: Context) {
        val n = usosHoy(c) + 1
        p(c).edit().putLong("usos_dia", Datos.hoy()).putInt("usos", n).apply()
    }
}

/**
 * Progreso de Jorge. Se guarda en la app (progreso.json) y SIEMPRE también en
 * Descargas/Ingles JAT/InglesJAT_respaldo.json (regla fija: todo con respaldo).
 */
object Datos {
    private var j: JSONObject? = null
    private const val NOMBRE = "InglesJAT_respaldo.json"
    private const val CARPETA = "Ingles JAT"

    fun hoy(): Long {
        val ahora = System.currentTimeMillis()
        return (ahora + TimeZone.getDefault().getOffset(ahora)) / 86_400_000L
    }

    private fun archivo(c: Context) = File(c.filesDir, "progreso.json")

    fun d(c: Context): JSONObject {
        j?.let { return it }
        val f = archivo(c)
        val leido = try { if (f.exists()) JSONObject(f.readText()) else JSONObject() } catch (_: Exception) { JSONObject() }
        j = leido
        return leido
    }

    fun obj(c: Context, k: String): JSONObject = d(c).optJSONObject(k) ?: JSONObject().also { d(c).put(k, it) }
    fun arr(c: Context, k: String): JSONArray = d(c).optJSONArray(k) ?: JSONArray().also { d(c).put(k, it) }

    fun vacio(c: Context) = d(c).length() == 0

    /** Guarda en la app y en el respaldo de Descargas. */
    fun guardar(c: Context) {
        val texto = d(c).toString()
        val app = c.applicationContext
        try { archivo(app).writeText(texto) } catch (_: Exception) {}
        thread { escribirRespaldo(app, texto) }
    }

    @Synchronized private fun escribirRespaldo(c: Context, texto: String) {
        val cr = c.contentResolver
        val guardado = Ajustes.respaldo(c)
        if (guardado.isNotEmpty()) {
            try {
                cr.openOutputStream(Uri.parse(guardado), "wt")?.use { it.write(texto.toByteArray()) }
                return
            } catch (_: Exception) { /* el archivo ya no existe: se crea otro */ }
        }
        try {
            val v = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, NOMBRE)
                put(MediaStore.Downloads.MIME_TYPE, "application/json")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/" + CARPETA)
            }
            val uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v) ?: return
            cr.openOutputStream(uri, "wt")?.use { it.write(texto.toByteArray()) }
            Ajustes.setRespaldo(c, uri.toString())
        } catch (_: Exception) {}
    }

    /** Recupera desde un archivo elegido por Jorge. Devuelve true si se pudo. */
    fun recuperar(c: Context, uri: Uri): Boolean {
        return try {
            val texto = c.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } ?: return false
            val nuevo = JSONObject(texto)
            j = nuevo
            try {
                c.contentResolver.takePersistableUriPermission(uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                Ajustes.setRespaldo(c, uri.toString())
            } catch (_: Exception) {}
            guardar(c)
            true
        } catch (_: Exception) { false }
    }

    // ---------- Minutos y racha ----------

    fun sumarMinutos(c: Context, min: Double) {
        val m = obj(c, "minutos")
        val k = hoy().toString()
        m.put(k, m.optDouble(k, 0.0) + min)
        guardar(c)
    }

    fun minutosDe(c: Context, dia: Long): Double = obj(c, "minutos").optDouble(dia.toString(), 0.0)

    fun racha(c: Context): Int {
        val meta = Ajustes.meta(c)
        val m = obj(c, "minutos")
        val dias = HashSet<Long>()
        for (k in m.keys()) if (m.optDouble(k, 0.0) >= meta) k.toLongOrNull()?.let { dias.add(it) }
        return Logica.racha(dias, hoy())
    }

    // ---------- Escalera ----------

    fun aciertos(c: Context, id: String) = obj(c, "aciertos").optInt(id, 0)
    fun sumarAcierto(c: Context, id: String) { obj(c, "aciertos").put(id, aciertos(c, id) + 1); guardar(c) }

    fun dialogoHecho(c: Context, p: Int, i: Int) = obj(c, "dialogos").optBoolean("$p.$i", false)
    fun setDialogoHecho(c: Context, p: Int, i: Int) { obj(c, "dialogos").put("$p.$i", true); guardar(c) }

    fun sombraHecha(c: Context, id: String) = obj(c, "sombra").optBoolean(id, false)
    fun setSombraHecha(c: Context, id: String) { obj(c, "sombra").put(id, true); guardar(c) }

    fun superados(c: Context): List<Boolean> =
        Contenido.peldanos.map { p -> Logica.superado(p.frases.map { aciertos(c, it.id) }) }

    // ---------- Repaso ----------

    fun repasoFallo(c: Context, id: String) {
        val r = Logica.fallo(hoy())
        obj(c, "repaso").put(id, JSONArray().put(r.nivel).put(r.toca)); guardar(c)
    }

    fun repasoAcierto(c: Context, id: String) {
        val rep = obj(c, "repaso")
        val a = rep.optJSONArray(id) ?: return
        val n = Logica.acierto(Logica.Repaso(a.optInt(0), a.optLong(1)), hoy())
        if (n == null) rep.remove(id) else rep.put(id, JSONArray().put(n.nivel).put(n.toca))
        guardar(c)
    }

    fun repasoPendientes(c: Context): List<String> {
        val rep = obj(c, "repaso"); val h = hoy()
        return rep.keys().asSequence().filter { (rep.optJSONArray(it)?.optLong(1) ?: Long.MAX_VALUE) <= h }.toList()
    }

    fun repasoTotal(c: Context) = obj(c, "repaso").length()

    /** Próximo día con repaso (o null). */
    fun repasoProximo(c: Context): Long? {
        val rep = obj(c, "repaso")
        return rep.keys().asSequence().mapNotNull { rep.optJSONArray(it)?.optLong(1) }.minOrNull()
    }

    // ---------- Frases guardadas (de Gemini o de canciones) ----------

    /** Guarda una frase para practicar y la manda al repaso. Devuelve su id. */
    fun guardarFrase(c: Context, en: String, es: String, origen: String): String {
        val a = arr(c, "frases")
        for (i in 0 until a.length()) if (a.getJSONObject(i).optString("en").equals(en, true)) return "f$i"
        a.put(JSONObject().put("en", en).put("es", es).put("origen", origen))
        val id = "f${a.length() - 1}"
        repasoFallo(c, id)
        return id
    }

    fun frasePropia(c: Context, id: String): JSONObject? =
        id.removePrefix("f").toIntOrNull()?.let { arr(c, "frases").optJSONObject(it) }

    // ---------- Pares parecidos ----------

    fun parResultado(c: Context, palabra: String, bien: Boolean) {
        val p = obj(c, "pares")
        val a = p.optJSONArray(palabra) ?: JSONArray().put(0).put(0)
        p.put(palabra, JSONArray().put(a.optInt(0) + if (bien) 1 else 0).put(a.optInt(1) + 1))
        if (!bien) repasoFallo(c, "p:$palabra") else guardar(c)
    }

    fun parPct(c: Context, palabra: String): Int? {
        val a = obj(c, "pares").optJSONArray(palabra) ?: return null
        return if (a.optInt(1) == 0) null else a.optInt(0) * 100 / a.optInt(1)
    }
}
