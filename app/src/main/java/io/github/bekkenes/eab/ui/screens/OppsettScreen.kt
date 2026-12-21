/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.ui.screens

import androidx.compose.material.icons.outlined.Work
import io.github.bekkenes.eab.R
import androidx.compose.ui.res.stringResource
import android.app.Activity
import io.github.bekkenes.eab.sprak.Sprak
import androidx.compose.material.icons.outlined.Language
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.RadioButton
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.padding
import io.github.bekkenes.eab.ui.theme.Disponibel
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.bekkenes.eab.data.Bildetype
import io.github.bekkenes.eab.data.Oppsett
import io.github.bekkenes.eab.gps.GpsTilstand
import io.github.bekkenes.eab.regelmotor.Regelverk
import io.github.bekkenes.eab.ui.theme.Brudd as BruddFarge
import io.github.bekkenes.eab.ui.theme.Hvile
import io.github.bekkenes.eab.ui.theme.Kjoring
import io.github.bekkenes.eab.varsel.Varsler

class OppsettHandlinger(
    val settFirma: (String) -> Unit,
    val settSjafor: (String) -> Unit,
    val settForhaandsvarsel: (Boolean) -> Unit,
    val settAutoGps: (Boolean) -> Unit,
    val settFats: (Boolean) -> Unit,
    val velgBilde: (Bildetype, Uri) -> Unit,
    val fjernBilder: () -> Unit,
)

