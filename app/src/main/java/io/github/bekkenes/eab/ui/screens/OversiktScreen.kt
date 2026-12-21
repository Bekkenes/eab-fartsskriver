/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.outlined.Weekend
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.bekkenes.eab.R
import io.github.bekkenes.eab.data.Bildetype
import io.github.bekkenes.eab.data.Oppsett
import io.github.bekkenes.eab.gps.GpsTilstand
import io.github.bekkenes.eab.regelmotor.AktivitetType
import io.github.bekkenes.eab.regelmotor.Alvorlighet
import io.github.bekkenes.eab.regelmotor.Innstillinger
import io.github.bekkenes.eab.ui.Skjermdata
import io.github.bekkenes.eab.ui.theme.Arbeid
import io.github.bekkenes.eab.ui.theme.Brudd as BruddFarge
import io.github.bekkenes.eab.ui.theme.Disponibel
import io.github.bekkenes.eab.ui.theme.Hvile
import io.github.bekkenes.eab.ui.theme.Kjoring
import java.time.Duration
import java.time.temporal.ChronoUnit
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue

@Composable
fun OversiktScreen(
    data: Skjermdata?,
    oppsett: Oppsett,
    bilder: Map<Bildetype, Bitmap?>,
    onVelg: (AktivitetType) -> Unit,
    onStartFri: () -> Unit,
    onTilpass: () -> Unit,
    onArt12: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FaneSide(modifier) {
        Toppkort(oppsett, bilder, onTilpass)
        Modusvelger(data?.pagaaende?.type, data?.pagaaende?.fri == true, onVelg)
        if (data == null) return@FaneSide
        if (data.pagaaende?.fri != true) FriKnapp(onStartFri)
        Hovedkort(data)
        KjoretidKort(data)
        if (data.sammendrag.fats) ArbeidstidKort(data)
        HvileKort(data)
        BruddKort(data, onArt12)
    }
}

// ---------- 1. Firmabanner, logo og profilbilde ----------

