package io.github.bekkenes.eab.regelmotor

import io.github.bekkenes.eab.regelmotor.regler.Ukehviletype
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** EU 561/2006 art. 8 og 9 – døgnhvile og ukehvile. Alvorlighet etter 2016/403. */
class DognhvileRegelTest {
    private val ID = "EU561-art8-2"

    /** 15 t arbeidsdag (kjøring med pause + annet arbeid) etterfulgt av [hvile]. */
    private fun Testlogg.dag15(hvile: java.time.Duration) =
        kjor(t(4, 30)).hvil(min(45)).kjor(t(4)).arbeid(t(5, 45)).hvil(hvile)

    @Test
    fun `11t døgnhvile innen 24t er normal`() {
        val l = Testlogg().kjor(t(4, 30)).hvil(min(45)).kjor(t(4, 30)).arbeid(t(1, 15)).hvil(t(11)).kjor(t(1))
        val s = l.vurder()
        assertTrue(s.brudd(ID).isEmpty())
        val dogn = l.tidslinje().arbeidsdogn.dogn
        assertEquals(Dognhviletype.NORMAL, dogn[0].hviletype)
        assertEquals(oslo(2026, 12, 8, 4), s.dognhvile.dognStart)
    }

    @Test
    fun `seneste start for døgnhvile som i prototypen 1830 og 2030`() {
        val s = Testlogg(oslo(2026, 12, 14, 5, 30)).arbeid(min(57)).kjor(t(3, 3)).hvil(min(15)).kjor(t(2)).vurder()
        assertEquals(oslo(2026, 12, 14, 18, 30), s.dognhvile.senestNormal)
        assertEquals(oslo(2026, 12, 14, 20, 30), s.dognhvile.senestRedusert)
        assertEquals(t(6, 15), s.dognhvile.spenn)
    }

    @Test
    fun `tre reduserte døgnhviler er lov, den fjerde er brudd mot 11t`() {
        val l = Testlogg(MANDAG_0600.minus(t(45))).hvil(t(45))
        repeat(3) { l.dag15(t(9)) }
        val etterTre = l.vurder(l.tid)
        assertTrue(etterTre.brudd(ID).isEmpty())
        assertEquals(3, etterTre.dognhvile.reduserteBrukt)

        l.kjor(t(1))
        val s1 = l.vurder()
        assertNull("ingen reduksjon igjen", s1.dognhvile.senestRedusert)
        assertNotNull(s1.dognhvile.senestNormal)

        l.kjor(t(3, 30)).hvil(min(45)).kjor(t(4)).arbeid(t(5, 45)).hvil(t(9)).kjor(t(1))
        val b = l.vurder().brudd(ID).single()
        assertEquals(Alvorlighet.SI, b.alvorlighet) // 9t: 8t30m ≤ hvile < 10t
        assertEquals(t(2), b.avvik)
    }

    @Test
    fun `delt døgnhvile 3t + 9t er normal`() {
        val l = Testlogg().kjor(t(4, 30)).hvil(t(3)).kjor(t(4, 30)).arbeid(t(3)).hvil(t(9)).kjor(t(1))
        assertTrue(l.vurder().brudd(ID).isEmpty())
        val d = l.tidslinje().arbeidsdogn
        assertEquals(Dognhviletype.DELT, d.dogn[0].hviletype)
        assertEquals(0, d.reduserteNaa)
    }

    @Test
    fun `9t før 3t er ikke delt hvile, men redusert`() {
        val l = Testlogg().kjor(t(4, 30)).hvil(min(45)).kjor(t(4, 30)).arbeid(t(3, 15)).hvil(t(9)).kjor(t(2)).hvil(t(3)).kjor(t(1))
        assertEquals(Dognhviletype.REDUSERT, l.tidslinje().arbeidsdogn.dogn[0].hviletype)
        assertEquals(1, l.vurder().dognhvile.reduserteBrukt)
    }

    @Test
    fun `8t hvile når reduksjon er tilgjengelig er MI mot 9t`() {
        val l = Testlogg().kjor(t(4, 30)).hvil(min(45)).kjor(t(4, 30)).arbeid(t(6, 15)).hvil(t(8)).kjor(t(1))
        val b = l.vurder().brudd(ID).single()
        assertEquals(Alvorlighet.MI, b.alvorlighet)
        assertEquals(t(1), b.avvik)
    }

