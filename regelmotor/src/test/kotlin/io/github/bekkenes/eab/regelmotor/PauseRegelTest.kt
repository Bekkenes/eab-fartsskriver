package io.github.bekkenes.eab.regelmotor

import io.github.bekkenes.eab.regelmotor.regler.PauseRegel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** EU 561/2006 art. 7 – pause etter 4 t 30 min kjøring. Alvorlighet etter 2016/403. */
class PauseRegelTest {
    private fun vurder(l: Testlogg) = PauseRegel().vurder(l.tidslinje())

    @Test
    fun `nøyaktig 4t 30m kjøring er lov`() {
        val r = vurder(Testlogg().kjor(t(4, 30)))
        assertTrue(r.brudd.isEmpty())
        assertEquals(t(0), r.gjenstaaende)
        assertEquals(Status.VARSEL, r.status)
    }

    @Test
    fun `ett minutt over 4t 30m er MI-brudd som pågår`() {
        val r = vurder(Testlogg().kjor(t(4, 31)))
        val b = r.brudd.single()
        assertEquals(Alvorlighet.MI, b.alvorlighet)
        assertEquals(min(1), b.avvik)
        assertTrue(b.pagaar)
        assertEquals(Status.BRUDD, r.status)
    }

    @Test
    fun `5t er SI og 6t er VSI`() {
        assertEquals(Alvorlighet.SI, vurder(Testlogg().kjor(t(5)).hvil(min(45))).brudd.single().alvorlighet)
        assertEquals(Alvorlighet.VSI, vurder(Testlogg().kjor(t(6)).hvil(min(45))).brudd.single().alvorlighet)
    }

    @Test
    fun `45 min pause nullstiller`() {
        val r = vurder(Testlogg().kjor(t(4, 30)).hvil(min(45)).kjor(t(2)))
        assertTrue(r.brudd.isEmpty())
        assertEquals(t(2), r.kjortSidenPause)
        assertEquals(t(2, 30), r.gjenstaaende)
    }

    @Test
    fun `44 min pause nullstiller ikke`() {
        val r = vurder(Testlogg().kjor(t(4)).hvil(min(44)).kjor(t(1)))
        assertEquals(t(5), r.kjortSidenPause)
        assertEquals(Alvorlighet.SI, r.brudd.single().alvorlighet)
    }

    @Test
    fun `delt pause 15 + 30 nullstiller`() {
        val r = vurder(Testlogg().kjor(t(2)).hvil(min(15)).kjor(t(2)).hvil(min(30)).kjor(t(1)))
        assertTrue(r.brudd.isEmpty())
        assertEquals(t(1), r.kjortSidenPause)
        assertFalse(r.forsteDelTatt)
    }

    @Test
    fun `delt pause i feil rekkefølge 30 + 15 nullstiller ikke`() {
        val r = vurder(Testlogg().kjor(t(2)).hvil(min(30)).kjor(t(2)).hvil(min(15)).kjor(t(1)))
        assertEquals(t(5), r.kjortSidenPause)
        assertEquals(1, r.brudd.size)
    }

    @Test
    fun `30 + 30 nullstiller fordi første del er minst 15 min`() {
        val r = vurder(Testlogg().kjor(t(2)).hvil(min(30)).kjor(t(2)).hvil(min(30)).kjor(t(1)))
        assertTrue(r.brudd.isEmpty())
    }

    @Test
    fun `etter første del kreves bare 30 min`() {
        val r = vurder(Testlogg().kjor(t(2)).hvil(min(15)).kjor(t(1)))
        assertTrue(r.forsteDelTatt)
        assertEquals(min(30), r.nestePause)
        assertEquals(t(1, 30), r.gjenstaaende)
    }

    @Test
    fun `pause under 15 min teller ikke som første del`() {
        val r = vurder(Testlogg().kjor(t(2)).hvil(min(14)).kjor(t(1)))
        assertFalse(r.forsteDelTatt)
        assertEquals(min(45), r.nestePause)
    }

    @Test
    fun `annet arbeid og disponibel tid er ikke pause`() {
        val r = vurder(Testlogg().kjor(t(3)).arbeid(min(45)).disp(min(45)).kjor(t(2)))
        assertEquals(t(5), r.kjortSidenPause)
        assertEquals(1, r.brudd.size)
    }

    @Test
    fun `pause senest regnes fra naa`() {
        val l = Testlogg().kjor(t(3))
        val r = vurder(l)
        assertEquals(l.tid.plus(t(1, 30)), r.pauseSenest)
        assertEquals(Status.OK, r.status)
    }

    @Test
    fun `art 12-merknad følger bruddet`() {
        val s = Testlogg().kjor(t(4, 30)).kjor(min(20), merknad = "Manglende egnet parkeringsplass").hvil(min(45)).vurder()
        val b = s.brudd("EU561-art7").single()
        assertEquals("Manglende egnet parkeringsplass", b.art12Merknad)
    }
}