@Composable
fun OppsettScreen(
    oppsett: Oppsett,
    h: OppsettHandlinger,
    modifier: Modifier = Modifier,
    /** Kort som vises over «Om appen», for eksempel oppdateringer. */
    ekstra: @Composable ColumnScope.() -> Unit = {},
) {
    val context = LocalContext.current
    FaneSide(modifier, stringResource(R.string.oppsett_tittel), stringResource(R.string.oppsett_undertittel)) {
        // Firma og sjåfør
        Kort {
            KortTopp(stringResource(R.string.firma_sjafor), Icons.Outlined.Person, Kjoring)
            // Lokal tekst, slik at markøren ikke hopper mens lagringen skjer i bakgrunnen.
            var firma by remember { mutableStateOf(oppsett.firma) }
            var sjafor by remember { mutableStateOf(oppsett.sjafor) }
            OutlinedTextField(
                value = firma,
                onValueChange = { firma = it; h.settFirma(it) },
                label = { Text(stringResource(R.string.firmanavn)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = sjafor,
                onValueChange = { sjafor = it; h.settSjafor(it) },
                label = { Text(stringResource(R.string.sjafornavn)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Bilder
        Kort {
            KortTopp(stringResource(R.string.bilder_forsiden), Icons.Outlined.Image, Kjoring) {
                TextButton(onClick = h.fjernBilder) { Text(stringResource(R.string.tilbakestill)) }
            }
            Bildevalg(stringResource(R.string.firmabanner), stringResource(R.string.firmabanner_tekst), Bildetype.Banner, h)
            Bildevalg(stringResource(R.string.firmalogo), stringResource(R.string.firmalogo_tekst), Bildetype.Logo, h)
            Bildevalg(stringResource(R.string.profilbilde), stringResource(R.string.profilbilde_tekst), Bildetype.Avatar, h)
            Text(
                stringResource(R.string.bilder_info),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Varsler
        Kort {
            KortTopp(stringResource(R.string.varsler), Icons.Outlined.Notifications, Hvile)
            var harVarseltillatelse by remember { mutableStateOf(Varsler.harTillatelse(context)) }
            val varselTillatelse = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
                harVarseltillatelse = ok
                h.settForhaandsvarsel(ok)
            }
            Bryter(
                stringResource(R.string.forhandsvarsel),
                stringResource(R.string.forhandsvarsel_tekst),
                oppsett.forhaandsvarsel && harVarseltillatelse,
            ) { paa ->
                if (paa && !Varsler.harTillatelse(context) && Build.VERSION.SDK_INT >= 33) {
                    varselTillatelse.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    h.settForhaandsvarsel(paa)
                }
            }
            if (oppsett.forhaandsvarsel && !Varsler.kanVarslePresist(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Inforad(stringResource(R.string.presis_tittel), stringResource(R.string.presis_tekst)) {
                    TextButton(onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName)),
                        )
                    }) { Text(stringResource(R.string.tillat)) }
                }
            }
        }

        // Automatisk med GPS
        Kort {
            KortTopp(stringResource(R.string.auto_gps), Icons.Outlined.LocationOn, Kjoring)
            val gpsAktiv by GpsTilstand.aktiv.collectAsState()
            var melding by remember { mutableStateOf<Int?>(null) }
            val gpsTillatelse = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { svar ->
                val posisjon = svar[Manifest.permission.ACCESS_FINE_LOCATION] == true
                if (posisjon) {
                    melding = null
                    h.settAutoGps(true)
                } else {
                    melding = R.string.gps_trenger_posisjon
                    h.settAutoGps(false)
                }
            }
            Bryter(
                stringResource(R.string.registrer_auto),
                stringResource(R.string.registrer_auto_tekst),
                oppsett.autoGps,
            ) { paa ->
                if (paa && !GpsTilstand.harTillatelse(context)) {
                    val tillatelser = buildList {
                        add(Manifest.permission.ACCESS_FINE_LOCATION)
                        add(Manifest.permission.ACCESS_COARSE_LOCATION)
                        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    gpsTillatelse.launch(tillatelser.toTypedArray())
                } else {
                    h.settAutoGps(paa)
                }
            }
            Text(
                stringResource(R.string.gps_info),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (oppsett.autoGps) {
                Text(
                    stringResource(if (gpsAktiv) R.string.gps_status_folger else R.string.gps_status_starter),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (gpsAktiv) Hvile else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            melding?.let { Text(stringResource(it), style = MaterialTheme.typography.labelMedium, color = BruddFarge) }
        }

        // Norsk arbeidstid (FATS)
        Kort {
            KortTopp(stringResource(R.string.fats_tittel), Icons.Outlined.Work, Disponibel)
            Bryter(stringResource(R.string.fats_bryter), stringResource(R.string.fats_tekst), oppsett.fats, h.settFats)
        }

        Sprakkort()

        ekstra()

        // Om appen
        Kort {
            KortTopp(stringResource(R.string.om_appen), Icons.Outlined.Favorite, Hvile)
            val versjon = try {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName
            } catch (e: Exception) {
                null
            }
            Text(
                versjon?.let { stringResource(R.string.app_versjon, stringResource(R.string.app_full_name), it) }
                    ?: stringResource(R.string.app_full_name),
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
            )
            Text(
                stringResource(R.string.om_gratis),
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                stringResource(R.string.om_minne),
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                stringResource(R.string.om_regelverk, Regelverk.VERSJON),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Bildevalg(tittel: String, tekst: String, type: Bildetype, h: OppsettHandlinger) {
    val velger = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) h.velgBilde(type, uri)
    }
    Inforad(tittel, tekst) {
        FilledTonalButton(onClick = {
            velger.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }) { Text(stringResource(R.string.last_opp)) }
    }
}

/** Språkvalg: som telefonen, eller et av språkene appen er oversatt til. */
@Composable
private fun Sprakkort() {
    val context = LocalContext.current
    val aktivitet = context as? Activity
    val valgt = remember { Sprak.valgt(context) }
    Kort {
        KortTopp(stringResource(R.string.sprak), Icons.Outlined.Language, Disponibel)
        val valg = listOf<Pair<String?, String>>(null to stringResource(R.string.sprak_telefon)) +
            Sprak.Stottede.map { it.kode to stringResource(it.navn) }
        valg.forEach { (kode, navn) ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .selectable(
                        selected = kode == valgt,
                        onClick = { if (kode != valgt && aktivitet != null) Sprak.velg(aktivitet, kode) },
                        role = Role.RadioButton,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = kode == valgt, onClick = null)
                Text(navn, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 8.dp))
            }
        }
        Text(
            stringResource(R.string.sprak_info),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun Bryter(tittel: String, tekst: String, paa: Boolean, onEndre: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(tittel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(tekst, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = paa, onCheckedChange = onEndre)
    }
}
