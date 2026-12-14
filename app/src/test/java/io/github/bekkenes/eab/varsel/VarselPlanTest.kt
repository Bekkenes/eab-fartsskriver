/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.varsel

import io.github.bekkenes.eab.regelmotor.Aktivitet
import io.github.bekkenes.eab.regelmotor.AktivitetType.ARBEID
import io.github.bekkenes.eab.regelmotor.AktivitetType.HVILE
import io.github.bekkenes.eab.regelmotor.AktivitetType.KJORING
import io.github.bekkenes.eab.regelmotor.Regelmotor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

class VarselPlanTest {
    private val motor = Regelmotor()
    private val start = Instant.parse("2026-12-14T05:00:00Z") // 06:00 i Oslo
    private fun min(m: Long) = start.plus(Duration.ofMinutes(m))

    @Test
    fun `kjøring gir varsel 30 og 15 min før 4t 30m og før 6t arbeid`() {
        val logg = listOf(Aktivitet(KJORING, start, null))
        val naa = min(60)
        val plan = VarselPlan.lag(motor.vurder(logg, naa))
        val tider = plan.associate { it.id to it.tid }
        assertEquals(min(270 - 30), tider[VarselPlan.ID_KJORING_30])
        assertEquals(min(270 - 15), tider[VarselPlan.ID_KJORING_15])
        assertEquals(min(360 - 30), tider[VarselPlan.ID_ARBEID_30])
        assertEquals(min(360 - 15), tider[VarselPlan.ID_ARBEID_15])
        assertTrue(plan.first { it.id == VarselPlan.ID_KJORING_30 }.tekst.contains("10:30"))
    }

    @Test
    fun `arbeid gir bare arbeidstidsvarsler`() {
        val logg = listOf(Aktivitet(ARBEID, start, null))
        val plan = VarselPlan.lag(motor.vurder(logg, min(10)))
        assertEquals(setOf(VarselPlan.ID_ARBEID_30, VarselPlan.ID_ARBEID_15), plan.map { it.id }.toSet())
    }

    @Test
    fun `passerte varsler planlegges ikke`() {
        val logg = listOf(Aktivitet(KJORING, start, null))
        val plan = VarselPlan.lag(motor.vurder(logg, min(250)))
        assertEquals(listOf(VarselPlan.ID_KJORING_15), plan.filter { it.id <= VarselPlan.ID_KJORING_15 }.map { it.id })
    }

    @Test
    fun `pause gir ingen varsler`() {
        val logg = listOf(Aktivitet(KJORING, start, min(60)), Aktivitet(HVILE, min(60), null))
        assertTrue(VarselPlan.lag(motor.vurder(logg, min(70))).isEmpty())
    }
}
