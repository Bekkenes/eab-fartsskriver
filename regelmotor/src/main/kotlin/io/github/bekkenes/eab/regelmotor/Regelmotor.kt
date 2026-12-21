package io.github.bekkenes.eab.regelmotor

import io.github.bekkenes.eab.regelmotor.regler.*
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** Det Oversikt-fanen trenger, samlet. */
data class Sammendrag(
    val naa: Instant,
    val regelverk: String,
    val aktivitet: AktivitetType?,
    val pause: PauseResultat,
    val dagligKjoretid: DagligKjoretidResultat,
    val ukentligKjoretid: UkentligKjoretidResultat,
    val dognhvile: DognhvileResultat,
    val ukehvile: UkehvileResultat,
    val arbeidstid: ArbeidstidResultat,
    /** Alle brudd i tidslinjen, eldste først. */
    val brudd: List<Brudd>,
    /** Om FATS (norsk arbeidstid) gjelder. Når den er av, gir [arbeidstid] ingen brudd og påvirker ikke [status]. */
    val fats: Boolean = true,
) {
    /** Den strengeste statusen akkurat nå. */
    val status: Status get() = listOfNotNull(pause, dagligKjoretid, ukentligKjoretid, dognhvile, ukehvile, arbeidstid.takeIf { fats })
        .maxOf { it.status }

    /** Brudd som slutter innenfor de siste [dager] døgnene (standard 28, kontrollperioden). */
    fun bruddSiste(dager: Long = 28): List<Brudd> = brudd.filter { !it.til.isBefore(naa.minus(timer(24 * dager))) }
}

/** Tall for én kalenderdag i Logg-fanen. */
data class Dagsoversikt(
    val dato: LocalDate,
    val kjoring: Duration,
    val arbeid: Duration,
    val disponibel: Duration,
    val hvile: Duration,
    val brudd: List<Brudd>,
)

/** Inngangen til regelmotoren. Ren funksjon av aktivitetene og tidspunktet [naa]. */
class Regelmotor(val innstillinger: Innstillinger = Innstillinger()) {

    fun tidslinje(aktiviteter: List<Aktivitet>, naa: Instant) = Tidslinje.bygg(aktiviteter, naa, innstillinger)

    fun vurder(aktiviteter: List<Aktivitet>, naa: Instant): Sammendrag = vurder(tidslinje(aktiviteter, naa))

    fun vurder(t: Tidslinje): Sammendrag {
        val pause = PauseRegel().vurder(t)
        val daglig = DagligKjoretidRegel().vurder(t)
        val ukentlig = UkentligKjoretidRegel().vurder(t)
        val dogn = DognhvileRegel().vurder(t)
        val uke = UkehvileRegel().vurder(t)
        val arbeid = ArbeidstidRegel().vurder(t)
        val fats = t.innstillinger.fats
        val alle = (pause.brudd + daglig.brudd + ukentlig.brudd + dogn.brudd + uke.brudd + (if (fats) arbeid.brudd else emptyList()))
            .map { b -> b.copy(art12Merknad = art12(t, b)) }
            .sortedWith(compareBy({ it.til }, { it.regelId }))
        return Sammendrag(
            naa = t.naa,
            regelverk = Regelverk.beskrivelse,
            aktivitet = t.naavaerende?.type,
            pause = pause,
            dagligKjoretid = daglig,
            ukentligKjoretid = ukentlig,
            dognhvile = dogn,
            ukehvile = uke,
            arbeidstid = arbeid,
            brudd = alle,
            fats = fats,
        )
    }

    /** Dagsoversikter for de siste [dager] kalenderdagene, nyeste først (Logg-fanen, 28-dagers historikk). */
    fun historikk(aktiviteter: List<Aktivitet>, naa: Instant, dager: Int = 28): List<Dagsoversikt> {
        val t = tidslinje(aktiviteter, naa)
        val brudd = vurder(t).brudd
        val idag = naa.atZone(innstillinger.tidssone).toLocalDate()
        return (0 until dager).map { idag.minusDays(it.toLong()) }.map { dato ->
            val fra = dato.atStartOfDay(innstillinger.tidssone).toInstant()
            val til = minOf(dato.plusDays(1).atStartOfDay(innstillinger.tidssone).toInstant(), naa)
            Dagsoversikt(
                dato = dato,
                kjoring = t.sum(setOf(AktivitetType.KJORING), fra, til),
                arbeid = t.sum(setOf(AktivitetType.ARBEID), fra, til),
                disponibel = t.sum(setOf(AktivitetType.DISPONIBEL), fra, til),
                hvile = t.sum(setOf(AktivitetType.HVILE), fra, til),
                brudd = brudd.filter { it.til.atZone(innstillinger.tidssone).toLocalDate() == dato },
            )
        }
    }

    /** EU 561/2006 art. 12: merknad på en aktivitet som overlapper bruddet følger med bruddet. */
    private fun art12(t: Tidslinje, b: Brudd): String? =
        t.perioder.firstOrNull { it.merknad != null && it.start.isBefore(maxOf(b.til, b.fra.plusSeconds(1))) && it.slutt.isAfter(b.fra) }?.merknad
}
