package ec.jat.ingles

/**
 * Lógica pura (sin Android) para poder probarla con pruebas automáticas
 * antes de crear el APK.
 */
object Logica {

    // ---------- Comparar lo que dijo Jorge con la frase correcta ----------

    private val numeros = mapOf(
        "0" to "zero", "1" to "one", "2" to "two", "3" to "three", "4" to "four", "5" to "five",
        "6" to "six", "7" to "seven", "8" to "eight", "9" to "nine", "10" to "ten",
        "11" to "eleven", "12" to "twelve", "20" to "twenty", "30" to "thirty", "100" to "hundred"
    )

    /** Formas habladas y contracciones -> forma completa (para no castigar "I'm" vs "I am"). */
    private val formas = mapOf(
        "i'm" to "i am", "you're" to "you are", "we're" to "we are", "they're" to "they are",
        "he's" to "he is", "she's" to "she is", "it's" to "it is", "that's" to "that is",
        "what's" to "what is", "where's" to "where is", "there's" to "there is", "who's" to "who is",
        "how's" to "how is", "here's" to "here is", "let's" to "let us",
        "i'll" to "i will", "you'll" to "you will", "we'll" to "we will", "it'll" to "it will",
        "they'll" to "they will", "he'll" to "he will", "she'll" to "she will", "that'll" to "that will",
        "i've" to "i have", "you've" to "you have", "we've" to "we have", "they've" to "they have",
        "i'd" to "i would", "you'd" to "you would", "we'd" to "we would", "it'd" to "it would",
        "don't" to "do not", "doesn't" to "does not", "didn't" to "did not", "isn't" to "is not",
        "aren't" to "are not", "wasn't" to "was not", "weren't" to "were not", "can't" to "can not",
        "cannot" to "can not", "couldn't" to "could not", "won't" to "will not", "wouldn't" to "would not",
        "shouldn't" to "should not", "haven't" to "have not", "hasn't" to "has not", "hadn't" to "had not",
        "gonna" to "going to", "wanna" to "want to", "gotta" to "got to", "hafta" to "have to",
        "kinda" to "kind of", "sorta" to "sort of", "lemme" to "let me", "gimme" to "give me",
        "dunno" to "do not know", "whaddya" to "what do you", "outta" to "out of", "ya" to "you",
        "cause" to "because", "cuz" to "because", "'cause" to "because", "ok" to "okay",
        "y'all" to "you all", "ain't" to "is not", "c'mon" to "come on", "y'know" to "you know"
    )

    /** Pasa una frase a palabras simples y comparables. */
    fun palabras(frase: String): List<String> {
        val limpio = frase.lowercase()
            .replace('’', '\'').replace('‘', '\'')
            .replace(Regex("[^a-z0-9' ]"), " ")
        val r = ArrayList<String>()
        for (w0 in limpio.split(' ')) {
            val w = w0.trim('\'')
            if (w.isEmpty()) continue
            val f = formas[w] ?: formas["'$w"] ?: numeros[w] ?: w
            r.addAll(f.split(' '))
        }
        return r
    }

    /** Largo de la subsecuencia común más larga (palabras en orden). */
    fun comunes(a: List<String>, b: List<String>): Int {
        if (a.isEmpty() || b.isEmpty()) return 0
        var prev = IntArray(b.size + 1)
        var cur = IntArray(b.size + 1)
        for (i in 1..a.size) {
            for (j in 1..b.size) {
                cur[j] = if (a[i - 1] == b[j - 1]) prev[j - 1] + 1 else maxOf(prev[j], cur[j - 1])
            }
            val t = prev; prev = cur; cur = t
        }
        return prev[b.size]
    }

    /** Parecido entre 0 y 1 (1 = igual), castiga tanto lo que falta como lo que sobra. */
    fun parecido(dicho: String, correcta: String): Double {
        val a = palabras(dicho); val b = palabras(correcta)
        if (a.isEmpty() || b.isEmpty()) return 0.0
        return 2.0 * comunes(a, b) / (a.size + b.size)
    }

    /** Mejor parecido entre varias cosas que entendió el celular y varias respuestas válidas. */
    fun mejor(dichos: List<String>, validas: List<String>): Double {
        var m = 0.0
        for (d in dichos) for (v in validas) m = maxOf(m, parecido(d, v))
        return m
    }

