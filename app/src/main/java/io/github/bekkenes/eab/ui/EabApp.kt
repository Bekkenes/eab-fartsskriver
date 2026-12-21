/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.ui

import android.Manifest
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.bekkenes.eab.R
import io.github.bekkenes.eab.data.Bildetype
import io.github.bekkenes.eab.data.Oppsett
import io.github.bekkenes.eab.gps.GpsTilstand
import io.github.bekkenes.eab.ui.beskjaer.BeskjaerDialog
import io.github.bekkenes.eab.oppdatering.OppdateringStatus
import io.github.bekkenes.eab.regelmotor.AktivitetType
import io.github.bekkenes.eab.ui.screens.Art12Dialog
import io.github.bekkenes.eab.ui.screens.OppdateringDialog
import io.github.bekkenes.eab.ui.screens.OppdateringHandlinger
import io.github.bekkenes.eab.ui.screens.OppdateringKort
import io.github.bekkenes.eab.ui.screens.GpsSporsmalDialog
import io.github.bekkenes.eab.ui.screens.LoggScreen
import io.github.bekkenes.eab.ui.screens.OppsettHandlinger
import io.github.bekkenes.eab.ui.screens.OppsettScreen
import io.github.bekkenes.eab.ui.screens.OversiktScreen
import io.github.bekkenes.eab.ui.screens.ReglerScreen
import io.github.bekkenes.eab.varsel.Varsler

enum class Fane(@StringRes val tittel: Int, val ikon: ImageVector) {
    Oversikt(R.string.tab_oversikt, Icons.Outlined.Dashboard),
    Logg(R.string.tab_logg, Icons.Outlined.Description),
    Regler(R.string.tab_regler, Icons.AutoMirrored.Outlined.MenuBook),
    Oppsett(R.string.tab_oppsett, Icons.Outlined.Settings),
}

