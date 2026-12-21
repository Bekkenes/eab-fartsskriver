/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.data

import io.github.bekkenes.eab.regelmotor.Aktivitet
import io.github.bekkenes.eab.regelmotor.AktivitetType
import io.github.bekkenes.eab.regelmotor.Brudd
import java.time.Duration
import java.time.Instant

/**
 * Rene funksjoner for å endre aktivitetsloggen. Loggen er sortert etter start, uten overlapp,
 * og den siste aktiviteten står normalt åpen (slutt = null). Ingen Android-avhengigheter,
 * slik at alt kan testes med vanlige enhetstester.
 */
object Loggendring {

    /** Hvor lenge data tas vare på. FATS-snittet trenger 16 uker; vi beholder litt over ett år. */
    val OPPBEVARING: Duration = Duration.ofDays(400)

    /**
     * Bytter til [type] fra tidspunktet [fra]. Aktiviteter som startet etter [fra] fjernes
     * (brukes når et svar gjelder bakover i tid, for eksempel «stoppet for 4 min siden»).
     * Bytte til samme type som pågår, gjør ingenting.
     */
    fun bytt(logg: List<Aktivitet>, type: AktivitetType, fra: Instant): List<Aktivitet> {
        val beholdt = logg.filter { it.start.isBefore(fra) }
        val siste = beholdt.lastOrNull()
        if (siste != null && siste.type == type && (siste.slutt == null || !siste.slutt!!.isBefore(fra))) {
            return beholdt.dropLast(1) + siste.copy(slutt = null)
        }
        val avsluttet = beholdt.map { a ->
            if (a.slutt == null || a.slutt!!.isAfter(fra)) a.copy(slutt = fra) else a
        }
        return avsluttet + Aktivitet(type = type, start = fra, slutt = null)
    }

    /**
     * «Start ukehvile / fri»: starter hvile fra [fra] og merker den som ukehvile/fri. Pågår det allerede
     * en hvile (pause), merkes den i stedet, slik at ukehvilen regnes fra da pausen startet.
     */
    fun startFri(logg: List<Aktivitet>, fra: Instant): List<Aktivitet> {
        val ny = bytt(logg, AktivitetType.HVILE, fra)
        return ny.dropLast(1) + ny.last().copy(fri = true)
    }

    /**
     * Flytter starttiden til aktivitet nr. [indeks]. Forrige aktivitet slutter da på det nye
     * tidspunktet. Starttiden holdes mellom forrige starts og aktivitetens egen slutt (eller [naa]).
     */
    fun endreStart(logg: List<Aktivitet>, indeks: Int, nyStart: Instant, naa: Instant): List<Aktivitet> {
        if (indeks !in logg.indices) return logg
        val a = logg[indeks]
        val forrige = logg.getOrNull(indeks - 1)
        val min = forrige?.start?.plusSeconds(60) ?: Instant.EPOCH
        val max = (a.slutt ?: naa).minusSeconds(60)
        if (max.isBefore(min)) return logg
        val start = when {
            nyStart.isBefore(min) -> min
            nyStart.isAfter(max) -> max
            else -> nyStart
        }
        return logg.mapIndexed { i, x ->
            when (i) {
                indeks - 1 -> if (x.slutt == null || x.slutt == a.start || x.slutt!!.isAfter(start)) x.copy(slutt = start) else x
                indeks -> x.copy(start = start)
                else -> x
            }
        }
    }

    /**
     * Sletter aktivitet nr. [indeks]. Forrige aktivitet forlenges over tiden som ble slettet
     * (og blir åpen igjen om det var den siste).
     */
    fun slett(logg: List<Aktivitet>, indeks: Int): List<Aktivitet> {
        if (indeks !in logg.indices) return logg
        val slettet = logg[indeks]
        return logg.mapIndexedNotNull { i, x ->
            when (i) {
                indeks -> null
                indeks - 1 -> if (x.slutt == slettet.start) x.copy(slutt = slettet.slutt) else x
                else -> x
            }
        }
    }

    /**
     * Legger en artikkel 12-merknad på aktiviteten som dekker bruddet [brudd], eller på den
     * pågående/siste aktiviteten om [brudd] er `null`. Eksisterende merknad beholdes og den nye
     * legges til på ny linje.
     */
    fun leggTilMerknad(logg: List<Aktivitet>, tekst: String, brudd: Brudd?): List<Aktivitet> {
        if (logg.isEmpty() || tekst.isBlank()) return logg
        val indeks = if (brudd == null) logg.lastIndex else {
            val tidspunkt = maxOf(brudd.fra, brudd.til.minusSeconds(1))
            logg.indexOfLast { !it.start.isAfter(tidspunkt) && (it.slutt == null || it.slutt!!.isAfter(brudd.fra)) }
                .takeIf { it >= 0 } ?: logg.lastIndex
        }
        return logg.mapIndexed { i, a ->
            if (i != indeks) a else a.copy(merknad = listOfNotNull(a.merknad, tekst.trim()).joinToString("\n"))
        }
    }

    /** Fjerner aktiviteter som sluttet før oppbevaringstiden. */
    fun ryddGammelt(logg: List<Aktivitet>, naa: Instant): List<Aktivitet> {
        val grense = naa.minus(OPPBEVARING)
        return logg.filter { it.slutt == null || it.slutt!!.isAfter(grense) }
    }

    private fun maxOf(a: Instant, b: Instant) = if (a.isAfter(b)) a else b
}