    /** Para la "sombra": qué palabras de la frase correcta sí se escucharon (true = verde). */
    fun marcar(dicho: String, correcta: String): List<Pair<String, Boolean>> {
        val originales = correcta.split(' ').filter { it.isNotBlank() }
        val oidas = palabras(dicho)
        // Cada palabra original puede valer varias palabras simples ("I'm" = "i am")
        val grupos = originales.map { palabras(it) }
        val plano = grupos.flatten()
        val ok = BooleanArray(plano.size)
        // LCS con recuperación del camino
        val n = plano.size; val m = oidas.size
        val t = Array(n + 1) { IntArray(m + 1) }
        for (i in 1..n) for (j in 1..m)
            t[i][j] = if (plano[i - 1] == oidas[j - 1]) t[i - 1][j - 1] + 1 else maxOf(t[i - 1][j], t[i][j - 1])
        var i = n; var j = m
        while (i > 0 && j > 0) {
            when {
                plano[i - 1] == oidas[j - 1] -> { ok[i - 1] = true; i--; j-- }
                t[i - 1][j] >= t[i][j - 1] -> i--
                else -> j--
            }
        }
        val r = ArrayList<Pair<String, Boolean>>()
        var k = 0
        for ((idx, g) in grupos.withIndex()) {
            var todas = g.isNotEmpty()
            for (x in g) { if (!ok[k]) todas = false; k++ }
            r.add(Pair(originales[idx], todas))
        }
        return r
    }

    /** Porcentaje de palabras de la frase correcta que se escucharon. */
    fun puntaje(dicho: String, correcta: String): Int {
        val m = marcar(dicho, correcta)
        if (m.isEmpty()) return 0
        return (m.count { it.second } * 100) / m.size
    }

    /** Mejor puntaje entre todo lo que entendió el celular. */
    fun puntajeMejor(dichos: List<String>, correcta: String): Pair<String, Int> {
        var best = Pair("", -1)
        for (d in dichos) {
            val p = puntaje(d, correcta)
            if (p > best.second) best = Pair(d, p)
        }
        return if (best.second < 0) Pair("", 0) else best
    }

    // ---------- Pares parecidos (bee / beer / bear) ----------

    /**
     * Qué palabra del grupo entendió el celular.
     * Devuelve la palabra del grupo que aparece primero en los resultados, o null.
     */
    fun palabraOida(dichos: List<String>, grupo: List<String>): String? {
        for (d in dichos) {
            val ws = palabras(d)
            for (w in ws) {
                for (g in grupo) {
                    val gw = palabras(g)
                    if (gw.size == 1 && gw[0] == w) return g
                }
            }
            // palabras de varias partes
            for (g in grupo) {
                val gw = palabras(g)
                if (gw.size > 1 && ws.windowed(gw.size).any { it == gw }) return g
            }
        }
        return null
    }

    // ---------- Letras .lrc ----------

    data class Linea(val ms: Long, val texto: String)

    /** Lee un archivo .lrc (acepta varias marcas de tiempo por línea y [offset:]). */
    fun leerLrc(texto: String): List<Linea> {
        val marca = Regex("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?]")
        var offset = 0L
        val r = ArrayList<Linea>()
        for (l0 in texto.lines()) {
            val l = l0.trim().removePrefix("\uFEFF")
            val off = Regex("^\\[offset:\\s*([+-]?\\d+)\\s*]", RegexOption.IGNORE_CASE).find(l)
            if (off != null) { offset = off.groupValues[1].toLongOrNull() ?: 0L; continue }
            val marcas = marca.findAll(l).toList()
            if (marcas.isEmpty()) continue
            // Solo marcas que están al inicio (pegadas)
            var fin = 0
            val tiempos = ArrayList<Long>()
            for (mk in marcas) {
                if (mk.range.first != fin) break
                val min = mk.groupValues[1].toLong()
                val seg = mk.groupValues[2].toLong()
                val fr = mk.groupValues[3]
                val ms = when (fr.length) { 0 -> 0L; 1 -> fr.toLong() * 100; 2 -> fr.toLong() * 10; else -> fr.take(3).toLong() }
                tiempos.add(min * 60000 + seg * 1000 + ms)
                fin = mk.range.last + 1
            }
            val txt = l.substring(fin).replace(Regex("<\\d{1,2}:\\d{1,2}(?:[.:]\\d{1,3})?>"), "").trim()
            if (txt.isEmpty()) continue
            for (t in tiempos) r.add(Linea(maxOf(0L, t - offset), txt))
        }
        r.sortBy { it.ms }
        return r
    }

