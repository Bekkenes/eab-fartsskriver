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
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import io.github.bekkenes.eab.regelmotor.Regelverk

private data class Regelpunkt(@StringRes val overskrift: Int, @StringRes val tekst: Int)

/** Et regelkort. Tekstene ligger i strings.xml (regel_*), slik at de kan oversettes. */
private data class Regelkort(
    @StringRes val tittel: Int,
    @StringRes val merke: Int,
    @StringRes val sokeord: Int,
    val punkter: List<Regelpunkt>,
)

private val Regelkortene = listOf(
    Regelkort(
        R.string.regel_kjoretid_tittel, R.string.regel_kjoretid_merke, R.string.regel_kjoretid_sokeord,
        listOf(
            Regelpunkt(R.string.regel_kjoretid_1_overskrift, R.string.regel_kjoretid_1_tekst),
            Regelpunkt(R.string.regel_kjoretid_2_overskrift, R.string.regel_kjoretid_2_tekst),
            Regelpunkt(R.string.regel_kjoretid_3_overskrift, R.string.regel_kjoretid_3_tekst),
            Regelpunkt(R.string.regel_kjoretid_4_overskrift, R.string.regel_kjoretid_4_tekst),
        ),
    ),
    Regelkort(
        R.string.regel_pauser_tittel, R.string.regel_pauser_merke, R.string.regel_pauser_sokeord,
        listOf(
            Regelpunkt(R.string.regel_pauser_1_overskrift, R.string.regel_pauser_1_tekst),
            Regelpunkt(R.string.regel_pauser_2_overskrift, R.string.regel_pauser_2_tekst),
            Regelpunkt(R.string.regel_pauser_3_overskrift, R.string.regel_pauser_3_tekst),
        ),
    ),
    Regelkort(
        R.string.regel_dognhvile_tittel, R.string.regel_dognhvile_merke, R.string.regel_dognhvile_sokeord,
        listOf(
            Regelpunkt(R.string.regel_dognhvile_1_overskrift, R.string.regel_dognhvile_1_tekst),
            Regelpunkt(R.string.regel_dognhvile_2_overskrift, R.string.regel_dognhvile_2_tekst),
            Regelpunkt(R.string.regel_dognhvile_3_overskrift, R.string.regel_dognhvile_3_tekst),
        ),
    ),
    Regelkort(
        R.string.regel_ukehvile_tittel, R.string.regel_ukehvile_merke, R.string.regel_ukehvile_sokeord,
        listOf(
            Regelpunkt(R.string.regel_ukehvile_1_overskrift, R.string.regel_ukehvile_1_tekst),
            Regelpunkt(R.string.regel_ukehvile_2_overskrift, R.string.regel_ukehvile_2_tekst),
            Regelpunkt(R.string.regel_ukehvile_3_overskrift, R.string.regel_ukehvile_3_tekst),
            Regelpunkt(R.string.regel_ukehvile_4_overskrift, R.string.regel_ukehvile_4_tekst),
            Regelpunkt(R.string.regel_ukehvile_5_overskrift, R.string.regel_ukehvile_5_tekst),
            Regelpunkt(R.string.regel_ukehvile_6_overskrift, R.string.regel_ukehvile_6_tekst),
            Regelpunkt(R.string.regel_ukehvile_7_overskrift, R.string.regel_ukehvile_7_tekst),
            Regelpunkt(R.string.regel_ukehvile_8_overskrift, R.string.regel_ukehvile_8_tekst),
        ),
    ),
    Regelkort(
        R.string.regel_fats_tittel, R.string.regel_fats_merke, R.string.regel_fats_sokeord,
        listOf(
            Regelpunkt(R.string.regel_fats_1_overskrift, R.string.regel_fats_1_tekst),
            Regelpunkt(R.string.regel_fats_2_overskrift, R.string.regel_fats_2_tekst),
            Regelpunkt(R.string.regel_fats_3_overskrift, R.string.regel_fats_3_tekst),
            Regelpunkt(R.string.regel_fats_4_overskrift, R.string.regel_fats_4_tekst),
            Regelpunkt(R.string.regel_fats_5_overskrift, R.string.regel_fats_5_tekst),
        ),
    ),
    Regelkort(
        R.string.regel_unntak_tittel, R.string.regel_unntak_merke, R.string.regel_unntak_sokeord,
        listOf(
            Regelpunkt(R.string.regel_unntak_1_overskrift, R.string.regel_unntak_1_tekst),
            Regelpunkt(R.string.regel_unntak_2_overskrift, R.string.regel_unntak_2_tekst),
        ),
    ),
    Regelkort(
        R.string.regel_om_tittel, R.string.regel_om_merke, R.string.regel_om_sokeord,
        listOf(
            Regelpunkt(R.string.regel_om_1_overskrift, R.string.regel_om_1_tekst),
            Regelpunkt(R.string.regel_om_2_overskrift, R.string.regel_om_2_tekst),
        ),
    ),
)

