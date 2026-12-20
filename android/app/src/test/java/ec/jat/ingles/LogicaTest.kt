package ec.jat.ingles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas duras: corren en GitHub antes de crear el APK. Si una falla, no se publica. */
class LogicaTest {

    // ----- Comparar voz -----

    @Test fun contraccionesValenIgual() {
        assertEquals(1.0, Logica.parecido("I'm tired", "I am tired"), 0.001)
        assertEquals(1.0, Logica.parecido("I am gonna call you", "I'm going to call you"), 0.001)
        assertEquals(1.0, Logica.parecido("I DON'T KNOW!", "i do not know"), 0.001)
        assertEquals(1.0, Logica.parecido("I wanna go home", "I want to go home."), 0.001)
        assertEquals(1.0, Logica.parecido("lemme check", "Let me check"), 0.001)
    }

    @Test fun apostrofeCurvoDelTeclado() {
        assertEquals(1.0, Logica.parecido("I’m late", "I'm late"), 0.001)
    }

    @Test fun numerosEnDigitos() {
        assertEquals(1.0, Logica.parecido("I need 2 boxes", "I need two boxes"), 0.001)
    }

    @Test fun fraseVaciaNoRevienta() {
        assertEquals(0.0, Logica.parecido("", "hello"), 0.001)
        assertEquals(0.0, Logica.parecido("hello", ""), 0.001)
        assertEquals(0, Logica.puntaje("", "Hello there"))
        assertEquals(0, Logica.puntaje("hello", ""))
        assertEquals(Pair("", 0), Logica.puntajeMejor(emptyList(), "hi"))
    }

    @Test fun parecidoCastigaLoQueSobraYFalta() {
        val p1 = Logica.parecido("I am", "I am very tired today")
        val p2 = Logica.parecido("I am very tired today and I want to sleep now please", "I am very tired today")
        assertTrue(p1 < 0.8); assertTrue(p2 < 0.8)
        assertTrue(Logica.parecido("I am very tired", "I am very tired today") >= 0.8)
    }

    @Test fun ordenImporta() {
        assertTrue(Logica.parecido("tired am I", "I am tired") < 0.8)
    }

    @Test fun mejorEntreVariasOpciones() {
        val m = Logica.mejor(listOf("I am lay", "I'm late"), listOf("I'm running late", "I'm late"))
        assertEquals(1.0, m, 0.001)
    }

    @Test fun marcarPalabras() {
        val m = Logica.marcar("I am tired", "I'm very tired")
        assertEquals(listOf("I'm" to true, "very" to false, "tired" to true), m)
        assertEquals(66, Logica.puntaje("I am tired", "I'm very tired"))
        assertEquals(100, Logica.puntaje("i'm very tired", "I'm very tired."))
    }

    @Test fun marcarConPuntuacion() {
        val m = Logica.marcar("how is it going", "How's it going?")
        assertTrue(m.all { it.second })
    }

    @Test fun puntajeMejorEscogeElMejor() {
        val r = Logica.puntajeMejor(listOf("how sit going", "how's it going"), "How's it going?")
        assertEquals(100, r.second)
        assertEquals("how's it going", r.first)
    }

    // ----- Pares parecidos -----

    @Test fun paresBeeBeerBear() {
        val g = listOf("bee", "beer", "bear")
        assertEquals("bear", Logica.palabraOida(listOf("bear"), g))
        assertEquals("beer", Logica.palabraOida(listOf("a beer"), g))
        assertEquals("bee", Logica.palabraOida(listOf("the bee is"), g))
        assertNull(Logica.palabraOida(listOf("bay", "be"), g))
        assertEquals("bee", Logica.palabraOida(listOf("nothing", "bee"), g))
        assertNull(Logica.palabraOida(emptyList(), g))
    }

    @Test fun paresNoConfundePalabraLarga() {
        // "beers" no es "beer" ni "bee"
        assertNull(Logica.palabraOida(listOf("beers"), listOf("bee", "beer")))
    }

    // ----- Letras .lrc -----

    @Test fun lrcBasico() {
        val l = Logica.leerLrc("[ar:Artista]\n[ti:Canción]\n[00:12.50]Hello world\n[00:05.00]First line\n\n[01:02]Third")
        assertEquals(3, l.size)
        assertEquals(5000L, l[0].ms); assertEquals("First line", l[0].texto)
        assertEquals(12500L, l[1].ms)
        assertEquals(62000L, l[2].ms)
    }

    @Test fun lrcVariasMarcasYOffset() {
        val l = Logica.leerLrc("[offset:500]\n[00:10.00][00:20.00]Chorus\n[00:15.123]Verse")
        assertEquals(listOf(9500L, 14623L, 19500L), l.map { it.ms })
        assertEquals("Chorus", l[2].texto)
    }

    @Test fun lrcSinTextoYPalabraPorPalabra() {
        val l = Logica.leerLrc("\uFEFF[00:01.00]\n[00:02.00]<00:02.00>Hi <00:02.50>there")
        assertEquals(1, l.size); assertEquals("Hi there", l[0].texto)
    }

