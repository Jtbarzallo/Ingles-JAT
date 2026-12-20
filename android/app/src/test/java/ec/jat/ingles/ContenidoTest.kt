package ec.jat.ingles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Revisa que el contenido escrito no tenga errores de formato. */
class ContenidoTest {

    @Test fun seisPeldanosCompletos() {
        val ps = Contenido.peldanos
        assertEquals(6, ps.size)
        for (p in ps) {
            assertTrue(p.titulo, p.frases.size >= 9)
            assertEquals(p.titulo, 2, p.dialogos.size)
            for (d in p.dialogos) {
                assertEquals(d.pregunta, 3, d.opciones.size)
                assertTrue(d.pregunta, d.lineas.size >= 3)
                assertTrue(d.lineas.all { it.isNotBlank() })
            }
            for (f in p.frases) {
                assertTrue(f.id, f.es.isNotBlank() && f.en.isNotBlank() && f.molde.isNotBlank())
                // La frase correcta, dicha tal cual, saca 100
                assertEquals(f.en, 100, Logica.puntaje(f.en, f.en))
                assertEquals(1.0, Logica.mejor(listOf(f.en), f.validas), 0.001)
                // Cada respuesta alternativa se reconoce como válida
                for (a in f.alt) assertEquals(a, 1.0, Logica.mejor(listOf(a), f.validas), 0.001)
            }
        }
    }

    @Test fun idsUnicosYBuscables() {
        val ids = Contenido.peldanos.flatMap { p -> p.frases.map { it.id } }
        assertEquals(ids.size, ids.toSet().size)
        for (id in ids) assertEquals(id, Contenido.frase(id)?.id)
    }

    @Test fun paresParecidos() {
        val gs = Contenido.pares
        assertTrue(gs.size >= 8)
        val todas = gs.flatten().map { it.en }
        assertEquals(todas.size, todas.toSet().size)
        for (g in gs) {
            assertTrue(g.size >= 2)
            val enes = g.map { it.en }
            for (p in g) {
                assertEquals(p.en, 1, Logica.palabras(p.en).size)
                // El celular entiende cada palabra como ella misma, no como su par
                assertEquals(p.en, Logica.palabraOida(listOf(p.en), enes))
                assertTrue(p.emoji.isNotBlank() && p.es.isNotBlank() && p.tip.isNotBlank())
            }
        }
        assertEquals(listOf("bee", "beer", "bear"), Contenido.grupoDe("beer")!!.map { it.en })
    }
}
