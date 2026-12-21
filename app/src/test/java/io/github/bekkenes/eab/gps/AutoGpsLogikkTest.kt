/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.gps

import io.github.bekkenes.eab.regelmotor.AktivitetType
import io.github.bekkenes.eab.regelmotor.AktivitetType.ARBEID
import io.github.bekkenes.eab.regelmotor.AktivitetType.HVILE
import io.github.bekkenes.eab.regelmotor.AktivitetType.KJORING
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class AutoGpsLogikkTest {
    private val t0 = Instant.parse("2026-12-14T06:00:00Z")
    private fun s(sek: Long) = t0.plusSeconds(sek)

    /** Kjører målinger hvert 2. sekund fra [fra] til [til] sekunder med fast fart. */
    private fun AutoGpsLogikk.kjor(fart: Float, fra: Long, til: Long, aktivitet: () -> AktivitetType?): List<GpsHandling> =
        (fra..til step 2).flatMap { maaling(fart, s(it), aktivitet()) }

    @Test
    fun `bytter til kjøring etter 20 sekunder over 10 kmt`() {
        val l = AutoGpsLogikk()
        val ut = l.kjor(40f, 0, 18) { ARBEID }
        assertTrue(ut.isEmpty())
        assertEquals(listOf(GpsHandling.ByttTilKjoring(s(0))), l.maaling(40f, s(20), ARBEID))
    }

    @Test
    fun `kort fart under grensen gir ingen endring`() {
        val l = AutoGpsLogikk()
        assertTrue(l.kjor(8f, 0, 300) { HVILE }.isEmpty())
    }

    @Test
    fun `spør etter tre minutter stille og bare én gang`() {
        val l = AutoGpsLogikk()
        val ut = l.kjor(0f, 0, 600) { KJORING }
        assertEquals(listOf(GpsHandling.Spor(s(0))), ut)
    }

    @Test
    fun `kort stopp i kø spør ikke`() {
        val l = AutoGpsLogikk()
        val ut = l.kjor(0f, 0, 120) { KJORING } + l.kjor(50f, 122, 200) { KJORING } + l.kjor(0f, 202, 320) { KJORING }
        assertTrue(ut.isEmpty())
    }

    @Test
    fun `spørsmålet avbrytes når bilen kjører igjen`() {
        val l = AutoGpsLogikk()
        l.kjor(0f, 0, 200) { KJORING }
        assertEquals(listOf(GpsHandling.AvbrytSporsmal), l.maaling(50f, s(202), KJORING))
    }

    @Test
    fun `manuelt valg avbryter spørsmålet uten nytt spørsmål`() {
        val l = AutoGpsLogikk()
        l.kjor(0f, 0, 200) { KJORING }
        l.manueltValg(HVILE)
        assertTrue(l.kjor(0f, 202, 800) { HVILE }.isEmpty())
    }

    @Test
    fun `hvile valgt i fart (ferge) overstyrer til bilen har stått stille`() {
        val l = AutoGpsLogikk()
        l.kjor(30f, 0, 60) { KJORING }
        l.manueltValg(HVILE)
        // Fergen går i 30 km/t i en time: ingen bytte.
        assertTrue(l.kjor(30f, 62, 3600) { HVILE }.isEmpty())
        // Fergen legger til: stille i ett minutt.
        assertTrue(l.kjor(0f, 3602, 3662) { HVILE }.isEmpty())
        // Bilen kjører av fergen: kjøring igjen etter 20 sek.
        val ut = l.kjor(25f, 3664, 3690) { HVILE }
        assertEquals(GpsHandling.ByttTilKjoring(s(3664)), ut.first())
    }

    @Test
    fun `valg mens bilen står stille stopper ikke automatisk kjøring etterpå`() {
        val l = AutoGpsLogikk()
        l.maaling(0f, s(0), null)
        l.manueltValg(HVILE)
        val ut = l.kjor(50f, 2, 30) { HVILE }
        assertEquals(GpsHandling.ByttTilKjoring(s(2)), ut.first())
    }
}
