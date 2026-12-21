/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.gps

import io.github.bekkenes.eab.regelmotor.AktivitetType
import java.time.Duration
import java.time.Instant

/** Hva tjenesten skal gjøre etter en ny fartsmåling. */
sealed interface GpsHandling {
    /** Bilen har kjørt en stund: registrer kjøring fra [fra]. */
    data class ByttTilKjoring(val fra: Instant) : GpsHandling
    /** Bilen har stått stille siden [stoppetFra]: spør sjåføren om arbeid eller pause. */
    data class Spor(val stoppetFra: Instant) : GpsHandling
    /** Et åpent spørsmål er ikke lenger aktuelt (bilen kjører igjen, eller sjåføren har valgt selv). */
    data object AvbrytSporsmal : GpsHandling
}

/**
 * Bestemmer når «Automatisk med GPS» bytter til kjøring og når den spør ved stopp.
 * Ren logikk uten Android, slik at den kan testes.
 *
 * - Over [kjorefart] i minst [bekreftKjoring]: bytt til kjøring (bakdatert til da farten startet).
 * - Under [stoppfart] i minst [stopptid] mens det registreres kjøring: spør om arbeid eller pause.
 *   Appen gjetter ikke.
 * - Manuelle valg går alltid foran. Velger sjåføren noe annet enn kjøring mens bilen er i fart
 *   (for eksempel hvile på ferge), bytter appen ikke tilbake til kjøring før bilen har stått
 *   stille i minst [stoppForNyStart].
 */
class AutoGpsLogikk(
    private val kjorefart: Float = 10f,
    private val stoppfart: Float = 5f,
    private val bekreftKjoring: Duration = Duration.ofSeconds(20),
    private val stopptid: Duration = Duration.ofMinutes(3),
    private val stoppForNyStart: Duration = Duration.ofMinutes(1),
) {
    private var bevegelseFra: Instant? = null
    private var stoppetFra: Instant? = null
    private var harSpurt = false
    private var sisteFart = 0f
    private var undertrykt = false
    private var undertryktStopp: Instant? = null

    /** Siste målte fart i km/t (for visning). */
    val fart: Float get() = sisteFart

    /** Sjåføren har trykket på en aktivitetsknapp selv (eller svart på spørsmålet). */
    fun manueltValg(type: AktivitetType) {
        undertrykt = type != AktivitetType.KJORING && sisteFart >= kjorefart
        undertryktStopp = null
        bevegelseFra = null
        stoppetFra = null
        harSpurt = false
    }

    /** Ny fartsmåling i km/t ved tidspunktet [tid], når [aktivitet] er registrert. */
    fun maaling(fartKmt: Float, tid: Instant, aktivitet: AktivitetType?): List<GpsHandling> {
        sisteFart = fartKmt
        val ut = mutableListOf<GpsHandling>()

        if (undertrykt) {
            if (fartKmt < stoppfart) {
                val fra = undertryktStopp ?: tid.also { undertryktStopp = it }
                if (Duration.between(fra, tid) >= stoppForNyStart) {
                    undertrykt = false
                    undertryktStopp = null
                }
            } else {
                undertryktStopp = null
            }
            if (undertrykt) return ut
        }

        if (fartKmt >= kjorefart) {
            stoppetFra = null
            if (harSpurt) {
                harSpurt = false
                ut += GpsHandling.AvbrytSporsmal
            }
            val fra = bevegelseFra ?: tid.also { bevegelseFra = it }
            if (aktivitet != AktivitetType.KJORING && Duration.between(fra, tid) >= bekreftKjoring) {
                ut += GpsHandling.ByttTilKjoring(fra)
            }
            return ut
        }

        bevegelseFra = null
        if (aktivitet != AktivitetType.KJORING) {
            stoppetFra = null
            if (harSpurt) {
                harSpurt = false
                ut += GpsHandling.AvbrytSporsmal
            }
            return ut
        }
        if (fartKmt < stoppfart) {
            val fra = stoppetFra ?: tid.also { stoppetFra = it }
            if (!harSpurt && Duration.between(fra, tid) >= stopptid) {
                harSpurt = true
                ut += GpsHandling.Spor(fra)
            }
        }
        return ut
    }
}
