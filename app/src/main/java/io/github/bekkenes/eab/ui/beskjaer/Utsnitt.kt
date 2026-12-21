/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.ui.beskjaer

import kotlin.math.max
import kotlin.math.roundToInt

/** Et rektangel i bildets piksler. */
data class Pikselrute(val x: Int, val y: Int, val bredde: Int, val hoyde: Int)

/**
 * Regnestykket bak beskjæringen. Rammen ([rammeB] × [rammeH]) står fast midt på skjermen,
 * og bildet ([bildeB] × [bildeH]) flyttes og zoomes under den. Bildet dekker alltid hele rammen.
 *
 * @property zoom 1 = bildet akkurat dekker rammen.
 * @property dx, dy hvor langt bildets midtpunkt er flyttet fra rammens midtpunkt, i skjermpiksler.
 */
data class Utsnitt(
    val bildeB: Int,
    val bildeH: Int,
    val rammeB: Float,
    val rammeH: Float,
    val zoom: Float = 1f,
    val dx: Float = 0f,
    val dy: Float = 0f,
) {
    /** Skala fra bildepiksler til skjermpiksler. */
    val skala: Float get() = max(rammeB / bildeB, rammeH / bildeH) * zoom

    val visningB: Float get() = bildeB * skala
    val visningH: Float get() = bildeH * skala

    /** Flytter og zoomer, og holder bildet innenfor rammen. */
    fun endre(panX: Float, panY: Float, zoomFaktor: Float): Utsnitt {
        val ny = copy(zoom = (zoom * zoomFaktor).coerceIn(1f, MAKS_ZOOM), dx = dx + panX, dy = dy + panY)
        return ny.begrens()
    }

    fun begrens(): Utsnitt {
        val maksX = ((visningB - rammeB) / 2).coerceAtLeast(0f)
        val maksY = ((visningH - rammeH) / 2).coerceAtLeast(0f)
        return copy(dx = dx.coerceIn(-maksX, maksX), dy = dy.coerceIn(-maksY, maksY))
    }

    /** Hvilken del av bildet som er innenfor rammen. */
    fun kilde(): Pikselrute {
        val s = skala
        val b = (rammeB / s).roundToInt().coerceIn(1, bildeB)
        val h = (rammeH / s).roundToInt().coerceIn(1, bildeH)
        val x = ((visningB / 2 - dx - rammeB / 2) / s).roundToInt().coerceIn(0, bildeB - b)
        val y = ((visningH / 2 - dy - rammeH / 2) / s).roundToInt().coerceIn(0, bildeH - h)
        return Pikselrute(x, y, b, h)
    }

    companion object {
        const val MAKS_ZOOM = 5f
    }
}
