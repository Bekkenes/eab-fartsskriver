package io.github.bekkenes.eab.regelmotor

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * En sammenhengende periode på tidslinjen. Hull mellom registrerte aktiviteter fylles med
 * [AktivitetType.HVILE] og får [utfylt] = `true`.
 */
data class Periode(
    val type: AktivitetType,
    val start: Instant,
    val slutt: Instant,
    val merknad: String? = null,
    val ferge: Boolean = false,
    val utfylt: Boolean = false,
) {
    val varighet: Duration get() = Duration.between(start, slutt)
    val erArbeid: Boolean get() = type == AktivitetType.KJORING || type == AktivitetType.ARBEID
}

/**
 * En sammenhengende hvileperiode. Hvile som er avbrutt av ferge/tog (art. 9) slås sammen til én blokk;
 * [hvile] er da summen av hviledelene, mens [start]–[slutt] dekker hele blokken.
 *
 * @property pagaar hvilen pågår nå.
 */
data class Hvileblokk(
    val start: Instant,
    val slutt: Instant,
    val hvile: Duration,
    val pagaar: Boolean,
    val fergeavbrudd: Int = 0,
) {
    val lengde: Duration get() = Duration.between(start, slutt)

    /** Hvile innenfor blokken som ligger før [grense]. */
    fun hvileFor(grense: Instant): Duration {
        if (!slutt.isAfter(grense)) return hvile
        if (!grense.isAfter(start)) return Duration.ZERO
        val avbrudd = lengde - hvile
        val del = Duration.between(start, grense) - avbrudd
        return if (del.isNegative) Duration.ZERO else del
    }
}

/**
 * Normalisert tidslinje: sortert, uten overlapp, klippet ved [naa] og uten hull.
 * Lages med [Tidslinje.bygg].
 */
