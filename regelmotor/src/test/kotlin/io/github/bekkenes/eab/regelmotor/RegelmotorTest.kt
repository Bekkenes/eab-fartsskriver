package io.github.bekkenes.eab.regelmotor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Scenarioer på tvers av reglene, slik Oversikt- og Logg-fanen bruker dem. */
class RegelmotorTest {

    @Test
    fun `vanlig arbeidsuke gir ingen brudd`() {
        val l = Testlogg(MANDAG_0600.minus(t(45))).hvil(t(45))
        repeat(5) { i ->
            l.til(MANDAG_0600.plus(t(24L * i)))
            l.arbeid(min(30)).kjor(t(4, 30)).hvil(min(45)).kjor(t(4)).arbeid(min(30))
        }
        val s = l.vurder(oslo(2026, 12, 12, 12))
        assertEquals(emptyList<Brudd>(), s.brudd)
        assertEquals(Status.OK, s.status)
        assertEquals(t(42, 30), s.ukentligKjoretid.kjortDenneUken)
    }

    @Test
    fun `Oversikt for en morgen som i prototypen`() {
        // 05:30 annet arbeid, 06:27 kjøring, 09:30 pause 45 min, 10:15 kjøring til 13:27.
        val l = Testlogg(oslo(2026, 12, 14, 5, 30)).arbeid(min(57)).kjor(t(3, 3)).hvil(min(45)).kjor(t(3, 12))
        val s = Regelmotor().vurder(l.pagaar(), oslo(2026, 12, 14, 13, 27))
        assertEquals(AktivitetType.KJORING, s.aktivitet)
        assertEquals(t(1, 18), s.pause.gjenstaaende)
        assertEquals(oslo(2026, 12, 14, 14, 45), s.pause.pauseSenest)
        assertEquals(t(6, 15), s.dagligKjoretid.kjortIDag)
        assertEquals(oslo(2026, 12, 14, 18, 30), s.dognhvile.senestNormal)
        assertEquals(oslo(2026, 12, 14, 20, 30), s.dognhvile.senestRedusert)
        assertEquals(t(7, 12), s.arbeidstid.arbeidIDag)
        assertEquals(t(3, 12), s.arbeidstid.sammenhengendeArbeid)
        assertTrue(s.brudd.isEmpty())
    }

    @Test
    fun `brudd siste 28 dager og historikk`() {
        val l = Testlogg(oslo(2026, 12, 10, 6)).kjor(t(4, 42)).hvil(min(45)).kjor(t(2))
        val s = l.vurder(oslo(2026, 12, 14, 12))
        val b = s.bruddSiste().single { it.regelId == "EU561-art7" }
        assertEquals(min(12), b.avvik)
        assertEquals("MI", b.alvorlighet?.kode)

        val h = Regelmotor().historikk(l.aktiviteter, oslo(2026, 12, 14, 12))
        assertEquals(28, h.size)
        val torsdag = h.single { it.dato.dayOfMonth == 10 }
        assertEquals(t(6, 42), torsdag.kjoring)
        assertEquals(1, torsdag.brudd.size)
    }

    @Test
    fun `regelverksversjon kan vises i Regler-fanen`() {
        assertTrue(Regelverk.VERSJON.isNotBlank())
        assertTrue(Regelverk.beskrivelse.contains("2020/1054"))
        assertEquals(3, Regelverk.kilder.size)
        assertTrue(Testlogg().kjor(t(1)).vurder().regelverk.contains(Regelverk.VERSJON))
    }

    @Test
    fun `tom logg gir ingen brudd`() {
        val s = Regelmotor().vurder(emptyList(), MANDAG_0600)
        assertTrue(s.brudd.isEmpty())
        assertEquals(t(4, 30), s.pause.gjenstaaende)
    }
}
