package io.github.bekkenes.eab.regelmotor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** EU 561/2006 art. 6 – daglig, ukentlig og toukers kjøretid. Alvorlighet etter 2016/403. */
class KjoretidRegelTest {

    /** Lager [dager] arbeidsdager fra mandag 06:00 med [kjoring] per dag og 11 t døgnhvile på slutten. */
    private fun uke(vararg kjoring: java.time.Duration, start: java.time.Instant = MANDAG_0600): Testlogg {
        val l = Testlogg(start)
        kjoring.forEachIndexed { i, k ->
            l.til(start.plus(t(24L * i)))
            l.kjorMedPauser(k)
        }
        return l
    }

    @Test
    fun `9t daglig kjøretid er lov`() {
        val s = uke(t(9)).vurder()
        assertTrue(s.brudd("EU561-art6-1").isEmpty())
        assertEquals(t(9), s.dagligKjoretid.kjortIDag)
        assertEquals(0, s.dagligKjoretid.tiTimersdagerBrukt)
    }

    @Test
    fun `utvidelse til 10t to ganger i uken er lov`() {
        val s = uke(t(10), t(10)).vurder()
        assertTrue(s.brudd("EU561-art6-1").isEmpty())
        assertEquals(2, s.dagligKjoretid.tiTimersdagerBrukt)
    }

    @Test
    fun `tredje 10-timersdag i uken er brudd mot 9t-grensen`() {
        val s = uke(t(10), t(10), t(9, 30)).vurder()
        val b = s.brudd("EU561-art6-1").single()
        assertEquals(Alvorlighet.MI, b.alvorlighet)
        assertEquals(min(30), b.avvik)
    }

    @Test
    fun `over 10t med utvidelse tilgjengelig vurderes mot 10t`() {
        assertEquals(Alvorlighet.MI, uke(t(10, 30)).vurder().brudd("EU561-art6-1").single().alvorlighet)
        assertEquals(Alvorlighet.SI, uke(t(11, 30)).vurder().brudd("EU561-art6-1").single().alvorlighet)
        assertEquals(Alvorlighet.VSI, uke(t(12)).vurder().brudd("EU561-art6-1").single().alvorlighet)
    }

    @Test
    fun `uten utvidelse er 10t SI og 11t VSI`() {
        val a = uke(t(10), t(10), t(10)).vurder().brudd("EU561-art6-1").single()
        assertEquals(Alvorlighet.SI, a.alvorlighet)
        val b = uke(t(10), t(10), t(11)).vurder().brudd("EU561-art6-1").single()
        assertEquals(Alvorlighet.VSI, b.alvorlighet)
    }

    @Test
    fun `utvidelser telles per kalenderuke`() {
        // Lørdag og søndag 10t, så mandag 10t i ny uke: ingen brudd.
        val s = uke(t(10), t(10), t(10), start = oslo(2026, 12, 12, 6)).vurder()
        assertTrue(s.brudd("EU561-art6-1").isEmpty())
        assertEquals(1, s.dagligKjoretid.tiTimersdagerBrukt)
    }

    @Test
    fun `status for dagen viser gjenstående og om den kan utvides`() {
        val r = uke(t(6)).vurder().dagligKjoretid
        assertEquals(t(9), r.grense)
        assertTrue(r.kanUtvides)
        assertEquals(t(3), r.gjenstaaende)
        assertEquals(t(4), r.gjenstaaendeMedUtvidelse)
    }

    @Test
    fun `når begge utvidelser er brukt er grensen 9t`() {
        val r = uke(t(10), t(10), t(6)).vurder().dagligKjoretid
        assertFalse(r.kanUtvides)
        assertEquals(t(3), r.gjenstaaendeMedUtvidelse)
    }

    @Test
    fun `56t i uken er lov, 57t er MI`() {
        val ok = uke(t(9), t(9), t(9), t(9), t(10), t(10)).vurder()
        assertTrue(ok.brudd("EU561-art6-2").isEmpty())
        assertEquals(t(56), ok.ukentligKjoretid.kjortDenneUken)
        assertEquals(t(0), ok.ukentligKjoretid.gjenstaaende)

        val mi = uke(t(9), t(9), t(9), t(9), t(10), t(10), t(1)).vurder()
        val b = mi.brudd("EU561-art6-2").single()
        assertEquals(Alvorlighet.MI, b.alvorlighet)
        assertEquals(t(1), b.avvik)
    }

    @Test
    fun `ukentlig kjøretid 61t er SI, 66t er VSI, 70t er MSI`() {
        fun alv(siste: java.time.Duration) =
            uke(t(9), t(9), t(9), t(9), t(10), t(10), siste).vurder().brudd("EU561-art6-2").single().alvorlighet
        assertEquals(Alvorlighet.SI, alv(t(5)))
        assertEquals(Alvorlighet.VSI, alv(t(10)))
        // 70t krever mer enn 7 dager à 10t i samme uke; test terskelen direkte.
        assertEquals(Alvorlighet.MSI, Alvorlighetsgrad.ukentligKjoring(t(70)))
        assertEquals(Alvorlighet.VSI, Alvorlighetsgrad.ukentligKjoring(t(69, 59)))
    }

    @Test
    fun `90t over to uker`() {
        // Uke 1: 50t, uke 2: 45t = 95t → MI.
        val l = Testlogg(MANDAG_0600)
        listOf(t(10), t(10), t(10), t(10), t(10)).forEachIndexed { i, k -> l.til(MANDAG_0600.plus(t(24L * i))); l.kjorMedPauser(k) }
        val uke2 = MANDAG_0600.plus(t(24L * 7))
        listOf(t(9), t(9), t(9), t(9), t(9)).forEachIndexed { i, k -> l.til(uke2.plus(t(24L * i))); l.kjorMedPauser(k) }
        val s = l.vurder()
        val b = s.brudd("EU561-art6-3").single()
        assertEquals(t(5), b.avvik)
        assertEquals(Alvorlighet.MI, b.alvorlighet)
        assertEquals(t(95), s.ukentligKjoretid.kjortToUker)
        assertEquals(t(-5), s.ukentligKjoretid.gjenstaaende)
    }

    @Test
    fun `toukers-terskler 100t SI, 105t VSI, 112t30m MSI`() {
        assertEquals(Alvorlighet.MI, Alvorlighetsgrad.toUkersKjoring(t(99, 59)))
        assertEquals(Alvorlighet.SI, Alvorlighetsgrad.toUkersKjoring(t(100)))
        assertEquals(Alvorlighet.VSI, Alvorlighetsgrad.toUkersKjoring(t(105)))
        assertEquals(Alvorlighet.MSI, Alvorlighetsgrad.toUkersKjoring(t(112, 30)))
    }

    @Test
    fun `daglige terskler 9t-grense, MSI ved 13t30m`() {
        assertEquals(Alvorlighet.MSI, Alvorlighetsgrad.dagligKjoring9(t(13, 30)))
        assertEquals(Alvorlighet.MSI, Alvorlighetsgrad.dagligKjoring10(t(15)))
        assertEquals(Alvorlighet.VSI, Alvorlighetsgrad.dagligKjoring10(t(14, 59)))
    }
}
