package ec.jat.ingles

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Colores del Reproductor JAT (textos oscuros para que se lean bien)
const val FONDO = 0xFFFBFBFC.toInt()
const val TARJETA = 0xFFF1F2F5.toInt()
const val AZUL = 0xFF1E3A8A.toInt()
const val AZUL_CLARO = 0xFFDCE4F4.toInt()
const val TEXTO = 0xFF111318.toInt()
const val GRIS = 0xFF3E4350.toInt()
const val SEL = 0xFFE6E8ED.toInt()
const val LINEA = 0xFFE3E5EA.toInt()
const val BARRA = 0xFFF2F3F6.toInt()
const val VERDE = 0xFF1E9E5A.toInt()
const val VERDE_CLARO = 0xFFDDF3E6.toInt()
const val ROJO = 0xFFD93025.toInt()
const val ROJO_CLARO = 0xFFFBE0DE.toInt()
const val AMBAR = 0xFFB86E00.toInt()
const val AMBAR_CLARO = 0xFFFFEFD2.toInt()

/** Guarda los errores inesperados en un archivo (para revisar fallas). */
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        val anterior = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                val f = File(getExternalFilesDir(null), "errores.txt")
                val hora = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                f.appendText("\n[$hora]\n" + android.util.Log.getStackTraceString(e))
            } catch (_: Exception) {}
            anterior?.uncaughtException(t, e)
        }
    }
}

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

fun Context.texto(t: CharSequence, sp: Float = 19f, color: Int = TEXTO, negrita: Boolean = false): TextView =
    TextView(this).apply {
        text = t
        textSize = sp
        setTextColor(color)
        if (negrita) setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        setLineSpacing(0f, 1.1f)
    }

fun fondoRedondo(color: Int, radio: Float, borde: Int = 0, colorBorde: Int = 0) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = radio
    if (borde > 0) setStroke(borde, colorBorde)
}

/** Botón grande y en negrita. */
fun Context.boton(t: String, color: Int = SEL, accion: () -> Unit): TextView {
    val claro = color == SEL || color == AZUL_CLARO || color == VERDE_CLARO || color == AMBAR_CLARO || color == ROJO_CLARO
    return texto(t, 20f, if (claro) TEXTO else Color.WHITE, true).apply {
        gravity = Gravity.CENTER
        background = fondoRedondo(color, dp(14).toFloat())
        setPadding(dp(12), dp(16), dp(12), dp(16))
        setOnClickListener { accion() }
    }
}

fun Context.chip(t: CharSequence, accion: () -> Unit): TextView = texto(t, 18f, TEXTO, true).apply {
    gravity = Gravity.CENTER
    setPadding(dp(16), dp(10), dp(16), dp(10))
    setOnClickListener { accion() }
    pintarChip(this, false)
}

fun pintarChip(v: TextView, activo: Boolean) {
    v.background = fondoRedondo(if (activo) AZUL else SEL, v.context.dp(22).toFloat())
    v.setTextColor(if (activo) Color.WHITE else TEXTO)
}

fun Context.icono(res: Int, color: Int = TEXTO, lado: Int = 26): ImageView = ImageView(this).apply {
    setImageResource(res)
    imageTintList = ColorStateList.valueOf(color)
    layoutParams = LinearLayout.LayoutParams(dp(lado), dp(lado))
}

fun Context.tarjeta(color: Int = TARJETA): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    background = fondoRedondo(color, dp(18).toFloat())
    setPadding(dp(18), dp(16), dp(18), dp(18))
}

fun Context.columna(): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(dp(16), dp(12), dp(16), dp(24))
}

fun Context.fila(): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
}

fun Context.desplazable(contenido: View): ScrollView = ScrollView(this).apply {
    isFillViewport = true
    addView(contenido)
}

/** Agrega una vista con margen de abajo. */
fun LinearLayout.poner(v: View, abajo: Int = 12, ancho: Int = -1, peso: Float = 0f): View {
    val lp = if (peso > 0f) LinearLayout.LayoutParams(0, -2, peso) else LinearLayout.LayoutParams(ancho, -2)
    lp.bottomMargin = context.dp(abajo)
    addView(v, lp)
    return v
}

/** Fila de botones del mismo ancho. */
fun Context.filaBotones(vararg botones: View): LinearLayout = fila().apply {
    for ((i, b) in botones.withIndex()) {
        val lp = LinearLayout.LayoutParams(0, -2, 1f)
        if (i > 0) lp.marginStart = dp(10)
        addView(b, lp)
    }
}

/** Barra de avance simple. */
class Barra(c: Context) : View(c) {
    var pct = 0; set(v) { field = v.coerceIn(0, 100); invalidate() }
    var color = VERDE
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onMeasure(w: Int, h: Int) {
        setMeasuredDimension(MeasureSpec.getSize(w), context.dp(12))
    }
    override fun onDraw(canvas: Canvas) {
        val r = height / 2f
        p.color = LINEA
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), r, r, p)
        if (pct > 0) {
            p.color = color
            canvas.drawRoundRect(0f, 0f, maxOf(height.toFloat(), width * pct / 100f), height.toFloat(), r, r, p)
        }
    }
}

fun Context.barra(pct: Int, color: Int = VERDE): Barra = Barra(this).apply {
    this.pct = pct; this.color = color
    layoutParams = LinearLayout.LayoutParams(-1, dp(12))
}

