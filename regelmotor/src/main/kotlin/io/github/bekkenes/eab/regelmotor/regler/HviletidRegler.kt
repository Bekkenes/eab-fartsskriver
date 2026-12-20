package io.github.bekkenes.eab.regelmotor.regler

import io.github.bekkenes.eab.regelmotor.*
import java.time.Duration
import java.time.Instant
import java.time.temporal.IsoFields

/**
 * @property dognStart når nåværende arbeidsdøgn startet (slutten av forrige døgn-/ukehvile).
 * @property spenn tid fra [dognStart] til nå (eller til døgnhvilen startet).
 * @property senestNormal seneste start for 11 t døgnhvile innen 24 t.
 * @property senestRedusert seneste start for 9 t hvile (redusert, eller andre del av delt hvile).
 *   `null` om ingen reduksjon er igjen og første del av delt hvile ikke er tatt.
 * @property reduserteBrukt reduserte døgnhviler siden forrige ukehvile (maks 3).
 * @property pagaaendeHvile døgnhvilen som pågår nå, om sjåføren hviler.
 */
data class DognhvileResultat(
    override val status: Status,
    override val brudd: List<Brudd>,
    val dognStart: Instant?,
    val spenn: Duration,
    val senestNormal: Instant?,
    val senestRedusert: Instant?,
    val reduserteBrukt: Int,
    val deltForsteDelTatt: Boolean,
    val pagaaendeHvile: Hvileblokk?,
    val pagaaendeHviletype: Dognhviletype?,
) : RegelResultat {
    val maksReduserte: Int get() = 3
}

/**
 * EU 561/2006 art. 8 nr. 2 og 4, art. 4 g: Innen 24 t etter forrige døgn- eller ukehvile skal ny døgnhvile
 * være tatt: normalt 11 t, delt 3 t + 9 t, eller redusert 9 t høyst tre ganger mellom to ukehviler.
 * Art. 9: Hvile kan avbrytes av ferge/tog høyst to ganger og til sammen høyst 1 t.
 */
class DognhvileRegel : Regel<DognhvileResultat> {
    override val id = "EU561-art8-2"
    override val kilde = "EU 561/2006 art. 8 nr. 2 og 4"

    override fun vurder(tidslinje: Tidslinje): DognhvileResultat {
        val beregning = tidslinje.arbeidsdogn
        val siste = beregning.dogn.lastOrNull()
        val naa = tidslinje.naa
        val pagaarHvile = siste?.hvile?.takeIf { it.pagaar }
        // Når døgnet pågår uten hvile ennå:
        val aapent = siste?.takeIf { it.slutt == null }
        val reduserte = beregning.reduserteNaa
        val senestNormal = aapent?.frist?.minus(timer(11))
        val senestRedusert = aapent?.takeIf { it.deltForsteDel || reduserte < 3 }?.frist?.minus(timer(9))
        val spenn = siste?.let { Duration.between(it.start, it.sluttEller(naa)) } ?: Duration.ZERO

        val status = when {
            aapent == null -> Status.OK
            beregning.brudd.any { it.pagaar } -> Status.BRUDD
            else -> {
                val frist = senestRedusert ?: senestNormal!!
                status(Duration.between(naa, frist), tidslinje.innstillinger.varselFor)
            }
        }
        return DognhvileResultat(
            status = status,
            brudd = beregning.brudd,
            dognStart = siste?.start,
            spenn = spenn,
            senestNormal = senestNormal,
            senestRedusert = senestRedusert,
            reduserteBrukt = reduserte,
            deltForsteDelTatt = aapent?.deltForsteDel ?: false,
            pagaaendeHvile = pagaarHvile,
            pagaaendeHviletype = if (pagaarHvile != null) siste.hviletype else null,
        )
    }
}

enum class Ukehviletype { NORMAL, REDUSERT }

data class Ukehvile(val blokk: Hvileblokk, val type: Ukehviletype) {
    /** Hvor mye som mangler på 45 t (kompensasjonsbehov ved redusert ukehvile). */
    val underskudd: Duration get() = if (type == Ukehviletype.REDUSERT) timer(45) - blokk.hvile else Duration.ZERO
}

/** Kompensasjon for redusert ukehvile som ikke er tatt ennå. */
data class Kompensasjon(val for_: Ukehvile, val timer: Duration, val frist: Instant)