@Composable
fun EabApp(vm: EabViewModel = viewModel()) {
    val context = LocalContext.current
    var valgt by rememberSaveable { mutableStateOf(Fane.Oversikt) }
    val data by vm.data.collectAsStateWithLifecycle()
    val lagretOppsett by vm.oppsett.collectAsStateWithLifecycle()
    val oppsett = lagretOppsett ?: Oppsett()
    val sporsmal by GpsTilstand.sporsmal.collectAsState()
    var visArt12 by rememberSaveable { mutableStateOf(false) }
    var utsattSporsmal by remember { mutableStateOf<java.time.Instant?>(null) }

    // Oppdatering inne i appen (bare GitHub-versjonen).
    val oppdaterer = vm.oppdaterer
    val oppdatering by vm.oppdatering.collectAsStateWithLifecycle()
    var visOppdatering by rememberSaveable { mutableStateOf(false) }
    var avvistOppdatering by rememberSaveable { mutableStateOf(false) }
    var kanInstallere by remember { mutableStateOf(oppdaterer.kanInstallere()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { kanInstallere = oppdaterer.kanInstallere() }
    LaunchedEffect(lagretOppsett?.sjekkOppdatering) {
        if (oppdaterer.aktivert && lagretOppsett?.sjekkOppdatering == true && oppdatering == OppdateringStatus.Ukjent) {
            vm.sjekkOppdatering()
        }
    }
    // Spør bare av seg selv når bilen ikke kjører, og ikke igjen etter «Senere».
    val kjorer = data?.pagaaende?.type == AktivitetType.KJORING
    LaunchedEffect(oppdatering, kjorer) {
        if (oppdatering is OppdateringStatus.Tilgjengelig && !avvistOppdatering && !kjorer) visOppdatering = true
    }
    val oppdateringHandlinger = OppdateringHandlinger(
        sjekk = { vm.sjekkOppdatering() },
        lastNed = { s ->
            val info = when (s) {
                is OppdateringStatus.Tilgjengelig -> s.info
                is OppdateringStatus.Feil -> s.info
                else -> null
            }
            if (info != null) vm.lastNedOppdatering(info)
        },
        installer = { oppdaterer.installer(context, it.fil) },
        giTillatelse = { oppdaterer.aapneTillatelse(context) },
    )
    // Når nedlastingen er ferdig og appen har lov, åpnes Androids «Oppdater appen?» med en gang.
    LaunchedEffect(oppdatering) {
        val s = oppdatering
        if (s is OppdateringStatus.Klar && visOppdatering && kanInstallere) oppdaterer.installer(context, s.fil)
    }

    // Bildene lastes på nytt når de endres.
    var bilder by remember { mutableStateOf<Map<Bildetype, Bitmap?>>(emptyMap()) }
    LaunchedEffect(oppsett.bildeversjon) {
        bilder = Bildetype.entries.associateWith { vm.lesBilde(it) }
    }

    // Be om lov til varsler første gang (Android 13+), når forhåndsvarsel er på.
    val varselTillatelse = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) vm.planleggVarsler()
    }
    LaunchedEffect(lagretOppsett?.forhaandsvarsel) {
        if (lagretOppsett?.forhaandsvarsel == true && !Varsler.harTillatelse(context) && Build.VERSION.SDK_INT >= 33) {
            varselTillatelse.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Start eller stopp GPS-tjenesten etter innstillingen.
    LaunchedEffect(lagretOppsett?.autoGps) {
        when (lagretOppsett?.autoGps) {
            true -> GpsTilstand.start(context)
            false -> GpsTilstand.stopp(context)
            null -> Unit
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Fane.entries.forEach { fane ->
                    NavigationBarItem(
                        modifier = Modifier.testTag("fane_" + fane.name),
                        selected = valgt == fane,
                        onClick = { valgt = fane },
                        icon = { Icon(fane.ikon, contentDescription = null) },
                        label = { Text(stringResource(fane.tittel)) },
                    )
                }
            }
        },
    ) { innerPadding ->
        val modifier = Modifier.padding(innerPadding)
        when (valgt) {
            Fane.Oversikt -> OversiktScreen(
                data = data,
                oppsett = oppsett,
                bilder = bilder,
                onVelg = { vm.velg(it) },
                onStartFri = { vm.startFri() },
                onTilpass = { valgt = Fane.Oppsett },
                onArt12 = { visArt12 = true },
                modifier = modifier,
            )
            Fane.Logg -> LoggScreen(
                data = data,
                onNyStart = { i, t -> vm.endreStart(i, t) },
                onSlett = { vm.slett(it) },
                modifier = modifier,
            )
            Fane.Regler -> ReglerScreen(modifier)
            Fane.Oppsett -> if (lagretOppsett != null) {
                OppsettScreen(
                    oppsett = oppsett,
                    h = OppsettHandlinger(
                        settFirma = { vm.settFirma(it) },
                        settSjafor = { vm.settSjafor(it) },
                        settForhaandsvarsel = { vm.settForhaandsvarsel(it) },
                        settAutoGps = { vm.settAutoGps(it) },
                        velgBilde = { type, uri -> vm.velgBilde(type, uri) },
                        fjernBilder = { vm.fjernBilder() },
                    ),
                    modifier = modifier,
                    ekstra = {
                        if (oppdaterer.aktivert) {
                            OppdateringKort(
                                status = oppdatering,
                                sjekkVedOppstart = oppsett.sjekkOppdatering,
                                settSjekkVedOppstart = { vm.settSjekkOppdatering(it) },
                                h = oppdateringHandlinger,
                                onVis = {
                                    visOppdatering = true
                                    (oppdatering as? OppdateringStatus.Klar)?.let {
                                        if (kanInstallere) oppdaterer.installer(context, it.fil)
                                    }
                                },
                            )
                        }
                    },
                )
            }
        }
    }

    val d = data
    if (visArt12 && d != null) {
        Art12Dialog(
            brudd = d.sammendrag.bruddSiste(28).sortedByDescending { it.til },
            sone = d.tidssone,
            onLagre = { tekst, brudd ->
                vm.leggTilMerknad(tekst, brudd)
                visArt12 = false
            },
            onAvbryt = { visArt12 = false },
        )
    }

    val beskjaering by vm.beskjaering.collectAsStateWithLifecycle()
    beskjaering?.let { (type, bilde) ->
        BeskjaerDialog(
            tittel = when (type) {
                Bildetype.Banner -> stringResource(R.string.tilpass_banner)
                Bildetype.Logo -> stringResource(R.string.tilpass_logo)
                Bildetype.Avatar -> stringResource(R.string.tilpass_profil)
            },
            bilde = bilde,
            forhold = type.forhold,
            rund = type.rund,
            onBruk = { vm.lagreBeskaaret(type, it) },
            onAvbryt = { vm.avbrytBeskjaering() },
        )
    }

    if (visOppdatering) {
        OppdateringDialog(
            status = oppdatering,
            kanInstallere = kanInstallere,
            h = oppdateringHandlinger,
            onLukk = {
                visOppdatering = false
                avvistOppdatering = true
            },
        )
    }

    val s = sporsmal
    if (s != null && s != utsattSporsmal) {
        GpsSporsmalDialog(
            stoppetFra = s,
            sone = d?.tidssone ?: java.time.ZoneId.systemDefault(),
            onSvar = { vm.svarGps(it) },
            onSenere = { utsattSporsmal = s },
        )
    }
}
