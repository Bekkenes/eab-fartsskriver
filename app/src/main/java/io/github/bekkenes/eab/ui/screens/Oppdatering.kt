/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.ui.screens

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
        title = { Text("Ny versjon tilgjengelig") },
        text = {
            Text(
                "Versjon ${info.versjonsnavn} er klar. Trykk «Oppdater» for å laste den ned i nettleseren, " +
                    "og åpne filen når den er lastet ned. Loggen og innstillingene dine beholdes.",
            )
        },
        confirmButton = { Button(onClick = onOppdater) { Text("Oppdater") } },
        dismissButton = { TextButton(onClick = onLukk) { Text("Senere") } },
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
            is OppdateringStatus.Feil -> Triple("Fikk ikke sjekket", status.melding, BruddFarge)
        }
        Inforad(tittel, tekst, markering = farge) {
            when (status) {
                is OppdateringStatus.Tilgjengelig -> Button(onClick = { onOppdater(status.info) }) { Text("Oppdater") }
                OppdateringStatus.Sjekker -> Unit
                else -> FilledTonalButton(onClick = onSjekk) { Text("Sjekk nå") }
            }
        }
        Text(
            "Den nye versjonen lastes ned fra appens side på GitHub i nettleseren, som første gang. Android spør alltid før appen oppdateres.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
