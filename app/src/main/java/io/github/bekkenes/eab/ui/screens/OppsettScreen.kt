/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.ui.screens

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
    FaneSide(modifier, "Oppsett og profil", "Tilpass forsiden, varsler og automatikk") {
        // Firma og sjåfør
        Kort {
            KortTopp("Firma og sjåfør", Icons.Outlined.Person, Kjoring)
            // Lokal tekst, slik at markøren ikke hopper mens lagringen skjer i bakgrunnen.
            var firma by remember { mutableStateOf(oppsett.firma) }
            var sjafor by remember { mutableStateOf(oppsett.sjafor) }
            OutlinedTextField(
                value = firma,
                onValueChange = { firma = it; h.settFirma(it) },
                label = { Text("Firmanavn") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = sjafor,
                onValueChange = { sjafor = it; h.settSjafor(it) },
                label = { Text("Sjåførens navn") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Bilder
        Kort {
            KortTopp("Bilder på forsiden", Icons.Outlined.Image, Kjoring) {
                TextButton(onClick = h.fjernBilder) { Text("Tilbakestill") }
            }
            Bildevalg("Firmabanner", "Bakgrunn øverst på forsiden", Bildetype.Banner, h)
            Bildevalg("Firmalogo", "Kvadratisk ikon til venstre", Bildetype.Logo, h)
            Bildevalg("Profilbilde", "Rundt bilde til høyre", Bildetype.Avatar, h)
            Text(
                "Etter at du har valgt et bilde, kan du flytte og zoome for å velge utsnittet. Bildene kopieres inn i appen og blir bare på telefonen.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Varsler
        Kort {
            KortTopp("Varsler", Icons.Outlined.Notifications, Hvile)
            var harVarseltillatelse by remember { mutableStateOf(Varsler.harTillatelse(context)) }
            val varselTillatelse = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
                harVarseltillatelse = ok
                h.settForhaandsvarsel(ok)
            }
            Bryter(
                "Forhåndsvarsel før pause",
                "Varsler 30 og 15 min før 4t 30m kjøring og 6t arbeid",
                oppsett.forhaandsvarsel && harVarseltillatelse,
            ) { paa ->
                if (paa && !Varsler.harTillatelse(context) && Build.VERSION.SDK_INT >= 33) {
                    varselTillatelse.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    h.settForhaandsvarsel(paa)
                }
            }
            if (oppsett.forhaandsvarsel && !Varsler.kanVarslePresist(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Inforad("Varslene kan komme noen minutter for sent", "Gi appen lov til å bruke alarmer og påminnelser for presise varsler.") {
                    TextButton(onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName)),
                        )
                    }) { Text("Tillat") }
                }
            }
        }

        // Automatisk med GPS
        Kort {
            KortTopp("Automatisk med GPS", Icons.Outlined.LocationOn, Kjoring)
            val gpsAktiv by GpsTilstand.aktiv.collectAsState()
            var melding by remember { mutableStateOf<String?>(null) }
            val gpsTillatelse = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { svar ->
                val posisjon = svar[Manifest.permission.ACCESS_FINE_LOCATION] == true
                if (posisjon) {
                    melding = null
                    h.settAutoGps(true)
                } else {
                    melding = "Appen trenger nøyaktig posisjon for å se farten. Du kan gi tillatelse i innstillingene for appen."
                    h.settAutoGps(false)
                }
            }
            Bryter(
                "Registrer kjøring automatisk",
                "Bytter til Kjøring over ca. 10 km/t. Etter noen minutter stille spør appen om du jobber eller har pause.",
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
                "Knappene på forsiden overstyrer alltid. Velger du pause eller hvile mens bilen er i fart, for eksempel på ferge, " +
                    "bytter appen ikke tilbake før bilen har stått stille. Bare farten brukes. Posisjonen lagres ikke og forlater aldri telefonen.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (oppsett.autoGps) {
                Text(
                    if (gpsAktiv) "Status: følger farten" else "Status: starter …",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (gpsAktiv) Hvile else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            melding?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = BruddFarge) }
        }

        ekstra()

        // Om appen
        Kort {
            KortTopp("Om appen", Icons.Outlined.Favorite, Hvile)
            val versjon = try {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName
            } catch (e: Exception) {
                null
            }
            Text(
                "EAB – Fartsskriver og hviletid" + (versjon?.let { ", versjon $it" } ?: ""),
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
            )
            Text(
                "100 % gratis og åpen kildekode (GPLv3). Ingen reklame, ingen sporing og ingen konto. Alle data lagres bare på telefonen. " +
                    "Kildekoden ligger på github.com/Bekkenes/eab-fartsskriver.",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "EAB er initialene til Evald Atle Bekkenes, som jobbet mange år i transportbransjen, fra Norske Godslinjer til Bring. " +
                    "Appen er laget til minne om ham.",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "Regelverk ${Regelverk.VERSJON}. Appen er et hjelpemiddel og erstatter ikke fartsskriveren i bilen.",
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
        }) { Text("Last opp") }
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
