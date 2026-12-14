package io.github.bekkenes.eab.regelmotor.regler

import io.github.bekkenes.eab.regelmotor.*
import java.time.Duration
import java.time.Instant

/**
 * @property kjortIDag kjøretid i nåværende arbeidsdøgn.
 * @property grense 9 t, eller 10 t når dagen allerede er utvidet.
 * @property kanUtvides en 10-timersdag er fortsatt tilgjengelig denne uken.
 * @property tiTimersdagerBrukt antall 10-timersdager i inneværende uke (inkludert i dag om den er over 9 t).
 */
data class DagligKjoretidResultat(
    override val status: Status,
    override val brudd: List<Brudd>,
    val kjortIDag: Duration,
    val grense: Duration,
    val kanUtvides: Boolean,
    val tiTimersdagerBrukt: Int,
    val gjenstaaende: Duration,
    val gjenstaaendeMedUtvidelse: Duration,
) : RegelResultat

/**
 * EU 561/2006 art. 6 nr. 1: Daglig kjøretid (mellom to døgnhviler, art. 4 k) er høyst 9 t, men kan
 * utvides til 10 t høyst to ganger i kalenderuken.
 *
 * En utvidelse regnes til uken der arbeidsdøgnet starter.
 */
class DagligKjoretidRegel : Regel<DagligKjoretidResultat> {
    override val id = "EU561-art6-1"
    override val kilde = "EU 561/2006 art. 6 nr. 1"

    override fun vurder(tidslinje: Tidslinje): DagligKjoretidResultat {
        val brudd = mutableListOf<Brudd>()
        val utvidelser = mutableMapOf<Instant, Int>()
        val ni = timer(9)
        val ti = timer(10)
        var sisteKjort = Duration.ZERO
        var sisteUtvidet = false
        val dogn = tidslinje.arbeidsdogn.dogn

        for ((i, d) in dogn.withIndex()) {
            val slutt = d.sluttEller(tidslinje.naa)
            val kjort = tidslinje.kjoring(d.start, slutt)
            val uke = tidslinje.ukestart(d.start)
            val brukt = utvidelser[uke] ?: 0
            val pagaar = d.slutt == null && tidslinje.naavaerende?.type == AktivitetType.KJORING
            var utvidet = false
            if (kjort > ni) {
                if (brukt < 2) {
                    utvidet = true
                    utvidelser[uke] = brukt + 1
                    if (kjort > ti) {
                        brudd += Brudd(
                            id, kilde, d.start, slutt,
                            "Daglig kjøretid ${kjort.somTekst()} over utvidet grense 10t 00m",
                            Alvorlighetsgrad.dagligKjoring10(kjort), kjort - ti, pagaar,
                        )
                    }
                } else {
                    brudd += Brudd(
                        id, kilde, d.start, slutt,
                        "Daglig kjøretid ${kjort.somTekst()} over 9t 00m (begge 10-timersdager er brukt denne uken)",
                        Alvorlighetsgrad.dagligKjoring9(kjort), kjort - ni, pagaar,
                    )
                }
            }
            if (i == dogn.lastIndex) {
                sisteKjort = kjort
                sisteUtvidet = utvidet
            }
        }

        val dennUke = tidslinje.ukestart(dogn.lastOrNull()?.start ?: tidslinje.naa)
        val bruktNaa = utvidelser[dennUke] ?: 0
        val kanUtvides = sisteUtvidet || bruktNaa < 2
        val grense = if (sisteUtvidet) ti else ni
        val gjenstaaende = grense - sisteKjort
        val medUtv = (if (kanUtvides) ti else ni) - sisteKjort
        val dagenErSlutt = dogn.lastOrNull()?.slutt != null
        val varsel = tidslinje.innstillinger.varselFor
        return DagligKjoretidResultat(
            status = when {
                brudd.any { it.pagaar } -> Status.BRUDD
                dagenErSlutt -> Status.OK
                else -> status(medUtv, varsel).let { if (it == Status.OK && gjenstaaende <= varsel) Status.VARSEL else it }
            },
            brudd = brudd,
            kjortIDag = sisteKjort,
            grense = grense,
            kanUtvides = kanUtvides,
            tiTimersdagerBrukt = bruktNaa,
            gjenstaaende = gjenstaaende,
            gjenstaaendeMedUtvidelse = medUtv,
        )
    }
}

/**
 * @property kjortDenneUken kjøretid i inneværende kalenderuke.
 * @property kjortToUker kjøretid forrige og inneværende uke.
 * @property gjenstaaende minste av (56 t − denne uken) og (90 t − to uker).
 */
data class UkentligKjoretidResultat(
    override val status: Status,
    override val brudd: List<Brudd>,
    val kjortDenneUken: Duration,
    val kjortToUker: Duration,
    val ukegrense: Duration,
    val toUkersgrense: Duration,
    val gjenstaaende: Duration,
) : RegelResultat

/**
 * EU 561/2006 art. 6 nr. 2 og 3: Ukentlig kjøretid høyst 56 t, og høyst 90 t i to sammenhengende uker.
 * Uke er mandag 00:00 – søndag 24:00 (art. 4 i).
 */
class UkentligKjoretidRegel : Regel<UkentligKjoretidResultat> {
    override val id = "EU561-art6-2"
    override val kilde = "EU 561/2006 art. 6 nr. 2"
    val idToUker = "EU561-art6-3"
    val kildeToUker = "EU 561/2006 art. 6 nr. 3"

    override fun vurder(tidslinje: Tidslinje): UkentligKjoretidResultat {
        val uke56 = timer(56)
        val uke90 = timer(90)
        val brudd = mutableListOf<Brudd>()
        val uker = tidslinje.uker()
        val sum = uker.map { u -> u to tidslinje.kjoring(u, minOf(tidslinje.nesteUke(u), tidslinje.naa)) }
        val naaUke = tidslinje.ukestart(tidslinje.naa)
        val kjorerNaa = tidslinje.naavaerende?.type == AktivitetType.KJORING

        for ((i, us) in sum.withIndex()) {
            val (u, k) = us
            val slutt = minOf(tidslinje.nesteUke(u), tidslinje.naa)
            if (k > uke56) {
                brudd += Brudd(
                    id, kilde, u, slutt, "Ukentlig kjøretid ${k.somTekst()} over 56t 00m",
                    Alvorlighetsgrad.ukentligKjoring(k), k - uke56, u == naaUke && kjorerNaa,
                )
            }
            if (i > 0) {
                val to = sum[i - 1].second + k
                if (to > uke90) {
                    brudd += Brudd(
                        idToUker, kildeToUker, sum[i - 1].first, slutt,
                        "Kjøretid to uker på rad ${to.somTekst()} over 90t 00m",
                        Alvorlighetsgrad.toUkersKjoring(to), to - uke90, u == naaUke && kjorerNaa,
                    )
                }
            }
        }

        val denne = sum.lastOrNull()?.takeIf { it.first == naaUke }?.second ?: Duration.ZERO
        val forrigeUke = tidslinje.ukestart(tidslinje.naa.minus(timer(24 * 7)))
        val forrige = sum.firstOrNull { it.first == forrigeUke }?.second ?: Duration.ZERO
        val to = denne + forrige
        val gjenstaaende = minOf(uke56 - denne, uke90 - to)
        return UkentligKjoretidResultat(
            status = status(gjenstaaende, tidslinje.innstillinger.varselFor),
            brudd = brudd,
            kjortDenneUken = denne,
            kjortToUker = to,
            ukegrense = uke56,
            toUkersgrense = uke90,
            gjenstaaende = gjenstaaende,
        )
    }
}
