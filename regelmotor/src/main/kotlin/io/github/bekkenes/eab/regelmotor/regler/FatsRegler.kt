package io.github.bekkenes.eab.regelmotor.regler

import io.github.bekkenes.eab.regelmotor.*
import java.time.Duration
import java.time.Instant

/**
 * @property sammenhengendeArbeid arbeidstid siden siste godkjente pause (minst 30 min, i deler på minst 15 min).
 * @property arbeidIDag arbeidstid (kjøring + annet arbeid) i nåværende arbeidsdøgn.
 * @property pauseIDag pauser på minst 15 min i nåværende arbeidsdøgn.
 * @property pauseKrav 0, 30 eller 45 min etter samlet arbeidstid i dag.
 * @property nattarbeid det er arbeidet i natteperioden i nåværende arbeidsdøgn.
 * @property nattgrense 10 t arbeidstid i arbeidsdøgnet når det er nattarbeid.
 * @property arbeidDenneUken arbeidstid i inneværende kalenderuke (maks 60 t).
 * @property snitt16Uker gjennomsnittlig ukentlig arbeidstid over de siste (inntil) 16 ukene, inkludert denne.
 */
data class ArbeidstidResultat(
    override val status: Status,
    override val brudd: List<Brudd>,
    val sammenhengendeArbeid: Duration,
    val sammenhengendeGrense: Duration,
    val arbeidIDag: Duration,
    val pauseIDag: Duration,
    val pauseKrav: Duration,
    val nattarbeid: Boolean,
    val nattgrense: Duration,
    val arbeidDenneUken: Duration,
    val ukegrense: Duration,
    val snitt16Uker: Duration,
    val snittgrense: Duration,
) : RegelResultat

/**
 * FATS (forskrift om arbeidstid innenfor vegtransport). Arbeidstid er kjøring og annet arbeid (§ 5 nr. 1);
 * disponibel tid («tilgjengelig», § 5 nr. 2) regnes ikke som arbeidstid og heller ikke som pause.
 *
 * - § 15: Pause senest etter 6 t arbeid. Minst 30 min ved 6–9 t arbeid, 45 min over 9 t. Kan deles i deler på minst 15 min.
 * - § 12: Ved nattarbeid (21:00–06:00, § 5 nr. 8) høyst 10 t arbeidstid i løpet av 24 timer.
 * - § 13: Høyst 60 t i én uke, og i gjennomsnitt høyst 48 t (vises som status, ikke som brudd).
 */
class ArbeidstidRegel : Regel<ArbeidstidResultat> {
    override val id = "FATS"
    override val kilde = "FATS §§ 12, 13 og 15"

