package ec.jat.ingles

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.text.InputType
import android.widget.EditText
import androidx.activity.result.contract.ActivityResultContracts
import org.json.JSONArray
import org.json.JSONObject
import kotlin.concurrent.thread

/** Canciones (con tus letras .lrc) y entrenador de series. */
class MusicaActivity : Pantalla() {

    override val pestana = 2

    data class Cancion(val nombre: String, val lrc: Uri, val audio: Uri?)

    companion object {
        private var cache: List<Cancion>? = null
        private var buscando = false
        private val AUDIO = setOf("mp3", "m4a", "aac", "flac", "ogg", "opus", "wav")

        /** Busca .lrc y su audio con el mismo nombre (hasta 4 carpetas adentro). */
        fun buscar(c: Context, arbol: Uri): List<Cancion> {
            val lrc = HashMap<String, Pair<String, Uri>>()
            val audio = HashMap<String, Uri>()
            val cr = c.contentResolver
            fun recorrer(docId: String, nivel: Int) {
                if (nivel > 4) return
                val hijos = DocumentsContract.buildChildDocumentsUriUsingTree(arbol, docId)
                try {
                    cr.query(hijos, arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE), null, null, null)?.use { cur ->
                        while (cur.moveToNext()) {
                            val id = cur.getString(0)
                            val nombre = cur.getString(1) ?: ""
                            val mime = cur.getString(2) ?: ""
                            if (mime == DocumentsContract.Document.MIME_TYPE_DIR) recorrer(id, nivel + 1)
                            else if (nombre.isNotEmpty()) {
                                val ext = nombre.substringAfterLast('.', "").lowercase()
                                val base = nombre.substringBeforeLast('.').lowercase()
                                val uri = DocumentsContract.buildDocumentUriUsingTree(arbol, id)
                                if (ext == "lrc") lrc[base] = Pair(nombre.substringBeforeLast('.'), uri)
                                else if (ext in AUDIO) audio[base] = uri
                            }
                        }
                    }
                } catch (_: Exception) {}
            }
            recorrer(DocumentsContract.getTreeDocumentId(arbol), 0)
            return lrc.map { (k, v) -> Cancion(v.first, v.second, audio[k]) }.sortedBy { it.nombre.lowercase() }
        }
    }

    private val elegirCarpeta = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            Ajustes.setCarpeta(this, uri.toString())
            cache = null
            dibujar()
        }
    }

    override fun onResume() { super.onResume(); dibujar() }

    private fun dibujar() {
        val col = columna()

        // ----- Canciones -----
        col.poner(texto("🎵 Canciones", 23f, TEXTO, true), 4)
        col.poner(texto("Usa las letras (.lrc) que ya tienes con tu música. Pasos: 1) escucha con la letra oculta, 2) con la letra brillando, 3) canta encima, 4) guarda 3 frases, 5) oculta otra vez y compara.", 17f, GRIS), 10)
        val carpeta = Ajustes.carpeta(this)
        if (carpeta.isEmpty()) {
            col.poner(boton("📁 Elegir mi carpeta de música", AZUL) { elegirCarpeta.launch(null) }, 18)
        } else {
            val lista = cache
            if (lista == null) {
                col.poner(texto("Buscando canciones con letra…", 18f, GRIS, true), 12)
                if (!buscando) {
                    buscando = true
                    thread {
                        val r = try { buscar(applicationContext, Uri.parse(carpeta)) } catch (_: Exception) { emptyList() }
                        runOnUiThread { cache = r; buscando = false; if (!isFinishing) dibujar() }
                    }
                }
            } else if (lista.isEmpty()) {
                col.poner(texto("No encontré archivos .lrc en esa carpeta. Elige la carpeta donde están tus letras (las mismas del Reproductor JAT).", 17f, AMBAR, true), 10)
            } else {
                val notas = Datos.obj(this, "canciones")
                for (s in lista) {
                    val t = tarjeta(0xFFFFFFFF.toInt()).apply { elevation = dp(2).toFloat() }
                    t.poner(texto(s.nombre, 20f, TEXTO, true), 2)
                    val n = notas.optJSONObject(s.nombre)
                    val estado = if (n == null) "Sin practicar" else
                        "Practicada ${n.optInt("veces")} vez(es) · última: " + listOf("entendí poco", "la mitad", "casi todo")[n.optInt("ultima").coerceIn(0, 2)]
                    t.poner(texto((if (s.audio == null) "Solo letra (no encontré el audio) · " else "") + estado, 16f, GRIS), 0)
                    t.setOnClickListener {
                        startActivity(Intent(this, CancionActivity::class.java)
                            .putExtra("nombre", s.nombre).putExtra("lrc", s.lrc.toString())
                            .putExtra("audio", s.audio?.toString()))
                    }
                    col.poner(t, 10)
                }
            }
            col.poner(filaBotones(
                boton("📁 Otra carpeta") { elegirCarpeta.launch(null) },
                boton("🔄 Buscar otra vez") { cache = null; dibujar() }
            ), 22)
        }

        // ----- Series -----
        col.poner(texto("📺 Entrenador de series", 23f, TEXTO, true), 4)
        col.poner(texto("La serie la ves donde siempre. Aquí te digo qué ver y cómo, y tú me cuentas cuánto entendiste. Con 3 \"casi todo\" seguidos subes de fase.", 17f, GRIS), 10)
        val series = Datos.arr(this, "series")
        for (i in 0 until series.length()) {
            val s = series.getJSONObject(i)
            col.poner(tarjetaSerie(s, i), 10)
        }
        col.poner(boton("＋ Agregar una serie", AZUL) { agregarSerie() }, 8)
        armar("Música y series", desplazable(col))
    }

    private val tareas = listOf(
        "",
        "Fase 1: mira 10 minutos con subtítulos EN INGLÉS (no en español).",
        "Fase 2: mira OTRA VEZ esos mismos 10 minutos, ahora SIN subtítulos.",
        "Fase 3: mira 10 minutos NUEVOS sin subtítulos."
    )

    private fun tarjetaSerie(s: JSONObject, i: Int): android.view.View {
        val t = tarjeta(0xFFFFFFFF.toInt()).apply { elevation = dp(2).toFloat() }
        val fase = s.optInt("fase", 1).coerceIn(1, 3)
        t.poner(texto(s.optString("nombre"), 21f, TEXTO, true), 4)
        t.poner(texto(tareas[fase], 18f, AZUL, true), 6)
        t.poner(texto("Seguidos con \"casi todo\": ${s.optInt("b")} de 3", 16f, GRIS), 10)
        t.poner(texto("Cuando termines, ¿cuánto entendiste?", 17f, TEXTO, true), 8)
        val notas = listOf("Poco", "La mitad", "Casi todo")
        val bs = notas.mapIndexed { n, txt ->
            boton(txt, if (n == 2) VERDE_CLARO else if (n == 0) ROJO_CLARO else SEL) {
                val antes = Logica.Serie(fase, s.optInt("b"), s.optInt("m"))
                val nuevo = Logica.calificarSerie(antes, n)
                s.put("fase", nuevo.fase).put("b", nuevo.seguidosBien).put("m", nuevo.seguidosMal)
                Datos.sumarMinutos(this, 10.0) // los 10 minutos que viste cuentan para tu meta
                aviso(when {
                    nuevo.fase > fase -> "🎉 ¡Subiste a la fase ${nuevo.fase}!"
                    nuevo.fase < fase -> "Volvemos a la fase ${nuevo.fase} para afianzar. ¡Tranquilo, es normal!"
                    else -> "Anotado. +10 minutos para tu meta de hoy."
                })
                dibujar()
            }.apply { textSize = 17f }
        }
        t.poner(filaBotones(*bs.toTypedArray()), 0)
        t.setOnLongClickListener {
            AlertDialog.Builder(this).setTitle("¿Quitar \"${s.optString("nombre")}\"?")
                .setPositiveButton("Quitar") { _, _ ->
                    val a = Datos.arr(this, "series"); val n = JSONArray()
                    for (k in 0 until a.length()) if (k != i) n.put(a.get(k))
                    Datos.d(this).put("series", n); Datos.guardar(this); dibujar()
                }.setNegativeButton("No", null).show()
            true
        }
        return t
    }

    private fun agregarSerie() {
        val e = EditText(this).apply {
            hint = "Nombre de la serie"; textSize = 20f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        }
        val caja = columna().apply { addView(e) }
        AlertDialog.Builder(this).setTitle("Agregar serie").setView(caja)
            .setPositiveButton("Agregar") { _, _ ->
                val n = e.text.toString().trim()
                if (n.isNotEmpty()) {
                    Datos.arr(this, "series").put(JSONObject().put("nombre", n).put("fase", 1).put("b", 0).put("m", 0))
                    Datos.guardar(this); dibujar()
                }
            }.setNegativeButton("Cancelar", null).show()
    }
}
