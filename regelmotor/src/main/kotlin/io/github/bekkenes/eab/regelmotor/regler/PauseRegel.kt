package io.github.bekkenes.eab.regelmotor.regler

import io.github.bekkenes.eab.regelmotor.*
import java.time.Duration
import java.time.Instant

/**
 * @property kjortSidenPause kjøretid siden siste godkjente pause eller hvile.
 * @property forsteDelTatt en pause på minst 15 min er tatt i denne kjøreperioden (delt pause).
 * @property nestePause hvor lang neste pause må være: 45 min, eller 30 min om første del er tatt.
 * @property pauseSenest når pausen senest må starte om sjåføren kjører sammenhengende fra nå.
 */
data class PauseResultat(
    override val status: Status,
    override val brudd: List<Brudd>,
    val kjortSidenPause: Duration,
    val grense: Duration,
    val gjenstaaende: Duration,
    val forsteDelTatt: Boolean,
    val nestePause: Duration,
    val pauseSenest: Instant,
) : RegelResultat

/**
 * EU 561/2006 art. 7: Etter høyst 4 t 30 min kjøring skal det tas en pause på minst 45 min, med mindre
 * det tas hvile. Pausen kan deles i minst 15 min fulgt av minst 30 min. Annet arbeid og disponibel tid er
 * ikke pause.
 */
class PauseRegel : Regel<PauseResultat> {
    override val id = "EU561-art7"
    override val kilde = "EU 561/2006 art. 7"

    override fun vurder(tidslinje: Tidslinje): PauseResultat {
        val grense = timer(4, 30)
        val brudd = mutableListOf<Brudd>()
        var kjort = Duration.ZERO
        var del1 = false
        var periodeStart: Instant? = null
        var sisteKjoring: Instant? = null

        fun avslutt(pagaar: Boolean) {
            if (kjort > grense && periodeStart != null) {
                brudd += Brudd(
                    regelId = id, kilde = kilde, fra = periodeStart!!, til = sisteKjoring!!,
                    beskrivelse = "Sammenhengende kjøring ${kjort.somTekst()} uten godkjent pause (maks 4t 30m)",
                    alvorlighet = Alvorlighetsgrad.sammenhengendeKjoring(kjort),
                    avvik = kjort - grense, pagaar = pagaar,
                )
            }
        }

        for (p in tidslinje.perioder) {
            when (p.type) {
                AktivitetType.KJORING -> {
                    if (kjort.isZero) periodeStart = p.start
                    kjort += p.varighet
                    sisteKjoring = p.slutt
                }
                AktivitetType.HVILE -> {
                    val d = p.varighet
                    if (d >= minutter(45) || (del1 && d >= minutter(30))) {
                        avslutt(pagaar = false)
                        kjort = Duration.ZERO
                        del1 = false
                        periodeStart = null
                    } else if (d >= minutter(15)) {
                        del1 = true
                    }
                }
                AktivitetType.ARBEID, AktivitetType.DISPONIBEL -> Unit
            }
        }
        avslutt(pagaar = tidslinje.naavaerende?.type == AktivitetType.KJORING)

        val gjenstaaende = grense - kjort
        return PauseResultat(
            status = if (brudd.any { it.pagaar }) Status.BRUDD else status(gjenstaaende, tidslinje.innstillinger.varselFor),
            brudd = brudd,
            kjortSidenPause = kjort,
            grense = grense,
            gjenstaaende = gjenstaaende,
            forsteDelTatt = del1,
            nestePause = if (del1) minutter(30) else minutter(45),
            pauseSenest = tidslinje.naa.plus(if (gjenstaaende.isNegative) Duration.ZERO else gjenstaaende),
        )
    }
}
