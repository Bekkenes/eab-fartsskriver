package io.github.bekkenes.eab.regelmotor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TidslinjeTest {

    @Test(expected = IllegalArgumentException::class)
    fun `overlappende aktiviteter avvises`() {
        Tidslinje.bygg(
            listOf(
                Aktivitet(AktivitetType.KJORING, MANDAG_0600, MANDAG_0600.plus(t(2))),
                Aktivitet(AktivitetType.ARBEID, MANDAG_0600.plus(t(1)), MANDAG_0600.plus(t(3))),
            ),
            MANDAG_0600.plus(t(5)),
        )
    }

    @Test
    fun `hull fylles med hvile og pågående aktivitet klippes ved naa`() {
        val akt = listOf(
            Aktivitet(AktivitetType.KJORING, MANDAG_0600, MANDAG_0600.plus(t(1))),
            Aktivitet(AktivitetType.ARBEID, MANDAG_0600.plus(t(2)), null),
        )
        val tl = Tidslinje.bygg(akt, MANDAG_0600.plus(t(3)))
        assertEquals(listOf(AktivitetType.KJORING, AktivitetType.HVILE, AktivitetType.ARBEID), tl.perioder.map { it.type })
        assertTrue(tl.perioder[1].utfylt)
        assertEquals(MANDAG_0600.plus(t(3)), tl.perioder[2].slutt)
        assertEquals(AktivitetType.ARBEID, tl.naavaerende?.type)
    }

    @Test
    fun `tid etter siste aktivitet regnes som hvile`() {
        val tl = Testlogg().kjor(t(2)).tidslinje(MANDAG_0600.plus(t(5)))
        assertEquals(AktivitetType.HVILE, tl.naavaerende?.type)
        assertEquals(t(3), tl.naavaerende?.varighet)
    }

    @Test
    fun `tilstøtende pause og hvile slås sammen`() {
        val tl = Testlogg().kjor(t(1)).hvil(min(20)).hvil(min(30)).kjor(t(1)).tidslinje()
        assertEquals(3, tl.perioder.size)
        assertEquals(min(50), tl.perioder[1].varighet)
    }

    @Test
    fun `uke starter mandag 0000 lokal tid ogsaa ved sommertid (art 4 i)`() {
        val tl = Testlogg(oslo(2026, 3, 29, 12)).kjor(t(1)).tidslinje()
        // Sommertid starter søndag 29. mars 2026; uken startet mandag 23. mars 00:00 (UTC+1).
        assertEquals(oslo(2026, 3, 23), tl.ukestart(oslo(2026, 3, 29, 12)))
        assertEquals(oslo(2026, 3, 30), tl.nesteUke(oslo(2026, 3, 23)))
    }

    @Test
    fun `nattoverlapp teller arbeid mellom 21 og 06 (FATS paragraf 5 nr 8)`() {
        val tl = Testlogg().kjor(t(1)).tidslinje()
        assertEquals(t(2), tl.nattOverlapp(oslo(2026, 12, 7, 19), oslo(2026, 12, 7, 23)))
        assertEquals(t(9), tl.nattOverlapp(oslo(2026, 12, 7, 20), oslo(2026, 12, 8, 7)))
    }

    @Test
    fun `ferge avbryter døgnhvile uten å dele den (art 9)`() {
        val tl = Testlogg().kjor(t(4)).hvil(t(5)).ferge(min(20)).hvil(t(6, 30)).kjor(t(1)).tidslinje()
        val b = tl.hvileblokker.single { it.hvile > t(3) }
        assertEquals(t(11, 30), b.hvile)
        assertEquals(1, b.fergeavbrudd)
    }

    @Test
    fun `ferge over 1 time slås ikke sammen (art 9)`() {
        val tl = Testlogg().kjor(t(4)).hvil(t(5)).ferge(min(61)).hvil(t(6, 30)).kjor(t(1)).tidslinje()
        assertEquals(listOf(t(5), t(6, 30)), tl.hvileblokker.map { it.hvile })
    }

    @Test
    fun `tre fergeavbrudd slås ikke sammen (art 9)`() {
        val tl = Testlogg().kjor(t(1)).hvil(t(4)).ferge(min(10)).hvil(t(4)).ferge(min(10)).hvil(t(4)).ferge(min(10)).hvil(t(4)).kjor(t(1)).tidslinje()
        assertEquals(listOf(t(12), t(4)), tl.hvileblokker.map { it.hvile })
    }

    @Test
    fun `tekstformat`() {
        assertEquals("4t 05m", t(4, 5).somTekst())
        assertEquals("-0t 12m", min(-12).somTekst())
    }
}
