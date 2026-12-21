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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.bekkenes.eab.oppdatering.OppdateringStatus
import io.github.bekkenes.eab.ui.theme.Brudd as BruddFarge
import io.github.bekkenes.eab.ui.theme.Hvile
import io.github.bekkenes.eab.ui.theme.Kjoring

/** Det oppdateringsdialogen og -kortet kan be om. */
class OppdateringHandlinger(
    val sjekk: () -> Unit,
    val lastNed: (OppdateringStatus) -> Unit,
    val installer: (OppdateringStatus.Klar) -> Unit,
    val giTillatelse: () -> Unit,
)

/**
 * «Ny versjon tilgjengelig». Viser fremdriften mens den lastes ned, og ber om tillatelse
 * til å installere første gang.
 */
@Composable
fun OppdateringDialog(
    status: OppdateringStatus,
    kanInstallere: Boolean,
    h: OppdateringHandlinger,
    onLukk: () -> Unit,
) {
    when (status) {
        is OppdateringStatus.Tilgjengelig -> AlertDialog(
            onDismissRequest = onLukk,
            icon = { Icon(Icons.Outlined.SystemUpdate, contentDescription = null) },
            title = { Text(stringResource(R.string.ny_versjon)) },
            text = {
                Text(stringResource(R.string.ny_versjon_tekst, status.info.versjonsnavn))
            },
            confirmButton = { Button(onClick = { h.lastNed(status) }) { Text(stringResource(R.string.oppdater)) } },
            dismissButton = { TextButton(onClick = onLukk) { Text(stringResource(R.string.senere)) } },
        )
        is OppdateringStatus.LasterNed -> AlertDialog(
            onDismissRequest = onLukk,
            title = { Text(stringResource(R.string.laster_ned_tittel)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val p = status.prosent
                    if (p == null) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(stringResource(R.string.versjon_x, status.info.versjonsnavn))
                    } else {
                        LinearProgressIndicator(progress = { p / 100f }, modifier = Modifier.fillMaxWidth())
                        Text(stringResource(R.string.versjon_prosent, status.info.versjonsnavn, p))
                    }
                }
            },
            confirmButton = { TextButton(onClick = onLukk) { Text(stringResource(R.string.skjul)) } },
        )
        is OppdateringStatus.Klar -> AlertDialog(
            onDismissRequest = onLukk,
            title = { Text(stringResource(if (kanInstallere) R.string.klar_installere else R.string.gi_lov_oppdatere)) },
            text = {
                Text(
                    if (kanInstallere) {
                        stringResource(R.string.klar_tekst, status.info.versjonsnavn)
                    } else {
                        stringResource(R.string.tillat_kilde_tekst)
                    },
                )
            },
            confirmButton = {
                if (kanInstallere) {
                    Button(onClick = { h.installer(status) }) { Text(stringResource(R.string.installer)) }
                } else {
                    Button(onClick = h.giTillatelse) { Text(stringResource(R.string.gi_tillatelse)) }
                }
            },
            dismissButton = { TextButton(onClick = onLukk) { Text(stringResource(R.string.senere)) } },
        )
        is OppdateringStatus.Feil -> AlertDialog(
            onDismissRequest = onLukk,
            title = { Text(stringResource(R.string.oppdatering_stoppet)) },
            text = { Text(stringResource(status.melding)) },
            confirmButton = {
                Button(onClick = { if (status.info != null) h.lastNed(status) else h.sjekk() }) { Text(stringResource(R.string.prov_igjen)) }
            },
            dismissButton = { TextButton(onClick = onLukk) { Text(stringResource(R.string.lukk)) } },
        )
        else -> Unit
    }
}

/** Kortet under Oppsett: bryter for automatisk sjekk, status og knapp. */
@Composable
fun OppdateringKort(
    status: OppdateringStatus,
    sjekkVedOppstart: Boolean,
    settSjekkVedOppstart: (Boolean) -> Unit,
    h: OppdateringHandlinger,
    onVis: () -> Unit,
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
            is OppdateringStatus.LasterNed -> Triple(
                stringResource(R.string.laster_ned),
                status.prosent?.let { stringResource(R.string.prosent, it) } ?: status.info.versjonsnavn,
                Kjoring,
            )
            is OppdateringStatus.Klar -> Triple(stringResource(R.string.klar_installere), status.info.versjonsnavn, Kjoring)
            is OppdateringStatus.Feil -> Triple(stringResource(R.string.fikk_ikke_sjekket), stringResource(status.melding), BruddFarge)
        }
        Inforad(tittel, tekst, markering = farge) {
            when (status) {
                is OppdateringStatus.Tilgjengelig, is OppdateringStatus.Klar, is OppdateringStatus.LasterNed ->
                    Button(onClick = onVis) { Text(stringResource(if (status is OppdateringStatus.Klar) R.string.installer else R.string.oppdater)) }
                OppdateringStatus.Sjekker -> Unit
                else -> FilledTonalButton(onClick = h.sjekk) { Text(stringResource(R.string.sjekk_naa)) }
            }
        }
        Text(
            stringResource(R.string.oppdatering_info),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