/**
 * En hvile som pågår nå, sett som mulig ukehvile (for «Start ukehvile / fri» i appen).
 *
 * @property minstekrav 45 t om neste ukehvile må være normal, ellers 24 t.
 * @property godkjentRedusert når hvilen holder som redusert ukehvile (24 t), `null` om normal kreves.
 * @property godkjentNormal når hvilen holder som normal ukehvile (45 t).
 * @property kompensasjon åpen kompensasjon som kan legges til denne hvilen (art. 8 nr. 7).
 * @property godkjentMedKompensasjon når 45 t + [kompensasjon] er hvilt, `null` uten åpen kompensasjon.
 */
data class PagaendeUkehvile(
    val blokk: Hvileblokk,
    val minstekrav: Duration,
    val godkjentRedusert: Instant?,
    val godkjentNormal: Instant,
    val kompensasjon: Duration,
    val godkjentMedKompensasjon: Instant?,
)

/**
 * @property forrige siste avsluttede (eller pågående) ukehvile.
 * @property sisteNormal siste avsluttede normale ukehvile (45 t eller mer).
 * @property senestStart seneste start for neste ukehvile (seks 24-timersperioder etter forrige).
 * @property kreverNormal neste ukehvile må være normal (45 t) fordi forrige var redusert.
 * @property pagaende hvilen som pågår nå, med når den holder som redusert og normal ukehvile.
 */
data class UkehvileResultat(
    override val status: Status,
    override val brudd: List<Brudd>,
    val ukehviler: List<Ukehvile>,
    val forrige: Ukehvile?,
    val sisteNormal: Ukehvile?,
    val senestStart: Instant?,
    val kreverNormal: Boolean,
    val apneKompensasjoner: List<Kompensasjon>,
    val pagaende: PagaendeUkehvile?,
) : RegelResultat

/**
 * EU 561/2006 art. 8 nr. 6, 6b, 7 og 9 (som endret ved forordning (EU) 2020/1054):
 * - Ukehvile skal starte senest etter seks 24-timersperioder fra slutten av forrige ukehvile.
 * - I to påfølgende uker skal sjåføren ta minst to normale ukehviler (45 t), eller én normal og én
 *   redusert (minst 24 t). Uke = mandag 00:00 til søndag 24:00 (art. 4 i).
 * - En ukehvile som faller i to uker, kan regnes i den ene eller den andre uken, men ikke i begge (art. 8 nr. 9).
 *   Motoren velger fordelingen som gir færrest brudd.
 * - Redusert ukehvile kompenseres med tilsvarende hvile i ett stykke før utgangen av tredje uke etter,
 *   knyttet til en annen hvile på minst 9 t.
 *
 * Bare uker som ligger helt innenfor loggen vurderes, og en uke som er hvile fra start til slutt (fri, ferie)
 * oppfyller kravet. Ikke dekket: unntaket i art. 8 nr. 6 annet ledd for to reduserte ukehviler på rad i
 * internasjonal godstransport (krever fire ukehviler, minst to normale, i fire påfølgende uker).
 */
class UkehvileRegel : Regel<UkehvileResultat> {
    override val id = "EU561-art8-6"
    override val kilde = "EU 561/2006 art. 8 nr. 6"

