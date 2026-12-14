package io.github.bekkenes.eab.regelmotor

import java.time.Duration
import java.time.Instant

enum class Dognhviletype {
    /** Minst 11 timer innen 24 timer. */
    NORMAL,
    /** Delt: først minst 3 timer, så minst 9 timer. */
    DELT,
    /** Minst 9, men under 11 timer. Høyst tre ganger mellom to ukehviler. */
    REDUSERT,
    /** For kort hvile: brudd. */
    UTILSTREKKELIG,
}

/**
 * Et arbeidsdøgn (EU 561/2006 art. 8 nr. 2): fra slutten av forrige døgn- eller ukehvile til starten
 * av neste døgnhvile. Ny døgnhvile må være tatt innen 24 timer etter [start].
 *
 * @property hvile døgnhvilen som avsluttet døgnet, `null` om døgnet pågår.
 * @property deltForsteDel en hvile på minst 3 timer er tatt i døgnet (første del av delt døgnhvile).
 * @property reduserteFor antall reduserte døgnhviler siden forrige ukehvile, før dette døgnet.
 */
data class Arbeidsdogn(
    val start: Instant,
    val hvile: Hvileblokk?,
    val hviletype: Dognhviletype?,
    val hvileInnen24t: Duration,
    val deltForsteDel: Boolean,
    val reduserteFor: Int,
) {
    val frist: Instant get() = start.plus(timer(24))
    /** Slutten av arbeidsdøgnet (start på døgnhvilen), eller `null` om det pågår. */
    val slutt: Instant? get() = hvile?.start
    fun sluttEller(naa: Instant): Instant = slutt ?: naa
}

/** Resultatet av inndelingen i arbeidsdøgn. */
class Arbeidsdognberegning(
    val dogn: List<Arbeidsdogn>,
    val brudd: List<Brudd>,
    /** Reduserte døgnhviler siden siste ukehvile, per nå. */
    val reduserteNaa: Int,
) {
    companion object {
        private const val REGEL = "EU561-art8-2"
        private const val KILDE = "EU 561/2006 art. 8 nr. 2 og 4"

        fun beregn(t: Tidslinje): Arbeidsdognberegning {
            val blokker = t.hvileblokker
            val dogn = mutableListOf<Arbeidsdogn>()
            val brudd = mutableListOf<Brudd>()
            val forste = t.perioder.firstOrNull() ?: return Arbeidsdognberegning(emptyList(), emptyList(), 0)

            var idx = 0
            var start: Instant
            var reduserte = 0
            if (forste.type == AktivitetType.HVILE) {
                val b = blokker[0]
                if (b.pagaar) return Arbeidsdognberegning(emptyList(), emptyList(), 0)
                start = b.slutt
                idx = 1
            } else {
                start = forste.start
            }

            while (true) {
                val frist = start.plus(timer(24))
                var delt3 = false
                var delt3Indeks = -1
                var lukket: Int? = null
                var type: Dognhviletype? = null
                var j = idx
                while (j < blokker.size && blokker[j].start.isBefore(frist)) {
                    val b = blokker[j]
                    val eff = b.hvileFor(frist)
                    when {
                        eff >= timer(11) -> { lukket = j; type = Dognhviletype.NORMAL }
                        delt3 && eff >= timer(9) -> { lukket = j; type = Dognhviletype.DELT }
                        eff >= timer(9) -> { lukket = j; type = Dognhviletype.REDUSERT }
                        !delt3 && b.hvile >= timer(3) && !b.pagaar -> { delt3 = true; delt3Indeks = j }
                    }
                    if (lukket != null) break
                    j++
                }

                if (lukket == null) {
                    if (t.naa.isBefore(frist)) {
                        dogn += Arbeidsdogn(start, null, null, Duration.ZERO, delt3, reduserte)
                        break
                    }
                    // Fristen er passert uten tilstrekkelig døgnhvile: brudd.
                    val iVindu = (idx until j).map { it to blokker[it].hvileFor(frist) }
                    val besteIVindu = iVindu.maxByOrNull { it.second }
                    // Døgnet avsluttes av den neste reelle hvilen (minst 7 t, eller hvile som pågår nå).
                    fun reell(i: Int) = blokker[i].hvile >= timer(7) || blokker[i].pagaar
                    val lukker = besteIVindu?.first?.takeIf { reell(it) }
                        ?: (j until blokker.size).firstOrNull { reell(it) }
                    val beste = lukker?.let { it to (besteIVindu?.second ?: Duration.ZERO) }
                    val hvileTatt = besteIVindu?.second ?: Duration.ZERO
                    // Delt hvile bare om den beste hvilen kommer etter en første del på minst 3 timer.
                    val delt = delt3 && besteIVindu != null && besteIVindu.first > delt3Indeks
                    val (krav, alvor, tekst) = when {
                        delt -> Triple(timer(9), Alvorlighetsgrad.deltDognhvile9(hvileTatt), "delt døgnhvile (3 t + 9 t)")
                        reduserte < 3 -> Triple(timer(9), Alvorlighetsgrad.redusertDognhvile9(hvileTatt), "redusert døgnhvile (9 t)")
                        else -> Triple(timer(11), Alvorlighetsgrad.dognhvile11(hvileTatt), "døgnhvile (11 t, reduksjon ikke tillatt)")
                    }
                    if (!delt && reduserte < 3) reduserte++
                    val sluttBrudd = beste?.let { blokker[it.first].start } ?: t.naa
                    brudd += Brudd(
                        regelId = REGEL, kilde = KILDE, fra = start, til = minOf(maxOf(sluttBrudd, frist), t.naa),
                        beskrivelse = "Døgnhvile for kort: ${hvileTatt.somTekst()} innen 24 t, krav til $tekst er ${krav.somTekst()}",
                        alvorlighet = alvor, avvik = krav - hvileTatt, pagaar = beste == null,
                    )
                    if (beste == null) {
                        dogn += Arbeidsdogn(start, null, null, Duration.ZERO, delt3, reduserte)
                        break
                    }
                    lukket = beste.first
                    type = Dognhviletype.UTILSTREKKELIG
                    dogn += Arbeidsdogn(start, blokker[lukket], type, hvileTatt, delt3, reduserte)
                } else {
                    val b = blokker[lukket]
                    val eff = b.hvileFor(frist)
                    // En pågående hvile som ennå kan bli 11 timer, telles ikke som redusert før fristen er passert.
                    val forelopig = b.pagaar && t.naa.isBefore(frist)
                    if (type == Dognhviletype.REDUSERT && !forelopig) {
                        if (reduserte >= 3) {
                            brudd += Brudd(
                                regelId = REGEL, kilde = KILDE, fra = start, til = minOf(b.slutt, t.naa),
                                beskrivelse = "Døgnhvile ${eff.somTekst()}: alle tre reduserte døgnhviler er brukt siden forrige ukehvile, krav 11t 00m",
                                alvorlighet = Alvorlighetsgrad.dognhvile11(eff), avvik = timer(11) - eff,
                            )
                        }
                        dogn += Arbeidsdogn(start, b, type, eff, delt3, reduserte)
                        reduserte++
                    } else {
                        dogn += Arbeidsdogn(start, b, type, eff, delt3, reduserte)
                    }
                }

                val b = blokker[lukket]
                if (b.hvile >= timer(24)) reduserte = 0
                if (b.pagaar) break
                start = b.slutt
                idx = lukket + 1
                if (!start.isBefore(t.naa)) break
            }
            return Arbeidsdognberegning(dogn, brudd, reduserte)
        }
    }
}
