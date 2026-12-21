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
import java.io.File

/** Hvor langt oppdateringen har kommet. */
sealed interface OppdateringStatus {
    /** Ikke sjekket ennå. */
    data object Ukjent : OppdateringStatus

    data object Sjekker : OppdateringStatus

    /** Appen er den nyeste versjonen. */
    data object Nyeste : OppdateringStatus

    data class Tilgjengelig(val info: Versjonsinfo) : OppdateringStatus

    /** [prosent] er `null` når størrelsen er ukjent. */
    data class LasterNed(val info: Versjonsinfo, val prosent: Int?) : OppdateringStatus

    /** APK-en er lastet ned, sjekksummen stemmer, og den er klar til å installeres. */
    data class Klar(val info: Versjonsinfo, val fil: File) : OppdateringStatus

    /** [info] er satt når feilen kom under nedlastingen, slik at sjåføren kan prøve igjen. */
    data class Feil(@StringRes val melding: Int, val info: Versjonsinfo? = null) : OppdateringStatus
}