    @Test
    fun `hvile utenfor 24-timersvinduet teller ikke`() {
        // Døgnet starter 06:00, hvile 20:00–07:00: bare 10t ligger innen 06:00 neste dag.
        val l = Testlogg().kjor(t(4, 30)).hvil(min(45)).kjor(t(4, 30)).arbeid(t(4, 15)).hvil(t(11)).kjor(t(1))
        assertEquals(Dognhviletype.REDUSERT, l.tidslinje().arbeidsdogn.dogn[0].hviletype)
    }

    @Test
    fun `ferge og tog avbryter ikke døgnhvilen (art 9)`() {
        val med = Testlogg().kjor(t(4, 30)).hvil(min(45)).kjor(t(4)).arbeid(t(1, 45))
            .hvil(t(5)).ferge(min(30)).hvil(t(6, 30)).kjor(t(1))
        assertTrue(med.vurder().brudd(ID).isEmpty())

        val uten = Testlogg().kjor(t(4, 30)).hvil(min(45)).kjor(t(4)).arbeid(t(1, 45))
            .hvil(t(5)).kjor(min(30)).hvil(t(6, 30)).kjor(t(1))
        val b = uten.vurder().brudd(ID).single()
        assertEquals("andre del av delt hvile er 6t 30m", Alvorlighet.VSI, b.alvorlighet)
    }

    @Test
    fun `ukehvile nullstiller antall reduserte døgnhviler`() {
        val l = Testlogg().dag15(t(9)).dag15(t(9)).kjor(t(4)).hvil(t(45)).kjor(t(1))
        assertEquals(0, l.vurder().dognhvile.reduserteBrukt)
    }

    @Test
    fun `pågående hvile som ennå kan bli 11t telles ikke som redusert`() {
        val l = Testlogg().kjor(t(4, 30)).hvil(min(45)).kjor(t(4, 30)).hvil(t(10))
        val s = l.vurder()
        assertEquals(0, s.dognhvile.reduserteBrukt)
        assertNotNull(s.dognhvile.pagaaendeHvile)
        assertEquals(Status.OK, s.dognhvile.status)
    }

    @Test
    fun `manglende døgnhvile etter fristen er brudd som pågår`() {
        // 06:00–17:45 med 2 t hvile, så arbeid til 06:30 neste dag: ingen døgnhvile innen 24 t.
        val l = Testlogg().kjor(t(4, 30)).hvil(min(45)).kjor(t(4, 30)).hvil(t(2)).arbeid(t(12))
        assertTrue("fristen er ikke passert ennå", l.vurder().brudd(ID).isEmpty())
        l.arbeid(min(45))
        val b = l.vurder().brudd(ID).single()
        assertTrue(b.pagaar)
        assertEquals(Alvorlighet.VSI, b.alvorlighet)
        assertEquals(Status.BRUDD, l.vurder().dognhvile.status)

        // Når sjåføren så hviler 11 t, starter et nytt arbeidsdøgn etter hvilen.
        l.hvil(t(11)).kjor(t(1))
        val s = l.vurder()
        assertTrue(s.brudd(ID).single().let { !it.pagaar })
        assertEquals(l.tid.minus(t(1)), s.dognhvile.dognStart)
    }

    @Test
    fun `terskler for døgnhvile (2016-403)`() {
        assertEquals(Alvorlighet.MI, Alvorlighetsgrad.dognhvile11(t(10)))
        assertEquals(Alvorlighet.SI, Alvorlighetsgrad.dognhvile11(t(8, 30)))
        assertEquals(Alvorlighet.VSI, Alvorlighetsgrad.dognhvile11(t(8, 29)))
        assertEquals(Alvorlighet.MI, Alvorlighetsgrad.redusertDognhvile9(t(8)))
        assertEquals(Alvorlighet.SI, Alvorlighetsgrad.redusertDognhvile9(t(7)))
        assertEquals(Alvorlighet.VSI, Alvorlighetsgrad.redusertDognhvile9(t(6, 59)))
    }
}

class UkehvileRegelTest {
    private val SEKS = "EU561-art8-6-seks"

    /** Én arbeidsdag på 24 t: 9 t kjøring med pauser, så 14t 15m døgnhvile. */
    private fun Testlogg.dag() = kjorMedPauser(t(9)).hvil(t(14, 15))

    /** Normal ukehvile fram til mandag 06:00, så fem dager med kjøring. Fredag slutter 15:45. */
    private fun uke(): Testlogg {
        val l = Testlogg(MANDAG_0600.minus(t(45))).hvil(t(45))
        repeat(4) { l.dag() }
        l.kjorMedPauser(t(9))
        return l
    }