    override fun vurder(tidslinje: Tidslinje): UkehvileResultat {
        val naa = tidslinje.naa
        val brudd = mutableListOf<Brudd>()
        val alle = tidslinje.hvileblokker
        val uker = alle.filter { it.hvile >= timer(24) }.map {
            Ukehvile(it, if (it.hvile >= timer(45)) Ukehviletype.NORMAL else Ukehviletype.REDUSERT)
        }

        // Seks 24-timersperioder.
        for (i in 1 until uker.size) {
            val frist = uker[i - 1].blokk.slutt.plus(timer(6 * 24))
            val start = uker[i].blokk.start
            if (start.isAfter(frist)) {
                val forSent = Duration.between(frist, start)
                brudd += Brudd(
                    "EU561-art8-6-seks", "EU 561/2006 art. 8 nr. 6", uker[i - 1].blokk.slutt, start,
                    "Ukehvile startet ${forSent.somTekst()} for sent (senest etter seks 24-timersperioder)",
                    Alvorlighetsgrad.seksDogn(forSent), forSent,
                )
            }
        }
        val forrige = uker.lastOrNull()
        val sisteAvsluttet = uker.lastOrNull { !it.blokk.pagaar }
        val senestStart = sisteAvsluttet?.blokk?.slutt?.plus(timer(6 * 24))
        val pagaarUkehvile = forrige?.blokk?.pagaar == true
        if (senestStart != null && !pagaarUkehvile && naa.isAfter(senestStart)) {
            // Pågående hvile som startet før fristen kan ennå bli ukehvile.
            val pagaende = alle.lastOrNull()?.takeIf { it.pagaar && !it.start.isAfter(senestStart) }
            if (pagaende == null) {
                val forSent = Duration.between(senestStart, naa)
                brudd += Brudd(
                    "EU561-art8-6-seks", "EU 561/2006 art. 8 nr. 6", sisteAvsluttet.blokk.slutt, naa,
                    "Ukehvile er ${forSent.somTekst()} på overtid (senest etter seks 24-timersperioder)",
                    Alvorlighetsgrad.seksDogn(forSent), forSent, pagaar = true,
                )
            }
        }

        // To påfølgende uker: minst to ukehviler, minst én normal.
        brudd += ToUkersregel(tidslinje, uker, id, kilde).brudd()

        // Kompensasjon (art. 8 nr. 7).
        val brukt = mutableSetOf<Hvileblokk>()
        val apne = mutableListOf<Kompensasjon>()
        for (u in uker.filter { it.type == Ukehviletype.REDUSERT && !it.blokk.pagaar }) {
            val behov = u.underskudd
            val uke = tidslinje.ukestart(u.blokk.start)
            val frist = uke.atZone(tidslinje.tidssone).plusWeeks(4).toLocalDate().atStartOfDay(tidslinje.tidssone).toInstant()
            val dekning = alle.firstOrNull { b ->
                b !in brukt && !b.start.isBefore(u.blokk.slutt) && !b.slutt.isAfter(frist) && !b.pagaar &&
                    b.hvile >= (if (b.hvile >= timer(45)) timer(45) else timer(9)) + behov
            }
            if (dekning != null) {
                brukt += dekning
            } else if (naa.isAfter(frist)) {
                brudd += Brudd(
                    "EU561-art8-7", "EU 561/2006 art. 8 nr. 7", u.blokk.start, frist,
                    "Redusert ukehvile er ikke kompensert (${behov.somTekst()} innen utgangen av tredje uke etter)",
                    null, behov,
                )
            } else {
                apne += Kompensasjon(u, behov, frist)
            }
        }

        val kreverNormal = sisteAvsluttet?.type == Ukehviletype.REDUSERT
        val pagaende = alle.lastOrNull()?.takeIf { it.pagaar }?.let { b ->
            val avbrudd = b.lengde - b.hvile
            fun naar(krav: Duration) = b.start.plus(krav).plus(avbrudd)
            val komp = apne.fold(Duration.ZERO) { sum, k -> sum + k.timer }
            PagaendeUkehvile(
                blokk = b,
                minstekrav = if (kreverNormal) timer(45) else timer(24),
                godkjentRedusert = if (kreverNormal) null else naar(timer(24)),
                godkjentNormal = naar(timer(45)),
                kompensasjon = komp,
                godkjentMedKompensasjon = if (komp.isZero) null else naar(timer(45) + komp),
            )
        }
        val status = when {
            brudd.any { it.pagaar } -> Status.BRUDD
            senestStart == null || pagaarUkehvile -> Status.OK
            else -> status(Duration.between(naa, senestStart), tidslinje.innstillinger.varselFor)
        }
        return UkehvileResultat(
            status, brudd, uker, forrige,
            sisteNormal = uker.lastOrNull { it.type == Ukehviletype.NORMAL && !it.blokk.pagaar },
            senestStart = senestStart,
            kreverNormal = kreverNormal,
            apneKompensasjoner = apne,
            pagaende = pagaende,
        )
    }
}

/**
 * Art. 8 nr. 6 første ledd: «I to påfølgende uker» minst to ukehviler, hvorav minst én normal.
 * Hver ukehvile tilordnes én uke (uken den starter eller uken den slutter, art. 8 nr. 9), og
 * tilordningen som gir færrest brudd velges med dynamisk programmering over ukehvilene i rekkefølge.
 */
