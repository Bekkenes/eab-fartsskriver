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
import androidx.compose.ui.platform.LocalContext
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
    R.string.art12_parkering,
    R.string.art12_ulykke,
    R.string.art12_vaer,
    R.string.art12_ferge,
    R.string.art12_annet,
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
        title = { Text(stringResource(R.string.art12_tittel)) },
        text = {
            Column(
                Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.art12_info),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(stringResource(R.string.aarsak), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Art12Aarsaker.forEachIndexed { i, tekst -> Valg(stringResource(tekst), aarsak == i) { aarsak = i } }
                OutlinedTextField(
                    value = notat,
                    onValueChange = { notat = it },
                    label = { Text(stringResource(R.string.tilleggsnotat)) },
                    placeholder = { Text(stringResource(R.string.tilleggsnotat_eks)) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
                Text(stringResource(R.string.gjelder), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                brudd.take(5).forEachIndexed { i, b ->
                    Valg("${b.til.atZone(sone).toLocalDate().kort()} • ${b.tekst()}", gjelder == i) { gjelder = i }
                }
                Valg(stringResource(R.string.det_jeg_gjor_naa), gjelder == -1) { gjelder = -1 }
            }
        },
        confirmButton = {
            val res = LocalContext.current.resources
            Button(onClick = {
                val tekst = res.getString(R.string.art12_merknad, res.getString(Art12Aarsaker[aarsak])) +
                    notat.trim().let { if (it.isEmpty()) "" else ". $it" }
                onLagre(tekst, brudd.getOrNull(gjelder))
            }) { Text(stringResource(R.string.lagre_i_logg)) }
        },
        dismissButton = { TextButton(onClick = onAvbryt) { Text(stringResource(R.string.avbryt)) } },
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
        title = { Text(stringResource(R.string.gps_stille_tittel)) },
        text = {
            Text(stringResource(R.string.gps_stille_tekst, stoppetFra.klokke(sone)))
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onSenere) { Text(stringResource(R.string.senere)) }
                Button(onClick = { onSvar(AktivitetType.ARBEID) }) { Text(AktivitetType.ARBEID.kortnavn()) }
                Button(onClick = { onSvar(AktivitetType.HVILE) }) { Text(AktivitetType.HVILE.kortnavn()) }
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
            title = { Text(stringResource(R.string.ny_starttid, aktivitet.type.navn().lowercase(Format.locale))) },
            text = { TimePicker(state = tidState) },
            confirmButton = {
                Button(onClick = {
                    val ny = start.with(LocalTime.of(tidState.hour, tidState.minute)).toInstant()
                    onNyStart(ny)
                }) { Text(stringResource(R.string.lagre)) }
            },
            dismissButton = { TextButton(onClick = { velgTid = false }) { Text(stringResource(R.string.avbryt)) } },
        )
        bekreftSlett -> AlertDialog(
            onDismissRequest = { bekreftSlett = false },
            title = { Text(stringResource(R.string.slette_tittel)) },
            text = { Text(stringResource(R.string.slette_tekst)) },
            confirmButton = { Button(onClick = onSlett) { Text(stringResource(R.string.slett)) } },
            dismissButton = { TextButton(onClick = { bekreftSlett = false }) { Text(stringResource(R.string.avbryt)) } },
        )
        else -> AlertDialog(
            onDismissRequest = onLukk,
            title = { Text(aktivitet.type.navn()) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.startet, start.toLocalDate().kort(), aktivitet.start.klokke(sone)))
                    aktivitet.slutt?.let { Text(stringResource(R.string.sluttet_kl, it.klokke(sone))) }
                    aktivitet.merknad?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
                    Text(
                        stringResource(R.string.glemte_trykke),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = { Button(onClick = { velgTid = true }) { Text(stringResource(R.string.endre_starttid)) } },
            dismissButton = {
                Row {
                    TextButton(onClick = { bekreftSlett = true }) { Text(stringResource(R.string.slett)) }
                    TextButton(onClick = onLukk) { Text(stringResource(R.string.lukk)) }
                }
            },
        )
    }
}