class Tidslinje private constructor(
    val perioder: List<Periode>,
    val naa: Instant,
    val innstillinger: Innstillinger,
) {
    val tidssone get() = innstillinger.tidssone

    /** Aktiviteten som pågår nå, eller `null` om tidslinjen er tom eller slutter før nå. */
    val naavaerende: Periode? get() = perioder.lastOrNull()?.takeIf { it.slutt == naa }

    /** Alle hvileblokker, med ferge-/togavbrudd slått sammen etter art. 9. */
    val hvileblokker: List<Hvileblokk> by lazy { lagHvileblokker() }

    /** Arbeidsdøgn og døgnhvile etter art. 8 (beregnes én gang og brukes av flere regler). */
    val arbeidsdogn: Arbeidsdognberegning by lazy { Arbeidsdognberegning.beregn(this) }

    /** Summen av tid med en av [typer] innenfor [fra, til). */
    fun sum(typer: Set<AktivitetType>, fra: Instant, til: Instant): Duration =
        perioder.asSequence()
            .filter { it.type in typer && it.slutt.isAfter(fra) && it.start.isBefore(til) }
            .fold(Duration.ZERO) { acc, p -> acc + overlapp(p.start, p.slutt, fra, til) }

    fun kjoring(fra: Instant, til: Instant) = sum(KJORING, fra, til)
    fun arbeidstid(fra: Instant, til: Instant) = sum(ARBEIDSTID, fra, til)

    /** Mandag 00:00 lokal tid i uken [t] ligger i (art. 4 i). */
    fun ukestart(t: Instant): Instant =
        t.atZone(tidssone).toLocalDate()
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .atStartOfDay(tidssone).toInstant()

    fun nesteUke(ukestart: Instant): Instant =
        ukestart.atZone(tidssone).plusWeeks(1).toLocalDate().atStartOfDay(tidssone).toInstant()

    /** Alle ukestarter fra første aktivitet til og med uken [naa] ligger i. */
    fun uker(): List<Instant> {
        val forste = perioder.firstOrNull()?.start ?: return emptyList()
        val res = mutableListOf<Instant>()
        var u = ukestart(forste)
        while (u.isBefore(naa) || u == ukestart(naa)) {
            res += u
            u = nesteUke(u)
            if (res.size > 10_000) break
        }
        return res
    }

    /** Hvor mye av [fra, til) som faller i natteperioden (FATS § 5 nr. 8). */
    fun nattOverlapp(fra: Instant, til: Instant): Duration {
        val ns = innstillinger.nattStart
        val nsl = innstillinger.nattSlutt
        var sum = Duration.ZERO
        var dato: LocalDate = fra.atZone(tidssone).toLocalDate().minusDays(1)
        val sisteDato = til.atZone(tidssone).toLocalDate()
        while (!dato.isAfter(sisteDato)) {
            val s = dato.atTime(ns).atZone(tidssone).toInstant()
            val sluttDato = if (nsl <= ns) dato.plusDays(1) else dato
            val e = sluttDato.atTime(nsl).atZone(tidssone).toInstant()
            sum += overlapp(fra, til, s, e)
            dato = dato.plusDays(1)
        }
        return sum
    }

    private fun lagHvileblokker(): List<Hvileblokk> {
        // 1) Rå blokker: sammenhengende HVILE.
        data class Raa(val fra: Int, val til: Int) // indekser i perioder, inklusive
        val raa = mutableListOf<Raa>()
        var i = 0
        while (i < perioder.size) {
            if (perioder[i].type == AktivitetType.HVILE) {
                var j = i
                while (j + 1 < perioder.size && perioder[j + 1].type == AktivitetType.HVILE) j++
                raa += Raa(i, j)
                i = j + 1
            } else {
                i++
            }
        }
        fun blokk(r: Raa) = Hvileblokk(
            start = perioder[r.fra].start,
            slutt = perioder[r.til].slutt,
            hvile = Duration.between(perioder[r.fra].start, perioder[r.til].slutt),
            pagaar = perioder[r.til].slutt == naa,
        )

        // 2) Art. 9: hvile avbrutt av ferge/tog høyst to ganger og til sammen høyst 1 time.
        val res = mutableListOf<Hvileblokk>()
        var k = 0
        while (k < raa.size) {
            val enkel = blokk(raa[k])
            var cur = enkel
            var avbruddTid = Duration.ZERO
            var siste = k
            while (siste + 1 < raa.size) {
                val gap = perioder.subList(raa[siste].til + 1, raa[siste + 1].fra)
                if (gap.any { !it.ferge }) break
                val gapTid = gap.fold(Duration.ZERO) { a, p -> a + p.varighet }
                if (cur.fergeavbrudd >= 2 || avbruddTid + gapTid > timer(1)) break
                val neste = blokk(raa[siste + 1])
                cur = Hvileblokk(cur.start, neste.slutt, cur.hvile + neste.hvile, neste.pagaar, cur.fergeavbrudd + 1)
                avbruddTid += gapTid
                siste++
            }
            // Unntaket gjelder døgnhvile og ukehvile, ikke korte pauser.
            if (siste > k && (cur.hvile >= timer(11) || cur.pagaar)) {
                res += cur
                k = siste + 1
            } else {
                res += enkel
                k++
            }
        }
        return res
    }

    companion object {
        val KJORING = setOf(AktivitetType.KJORING)

        /** FATS § 5 nr. 1: arbeidstid er kjøring og annet arbeid. Disponibel tid regnes ikke med. */
        val ARBEIDSTID = setOf(AktivitetType.KJORING, AktivitetType.ARBEID)

        /**
         * Bygger en normalisert tidslinje.
         *
         * @throws IllegalArgumentException ved overlappende aktiviteter eller slutt før start.
         */
        fun bygg(aktiviteter: List<Aktivitet>, naa: Instant, innstillinger: Innstillinger = Innstillinger()): Tidslinje {
            val klippet = aktiviteter
                .filter { it.start.isBefore(naa) }
                .map {
                    val slutt = it.slutt?.let { s -> minOf(s, naa) } ?: naa
                    require(!slutt.isBefore(it.start)) { "Aktivitet slutter før den starter: $it" }
                    Periode(it.type, it.start, slutt, it.merknad, it.ferge)
                }
                .filter { it.slutt.isAfter(it.start) }
                .sortedBy { it.start }

            val med = mutableListOf<Periode>()
            for (p in klippet) {
                val forrige = med.lastOrNull()
                if (forrige != null) {
                    require(!p.start.isBefore(forrige.slutt)) {
                        "Overlappende aktiviteter: ${forrige.type} ${forrige.start}–${forrige.slutt} og ${p.type} ${p.start}–${p.slutt}"
                    }
                    if (p.start.isAfter(forrige.slutt)) {
                        med += Periode(AktivitetType.HVILE, forrige.slutt, p.start, utfylt = true)
                    }
                }
                med += p
            }
            // Ingen registrert aktivitet fram til nå: regnes som hvile.
            med.lastOrNull()?.let { if (it.slutt.isBefore(naa)) med += Periode(AktivitetType.HVILE, it.slutt, naa, utfylt = true) }

            // Slå sammen tilstøtende hvile (pause som fortsetter som hvile er én hvileperiode).
            val sammenslatt = mutableListOf<Periode>()
            for (p in med) {
                val f = sammenslatt.lastOrNull()
                if (f != null && f.type == AktivitetType.HVILE && p.type == AktivitetType.HVILE) {
                    sammenslatt[sammenslatt.size - 1] = f.copy(
                        slutt = p.slutt,
                        merknad = f.merknad ?: p.merknad,
                        utfylt = f.utfylt && p.utfylt,
                    )
                } else {
                    sammenslatt += p
                }
            }
            return Tidslinje(sammenslatt, naa, innstillinger)
        }
    }
}
