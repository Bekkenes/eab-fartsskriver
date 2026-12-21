/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.data

import io.github.bekkenes.eab.regelmotor.Aktivitet
import io.github.bekkenes.eab.regelmotor.AktivitetType.ARBEID
import io.github.bekkenes.eab.regelmotor.AktivitetType.HVILE
import io.github.bekkenes.eab.regelmotor.AktivitetType.KJORING
import io.github.bekkenes.eab.regelmotor.Brudd
import io.github.bekkenes.eab.regelmotor.Bruddmelding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.Instant

class LoggendringTest {
    private val t0 = Instant.parse("2026-12-14T06:00:00Z")
    private fun t(min: Long) = t0.plus(Duration.ofMinutes(min))

    @Test
    fun `bytte lukker forrige og åpner ny`() {
        var logg = Loggendring.bytt(emptyList(), ARBEID, t(0))
        logg = Loggendring.bytt(logg, KJORING, t(30))
        assertEquals(listOf(Aktivitet(ARBEID, t(0), t(30)), Aktivitet(KJORING, t(30), null)), logg)
    }

    @Test
    fun `bytte til samme type gjør ingenting`() {
        val logg = Loggendring.bytt(emptyList(), KJORING, t(0))
        assertEquals(logg, Loggendring.bytt(logg, KJORING, t(10)))
    }

    @Test
    fun `start fri etter kjøring åpner hvile merket som fri`() {
        var logg = Loggendring.bytt(emptyList(), KJORING, t(0))
        logg = Loggendring.startFri(logg, t(60))
        assertEquals(listOf(Aktivitet(KJORING, t(0), t(60)), Aktivitet(HVILE, t(60), null, fri = true)), logg)
    }

    @Test
    fun `start fri under pause merker pausen, slik at ukehvilen regnes fra pausestart`() {
        var logg = Loggendring.bytt(emptyList(), KJORING, t(0))
        logg = Loggendring.bytt(logg, HVILE, t(60))
        logg = Loggendring.startFri(logg, t(90))
        assertEquals(listOf(Aktivitet(KJORING, t(0), t(60)), Aktivitet(HVILE, t(60), null, fri = true)), logg)
        // Kjøring etterpå avslutter friperioden.
        logg = Loggendring.bytt(logg, KJORING, t(3000))
        assertEquals(Aktivitet(HVILE, t(60), t(3000), fri = true), logg[1])
        assertEquals(Aktivitet(KJORING, t(3000), null), logg[2])
    }

    @Test
    fun `bakdatert bytte fjerner det som startet etterpå`() {
        var logg = Loggendring.bytt(emptyList(), KJORING, t(0))
        logg = Loggendring.bytt(logg, ARBEID, t(60))
        // Svar på GPS-spørsmål: pause fra t(55)
        logg = Loggendring.bytt(logg, HVILE, t(55))
        assertEquals(listOf(Aktivitet(KJORING, t(0), t(55)), Aktivitet(HVILE, t(55), null)), logg)
    }

    @Test
    fun `endre start flytter slutten på forrige`() {
        var logg = Loggendring.bytt(emptyList(), ARBEID, t(0))
        logg = Loggendring.bytt(logg, KJORING, t(30))
        logg = Loggendring.endreStart(logg, 1, t(20), t(60))
        assertEquals(listOf(Aktivitet(ARBEID, t(0), t(20)), Aktivitet(KJORING, t(20), null)), logg)
    }

    @Test
    fun `endre start holdes innenfor forrige start og nå`() {
        var logg = Loggendring.bytt(emptyList(), ARBEID, t(0))
        logg = Loggendring.bytt(logg, KJORING, t(30))
        val tidlig = Loggendring.endreStart(logg, 1, t(-100), t(60))
        assertEquals(t(1), tidlig[1].start)
        val sent = Loggendring.endreStart(logg, 1, t(500), t(60))
        assertEquals(t(59), sent[1].start)
    }

    @Test
    fun `slett forlenger forrige og åpner den igjen`() {
        var logg = Loggendring.bytt(emptyList(), ARBEID, t(0))
        logg = Loggendring.bytt(logg, KJORING, t(30))
        logg = Loggendring.slett(logg, 1)
        assertEquals(listOf(Aktivitet(ARBEID, t(0), null)), logg)
    }

    @Test
    fun `merknad havner på aktiviteten bruddet gjelder`() {
        var logg = Loggendring.bytt(emptyList(), KJORING, t(0))
        logg = Loggendring.bytt(logg, HVILE, t(290))
        logg = Loggendring.bytt(logg, ARBEID, t(340))
        val brudd = Brudd("EU561-art7", "EU 561/2006 art. 7", t(0), t(290), Bruddmelding.SammenhengendeKjoring(Duration.ofMinutes(290)), null, Duration.ofMinutes(20))
        logg = Loggendring.leggTilMerknad(logg, "Art. 12: full rasteplass", brudd)
        assertEquals("Art. 12: full rasteplass", logg[0].merknad)
        assertNull(logg[2].merknad)
        logg = Loggendring.leggTilMerknad(logg, "Notat 2", null)
        assertEquals("Notat 2", logg[2].merknad)
    }

    @Test
    fun `gamle aktiviteter ryddes bort`() {
        val gammel = Aktivitet(HVILE, t0.minus(Duration.ofDays(500)), t0.minus(Duration.ofDays(450)))
        val ny = Aktivitet(KJORING, t0, null)
        assertEquals(listOf(ny), Loggendring.ryddGammelt(listOf(gammel, ny), t0))
    }
}
