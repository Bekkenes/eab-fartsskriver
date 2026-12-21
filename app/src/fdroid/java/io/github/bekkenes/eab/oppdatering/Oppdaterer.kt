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
import java.io.File

/**
 * F-Droid-versjonen oppdateres av F-Droid. Her finnes derfor ingen oppdatering inne i appen,
 * ingen nettilgang og ingen tillatelse til å installere apper.
 */
@Suppress("UNUSED_PARAMETER")
class Oppdaterer(context: Context) {
    val status: StateFlow<OppdateringStatus> = MutableStateFlow(OppdateringStatus.Ukjent)
    val aktivert: Boolean get() = false
    suspend fun sjekk() = Unit
    suspend fun lastNed(info: Versjonsinfo) = Unit
    fun kanInstallere(): Boolean = false
    fun aapneTillatelse(fra: Context) = Unit
    fun installer(fra: Context, fil: File) = Unit
}
