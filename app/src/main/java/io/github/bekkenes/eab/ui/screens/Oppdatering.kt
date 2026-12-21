/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.ui.screens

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
            title = { Text("Ny versjon tilgjengelig") },
            text = {
                Text(
                    "Versjon ${status.info.versjonsnavn} er klar. Loggen og innstillingene dine beholdes når du oppdaterer.",
                )
            },
            confirmButton = { Button(onClick = { h.lastNed(status) }) { Text("Oppdater") } },
            dismissButton = { TextButton(onClick = onLukk) { Text("Senere") } },
        )
        is OppdateringStatus.LasterNed -> AlertDialog(
            onDismissRequest = onLukk,
            title = { Text("Laster ned oppdatering") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val p = status.prosent
                    if (p == null) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text("Versjon ${status.info.versjonsnavn}")
                    } else {
                        LinearProgressIndicator(progress = { p / 100f }, modifier = Modifier.fillMaxWidth())
                        Text("Versjon ${status.info.versjonsnavn} · $p %")
                    }
                }
            },
            confirmButton = { TextButton(onClick = onLukk) { Text("Skjul") } },
        )
        is OppdateringStatus.Klar -> AlertDialog(
            onDismissRequest = onLukk,
            title = { Text(if (kanInstallere) "Klar til å installere" else "Gi lov til å oppdatere") },
            text = {
                Text(
                    if (kanInstallere) {
                        "Versjon ${status.info.versjonsnavn} er lastet ned. Android spør om du vil oppdatere appen."
                    } else {
                        "Første gang må du gi appen lov til å installere oppdateringer. Slå på «Tillat fra denne kilden», " +
                            "og gå tilbake hit."
                    },
                )
            },
            confirmButton = {
                if (kanInstallere) {
                    Button(onClick = { h.installer(status) }) { Text("Installer") }
                } else {
                    Button(onClick = h.giTillatelse) { Text("Gi tillatelse") }
                }
            },
            dismissButton = { TextButton(onClick = onLukk) { Text("Senere") } },
        )
        is OppdateringStatus.Feil -> AlertDialog(
            onDismissRequest = onLukk,
            title = { Text("Oppdateringen stoppet") },
            text = { Text(status.melding) },
            confirmButton = {
                Button(onClick = { if (status.info != null) h.lastNed(status) else h.sjekk() }) { Text("Prøv igjen") }
            },
            dismissButton = { TextButton(onClick = onLukk) { Text("Lukk") } },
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
        KortTopp("Oppdateringer", Icons.Outlined.SystemUpdate, Kjoring)
        Bryter(
            "Se etter ny versjon",
            "Sjekker GitHub når appen starter. Ingen data om deg sendes med.",
            sjekkVedOppstart,
            settSjekkVedOppstart,
        )
        val (tittel, tekst, farge) = when (status) {
            OppdateringStatus.Ukjent -> Triple("Ikke sjekket ennå", null, null)
            OppdateringStatus.Sjekker -> Triple("Ser etter oppdatering …", null, null)
            OppdateringStatus.Nyeste -> Triple("Du har nyeste versjon", null, Hvile)
            is OppdateringStatus.Tilgjengelig -> Triple("Ny versjon tilgjengelig", status.info.versjonsnavn, Kjoring)
            is OppdateringStatus.LasterNed -> Triple(
                "Laster ned …",
                status.prosent?.let { "$it %" } ?: status.info.versjonsnavn,
                Kjoring,
            )
            is OppdateringStatus.Klar -> Triple("Klar til å installere", status.info.versjonsnavn, Kjoring)
            is OppdateringStatus.Feil -> Triple("Fikk ikke sjekket", status.melding, BruddFarge)
        }
        Inforad(tittel, tekst, markering = farge) {
            when (status) {
                is OppdateringStatus.Tilgjengelig, is OppdateringStatus.Klar, is OppdateringStatus.LasterNed ->
                    Button(onClick = onVis) { Text(if (status is OppdateringStatus.Klar) "Installer" else "Oppdater") }
                OppdateringStatus.Sjekker -> Unit
                else -> FilledTonalButton(onClick = h.sjekk) { Text("Sjekk nå") }
            }
        }
        Text(
            "Oppdateringen lastes ned fra appens side på GitHub og sjekkes før den installeres. Android spør alltid før appen oppdateres.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