    @Test fun lrcBasuraNoRevienta() {
        assertTrue(Logica.leerLrc("").isEmpty())
        assertTrue(Logica.leerLrc("texto sin marcas\n[xx:yy]nada").isEmpty())
    }

    @Test fun lineaActual() {
        val l = Logica.leerLrc("[00:01.00]a\n[00:05.00]b\n[00:09.00]c")
        assertEquals(-1, Logica.lineaActual(l, 500))
        assertEquals(0, Logica.lineaActual(l, 1000))
        assertEquals(1, Logica.lineaActual(l, 8999))
        assertEquals(2, Logica.lineaActual(l, 99999))
        assertEquals(-1, Logica.lineaActual(emptyList(), 5000))
    }

    // ----- Repaso -----

    @Test fun repasoIntervalos() {
        val r0 = Logica.fallo(100)
        assertEquals(Logica.Repaso(0, 101), r0)
        val r1 = Logica.acierto(r0, 101)!!
        assertEquals(Logica.Repaso(1, 104), r1)
        val r2 = Logica.acierto(r1, 104)!!
        assertEquals(111L, r2.toca)
        val r3 = Logica.acierto(r2, 111)!!
        val r4 = Logica.acierto(r3, 125)!!
        assertEquals(155L, r4.toca)
        assertNull(Logica.acierto(r4, 155)) // dominado
    }

    // ----- Racha -----

    @Test fun racha() {
        assertEquals(0, Logica.racha(emptySet(), 10))
        assertEquals(3, Logica.racha(setOf(8, 9, 10), 10))
        assertEquals(2, Logica.racha(setOf(8, 9), 10)) // hoy aún no cumple: no se pierde
        assertEquals(0, Logica.racha(setOf(7, 8), 10)) // ayer no cumplió: se perdió
        assertEquals(1, Logica.racha(setOf(10, 8), 10))
    }

    // ----- Series -----

    @Test fun seriesSubeConTresCasiTodo() {
        var s = Logica.Serie(1, 0, 0)
        s = Logica.calificarSerie(s, 2); s = Logica.calificarSerie(s, 2)
        assertEquals(1, s.fase)
        s = Logica.calificarSerie(s, 2)
        assertEquals(Logica.Serie(2, 0, 0), s)
    }

    @Test fun seriesLaMitadReiniciaCuenta() {
        var s = Logica.Serie(1, 0, 0)
        s = Logica.calificarSerie(s, 2); s = Logica.calificarSerie(s, 2)
        s = Logica.calificarSerie(s, 1)
        s = Logica.calificarSerie(s, 2)
        assertEquals(1, s.fase)
    }

    @Test fun seriesBajaConDosPoco() {
        var s = Logica.Serie(3, 0, 0)
        s = Logica.calificarSerie(s, 0)
        assertEquals(3, s.fase)
        s = Logica.calificarSerie(s, 0)
        assertEquals(2, s.fase)
        var u = Logica.Serie(1, 0, 0)
        repeat(5) { u = Logica.calificarSerie(u, 0) }
        assertEquals(1, u.fase) // no baja de la fase 1
        var t = Logica.Serie(3, 0, 0)
        repeat(9) { t = Logica.calificarSerie(t, 2) }
        assertEquals(3, t.fase) // no sube de la fase 3
    }

    // ----- Escalera -----

    @Test fun escalera() {
        assertFalse(Logica.superado(emptyList()))
        assertTrue(Logica.superado(listOf(2, 2, 2, 2, 0)))     // 80 %
        assertFalse(Logica.superado(listOf(2, 2, 2, 1, 0)))    // 60 %
        assertTrue(Logica.superado(listOf(5, 3, 2, 2, 2)))
        assertEquals(50, Logica.avance(listOf(1, 1)))
        assertEquals(100, Logica.avance(listOf(9, 2)))
        assertEquals(0, Logica.avance(emptyList()))
        assertTrue(Logica.abierto(0, emptyList()))
        assertFalse(Logica.abierto(1, listOf(false)))
        assertTrue(Logica.abierto(2, listOf(true, true)))
        assertFalse(Logica.abierto(5, listOf(true)))
    }

    // ----- Gemini -----

    @Test fun leerCorreccion() {
        val c = Logica.leerCorreccion("```json\n{\"ok\":false,\"fix\":\"I went home.\",\"es\":\"Pasado de go: went.\"}\n```")
        assertNotNull(c)
        assertFalse(c!!.bien)
        assertEquals("I went home.", c.corregida)
        assertEquals("Pasado de go: went.", c.explicacion)
        assertTrue(Logica.leerCorreccion("{\"ok\":true}")!!.bien)
        assertNull(Logica.leerCorreccion("sin json"))
        assertNull(Logica.leerCorreccion("{roto"))
    }

    @Test fun reducciones() {
        assertTrue(Logica.esReduccion("Gonna,"))
        assertTrue(Logica.esReduccion("whaddya"))
        assertFalse(Logica.esReduccion("going"))
    }
}