    override fun vurder(tidslinje: Tidslinje): ArbeidstidResultat {
        val naa = tidslinje.naa
        val brudd = mutableListOf<Brudd>()
        val seks = timer(6)
        val varsel = tidslinje.innstillinger.varselFor

        // § 15 første ledd: sammenhengende arbeid.
        var arbeid = Duration.ZERO
        var pausedeler = Duration.ZERO
        var fra: Instant? = null
        var sisteArbeid: Instant? = null
        fun avslutt(pagaar: Boolean) {
            if (arbeid > seks) brudd += Brudd(
                "FATS-15", "FATS § 15", fra!!, sisteArbeid!!,
                "Arbeid ${arbeid.somTekst()} uten pause (pause senest etter 6t 00m)",
                null, arbeid - seks, pagaar,
            )
        }
        for (p in tidslinje.perioder) {
            when {
                p.erArbeid -> {
                    if (arbeid.isZero) fra = p.start
                    arbeid += p.varighet
                    sisteArbeid = p.slutt
                }
                p.type == AktivitetType.HVILE && p.varighet >= minutter(15) -> {
                    pausedeler += p.varighet
                    if (pausedeler >= minutter(30)) {
                        avslutt(false)
                        arbeid = Duration.ZERO
                        pausedeler = Duration.ZERO
                        fra = null
                    }
                }
            }
        }
        avslutt(tidslinje.naavaerende?.erArbeid == true)

        // § 15 annet ledd og § 12: per arbeidsdøgn.
        val dogn = tidslinje.arbeidsdogn.dogn
        var arbeidIDag = Duration.ZERO
        var pauseIDag = Duration.ZERO
        var nattIDag = false
        for ((i, d) in dogn.withIndex()) {
            val slutt = d.sluttEller(naa)
            val a = tidslinje.arbeidstid(d.start, slutt)
            val pauser = tidslinje.perioder
                .filter { it.type == AktivitetType.HVILE && it.varighet >= minutter(15) && !it.start.isBefore(d.start) && !it.slutt.isAfter(slutt) }
                .fold(Duration.ZERO) { acc, p -> acc + p.varighet }
            val krav = pausekrav(a)
            val avsluttet = d.slutt != null
            if (avsluttet && pauser < krav) {
                brudd += Brudd(
                    "FATS-15", "FATS § 15", d.start, slutt,
                    "Pauser ${pauser.somTekst()} ved ${a.somTekst()} arbeid (krav ${krav.somTekst()})",
                    null, krav - pauser,
                )
            }
            val natt = tidslinje.perioder.any { it.erArbeid && it.slutt.isAfter(d.start) && it.start.isBefore(slutt) &&
                !tidslinje.nattOverlapp(maxOf(it.start, d.start), minOf(it.slutt, slutt)).isZero }
            if (natt && a > timer(10)) {
                brudd += Brudd(
                    "FATS-12", "FATS § 12", d.start, slutt,
                    "Nattarbeid: arbeidstid ${a.somTekst()} i arbeidsdøgnet (maks 10t 00m)",
                    null, a - timer(10), pagaar = !avsluttet && tidslinje.naavaerende?.erArbeid == true,
                )
            }
            if (i == dogn.lastIndex) {
                arbeidIDag = a; pauseIDag = pauser; nattIDag = natt
            }
        }

        // § 13: uke.
        val uker = tidslinje.uker().map { u -> u to tidslinje.arbeidstid(u, minOf(tidslinje.nesteUke(u), naa)) }
        for ((u, a) in uker) {
            if (a > timer(60)) brudd += Brudd(
                "FATS-13", "FATS § 13", u, minOf(tidslinje.nesteUke(u), naa),
                "Arbeidstid ${a.somTekst()} i uken (maks 60t 00m)", null, a - timer(60),
            )
        }
        val naaUke = tidslinje.ukestart(naa)
        val denne = uker.lastOrNull()?.takeIf { it.first == naaUke }?.second ?: Duration.ZERO
        val siste16 = uker.takeLast(16)
        val snitt = if (siste16.isEmpty()) Duration.ZERO
        else siste16.fold(Duration.ZERO) { acc, p -> acc + p.second }.dividedBy(siste16.size.toLong())

        val aapentDogn = dogn.lastOrNull()?.slutt == null
        val statuser = buildList {
            add(status(seks - arbeid, varsel))
            if (nattIDag && aapentDogn) add(status(timer(10) - arbeidIDag, varsel))
            add(status(timer(60) - denne, varsel))
            if (brudd.any { it.pagaar }) add(Status.BRUDD)
        }
        return ArbeidstidResultat(
            status = statuser.maxBy { it.ordinal },
            brudd = brudd,
            sammenhengendeArbeid = arbeid,
            sammenhengendeGrense = seks,
            arbeidIDag = arbeidIDag,
            pauseIDag = pauseIDag,
            pauseKrav = pausekrav(arbeidIDag),
            nattarbeid = nattIDag,
            nattgrense = timer(10),
            arbeidDenneUken = denne,
            ukegrense = timer(60),
            snitt16Uker = snitt,
            snittgrense = timer(48),
        )
    }

    private fun pausekrav(arbeid: Duration): Duration = when {
        arbeid > timer(9) -> minutter(45)
        arbeid > timer(6) -> minutter(30)
        else -> Duration.ZERO
    }
}