/** Olas verdes de la firma JanOceans. */
class Olas(c: Context) : View(c) {
    private val p1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = VERDE; strokeWidth = c.dp(3).toFloat(); strokeCap = Paint.Cap.ROUND
    }
    private val p2 = Paint(p1).apply { alpha = 128 }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        fun ola(y: Float, p: Paint) {
            val path = Path(); path.moveTo(w * 0.06f, y)
            val paso = w * 0.22f
            var x = w * 0.06f; var arriba = true
            for (i in 0 until 4) {
                path.quadTo(x + paso / 2, if (arriba) y - h * 0.25f else y + h * 0.25f, x + paso, y)
                x += paso; arriba = !arriba
            }
            canvas.drawPath(path, p)
        }
        ola(h * 0.36f, p1); ola(h * 0.72f, p2)
    }
}

/** Firma JanOceans: tarjeta blanca, olas verdes, "Jan" en verde. */
fun Context.firma(): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
    background = fondoRedondo(Color.WHITE, dp(14).toFloat())
    elevation = dp(2).toFloat()
    setPadding(dp(18), dp(12), dp(18), dp(12))
    addView(Olas(context), LinearLayout.LayoutParams(dp(46), dp(28)).apply { marginEnd = dp(12) })
    val logo = SpannableStringBuilder("JanOceans").apply {
        setSpan(ForegroundColorSpan(VERDE), 0, 3, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    addView(LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        addView(texto(logo, 20f, 0xFF1A1A2E.toInt(), true))
        addView(texto("JAT – Jorge Andrés Toledo · Cuenca, Ecuador · Dic 2026", 14f, 0xFF2E3440.toInt()))
    })
}

fun Context.versionApp(): String = try {
    packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0"
} catch (_: Exception) { "1.0" }

/**
 * Pantalla con el estilo del Reproductor JAT: título grande arriba,
 * contenido y barra de abajo (Escalera · Practicar · Música · Progreso).
 * pestana = -1 para pantallas internas (con flecha de volver, sin barra).
 */
abstract class Pantalla : ComponentActivity() {

    abstract val pestana: Int
    private var inicioMs = 0L
    /** Las pantallas de práctica cuentan minutos para la meta diaria. */
    open val cuentaMinutos = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (pestana > 0) {
            onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() = irA(0)
            })
        }
    }

    override fun onResume() { super.onResume(); inicioMs = System.currentTimeMillis() }

    override fun onPause() {
        super.onPause()
        if (cuentaMinutos && inicioMs > 0) {
            val seg = (System.currentTimeMillis() - inicioMs) / 1000
            // Máximo 30 min por vez (si se olvida la pantalla abierta no infla la meta)
            if (seg > 5) Datos.sumarMinutos(this, minOf(seg, 1800) / 60.0)
        }
        inicioMs = 0
    }

    fun armar(titulo: String, cuerpo: View, accion: View? = null): TextView {
        val raiz = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(FONDO) }
        val arriba = object : LinearLayout(this) {
            override fun dispatchDraw(canvas: Canvas) {
                super.dispatchDraw(canvas)
                canvas.drawRect(0f, height - dp(1).toFloat(), width.toFloat(), height.toFloat(), Paint().apply { color = LINEA })
            }
        }.apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(6), dp(12), dp(6))
            minimumHeight = dp(68)
        }
        if (pestana < 0) {
            val atras = icono(R.drawable.ic_atras, TEXTO, 30).apply {
                setPadding(dp(8), dp(8), dp(8), dp(8))
                layoutParams = LinearLayout.LayoutParams(dp(52), dp(52))
                setOnClickListener { finish() }
                contentDescription = "Volver"
            }
            arriba.addView(atras)
        }
        val t = texto(titulo, 25f, TEXTO, true).apply {
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(if (pestana < 0) 4 else 14), 0, 0, 0)
        }
        arriba.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        if (accion != null) arriba.addView(accion)
        raiz.addView(arriba)
        raiz.addView(cuerpo, LinearLayout.LayoutParams(-1, 0, 1f))
        if (pestana >= 0) raiz.addView(barraInferior(pestana))
        setContentView(raiz)
        return t
    }

    private fun barraInferior(actual: Int): LinearLayout {
        val barra = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(BARRA)
            setPadding(0, dp(10), 0, dp(10))
        }
        val items = listOf(
            Pair(R.drawable.ic_escalera, "Escalera"),
            Pair(R.drawable.ic_mic, "Practicar"),
            Pair(R.drawable.ic_musica, "Música"),
            Pair(R.drawable.ic_progreso, "Progreso")
        )
        for ((i, par) in items.withIndex()) {
            val activo = i == actual
            val pil = LinearLayout(this).apply {
                gravity = Gravity.CENTER
                if (activo) background = fondoRedondo(AZUL_CLARO, dp(18).toFloat())
                addView(icono(par.first, if (activo) AZUL else GRIS, 28))
            }
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                addView(pil, LinearLayout.LayoutParams(dp(64), dp(36)))
                addView(texto(par.second, 16f, if (activo) TEXTO else GRIS, true).apply {
                    gravity = Gravity.CENTER; setPadding(0, dp(5), 0, 0)
                })
                setOnClickListener { irA(i) }
            }
            barra.addView(item, LinearLayout.LayoutParams(0, -2, 1f))
        }
        return barra
    }

    fun irA(i: Int) {
        if (i == pestana) return
        val destino = when (i) {
            0 -> EscaleraActivity::class.java
            1 -> PracticarActivity::class.java
            2 -> MusicaActivity::class.java
            else -> ProgresoActivity::class.java
        }
        startActivity(Intent(this, destino).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
        @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }

    fun aviso(t: String) = android.widget.Toast.makeText(this, t, android.widget.Toast.LENGTH_LONG).show()
}