    @Test
    fun `normal uke uten brudd`() {
        val l = uke().hvil(t(62, 15)).kjor(t(1))
        val s = l.vurder()
        assertTrue(s.ukehvile.brudd.isEmpty())
        assertEquals(Ukehviletype.NORMAL, s.ukehvile.forrige?.type)
        assertFalse(s.ukehvile.kreverNormal)
    }

    @Test
    fun `ukehvile senest etter seks 24-timersperioder`() {
        val l = uke().hvil(t(14, 15))
        val s = l.vurder()
        assertEquals(MANDAG_0600.plus(t(144)), s.ukehvile.senestStart)
    }

    private fun sen(arbeidSondag: java.time.Duration): Brudd {
        val l = uke().hvil(t(14, 15)).kjorMedPauser(t(9)).til(oslo(2026, 12, 13, 6)).arbeid(arbeidSondag).hvil(t(45)).kjor(t(1))
        return l.vurder().brudd(SEKS).single()
    }

    @Test
    fun `ukehvile 2t for sent er MI, 5t SI, 13t VSI`() {
        sen(t(2)).let { assertEquals(Alvorlighet.MI, it.alvorlighet); assertEquals(t(2), it.avvik) }
        assertEquals(Alvorlighet.SI, sen(t(5)).alvorlighet)
        assertEquals(Alvorlighet.VSI, sen(t(13)).alvorlighet)
    }

    @Test
    fun `ukehvile på overtid nå er et pågående brudd`() {
        val l = uke().hvil(t(14, 15)).kjorMedPauser(t(9)).til(oslo(2026, 12, 13, 6)).arbeid(t(4))
        val s = l.vurder()
        val b = s.brudd(SEKS).single()
        assertTrue(b.pagaar)
        assertEquals(t(4), b.avvik)
        assertEquals(Status.BRUDD, s.ukehvile.status)
    }

    /**
     * To hele uker (7.–13. og 14.–20. desember) med ukehvile [forste] og [andre], så mandag 21. desember.
     * Hver uke: fem arbeidsdøgn fra mandag 06:00 med to timers forskyvning, så ukehvilen.
     */
    private fun toUker(forste: java.time.Duration, andre: java.time.Duration): Testlogg {
        val l = Testlogg(oslo(2026, 12, 7, 0)).hvil(t(6))
        repeat(5) { l.dag() }
        l.kjorMedPauser(t(9)).hvil(forste) // lørdag 12. kl. 15:45
        repeat(5) { l.dag() }
        l.kjorMedPauser(t(9)).hvil(andre)
        l.kjorMedPauser(t(9)).hvil(t(11))
        return l
    }

    @Test
    fun `to reduserte ukehviler i to påfølgende uker er brudd`() {
        val l = toUker(t(30), t(30))
        assertTrue(l.tid.isAfter(oslo(2026, 12, 21)))
        val b = l.vurder().brudd("EU561-art8-6").single()
        assertEquals(Alvorlighet.VSI, b.alvorlighet) // 30t < 36t
        assertEquals(t(15), b.avvik)
        assertEquals(oslo(2026, 12, 7), b.fra)
        assertEquals(oslo(2026, 12, 21), b.til)
        assertTrue(b.beskrivelse.startsWith("Uke 50 og 51"))
    }

    @Test
    fun `redusert og normal ukehvile i to påfølgende uker er lov`() {
        assertTrue(toUker(t(30), t(45)).vurder().ukehvile.brudd.none { it.regelId == "EU561-art8-6" })
        assertTrue(toUker(t(45), t(24)).vurder().ukehvile.brudd.none { it.regelId == "EU561-art8-6" })
    }

    @Test
    fun `to-ukersregelen vurderes ikke før begge ukene er slutt`() {
        val l = Testlogg(oslo(2026, 12, 7, 0)).hvil(t(6))
        repeat(5) { l.dag() }
        l.kjorMedPauser(t(9)).hvil(t(30))
        repeat(5) { l.dag() }
        l.kjorMedPauser(t(9)).hvil(t(26)) // søndag 20. desember, uken er ikke slutt
        val s = l.vurder()
        assertTrue(l.tid.isBefore(oslo(2026, 12, 21)))
        assertTrue(s.ukehvile.brudd.none { it.regelId == "EU561-art8-6" })
    }

    @Test
    fun `uke uten data før loggen startet vurderes ikke`() {
        // Loggen starter søndag 6. desember: uke 49 er ukjent, og uke 50 + 51 har en normal ukehvile.
        val l = Testlogg(MANDAG_0600.minus(t(24))).hvil(t(24))
        repeat(4) { l.dag() }
        l.kjorMedPauser(t(9)).hvil(t(30))
        repeat(5) { l.dag() }
        l.kjorMedPauser(t(9)).hvil(t(48)).kjor(t(1))
        assertTrue(l.vurder().ukehvile.brudd.none { it.regelId == "EU561-art8-6" })
    }

