package ec.jat.ingles

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import org.json.JSONObject

/** Abre el selector de archivos directo en Descargas/Ingles JAT. */
class ElegirRespaldo : ActivityResultContracts.OpenDocument() {
    override fun createIntent(context: Context, input: Array<String>): Intent =
        super.createIntent(context, input).putExtra(
            DocumentsContract.EXTRA_INITIAL_URI,
            Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADownload%2FIngles%20JAT")
        )
}

/** Ventanas de "hay versión nueva" y barra de descarga. */
object ActualizarUI {
    var yaBusco = false

    fun revisar(a: Activity, silencioso: Boolean, estado: ((String) -> Unit)? = null) {
        estado?.invoke("Buscando versión nueva…")
        Actualizador.buscar(a) { json ->
            a.runOnUiThread {
                if (a.isFinishing || a.isDestroyed) return@runOnUiThread
                val j = JSONObject(json)
                if (!j.optBoolean("ok")) {
                    estado?.invoke("Sin conexión con GitHub")
                    if (!silencioso) Toast.makeText(a, "Sin conexión con GitHub", Toast.LENGTH_LONG).show()
                } else if (j.optBoolean("hay")) {
                    estado?.invoke("Hay versión nueva: v" + j.optString("nueva"))
                    AlertDialog.Builder(a)
                        .setTitle("Nueva versión de Inglés JAT: v" + j.optString("nueva"))
                        .setMessage("Tienes la v" + j.optString("actual") + ".\n\nNovedades:\n" + j.optString("notas").ifBlank { "Mejoras y arreglos." })
                        .setPositiveButton("Actualizar") { _, _ -> descargar(a, j.optString("url")) }
                        .setNegativeButton("Después", null)
                        .show()
                } else {
                    estado?.invoke("Tienes la última versión (v" + j.optString("actual") + ")")
                }
            }
        }
    }

    private fun descargar(a: Activity, url: String) {
        val txt = a.texto("Descargando… 0 %", 18f)
        val barra = ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100 }
        val caja = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(a.dp(22), a.dp(16), a.dp(22), a.dp(8))
            addView(txt); addView(barra)
        }
        val d = AlertDialog.Builder(a).setTitle("Actualizando Inglés JAT").setView(caja)
            .setNegativeButton("Cerrar", null).show()
        Actualizador.descargarEInstalar(a, url) { json ->
            a.runOnUiThread {
                val e = JSONObject(json)
                val pct = e.optInt("pct")
                when (e.optString("estado")) {
                    "permiso" -> txt.text = "Android pide permiso: activa \"Permitir de esta fuente\" para Inglés JAT, vuelve y toca Actualizar otra vez."
                    "descargando" -> { barra.progress = pct; txt.text = "Descargando… $pct %" }
                    "instalando" -> { barra.progress = 100; txt.text = "Abriendo el instalador…"; d.dismiss() }
                    "error" -> txt.text = "No se pudo descargar. Revisa el internet e intenta de nuevo."
                }
            }
        }
    }
}