@Composable
private fun Toppkort(oppsett: Oppsett, bilder: Map<Bildetype, Bitmap?>, onTilpass: () -> Unit) {
    val flate = MaterialTheme.colorScheme.surface
    OutlinedCard(
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        colors = androidx.compose.material3.CardDefaults.outlinedCardColors(containerColor = flate),
    ) {
        // Banneret har fast forhold 3:1 (samme som beskjæringen), så hele bildet vises på alle skjermer.
        Box(Modifier.fillMaxWidth().aspectRatio(Bildetype.Banner.forhold)) {
            val banner = bilder[Bildetype.Banner]
            if (banner != null) {
                Image(banner.asImageBitmap(), contentDescription = stringResource(R.string.cd_firmabanner), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.horizontalGradient(listOf(Color(0xFF1E3A8A), Color(0xFF1E293B), Color(0xFF312E81)))),
                )
                Canvas(Modifier.fillMaxSize()) {
                    val steg = 16.dp.toPx()
                    var y = steg / 2
                    while (y < size.height) {
                        var x = steg / 2
                        while (x < size.width) {
                            drawCircle(Color(0x4090CAF9), radius = 1.dp.toPx(), center = Offset(x, y))
                            x += steg
                        }
                        y += steg
                    }
                }
            }
            Surface(
                onClick = onTilpass,
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.45f),
                contentColor = Color.White,
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
            ) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.tilpass), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        // Logo og profilbilde stikker litt opp i banneret; navnene står under bildet.
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                Modifier
                    .offset(y = (-24).dp)
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(2.dp, flate, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) {
                val logo = bilder[Bildetype.Logo]
                if (logo != null) {
                    Image(logo.asImageBitmap(), contentDescription = stringResource(R.string.cd_firmalogo), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Icon(AktivitetType.KJORING.ikon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                }
            }
            Column(Modifier.weight(1f).padding(start = 12.dp, top = 8.dp)) {
                Text(
                    oppsett.firma.ifBlank { stringResource(R.string.mitt_firma) },
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(R.string.sjafor_navn, oppsett.sjafor.ifBlank { stringResource(R.string.ikke_satt) }),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                Modifier
                    .offset(y = (-22).dp)
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .border(2.dp, flate, CircleShape)
                    .clickable(onClickLabel = stringResource(R.string.endre_profilbilde), role = Role.Button, onClick = onTilpass),
                contentAlignment = Alignment.Center,
            ) {
                val avatar = bilder[Bildetype.Avatar]
                if (avatar != null) {
                    Image(avatar.asImageBitmap(), contentDescription = stringResource(R.string.cd_profilbilde), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Text(
                        initialer(oppsett.sjafor).ifBlank { stringResource(R.string.initialer_standard) },
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

private fun initialer(navn: String): String =
    navn.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }

// ---------- 2. Aktivitetsknapper ----------

@Composable
private fun Modusvelger(aktiv: AktivitetType?, fri: Boolean, onVelg: (AktivitetType) -> Unit) {
    val gpsAktiv by GpsTilstand.aktiv.collectAsState()
    val fart by GpsTilstand.fart.collectAsState()
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 0.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.aktiv_modus),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (gpsAktiv) {
                Text(
                    fart?.let { stringResource(R.string.gps_fart, it) } ?: "GPS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
            if (aktiv != null) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(aktiv.farge))
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(R.string.modus_aktiv, if (fri) stringResource(R.string.ukehvile_fri) else aktiv.kortnavn()),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = aktiv.farge,
                )
            } else {
                Text(stringResource(R.string.ingen_aktivitet_valgt), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Knapperekkefolge.forEach { type ->
                val valgt = type == aktiv
                Surface(
                    onClick = { onVelg(type) },
                    modifier = Modifier.weight(1f).height(68.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = if (valgt) type.farge else MaterialTheme.colorScheme.surface,
                    contentColor = if (valgt) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    border = BorderStroke(1.dp, if (valgt) type.farge else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                ) {
                    Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(type.ikon, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.height(4.dp))
                        Text(type.kortnavn(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
    }
}

// ---------- 2b. Ukehvile / fri ----------

@Composable
private fun FriKnapp(onStartFri: () -> Unit) {
    OutlinedButton(
        onClick = onStartFri,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
    ) {
        Icon(Icons.Outlined.Weekend, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.start_ukehvile_fri), fontWeight = FontWeight.SemiBold)
    }
}

// ---------- 3. Nedtelling til neste pause ----------

@Composable
private fun Hovedkort(data: Skjermdata) {
    val s = data.sammendrag
    val sone = data.tidssone
    val aktiv = data.pagaaende?.type
    val kjoreigjen = s.pause.gjenstaaende
    val arbeidIgjen = s.arbeidstid.sammenhengendeGrense - s.arbeidstid.sammenhengendeArbeid

    val merkelapp: String
    val stort: String
    val etterStort: String
    val hoyreEtikett: String
    val hoyreVerdi: String
    val bunntekst: String
    var bunnBrikke: String? = null
    var advarsel = false

    when {
        aktiv == null -> {
            merkelapp = stringResource(R.string.neste_pause)
            stort = kjoreigjen.nedtelling()
            etterStort = stringResource(R.string.kjoring_igjen)
            hoyreEtikett = stringResource(R.string.ingen_aktivitet)
            hoyreVerdi = "–"
            bunntekst = stringResource(R.string.trykk_aktivitet)
        }
        aktiv == AktivitetType.HVILE && s.ukehvile.pagaende != null &&
            (data.pagaaende!!.fri || s.ukehvile.pagaende!!.blokk.hvile >= Duration.ofHours(24)) -> {
            val p = s.ukehvile.pagaende!!
            val hvilt = p.blokk.hvile
            val naa = data.naa
            merkelapp = stringResource(if (data.pagaaende!!.fri) R.string.ukehvile_fri_pagar else R.string.lang_hvile_pagar)
            stort = hvilt.nedtelling()
            etterStort = stringResource(R.string.hvilt)
            val neste = listOfNotNull(
                p.godkjentRedusert?.let { it to stringResource(R.string.redusert_24) },
                p.godkjentNormal to stringResource(R.string.normal_45),
                p.godkjentMedKompensasjon?.let { it to stringResource(R.string.med_kompensasjon) },
            ).firstOrNull { it.first.isAfter(naa) }
            if (neste != null) {
                hoyreEtikett = stringResource(R.string.etikett_kl, neste.second)
                hoyreVerdi = neste.first.klokke(sone)
                val igjen = Duration.between(naa, neste.first)
                bunnBrikke = stringResource(R.string.igjen_brikke, igjen.tekst())
            } else {
                hoyreEtikett = stringResource(R.string.ukehvilen_er)
                hoyreVerdi = stringResource(R.string.godkjent)
            }
            val setninger = mutableListOf<String>()
            if (p.godkjentRedusert == null) {
                setninger += stringResource(R.string.uke_forrige_redusert, p.godkjentNormal.tidspunkt(naa, sone))
            } else {
                setninger += stringResource(R.string.uke_redusert_normal, p.godkjentRedusert!!.tidspunkt(naa, sone), p.godkjentNormal.tidspunkt(naa, sone))
                setninger += stringResource(R.string.uke_tar_redusert)
            }
            p.godkjentMedKompensasjon?.let {
                setninger += stringResource(R.string.uke_med_kompensasjon, p.kompensasjon.tekst(), it.tidspunkt(naa, sone))
            }
            if (p.blokk.start.isBefore(data.pagaaende!!.start)) setninger += stringResource(R.string.regnet_fra, p.blokk.start.tidspunkt(naa, sone))
            bunntekst = setninger.joinToString(" ")
        }
        aktiv == AktivitetType.HVILE -> {
            val start = data.pagaaende!!.start
            val hvilt = Duration.between(start, data.naa)
            val trengs = s.pause.nestePause
            merkelapp = stringResource(R.string.pause_pagar)
            stort = hvilt.nedtelling()
            etterStort = stringResource(R.string.hvilt)
            if (s.pause.kjortSidenPause.isZero) {
                hoyreEtikett = stringResource(R.string.pausen_er)
                hoyreVerdi = stringResource(R.string.godkjent)
                bunntekst = stringResource(R.string.kan_kjore, kjoreigjen.tekst())
            } else {
                val ferdig = start.plus(trengs)
                hoyreEtikett = stringResource(R.string.godkjent_kl)
                hoyreVerdi = ferdig.klokke(sone)
                bunntekst = if (s.pause.forsteDelTatt) stringResource(R.string.fullforer_delt, trengs.toMinutes()) else stringResource(R.string.pause_nullstiller, trengs.toMinutes())
                val igjen = Duration.between(data.naa, ferdig)
                if (!igjen.isNegative) bunnBrikke = stringResource(R.string.min_igjen, igjen.toMinutes() + 1)
            }
        }
        else -> {
            val styrtAvKjoring = !s.fats || aktiv == AktivitetType.KJORING || aktiv == AktivitetType.DISPONIBEL || kjoreigjen <= arbeidIgjen
            val igjen = if (styrtAvKjoring) kjoreigjen else arbeidIgjen
            advarsel = igjen.isNegative
            merkelapp = stringResource(if (advarsel) R.string.pause_skulle_vaert else R.string.neste_pause)
            stort = (if (advarsel) "+" else "") + igjen.nedtelling()
            etterStort = stringResource(if (advarsel) R.string.over_grensen else R.string.gjenstar)
            hoyreEtikett = stringResource(R.string.pause_senest_kl)
            hoyreVerdi = if (aktiv == AktivitetType.DISPONIBEL) "–" else data.naa.plus(igjen).truncatedTo(ChronoUnit.MINUTES).klokke(sone)
            bunntekst = when {
                aktiv == AktivitetType.DISPONIBEL -> stringResource(R.string.disponibel_teller_ikke)
                styrtAvKjoring -> stringResource(R.string.styrt_kjoring, s.pause.kjortSidenPause.tekst())
                else -> stringResource(R.string.styrt_arbeid, s.arbeidstid.sammenhengendeArbeid.tekst())
            }
            if (!advarsel && igjen <= Duration.ofMinutes(30)) bunnBrikke = stringResource(R.string.min_gjenstar, igjen.toMinutes())
        }
    }

    val gradient = if (advarsel) listOf(Color(0xFFB91C1C), Color(0xFF7F1D1D)) else listOf(Color(0xFF2563EB), Color(0xFF1E40AF))
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(gradient))
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.12f), contentColor = Color.White) {
                    Text(
                        merkelapp.uppercase(),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp,
                    )
                }
                Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 12.dp)) {
                    Text(stort, color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        " $etterStort",
                        color = Color.White.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(hoyreEtikett, color = Color(0xFFBFDBFE), style = MaterialTheme.typography.labelSmall)
                Text(hoyreVerdi, color = Color(0xFFFCD34D), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }
        Box(Modifier.padding(vertical = 12.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.15f)))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(bunntekst, color = Color(0xFFDBEAFE), style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
            if (bunnBrikke != null) {
                Surface(shape = RoundedCornerShape(8.dp), color = Color.White.copy(alpha = 0.12f), contentColor = Color.White) {
                    Text(bunnBrikke!!, Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

// ---------- 4. Kjøretid ----------

@Composable
private fun KjoretidKort(data: Skjermdata) {
    val d = data.sammendrag.dagligKjoretid
    val u = data.sammendrag.ukentligKjoretid
    Kort {
        KortTopp(stringResource(R.string.kjoretid), Icons.Outlined.Schedule, Kjoring, undertittel = stringResource(R.string.kjoretid_kilde)) {
            Brikke(stringResource(R.string.ti_timer_brukt, d.tiTimersdagerBrukt), if (d.tiTimersdagerBrukt >= 2) Arbeid else MaterialTheme.colorScheme.primary)
        }
        Fremdrift(stringResource(R.string.daglig_kjoretid), d.kjortIDag, d.grense, Kjoring)
        Fremdrift(stringResource(R.string.ukentlig_kjoretid), u.kjortDenneUken, u.ukegrense, Hvile)
        Fremdrift(stringResource(R.string.to_ukers_kjoretid), u.kjortToUker, u.toUkersgrense, Disponibel)
        val igjen = if (d.kanUtvides && d.gjenstaaendeMedUtvidelse > d.gjenstaaende) {
            stringResource(R.string.igjen_idag_utvidet, d.gjenstaaende.tekst(), d.gjenstaaendeMedUtvidelse.tekst())
        } else {
            stringResource(R.string.igjen_idag, d.gjenstaaende.tekst())
        }
        Text(igjen, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------- 5. Arbeidstid (FATS) ----------

@Composable
private fun ArbeidstidKort(data: Skjermdata) {
    val a = data.sammendrag.arbeidstid
    val inn = Innstillinger()
    Kort {
        KortTopp(stringResource(R.string.arbeidstid_fats), Icons.Outlined.Work, Disponibel) {
            Brikke(
                stringResource(if (a.nattarbeid) R.string.nattarbeid_ja else R.string.nattarbeid_nei),
                if (a.nattarbeid) Arbeid else MaterialTheme.colorScheme.onSurfaceVariant,
                fet = a.nattarbeid,
            )
        }
        Fremdrift(stringResource(R.string.sammenhengende_arbeid, a.sammenhengendeGrense.tekst()), a.sammenhengendeArbeid, a.sammenhengendeGrense, Disponibel)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Nokkeltall(
                stringResource(R.string.arbeidstid_idag), a.arbeidIDag.tekst(), Modifier.weight(1f),
                grense = if (a.nattarbeid) a.nattgrense.tekst() else null,
            )
            Nokkeltall(stringResource(R.string.pauser_idag), a.pauseIDag.tekst(), Modifier.weight(1f), grense = a.pauseKrav.tekst())
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Nokkeltall(stringResource(R.string.denne_uken), a.arbeidDenneUken.tekst(), Modifier.weight(1f), grense = a.ukegrense.tekst())
            Nokkeltall(stringResource(R.string.snitt_16_uker), a.snitt16Uker.tekst(), Modifier.weight(1f), grense = a.snittgrense.tekst())
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurfaceVariant))
            Spacer(Modifier.width(6.dp))
            Text(
                stringResource(R.string.nattarbeid_info, inn.nattStart.toString(), inn.nattSlutt.toString()),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ---------- 6. Pauser og hviletid ----------

@Composable
private fun HvileKort(data: Skjermdata) {
    val s = data.sammendrag
    val sone = data.tidssone
    val p = s.pause
    val dogn = s.dognhvile
    val uke = s.ukehvile
    Kort {
        val tatt = stringResource(if (p.forsteDelTatt) R.string.tatt_15_45 else if (p.kjortSidenPause.isZero) R.string.pause_tatt else R.string.tatt_0_45)
        KortTopp(stringResource(R.string.pauser_hviletid), Icons.Outlined.Coffee, Hvile) {
            Text(tatt, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = Hvile)
        }
        Inforad(
            stringResource(R.string.pause_etter_430),
            stringResource(if (p.forsteDelTatt) R.string.delt_15_tatt else R.string.pause_45_eller_delt),
        ) {
            if (p.forsteDelTatt) Brikke(stringResource(R.string.delt), Hvile)
        }
        val dognTekst = when {
            dogn.pagaaendeHvile != null -> stringResource(R.string.hviler_naa, dogn.pagaaendeHvile!!.hvile.tekst())
            dogn.senestNormal != null && dogn.senestRedusert != null ->
                stringResource(R.string.senest_11_9, dogn.senestNormal!!.tidspunkt(data.naa, sone), dogn.senestRedusert!!.klokke(sone))
            dogn.senestNormal != null -> stringResource(R.string.senest_11, dogn.senestNormal!!.tidspunkt(data.naa, sone))
            else -> stringResource(R.string.starter_naar_jobb)
        }
        Inforad(stringResource(R.string.neste_dognhvile), dognTekst) {
            Brikke(stringResource(R.string.ni_timer_brukt, dogn.reduserteBrukt, dogn.maksReduserte), MaterialTheme.colorScheme.primary)
        }
        val ukeTekst = listOfNotNull(
            stringResource(if (uke.kreverNormal) R.string.normal_45_pakrevd else R.string.uke_45_eller_24),
            uke.senestStart?.let { stringResource(R.string.senest_punkt, it.tidspunkt(data.naa, sone)) },
        ).joinToString(" ")
        Inforad(stringResource(R.string.neste_ukehvile), ukeTekst) {
            uke.senestStart?.let { t ->
                val dager = Duration.between(data.naa, t).toDays()
                Text(
                    when {
                        t.isBefore(data.naa) -> stringResource(R.string.forfalt)
                        dager == 0L -> stringResource(R.string.i_dag)
                        else -> pluralStringResource(R.plurals.om_dager, dager.toInt(), dager.toInt())
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        uke.sisteNormal?.let { n ->
            val dager = Duration.between(n.blokk.slutt, data.naa).toDays()
            Inforad(
                stringResource(R.string.siste_normale_ukehvile),
                stringResource(
                    R.string.sluttet_naar,
                    n.blokk.slutt.tidspunkt(data.naa, sone),
                    if (dager == 0L) stringResource(R.string.i_dag_liten) else pluralStringResource(R.plurals.dager_siden, dager.toInt(), dager.toInt()),
                ),
            )
        }
        uke.apneKompensasjoner.forEach { k ->
            Inforad(
                stringResource(R.string.kompensasjon_tittel),
                stringResource(R.string.kompensasjon_tekst, k.timer.tekst(), k.frist.tidspunkt(data.naa, sone)),
            )
        }
        Text(
            stringResource(R.string.to_uker_info),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------- 7. Brudd og artikkel 12 ----------

@Composable
private fun BruddKort(data: Skjermdata, onArt12: () -> Unit) {
    val brudd = data.sammendrag.bruddSiste(28).sortedByDescending { it.til }
    val harBrudd = brudd.isNotEmpty()
    Kort(kantfarge = if (harBrudd) BruddFarge.copy(alpha = 0.35f) else null) {
        val antall = brudd.groupingBy { it.alvorlighetKode() }.eachCount()
        KortTopp(
            stringResource(R.string.brudd_28),
            Icons.Outlined.Warning,
            if (harBrudd) BruddFarge else Hvile,
            undertittel = if (brudd.isEmpty()) {
                stringResource(R.string.ingen_brudd)
            } else {
                pluralStringResource(R.plurals.brudd_registrert, brudd.size, brudd.size)
            },
        ) {
            if (!harBrudd) {
                Brikke(stringResource(R.string.ok), Hvile)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val rekkefolge = Alvorlighet.entries.map { it.kode } + "FATS"
                    rekkefolge.filter { it in antall }.forEach { kode ->
                        val alv = Alvorlighet.entries.firstOrNull { it.kode == kode }
                        Brikke("${antall[kode]} $kode", alv.farge())
                    }
                }
            }
        }
        brudd.take(10).forEach { b ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(BruddFarge.copy(alpha = 0.06f))
                    .border(1.dp, BruddFarge.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val dato = b.til.atZone(data.tidssone).toLocalDate().kort()
                    Text(
                        listOfNotNull(dato, b.kildeTekst(), if (b.pagaar) stringResource(R.string.pagar) else null).joinToString(" • "),
                        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Brikke(b.alvorlighetKode(), b.alvorlighet.farge())
                }
                Text(b.tekst(), style = MaterialTheme.typography.bodySmall)
                Text(
                    listOfNotNull(stringResource(R.string.avvik, b.avvik.tekst()), b.alvorlighet?.visningsnavn()).joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                b.art12Merknad?.let {
                    Text(
                        stringResource(R.string.merknad, it),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        if (brudd.size > 10) {
            Text(stringResource(R.string.og_flere, brudd.size - 10), style = MaterialTheme.typography.labelSmall)
        }
        Text(
            stringResource(R.string.koder_info),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onArt12, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.legg_til_art12))
        }
    }
}