    @Test
    fun `en hel uke fri teller ikke som brudd`() {
        val l = Testlogg(oslo(2026, 12, 7, 0)).hvil(t(6))
        repeat(5) { l.dag() }
        l.kjorMedPauser(t(9)).hvil(t(30)) // redusert i uke 50
        repeat(4) { l.dag() }
        l.kjorMedPauser(t(9)).hvil(t(24 * 12)) // fri fra torsdag 17. desember, hele uke 52
        repeat(5) { l.dag() }
        l.kjorMedPauser(t(9)).hvil(t(30))
        repeat(5) { l.dag() }
        val s = l.vurder()
        assertTrue(s.ukehvile.brudd.toString(), s.ukehvile.brudd.none { it.regelId == "EU561-art8-6" })
    }

    @Test
    fun `pågående ukehvile etter redusert må vare 45t pluss kompensasjon`() {
        val l = uke().hvil(t(24)).arbeid(t(1))
        repeat(4) { l.dag() }
        l.kjorMedPauser(t(9)).hvil(t(2))
        val start = l.tid.minus(t(2))
        val p = l.vurder().ukehvile.pagaende!!
        assertEquals(t(45), p.minstekrav)
        assertNull(p.godkjentRedusert)
        assertEquals(start.plus(t(45)), p.godkjentNormal)
        assertEquals(t(21), p.kompensasjon)
        assertEquals(start.plus(t(66)), p.godkjentMedKompensasjon)
    }

    @Test
    fun `pågående hvile etter normal ukehvile kan være redusert`() {
        val l = uke().hvil(t(3))
        val p = l.vurder().ukehvile.pagaende!!
        assertEquals(t(24), p.minstekrav)
        assertEquals(l.tid.minus(t(3)).plus(t(24)), p.godkjentRedusert)
        assertNull(p.godkjentMedKompensasjon)
    }

    @Test
    fun `redusert ukehvile gir åpen kompensasjon og krav om normal neste gang`() {
        val l = uke().hvil(t(24)).arbeid(t(1))
        val s = l.vurder().ukehvile
        assertTrue(s.brudd.isEmpty())
        assertTrue(s.kreverNormal)
        val k = s.apneKompensasjoner.single()
        assertEquals(t(21), k.timer)
        assertEquals(oslo(2027, 1, 4), k.frist) // utgangen av tredje uke etter uken med redusert hvile
    }

    @Test
    fun `kompensasjon knyttet til neste ukehvile`() {
        val l = uke().hvil(t(24)).arbeid(t(1))
        repeat(4) { l.dag() }
        l.kjorMedPauser(t(9)).hvil(t(66)).kjor(t(1))
        val s = l.vurder().ukehvile
        assertTrue(s.apneKompensasjoner.isEmpty())
        assertTrue(s.brudd.isEmpty())
    }

    @Test
    fun `manglende kompensasjon etter fristen er brudd`() {
        val l = uke().hvil(t(24)).arbeid(t(1))
        repeat(4) {
            repeat(4) { l.dag() }
            l.kjorMedPauser(t(9)).hvil(t(48))
        }
        l.kjor(t(1))
        val b = l.vurder().brudd("EU561-art8-7").single()
        assertEquals(t(21), b.avvik)
        assertNull(b.alvorlighet)
    }

    @Test
    fun `terskler for ukehvile (2016-403)`() {
        assertEquals(Alvorlighet.MI, Alvorlighetsgrad.redusertUkehvile24(t(22)))
        assertEquals(Alvorlighet.SI, Alvorlighetsgrad.redusertUkehvile24(t(20)))
        assertEquals(Alvorlighet.VSI, Alvorlighetsgrad.redusertUkehvile24(t(19, 59)))
        assertEquals(Alvorlighet.MI, Alvorlighetsgrad.ukehvile45(t(42)))
        assertEquals(Alvorlighet.SI, Alvorlighetsgrad.ukehvile45(t(36)))
        assertEquals(Alvorlighet.VSI, Alvorlighetsgrad.ukehvile45(t(35, 59)))
        assertEquals(Alvorlighet.MI, Alvorlighetsgrad.seksDogn(t(2, 59)))
        assertEquals(Alvorlighet.SI, Alvorlighetsgrad.seksDogn(t(3)))
        assertEquals(Alvorlighet.VSI, Alvorlighetsgrad.seksDogn(t(12)))
    }
}
