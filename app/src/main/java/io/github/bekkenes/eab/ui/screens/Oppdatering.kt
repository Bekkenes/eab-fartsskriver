/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.ui.screens

import io.github.bekkenes.eab.R
import androidx.compose.ui.res.stringResource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import io.github.bekkenes.eab.oppdatering.OppdateringStatus
import io.github.bekkenes.eab.oppdatering.Versjonsinfo
import io.github.bekkenes.eab.ui.theme.Brudd as BruddFarge
import io.github.bekkenes.eab.ui.theme.Hvile
import io.github.bekkenes.eab.ui.theme.Kjoring

/** «Ny versjon tilgjengelig». «Oppdater» åpner nedlastingen i nettleseren. */
@Composable
fun OppdateringDialog(info: Versjonsinfo, onOppdater: () -> Unit, onLukk: () -> Unit) {
    AlertDialog(
        onDismissRequest = onLukk,
        icon = { Icon(Icons.Outlined.SystemUpdate, contentDescription = null) },
        title = { Text(stringResource(R.string.ny_versjon)) },
        text = {
            Text(stringResource(R.string.ny_versjon_tekst, info.versjonsnavn))
        },
        confirmButton = { Button(onClick = onOppdater) { Text(stringResource(R.string.oppdater)) } },
        dismissButton = { TextButton(onClick = onLukk) { Text(stringResource(R.string.senere)) } },
    )
}

/** Kortet under Oppsett: bryter for automatisk sjekk, status og knapp. */
@Composable
fun OppdateringKort(
    status: OppdateringStatus,
    sjekkVedOppstart: Boolean,
    settSjekkVedOppstart: (Boolean) -> Unit,
    onSjekk: () -> Unit,
    onOppdater: (Versjonsinfo) -> Unit,
) {
    Kort {
        KortTopp(stringResource(R.string.oppdateringer), Icons.Outlined.SystemUpdate, Kjoring)
        Bryter(
            stringResource(R.string.se_etter_ny),
            stringResource(R.string.se_etter_ny_tekst),
            sjekkVedOppstart,
            settSjekkVedOppstart,
        )
        val (tittel, tekst, farge) = when (status) {
            OppdateringStatus.Ukjent -> Triple(stringResource(R.string.ikke_sjekket), null, null)
            OppdateringStatus.Sjekker -> Triple(stringResource(R.string.ser_etter), null, null)
            OppdateringStatus.Nyeste -> Triple(stringResource(R.string.nyeste), null, Hvile)
            is OppdateringStatus.Tilgjengelig -> Triple(stringResource(R.string.ny_versjon), status.info.versjonsnavn, Kjoring)
            is OppdateringStatus.Feil -> Triple(stringResource(R.string.fikk_ikke_sjekket), stringResource(status.melding), BruddFarge)
        }
        Inforad(tittel, tekst, markering = farge) {
            when (status) {
                is OppdateringStatus.Tilgjengelig -> Button(onClick = { onOppdater(status.info) }) { Text(stringResource(R.string.oppdater)) }
                OppdateringStatus.Sjekker -> Unit
                else -> FilledTonalButton(onClick = onSjekk) { Text(stringResource(R.string.sjekk_naa)) }
            }
        }
        Text(
            stringResource(R.string.oppdatering_info),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
