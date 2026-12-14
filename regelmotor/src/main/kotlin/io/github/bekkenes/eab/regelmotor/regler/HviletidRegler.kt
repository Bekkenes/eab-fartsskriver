package io.github.bekkenes.eab.regelmotor.regler

import io.github.bekkenes.eab.regelmotor.*
import java.time.Duration
import java.time.Instant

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
 * @property forrige siste avsluttede (eller pågående) ukehvile.
 * @property senestStart seneste start for neste ukehvile (seks 24-timersperioder etter forrige).
 * @property kreverNormal neste ukehvile må være normal (45 t) fordi forrige var redusert.
 */
data class UkehvileResultat(
    override val status: Status,
    override val brudd: List<Brudd>,
    val ukehviler: List<Ukehvile>,
    val forrige: Ukehvile?,
    val senestStart: Instant?,
    val kreverNormal: Boolean,
    val apneKompensasjoner: List<Kompensasjon>,
) : RegelResultat

/**
 * EU 561/2006 art. 8 nr. 6 og 7:
 * - Ukehvile skal starte senest etter seks 24-timersperioder fra slutten av forrige ukehvile.
 * - I to sammenhengende uker skal det være to normale ukehviler (45 t), eller én normal og én redusert (24 t).
 *   Motoren håndhever dette som at to reduserte ukehviler ikke kan følge hverandre.
 * - Redusert ukehvile kompenseres med tilsvarende hvile i ett stykke før utgangen av tredje uke etter,
 *   knyttet til en annen hvile på minst 9 t.
 *
 * Ikke dekket i v1: unntaket i art. 8 nr. 6 for to reduserte ukehviler på rad i internasjonal transport.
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

        // To reduserte ukehviler på rad.
        for (i in 1 until uker.size) {
            val a = uker[i - 1]
            val b = uker[i]
            if (a.type == Ukehviletype.REDUSERT && b.type == Ukehviletype.REDUSERT && !b.blokk.pagaar) {
                brudd += Brudd(
                    id, kilde, b.blokk.start, b.blokk.slutt,
                    "Ukehvile ${b.blokk.hvile.somTekst()} etter en redusert ukehvile: normal ukehvile på 45t 00m kreves",
                    Alvorlighetsgrad.ukehvile45(b.blokk.hvile), timer(45) - b.blokk.hvile,
                )
            }
        }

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
        val status = when {
            brudd.any { it.pagaar } -> Status.BRUDD
            senestStart == null || pagaarUkehvile -> Status.OK
            else -> status(Duration.between(naa, senestStart), tidslinje.innstillinger.varselFor)
        }
        return UkehvileResultat(status, brudd, uker, forrige, senestStart, kreverNormal, apne)
    }

}
