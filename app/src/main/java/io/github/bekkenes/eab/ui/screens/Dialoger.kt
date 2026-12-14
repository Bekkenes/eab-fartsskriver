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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.bekkenes.eab.regelmotor.Aktivitet
import io.github.bekkenes.eab.regelmotor.AktivitetType
import io.github.bekkenes.eab.regelmotor.Brudd
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

private val Art12Aarsaker = listOf(
    "Manglende egnet parkeringsplass",
    "Trafikkulykke / stengt vei",
    "Ekstremvær / kolonnekjøring",
    "Forsinket ferge / tog",
    "Annet",
)

/**
 * Artikkel 12-merknad (EU 561/2006): sjåføren kan avvike fra reglene for å nå et egnet stoppested,
 * og må skrive ned årsaken. Merknaden lagres på aktiviteten bruddet gjelder, og vises sammen med bruddet.
 */
@Composable
fun Art12Dialog(
    brudd: List<Brudd>,
    sone: ZoneId,
    onLagre: (tekst: String, brudd: Brudd?) -> Unit,
    onAvbryt: () -> Unit,
) {
    var aarsak by rememberSaveable { mutableIntStateOf(0) }
    var notat by rememberSaveable { mutableStateOf("") }
    // -1 = nåværende aktivitet, ellers indeks i [brudd].
    var gjelder by rememberSaveable { mutableIntStateOf(if (brudd.isEmpty()) -1 else 0) }

    AlertDialog(
        onDismissRequest = onAvbryt,
        title = { Text("Ny artikkel 12-merknad") },
        text = {
            Column(
                Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Dokumenter unntak ved uforutsette hendelser (for eksempel full rasteplass, ulykke eller vær) " +
                        "for å nå et egnet stoppested. Skriv også årsaken på utskriften fra fartsskriveren.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text("Årsak", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Art12Aarsaker.forEachIndexed { i, tekst -> Valg(tekst, aarsak == i) { aarsak = i } }
                OutlinedTextField(
                    value = notat,
                    onValueChange = { notat = it },
                    label = { Text("Tilleggsnotat (valgfritt)") },
                    placeholder = { Text("F.eks. E39 rasteplass full kl. 13:40, kjørte 10 min videre til neste.") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
                Text("Gjelder", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                brudd.take(5).forEachIndexed { i, b ->
                    Valg("${b.til.atZone(sone).toLocalDate().kort()} • ${b.beskrivelse}", gjelder == i) { gjelder = i }
                }
                Valg("Det jeg gjør nå", gjelder == -1) { gjelder = -1 }
            }
        },
        confirmButton = {
            Button(onClick = {
                val tekst = "Art. 12: ${Art12Aarsaker[aarsak]}" + notat.trim().let { if (it.isEmpty()) "" else ". $it" }
                onLagre(tekst, brudd.getOrNull(gjelder))
            }) { Text("Lagre i logg") }
        },
        dismissButton = { TextButton(onClick = onAvbryt) { Text("Avbryt") } },
    )
}

@Composable
private fun Valg(tekst: String, valgt: Boolean, onVelg: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = valgt, onClick = onVelg, role = Role.RadioButton),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = valgt, onClick = null)
        Text(tekst, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

/** «Bilen har stått stille. Jobber du, eller har du pause?» (Automatisk med GPS). */
@Composable
fun GpsSporsmalDialog(stoppetFra: Instant, sone: ZoneId, onSvar: (AktivitetType) -> Unit, onSenere: () -> Unit) {
    AlertDialog(
        onDismissRequest = onSenere,
        title = { Text("Bilen har stått stille") },
        text = {
            Text(
                "Bilen har stått stille siden kl. ${stoppetFra.klokke(sone)}. Jobber du, eller har du pause? " +
                    "Svaret registreres fra kl. ${stoppetFra.klokke(sone)}.",
            )
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onSenere) { Text("Senere") }
                Button(onClick = { onSvar(AktivitetType.ARBEID) }) { Text("Arbeid") }
                Button(onClick = { onSvar(AktivitetType.HVILE) }) { Text("Pause") }
            }
        },
    )
}

/** Endre starttid eller slette en registrert aktivitet (Logg-fanen). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EndreAktivitetDialog(
    aktivitet: Aktivitet,
    sone: ZoneId,
    onNyStart: (Instant) -> Unit,
    onSlett: () -> Unit,
    onLukk: () -> Unit,
) {
    val start = aktivitet.start.atZone(sone)
    var velgTid by remember { mutableStateOf(false) }
    var bekreftSlett by remember { mutableStateOf(false) }
    val tidState = rememberTimePickerState(initialHour = start.hour, initialMinute = start.minute, is24Hour = true)

    when {
        velgTid -> AlertDialog(
            onDismissRequest = { velgTid = false },
            title = { Text("Ny starttid for ${aktivitet.type.navn.lowercase()}") },
            text = { TimePicker(state = tidState) },
            confirmButton = {
                Button(onClick = {
                    val ny = start.with(LocalTime.of(tidState.hour, tidState.minute)).toInstant()
                    onNyStart(ny)
                }) { Text("Lagre") }
            },
            dismissButton = { TextButton(onClick = { velgTid = false }) { Text("Avbryt") } },
        )
        bekreftSlett -> AlertDialog(
            onDismissRequest = { bekreftSlett = false },
            title = { Text("Slette aktiviteten?") },
            text = { Text("Aktiviteten før blir forlenget over denne tiden.") },
            confirmButton = { Button(onClick = onSlett) { Text("Slett") } },
            dismissButton = { TextButton(onClick = { bekreftSlett = false }) { Text("Avbryt") } },
        )
        else -> AlertDialog(
            onDismissRequest = onLukk,
            title = { Text(aktivitet.type.navn) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Startet ${start.toLocalDate().kort()} kl. ${aktivitet.start.klokke(sone)}")
                    aktivitet.slutt?.let { Text("Sluttet kl. ${it.klokke(sone)}") }
                    aktivitet.merknad?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
                    Text(
                        "Glemte du å trykke? Juster starttiden. Aktiviteten før slutter da på det nye tidspunktet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = { Button(onClick = { velgTid = true }) { Text("Endre starttid") } },
            dismissButton = {
                Row {
                    TextButton(onClick = { bekreftSlett = true }) { Text("Slett") }
                    TextButton(onClick = onLukk) { Text("Lukk") }
                }
            },
        )
    }
}
