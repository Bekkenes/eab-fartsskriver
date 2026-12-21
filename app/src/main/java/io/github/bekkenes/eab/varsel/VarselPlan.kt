/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.varsel

import io.github.bekkenes.eab.regelmotor.AktivitetType
import io.github.bekkenes.eab.regelmotor.Sammendrag
import io.github.bekkenes.eab.regelmotor.somTekst
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Et varsel som skal vises på et bestemt tidspunkt. [id] er fast per varseltype. */
data class PlanlagtVarsel(val id: Int, val tid: Instant, val tittel: String, val tekst: String)

/** Tekstene i varslene. Appen bruker strings.xml ([RessursVarseltekster]); testene bruker [NorskeVarseltekster]. */
interface Varseltekster {
    fun pauseTittel(min: Long): String
    /** [delt]: første del av en delt pause er tatt, så det gjenstår 30 min. */
    fun pauseTekst(kl: String, delt: Boolean): String
    fun arbeidTittel(min: Long): String
    fun arbeidTekst(grense: Duration, kl: String): String
}

object NorskeVarseltekster : Varseltekster {
    override fun pauseTittel(min: Long) = "Pause om $min min"
    override fun pauseTekst(kl: String, delt: Boolean) =
        "Du når 4t 30m kjøring kl. $kl. Ta pause på ${if (delt) "30 min (andre del av delt pause)" else "45 min (eller 15 + 30 min)"}."
    override fun arbeidTittel(min: Long) = "Pause i arbeidstiden om $min min"
    override fun arbeidTekst(grense: Duration, kl: String) = "Du når ${grense.somTekst()} sammenhengende arbeid kl. $kl (FATS § 15)."
}

/**
 * Regner ut forhåndsvarslene: 30 og 15 minutter før 4t 30m sammenhengende kjøring
 * (EU 561/2006 art. 7) og før 6 t sammenhengende arbeid (FATS § 15).
 *
 * Tidene gjelder så lenge sjåføren fortsetter med det samme. Ved hvert aktivitetsbytte
 * regnes planen ut på nytt og gamle varsler erstattes.
 */
object VarselPlan {
    val FORHAAND: List<Long> = listOf(30L, 15L)

    const val ID_KJORING_30 = 1001
    const val ID_KJORING_15 = 1002
    const val ID_ARBEID_30 = 1003
    const val ID_ARBEID_15 = 1004
    val ALLE_ID = listOf(ID_KJORING_30, ID_KJORING_15, ID_ARBEID_30, ID_ARBEID_15)

    private val klokke = DateTimeFormatter.ofPattern("HH:mm")

    fun lag(
        s: Sammendrag,
        tidssone: ZoneId = ZoneId.of("Europe/Oslo"),
        tekster: Varseltekster = NorskeVarseltekster,
    ): List<PlanlagtVarsel> {
        val naa = s.naa
        val ut = mutableListOf<PlanlagtVarsel>()
        val kl = { t: Instant -> klokke.format(t.atZone(tidssone)) }

        if (s.aktivitet == AktivitetType.KJORING && !s.pause.gjenstaaende.isNegative) {
            val grense = naa.plus(s.pause.gjenstaaende)
            listOf(ID_KJORING_30, ID_KJORING_15).zip(FORHAAND).forEach { (id, min) ->
                val tid = grense.minus(Duration.ofMinutes(min))
                if (tid.isAfter(naa)) ut += PlanlagtVarsel(
                    id, tid,
                    tekster.pauseTittel(min),
                    tekster.pauseTekst(kl(grense), s.pause.forsteDelTatt),
                )
            }
        }

        val arbeidGjenstaar = s.arbeidstid.sammenhengendeGrense - s.arbeidstid.sammenhengendeArbeid
        if (s.fats && (s.aktivitet == AktivitetType.KJORING || s.aktivitet == AktivitetType.ARBEID) && !arbeidGjenstaar.isNegative) {
            val grense = naa.plus(arbeidGjenstaar)
            listOf(ID_ARBEID_30, ID_ARBEID_15).zip(FORHAAND).forEach { (id, min) ->
                val tid = grense.minus(Duration.ofMinutes(min))
                if (tid.isAfter(naa)) ut += PlanlagtVarsel(
                    id, tid,
                    tekster.arbeidTittel(min),
                    tekster.arbeidTekst(s.arbeidstid.sammenhengendeGrense, kl(grense)),
                )
            }
        }
        return ut
    }
}
