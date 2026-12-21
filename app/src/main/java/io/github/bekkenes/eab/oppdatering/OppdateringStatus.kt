/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.oppdatering

import androidx.annotation.StringRes

/** Hvor langt oppdateringen har kommet. */
sealed interface OppdateringStatus {
    /** Ikke sjekket ennå. */
    data object Ukjent : OppdateringStatus

    data object Sjekker : OppdateringStatus

    /** Appen er den nyeste versjonen. */
    data object Nyeste : OppdateringStatus

    data class Tilgjengelig(val info: Versjonsinfo) : OppdateringStatus

    data class Feil(@StringRes val melding: Int) : OppdateringStatus
}
