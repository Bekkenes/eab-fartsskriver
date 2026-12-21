/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.regelmotor

import java.time.Duration

/**
 * Hva et brudd gjelder, med tallene som trengs for å skrive en melding. Regelmotoren lager ingen
 * ferdig tekst på andre språk enn norsk: appen oversetter meldingen selv (strings.xml), og
 * [norsk] brukes i tester og som reserve.
 */
sealed interface Bruddmelding {
    data class SammenhengendeKjoring(val kjort: Duration) : Bruddmelding
    data class DagligKjoringOver10(val kjort: Duration) : Bruddmelding
    data class DagligKjoringOver9(val kjort: Duration) : Bruddmelding
    data class UkentligKjoring(val kjort: Duration) : Bruddmelding
    data class ToUkersKjoring(val kjort: Duration) : Bruddmelding

    /** Døgnhvilen ble for kort. [krav] avhenger av [type]. */
    data class DognhvileForKort(val hvile: Duration, val type: DognhvileKrav, val krav: Duration) : Bruddmelding
    data class DognhvileReduserteBrukt(val hvile: Duration) : Bruddmelding

    data class UkehvileForSent(val forSent: Duration) : Bruddmelding
    data class UkehvileOvertid(val forSent: Duration) : Bruddmelding
    data class KompensasjonMangler(val behov: Duration) : Bruddmelding

    /** [lengste] er `null` når det ikke var noen ukehvile i det hele tatt. */
    data class IngenNormalUkehvile(val uke1: Int, val uke2: Int, val lengste: Duration?) : Bruddmelding
    data class BareEnUkehvile(val uke1: Int, val uke2: Int) : Bruddmelding

    data class ArbeidUtenPause(val arbeid: Duration) : Bruddmelding
    data class ForLitePause(val pauser: Duration, val arbeid: Duration, val krav: Duration) : Bruddmelding
    data class Nattarbeid(val arbeid: Duration) : Bruddmelding
    data class UkentligArbeid(val arbeid: Duration) : Bruddmelding
}

/** Hvilket krav som gjaldt da døgnhvilen ble for kort. */
enum class DognhvileKrav { DELT, REDUSERT, NORMAL }

/** Meldingen på norsk. */
fun Bruddmelding.norsk(): String = when (this) {
    is Bruddmelding.SammenhengendeKjoring ->
        "Sammenhengende kjøring ${kjort.somTekst()} uten godkjent pause (maks 4t 30m)"
    is Bruddmelding.DagligKjoringOver10 ->
        "Daglig kjøretid ${kjort.somTekst()} over utvidet grense 10t 00m"
    is Bruddmelding.DagligKjoringOver9 ->
        "Daglig kjøretid ${kjort.somTekst()} over 9t 00m (begge 10-timersdager er brukt denne uken)"
    is Bruddmelding.UkentligKjoring ->
        "Ukentlig kjøretid ${kjort.somTekst()} over 56t 00m"
    is Bruddmelding.ToUkersKjoring ->
        "Kjøretid to uker på rad ${kjort.somTekst()} over 90t 00m"
    is Bruddmelding.DognhvileForKort -> {
        val tekst = when (type) {
            DognhvileKrav.DELT -> "delt døgnhvile (3 t + 9 t)"
            DognhvileKrav.REDUSERT -> "redusert døgnhvile (9 t)"
            DognhvileKrav.NORMAL -> "døgnhvile (11 t, reduksjon ikke tillatt)"
        }
        "Døgnhvile for kort: ${hvile.somTekst()} innen 24 t, krav til $tekst er ${krav.somTekst()}"
    }
    is Bruddmelding.DognhvileReduserteBrukt ->
        "Døgnhvile ${hvile.somTekst()}: alle tre reduserte døgnhviler er brukt siden forrige ukehvile, krav 11t 00m"
    is Bruddmelding.UkehvileForSent ->
        "Ukehvile startet ${forSent.somTekst()} for sent (senest etter seks 24-timersperioder)"
    is Bruddmelding.UkehvileOvertid ->
        "Ukehvile er ${forSent.somTekst()} på overtid (senest etter seks 24-timersperioder)"
    is Bruddmelding.KompensasjonMangler ->
        "Redusert ukehvile er ikke kompensert (${behov.somTekst()} innen utgangen av tredje uke etter)"
    is Bruddmelding.IngenNormalUkehvile ->
        "Uke $uke1 og $uke2: ingen normal ukehvile på 45t 00m. I to påfølgende uker kreves minst én normal ukehvile" +
            (lengste?.let { " (lengste var ${it.somTekst()})" } ?: "")
    is Bruddmelding.BareEnUkehvile ->
        "Uke $uke1 og $uke2: bare én ukehvile. I to påfølgende uker kreves minst to (én normal og én redusert på minst 24t)"
    is Bruddmelding.ArbeidUtenPause ->
        "Arbeid ${arbeid.somTekst()} uten pause (pause senest etter 6t 00m)"
    is Bruddmelding.ForLitePause ->
        "Pauser ${pauser.somTekst()} ved ${arbeid.somTekst()} arbeid (krav ${krav.somTekst()})"
    is Bruddmelding.Nattarbeid ->
        "Nattarbeid: arbeidstid ${arbeid.somTekst()} i arbeidsdøgnet (maks 10t 00m)"
    is Bruddmelding.UkentligArbeid ->
        "Arbeidstid ${arbeid.somTekst()} i uken (maks 60t 00m)"
}