/** Regelkortet med ferdige tekster på appens språk. */
private data class VistRegelkort(val tittel: String, val merke: String, val sokeord: String, val punkter: List<Pair<String, String>>)

@Composable
fun ReglerScreen(modifier: Modifier = Modifier) {
    var sok by rememberSaveable { mutableStateOf("") }
    val q = sok.trim().lowercase()
    val alle = Regelkortene.map { k ->
        VistRegelkort(
            stringResource(k.tittel),
            stringResource(k.merke),
            stringResource(k.sokeord),
            k.punkter.map { stringResource(it.overskrift) to stringResource(it.tekst) },
        )
    }
    val treff = alle.filter { k ->
        q.isEmpty() || k.tittel.lowercase().contains(q) || k.merke.lowercase().contains(q) || k.sokeord.contains(q) ||
            k.punkter.any { (o, t) -> o.lowercase().contains(q) || t.lowercase().contains(q) }
    }
    FaneSide(modifier, stringResource(R.string.regelverk), stringResource(R.string.regelverk_undertittel)) {
        OutlinedTextField(
            value = sok,
            onValueChange = { sok = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(50),
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            placeholder = { Text(stringResource(R.string.sok_regler)) },
        )
        if (treff.isEmpty()) {
            Text(stringResource(R.string.ingen_regler, sok), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        treff.forEachIndexed { i, k -> RegelkortVisning(k, startApen = i == 0 || q.isNotEmpty()) }
        Kilder()
    }
}

@Composable
private fun RegelkortVisning(k: VistRegelkort, startApen: Boolean) {
    var apen by rememberSaveable(k.tittel, startApen) { mutableStateOf(startApen) }
    Kort(Modifier.clickable { apen = !apen }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(k.tittel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(k.merke, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            Icon(if (apen) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = stringResource(if (apen) R.string.lukk else R.string.aapne))
        }
        AnimatedVisibility(apen) {
            Column {
                k.punkter.forEach { (overskrift, tekst) ->
                    Text(
                        buildAnnotatedString {
                            append("• ")
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("$overskrift: ") }
                            append(tekst)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun Kilder() {
    val uri = LocalUriHandler.current
    Kort {
        Text(stringResource(R.string.regelverk_versjon, Regelverk.VERSJON), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(
            stringResource(R.string.kilder_info, "${Regelverk.kontrollertPer.kort()} ${Regelverk.kontrollertPer.year}"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Regelverk.kilder.forEach { k ->
            Column(Modifier.clickable { uri.openUri(k.url) }) {
                Text(k.kortnavn, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(
                        when (k) {
                            Regelverk.EU_561 -> R.string.kilde_561
                            Regelverk.EU_2016_403 -> R.string.kilde_403
                            else -> R.string.kilde_fats
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.Underline),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
