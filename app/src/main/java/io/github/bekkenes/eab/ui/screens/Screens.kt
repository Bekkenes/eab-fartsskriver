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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.bekkenes.eab.R

/** Aktivitetene sjåføren kan velge manuelt (v1 leser ikke sjåførkortet). */
enum class Aktivitet(val tekst: Int) {
    Kjoring(R.string.mode_kjoring),
    Arbeid(R.string.mode_arbeid),
    Disponibel(R.string.mode_disponibel),
    Pause(R.string.mode_pause),
}

@Composable
fun OversiktScreen(modifier: Modifier = Modifier) {
    // Kun skjermtilstand foreløpig. Lagring og regelmotor kobles på i steg 2–3.
    var aktiv by rememberSaveable { mutableStateOf<Aktivitet?>(null) }

    FaneSide(tittel = stringResource(R.string.tab_oversikt), modifier = modifier) {
        PlassholderKort(
            "Fartsskrivermodus",
            if (aktiv == null) "Ingen aktivitet valgt" else "Nå: " + stringResource(aktiv!!.tekst),
        ) {
            Aktivitet.entries.chunked(2).forEach { rad ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rad.forEach { a ->
                        val knappModifier = Modifier.weight(1f)
                        if (a == aktiv) {
                            Button(onClick = { aktiv = a }, modifier = knappModifier) {
                                Text(stringResource(a.tekst))
                            }
                        } else {
                            OutlinedButton(onClick = { aktiv = a }, modifier = knappModifier) {
                                Text(stringResource(a.tekst))
                            }
                        }
                    }
                }
            }
        }
        PlassholderKort("Pause-nedtelling", "Kommer i steg 3")
        PlassholderKort("Kjøretid og arbeidstid", "EU 561/2006 og FATS – kommer i steg 2–3")
        PlassholderKort("Brudd og merknader", "Inkludert artikkel 12-notat – kommer i steg 3")
    }
}

@Composable
fun LoggScreen(modifier: Modifier = Modifier) {
    FaneSide(tittel = stringResource(R.string.tab_logg), modifier = modifier) {
        PlassholderKort("Tidslinje siste 24 timer", "Kommer i steg 3")
        PlassholderKort("Historikk 28 dager", "Kommer i steg 3")
    }
}

@Composable
fun ReglerScreen(modifier: Modifier = Modifier) {
    FaneSide(tittel = stringResource(R.string.tab_regler), modifier = modifier) {
        PlassholderKort("EU 561/2006", "Kjøre- og hviletid – kommer i steg 3")
        PlassholderKort("FATS", "Arbeidstid for sjåfører – kommer i steg 3")
    }
}

@Composable
fun OppsettScreen(modifier: Modifier = Modifier) {
    FaneSide(tittel = stringResource(R.string.tab_oppsett), modifier = modifier) {
        PlassholderKort("Firma og sjåfør", "Kommer i steg 3")
        PlassholderKort("Bilder og varsler", "Kommer i steg 3")
        PlassholderKort(
            "Om appen",
            stringResource(R.string.app_full_name) +
                ". Gratis og åpen kildekode (GPLv3). Ingen reklame eller sporing; alle data lagres kun på telefonen.",
        )
    }
}

@Composable
private fun FaneSide(
    tittel: String,
    modifier: Modifier = Modifier,
    innhold: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(tittel, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        innhold()
    }
}

@Composable
private fun PlassholderKort(
    tittel: String,
    tekst: String,
    innhold: @Composable ColumnScope.() -> Unit = {},
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tittel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                tekst,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            innhold()
        }
    }
}
