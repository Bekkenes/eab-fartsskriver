/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.ui.beskjaer

import org.junit.Assert.assertEquals
import org.junit.Test

class UtsnittTest {

    @Test
    fun `uten flytting gir midten av bildet`() {
        // 3000×2000-bilde i en 300×100-ramme (3:1): bredden styrer, skala 0,1.
        val u = Utsnitt(3000, 2000, 300f, 100f)
        assertEquals(Pikselrute(0, 500, 3000, 1000), u.kilde())
    }

    @Test
    fun `flytting ned viser toppen av bildet`() {
        val u = Utsnitt(3000, 2000, 300f, 100f).endre(0f, 1000f, 1f)
        assertEquals(50f, u.dy) // begrenset til kanten
        assertEquals(Pikselrute(0, 0, 3000, 1000), u.kilde())
    }

    @Test
    fun `zoom gir mindre utsnitt`() {
        val u = Utsnitt(2000, 2000, 200f, 200f).endre(0f, 0f, 2f)
        assertEquals(Pikselrute(500, 500, 1000, 1000), u.kilde())
    }

    @Test
    fun `zoom holdes mellom 1 og 5`() {
        val u = Utsnitt(2000, 2000, 200f, 200f)
        assertEquals(1f, u.endre(0f, 0f, 0.2f).zoom)
        assertEquals(5f, u.endre(0f, 0f, 50f).zoom)
    }

    @Test
    fun `høyt bilde i kvadratisk ramme`() {
        val u = Utsnitt(1000, 3000, 100f, 100f).endre(0f, -10_000f, 1f)
        assertEquals(Pikselrute(0, 2000, 1000, 1000), u.kilde())
    }
}
