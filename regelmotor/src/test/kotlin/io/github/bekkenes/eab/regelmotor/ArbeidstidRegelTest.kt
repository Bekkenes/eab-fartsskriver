package io.github.bekkenes.eab.regelmotor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** FATS (forskrift om arbeidstid innenfor vegtransport) §§ 12, 13 og 15. */
class ArbeidstidRegelTest {

    @Test
    fun `6t sammenhengende arbeid er lov (paragraf 15)`() {
        val s = Testlogg().arbeid(t(2)).kjor(t(4)).vurder()
        assertTrue(s.brudd("FATS-15").isEmpty())
        assertEquals(t(6), s.arbeidstid.sammenhengendeArbeid)
    }

    @Test
    fun `over 6t uten pause er brudd uten 2016-403-kategori`() {
        val s = Testlogg().arbeid(t(6, 15)).vurder()
        val b = s.brudd("FATS-15").single()
        assertEquals(min(15), b.avvik)
        assertNull(b.alvorlighet)
        assertTrue(b.pagaar)
    }

    @Test
    fun `uten FATS gir arbeidstiden ingen brudd, men regnes fortsatt ut`() {
        val l = Testlogg().arbeid(t(6, 15))
        val s = Regelmotor(Innstillinger(fats = false)).vurder(l.aktiviteter, l.tid)
        assertTrue(s.brudd.none { it.regelId.startsWith("FATS") })
        assertEquals(t(6, 15), s.arbeidstid.sammenhengendeArbeid)
        assertFalse(s.fats)
        assertEquals(Status.OK, s.status)
    }

    @Test
    fun `pause i to deler på 15 min nullstiller`() {
        val s = Testlogg().arbeid(t(4)).hvil(min(15)).arbeid(t(1)).hvil(min(15)).arbeid(t(3)).vurder()
        assertTrue(s.brudd("FATS-15").isEmpty())
        assertEquals(t(3), s.arbeidstid.sammenhengendeArbeid)
    }

    @Test
    fun `én pause på 15 min nullstiller ikke`() {
        val s = Testlogg().arbeid(t(4)).hvil(min(15)).arbeid(t(2, 30)).vurder()
        assertEquals(t(6, 30), s.arbeidstid.sammenhengendeArbeid)
        assertEquals(1, s.brudd("FATS-15").size)
    }

    @Test
    fun `disponibel tid er verken arbeid eller pause (paragraf 5)`() {
        val s = Testlogg().arbeid(t(4)).disp(t(1)).arbeid(t(2, 30)).vurder()
        assertEquals(t(6, 30), s.arbeidstid.sammenhengendeArbeid)
        assertEquals(t(6, 30), s.arbeidstid.arbeidIDag)
    }

    @Test
    fun `over 9t arbeid krever 45 min pause i løpet av dagen`() {
        val s = Testlogg().arbeid(t(4)).hvil(min(30)).arbeid(t(5, 30)).hvil(t(11)).arbeid(t(1)).vurder()
        val b = s.brudd("FATS-15").single()
        assertEquals(min(15), b.avvik)
    }

    @Test
    fun `pausekrav for dagen vises`() {
        val s = Testlogg().arbeid(t(4)).hvil(min(30)).arbeid(t(3)).vurder()
        assertEquals(min(30), s.arbeidstid.pauseKrav)
        assertEquals(min(30), s.arbeidstid.pauseIDag)
    }

    private fun langDag(start: java.time.Instant) =
        Testlogg(start).arbeid(t(4)).hvil(min(30)).arbeid(t(4)).hvil(min(15)).arbeid(t(2, 30))

    @Test
    fun `nattarbeid gir maks 10t arbeid (paragraf 12)`() {
        val s = langDag(oslo(2026, 12, 7, 20)).vurder()
        assertTrue(s.arbeidstid.nattarbeid)
        assertEquals(min(30), s.brudd("FATS-12").single().avvik)
    }

    @Test
    fun `10t 30m arbeid på dagtid er ikke nattarbeid`() {
        val s = langDag(oslo(2026, 12, 7, 7)).vurder()
        assertFalse(s.arbeidstid.nattarbeid)
        assertTrue(s.brudd("FATS-12").isEmpty())
    }

    @Test
    fun `maks 60t arbeid i én uke (paragraf 13)`() {
        val l = Testlogg()
        repeat(6) { i ->
            l.til(MANDAG_0600.plus(t(24L * i)))
            l.arbeid(t(4)).hvil(min(30)).arbeid(t(4)).hvil(min(15)).arbeid(t(2, 30))
        }
        val s = l.vurder()
        assertEquals(t(63), s.arbeidstid.arbeidDenneUken)
        assertEquals(t(3), s.brudd("FATS-13").single().avvik)
        assertEquals(t(63), s.arbeidstid.snitt16Uker)
    }
}