private class ToUkersregel(
    private val t: Tidslinje,
    private val ukehviler: List<Ukehvile>,
    private val regelId: String,
    private val kilde: String,
) {
    /** Det som teller i én uke: antall ukehviler (høyst 2 trengs) og den lengste. */
    private data class Uke(val antall: Int = 0, val lengste: Duration = Duration.ZERO) {
        val harNormal get() = lengste >= timer(45)
        fun med(hvile: Duration) = Uke(minOf(antall + 1, 2), if (hvile > lengste) minOf(hvile, timer(45)) else lengste)
    }

    private data class Tilstand(val siste: Int, val forrigeUke: Uke, val sisteUke: Uke)

    private val ukestarter = t.uker()
    private val forsteData = t.perioder.firstOrNull()?.start

    private fun ukeslutt(i: Int) = t.nesteUke(ukestarter[i])
    private fun indeks(tid: Instant) = ukestarter.indexOf(t.ukestart(tid))

    /** Uker som er hvile fra mandag 00:00 til søndag 24:00 (fri eller ferie). */
    private val friUker: Set<Int> = ukestarter.indices.filter { i ->
        t.hvileblokker.any { !it.start.isAfter(ukestarter[i]) && !it.slutt.isBefore(ukeslutt(i)) }
    }.toSet()

    private fun vurderbar(j: Int): Boolean =
        j >= 0 && j + 1 < ukestarter.size && forsteData != null &&
            !ukestarter[j].isBefore(forsteData) && !ukeslutt(j + 1).isAfter(t.naa) &&
            j !in friUker && j + 1 !in friUker

    private fun oppfylt(a: Uke, b: Uke) = a.antall + b.antall >= 2 && (a.harNormal || b.harNormal)

    /** Sjekker parene (j, j+1) for j fra [s].siste-1 til [til]-2 og returnerer bruddene. */
    private fun avslutt(s: Tilstand, til: Int): List<Int> {
        val res = mutableListOf<Int>()
        fun uke(i: Int) = when (i) {
            s.siste -> s.sisteUke
            s.siste - 1 -> s.forrigeUke
            else -> Uke()
        }
        for (j in (s.siste - 1)..(til - 2)) {
            if (vurderbar(j) && !oppfylt(uke(j), uke(j + 1))) res += j
        }
        return res
    }

    private fun flytt(s: Tilstand, til: Int, hvile: Duration): Tilstand {
        val forrige = when (til - 1) {
            s.siste -> s.sisteUke
            else -> Uke()
        }
        return Tilstand(til, forrige, Uke().med(hvile))
    }

    fun brudd(): List<Brudd> {
        if (ukestarter.size < 2) return emptyList()
        // Tilstand -> (bruddpar så langt). Færrest brudd vinner.
        var tilstander = mapOf(Tilstand(-1, Uke(), Uke()) to emptyList<Int>())
        for (u in ukehviler) {
            // En pågående hvile kan ennå bli 45 t, så den regnes som normal.
            val hvile = if (u.blokk.pagaar) timer(45) else u.blokk.hvile
            val fra = indeks(u.blokk.start)
            val til = indeks(u.blokk.slutt.minusNanos(1))
            val valg = listOf(fra, til).filter { it >= 0 }.distinct()
            val neste = mutableMapOf<Tilstand, List<Int>>()
            for ((s, b) in tilstander) {
                for (w in valg) {
                    if (w < s.siste) continue
                    val (ny, nyeBrudd) = if (w == s.siste) {
                        s.copy(sisteUke = s.sisteUke.med(hvile)) to emptyList()
                    } else {
                        flytt(s, w, hvile) to avslutt(s, w)
                    }
                    val sum = b + nyeBrudd
                    val gammel = neste[ny]
                    if (gammel == null || sum.size < gammel.size) neste[ny] = sum
                }
            }
            if (neste.isNotEmpty()) tilstander = neste
        }
        val beste = tilstander.entries.minBy { (s, b) -> b.size + avslutt(s, ukestarter.size + 1).size }
        val par = beste.value + avslutt(beste.key, ukestarter.size + 1)
        return par.distinct().map { j -> lagBrudd(j) }
    }

    private fun lagBrudd(j: Int): Brudd {
        val fra = ukestarter[j]
        val til = ukeslutt(j + 1)
        val i = ukehviler.filter { !it.blokk.pagaar && it.blokk.slutt.isAfter(fra) && it.blokk.start.isBefore(til) }
        val lengste = i.maxOfOrNull { it.blokk.hvile } ?: Duration.ZERO
        val a = fra.atZone(t.tidssone).get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
        val b = ukestarter[j + 1].atZone(t.tidssone).get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
        return if (lengste < timer(45)) {
            Brudd(
                regelId, kilde, fra, til,
                "Uke $a og $b: ingen normal ukehvile på 45t 00m. I to påfølgende uker kreves minst én normal ukehvile" +
                    if (i.isNotEmpty()) " (lengste var ${lengste.somTekst()})" else "",
                if (i.isEmpty()) null else Alvorlighetsgrad.ukehvile45(lengste),
                timer(45) - lengste,
            )
        } else {
            Brudd(
                regelId, kilde, fra, til,
                "Uke $a og $b: bare én ukehvile. I to påfølgende uker kreves minst to (én normal og én redusert på minst 24t)",
                null, timer(24),
            )
        }
    }
}
