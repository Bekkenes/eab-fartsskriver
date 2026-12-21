/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.oppdatering

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * F-Droid-versjonen oppdateres av F-Droid. Her finnes derfor ingen oppdatering inne i appen,
 * og ingen nettilgang.
 */
@Suppress("UNUSED_PARAMETER")
class Oppdaterer(context: Context) {
    val status: StateFlow<OppdateringStatus> = MutableStateFlow(OppdateringStatus.Ukjent)
    val aktivert: Boolean get() = false
    suspend fun sjekk() = Unit
    fun lastNed(fra: Context, info: Versjonsinfo) = Unit
}