    /** Índice de la línea que se está cantando en el momento ms (-1 = antes de la primera). */
    fun lineaActual(lineas: List<Linea>, ms: Long): Int {
        var lo = 0; var hi = lineas.size - 1; var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) / 2
            if (lineas[mid].ms <= ms) { ans = mid; lo = mid + 1 } else hi = mid - 1
        }
        return ans
    }

    // ---------- Repaso inteligente (vuelve a los 1, 3, 7, 14 y 30 días) ----------

    val INTERVALOS = intArrayOf(1, 3, 7, 14, 30)

    /** Nivel y día en que toca repasar. dia = número de día (días desde 1970). */
    data class Repaso(val nivel: Int, val toca: Long)

    fun fallo(dia: Long) = Repaso(0, dia + INTERVALOS[0])

    fun acierto(r: Repaso, dia: Long): Repaso? {
        val n = r.nivel + 1
        return if (n >= INTERVALOS.size) null // ya dominado, sale del repaso
        else Repaso(n, dia + INTERVALOS[n])
    }

    // ---------- Racha de días ----------

    /** Días seguidos cumpliendo la meta, contando hasta hoy (si hoy aún no cumple, cuenta desde ayer). */
    fun racha(diasCumplidos: Set<Long>, hoy: Long): Int {
        var d = if (hoy in diasCumplidos) hoy else hoy - 1
        var n = 0
        while (d in diasCumplidos) { n++; d-- }
        return n
    }

    // ---------- Entrenador de series ----------

    /** Fases: 1 con subtítulos en inglés, 2 sin subtítulos (escena ya vista), 3 sin subtítulos (escena nueva). */
    data class Serie(val fase: Int, val seguidosBien: Int, val seguidosMal: Int)

    /** nota: 0 = poco, 1 = la mitad, 2 = casi todo. */
    fun calificarSerie(s: Serie, nota: Int): Serie = when (nota) {
        2 -> {
            val b = s.seguidosBien + 1
            if (b >= 3 && s.fase < 3) Serie(s.fase + 1, 0, 0) else Serie(s.fase, minOf(b, 3), 0)
        }
        0 -> {
            val m = s.seguidosMal + 1
            if (m >= 2 && s.fase > 1) Serie(s.fase - 1, 0, 0) else Serie(s.fase, 0, minOf(m, 2))
        }
        else -> Serie(s.fase, 0, 0)
    }

    // ---------- Escalera ----------

    /** Una frase está dominada cuando se dijo bien 2 veces en el reto. */
    const val ACIERTOS_DOMINIO = 2

    /** Peldaño superado cuando el 80 % de sus frases están dominadas. */
    fun superado(aciertos: List<Int>): Boolean {
        if (aciertos.isEmpty()) return false
        val dom = aciertos.count { it >= ACIERTOS_DOMINIO }
        return dom * 100 >= aciertos.size * 80
    }

    fun avance(aciertos: List<Int>): Int {
        if (aciertos.isEmpty()) return 0
        return aciertos.sumOf { minOf(it, ACIERTOS_DOMINIO) } * 100 / (aciertos.size * ACIERTOS_DOMINIO)
    }

    /** El peldaño i está abierto si es el primero o el anterior está superado. */
    fun abierto(i: Int, superados: List<Boolean>): Boolean = i == 0 || superados.getOrElse(i - 1) { false }

    // ---------- Respuesta de Gemini ----------

    data class Correccion(val bien: Boolean, val corregida: String, val explicacion: String)

    /** Lee la respuesta JSON de Gemini aunque venga con texto alrededor o ```json. */
    fun leerCorreccion(texto: String): Correccion? {
        val ini = texto.indexOf('{'); val fin = texto.lastIndexOf('}')
        if (ini < 0 || fin <= ini) return null
        return try {
            val j = org.json.JSONObject(texto.substring(ini, fin + 1))
            Correccion(
                j.optBoolean("ok", false),
                j.optString("fix", "").trim(),
                j.optString("es", "").trim()
            )
        } catch (_: Exception) { null }
    }

    // ---------- Reducciones (palabras pegadas que se marcan en color) ----------

    val REDUCCIONES = setOf(
        "gonna", "wanna", "gotta", "kinda", "sorta", "lemme", "gimme", "dunno", "whaddya",
        "ya", "outta", "hafta", "'cause", "y'know", "c'mon", "ain't", "y'all", "tryna", "lotta", "gotcha"
    )

    fun esReduccion(w: String): Boolean =
        w.lowercase().trim(',', '.', '?', '!', ';', ':', '"') in REDUCCIONES
}
