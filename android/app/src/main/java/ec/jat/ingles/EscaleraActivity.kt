package ec.jat.ingles

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.Gravity

/** Pantalla principal: la escalera de 6 peldaños. */
class EscaleraActivity : Pantalla() {

    override val pestana = 0

    private val elegirRespaldo = registerForActivityResult(ElegirRespaldo()) { uri ->
        if (uri != null) aviso(if (Datos.recuperar(this, uri)) "✔ Progreso recuperado" else "Ese archivo no es un respaldo de Inglés JAT")
        dibujar()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Al instalar de nuevo: ofrecer una vez recuperar el progreso del respaldo
        if (Datos.vacio(this) && !Ajustes.ofrecioRecuperar(this)) {
            Ajustes.setOfrecioRecuperar(this)
            AlertDialog.Builder(this)
                .setTitle("¿Ya usaste Inglés JAT antes?")
                .setMessage("Si tienes un respaldo en Descargas/Ingles JAT, puedes recuperar tu progreso.")
                .setPositiveButton("Recuperar") { _, _ -> elegirRespaldo.launch(arrayOf("application/json", "*/*")) }
                .setNegativeButton("Empezar de cero", null)
                .show()
        }
        if (!ActualizarUI.yaBusco) { ActualizarUI.yaBusco = true; ActualizarUI.revisar(this, true) }
    }

    override fun onResume() { super.onResume(); dibujar() }

    private fun dibujar() {
        val col = columna()

        // Resumen del día
        val meta = Ajustes.meta(this)
        val hoyMin = Datos.minutosDe(this, Datos.hoy()).toInt()
        val resumen = tarjeta(AZUL_CLARO)
        resumen.poner(texto("🔥 Racha: ${Datos.racha(this)} días", 22f, TEXTO, true), 6)
        resumen.poner(texto("Hoy: $hoyMin de $meta minutos", 19f, TEXTO, true), 8)
        resumen.poner(barra(hoyMin * 100 / maxOf(1, meta), if (hoyMin >= meta) VERDE else AZUL), 4)
        val pend = Datos.repasoPendientes(this).size
        if (pend > 0) {
            resumen.poner(texto("🔁 Tienes $pend frases para repasar hoy (en Practicar)", 18f, AMBAR, true), 0)
        }
        col.poner(resumen, 16)

        val sup = Datos.superados(this)
        for ((i, p) in Contenido.peldanos.withIndex()) {
            val abierto = Logica.abierto(i, sup)
            val av = Logica.avance(p.frases.map { Datos.aciertos(this, it.id) })
            val t = tarjeta(if (!abierto) TARJETA else if (sup[i]) VERDE_CLARO else 0xFFFFFFFF.toInt())
            t.elevation = if (abierto) dp(2).toFloat() else 0f
            val f = fila()
            val num = texto(if (!abierto) "🔒" else if (sup[i]) "✔" else "${i + 1}", 24f, if (sup[i]) VERDE else AZUL, true).apply {
                gravity = Gravity.CENTER
                background = fondoRedondo(if (abierto) AZUL_CLARO else SEL, dp(24).toFloat())
            }
            f.addView(num, android.widget.LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(14) })
            val info = columna().apply { setPadding(0, 0, 0, 0) }
            info.poner(texto("Peldaño ${i + 1}: ${p.titulo}", 20f, if (abierto) TEXTO else GRIS, true), 2)
            info.poner(texto(p.para, 16f, GRIS), 6)
            if (abierto) info.poner(barra(av), 2)
            f.addView(info, android.widget.LinearLayout.LayoutParams(0, -2, 1f))
            t.addView(f)
            t.setOnClickListener {
                if (abierto) startActivity(Intent(this, PeldanoActivity::class.java).putExtra("p", i))
                else aviso("Supera el peldaño $i para abrir este (80 % de sus frases dominadas en el reto).")
            }
            col.poner(t, 12)
        }
        col.poner(texto("Cada peldaño: ① Oído primero · ② Bloques y sombra · ③ Reto de 5 segundos", 16f, GRIS), 12)
        armar("Inglés JAT", desplazable(col))
    }
}

/** Un peldaño: sus 3 pasos y sus bloques. */
class PeldanoActivity : Pantalla() {

    override val pestana = -1
    private var p = 0
    private var voz: Voz? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        p = intent.getIntExtra("p", 0).coerceIn(0, Contenido.peldanos.size - 1)
        voz = Voz(this)
    }

    override fun onResume() { super.onResume(); dibujar() }
    override fun onDestroy() { voz?.cerrar(); super.onDestroy() }

    private fun paso(n: String, titulo: String, detalle: String, hecho: Boolean, modo: String): android.view.View {
        val t = tarjeta(if (hecho) VERDE_CLARO else 0xFFFFFFFF.toInt())
        t.elevation = dp(2).toFloat()
        t.poner(texto("${if (hecho) "✔" else n}  $titulo", 21f, if (hecho) VERDE else TEXTO, true), 4)
        t.poner(texto(detalle, 17f, GRIS), 0)
        t.setOnClickListener {
            startActivity(Intent(this, EjercicioActivity::class.java).putExtra("modo", modo).putExtra("p", p))
        }
        return t
    }

    private fun dibujar() {
        val pel = Contenido.peldanos[p]
        val col = columna()
        col.poner(texto(pel.para, 18f, GRIS), 14)

        val oido = pel.dialogos.indices.count { Datos.dialogoHecho(this, p, it) }
        val sombra = pel.frases.count { Datos.sombraHecha(this, it.id) }
        val dom = pel.frases.count { Datos.aciertos(this, it.id) >= Logica.ACIERTOS_DOMINIO }
        col.poner(paso("①", "Oído primero", "Escucha 2 conversaciones SIN leer y adivina qué pasó. ($oido de ${pel.dialogos.size})",
            oido == pel.dialogos.size, "oido"))
        col.poner(paso("②", "Bloques y sombra", "Escucha y repite cada frase encima de la voz. ($sombra de ${pel.frases.size})",
            sombra == pel.frases.size, "sombra"))
        col.poner(paso("③", "Reto de 5 segundos", "Te digo la situación en español y la dices en inglés sin pensar. Dominadas: $dom de ${pel.frases.size}",
            Logica.superado(pel.frases.map { Datos.aciertos(this, it.id) }), "reto"), 18)

        col.poner(texto("Bloques de este peldaño (toca para escuchar)", 19f, TEXTO, true), 10)
        var molde = ""
        for (f in pel.frases) {
            if (f.molde != molde) {
                molde = f.molde
                col.poner(texto("${f.molde}  =  ${f.sentido}", 18f, AZUL, true), 6)
            }
            val fl = tarjeta()
            fl.poner(texto(f.en, 20f, TEXTO, true), 2)
            fl.poner(texto(f.es, 16f, GRIS), 0)
            fl.setOnClickListener { voz?.hablar(f.en) }
            col.poner(fl, 8)
        }
        armar("${p + 1}. ${pel.titulo}", desplazable(col))
    }
}
