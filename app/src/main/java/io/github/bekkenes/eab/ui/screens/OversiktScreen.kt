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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
        ArbeidstidKort(data)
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
                Image(banner.asImageBitmap(), contentDescription = "Firmabanner", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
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
                    Text("Tilpass", style = MaterialTheme.typography.labelSmall)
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
                    Image(logo.asImageBitmap(), contentDescription = "Firmalogo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Icon(AktivitetType.KJORING.ikon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                }
            }
            Column(Modifier.weight(1f).padding(start = 12.dp, top = 8.dp)) {
                Text(
                    oppsett.firma.ifBlank { "Mitt transportfirma" },
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "Sjåfør: " + oppsett.sjafor.ifBlank { "ikke satt" },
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
                    .clickable(onClickLabel = "Endre profilbilde", role = Role.Button, onClick = onTilpass),
                contentAlignment = Alignment.Center,
            ) {
                val avatar = bilder[Bildetype.Avatar]
                if (avatar != null) {
                    Image(avatar.asImageBitmap(), contentDescription = "Profilbilde", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Text(
                        initialer(oppsett.sjafor),
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

private fun initialer(navn: String): String =
    navn.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifBlank { "SJ" }

// ---------- 2. Aktivitetsknapper ----------

@Composable
private fun Modusvelger(aktiv: AktivitetType?, fri: Boolean, onVelg: (AktivitetType) -> Unit) {
    val gpsAktiv by GpsTilstand.aktiv.collectAsState()
    val fart by GpsTilstand.fart.collectAsState()
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 0.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "AKTIV MODUS",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (gpsAktiv) {
                Text(
                    "GPS" + (fart?.let { " • %.0f km/t".format(it) } ?: ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
            if (aktiv != null) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(aktiv.farge))
                Spacer(Modifier.width(6.dp))
                Text(
                    (if (fri) "Ukehvile / fri" else aktiv.kortnavn) + " aktiv",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = aktiv.farge,
                )
            } else {
                Text("Ingen aktivitet valgt", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        Text(type.kortnavn, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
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
        Text("Start ukehvile / fri", fontWeight = FontWeight.SemiBold)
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
            merkelapp = "Neste påkrevde pause"
            stort = kjoreigjen.nedtelling()
            etterStort = "kjøring igjen"
            hoyreEtikett = "Ingen aktivitet"
            hoyreVerdi = "–"
            bunntekst = "Trykk på en aktivitet over for å starte registreringen."
        }
        aktiv == AktivitetType.HVILE && s.ukehvile.pagaende != null &&
            (data.pagaaende!!.fri || s.ukehvile.pagaende!!.blokk.hvile >= Duration.ofHours(24)) -> {
            val p = s.ukehvile.pagaende!!
            val hvilt = p.blokk.hvile
            val naa = data.naa
            merkelapp = if (data.pagaaende!!.fri) "Ukehvile / fri pågår" else "Lang hvile pågår"
            stort = hvilt.nedtelling()
            etterStort = "hvilt"
            val neste = listOfNotNull(
                p.godkjentRedusert?.let { it to "Redusert (24t)" },
                p.godkjentNormal to "Normal (45t)",
                p.godkjentMedKompensasjon?.let { it to "Med kompensasjon" },
            ).firstOrNull { it.first.isAfter(naa) }
            if (neste != null) {
                hoyreEtikett = "${neste.second} kl."
                hoyreVerdi = neste.first.klokke(sone)
                val igjen = Duration.between(naa, neste.first)
                bunnBrikke = "${igjen.tekst()} igjen"
            } else {
                hoyreEtikett = "Ukehvilen er"
                hoyreVerdi = "godkjent"
            }
            bunntekst = buildString {
                if (p.godkjentRedusert == null) {
                    append("Forrige ukehvile var redusert, så denne må være normal: minst 45t, ferdig ${p.godkjentNormal.tidspunkt(naa, sone)}.")
                } else {
                    append("Redusert 24t: ${p.godkjentRedusert!!.tidspunkt(naa, sone)}. Normal 45t: ${p.godkjentNormal.tidspunkt(naa, sone)}.")
                    append(" Tar du redusert nå, må neste ukehvile være normal.")
                }
                p.godkjentMedKompensasjon?.let {
                    append(" Med kompensasjon (${p.kompensasjon.tekst()}): ${it.tidspunkt(naa, sone)}.")
                }
                if (p.blokk.start.isBefore(data.pagaaende!!.start)) append(" Regnet fra ${p.blokk.start.tidspunkt(naa, sone)}.")
            }
        }
        aktiv == AktivitetType.HVILE -> {
            val start = data.pagaaende!!.start
            val hvilt = Duration.between(start, data.naa)
            val trengs = s.pause.nestePause
            merkelapp = "Pause pågår"
            stort = hvilt.nedtelling()
            etterStort = "hvilt"
            if (s.pause.kjortSidenPause.isZero) {
                hoyreEtikett = "Pausen er"
                hoyreVerdi = "godkjent"
                bunntekst = "Du kan kjøre ${kjoreigjen.tekst()} før neste pause."
            } else {
                val ferdig = start.plus(trengs)
                hoyreEtikett = "Godkjent kl."
                hoyreVerdi = ferdig.klokke(sone)
                bunntekst = if (s.pause.forsteDelTatt) "Fullfører delt pause (15 min tatt, ${trengs.toMinutes()} min nå)" else "Pause på ${trengs.toMinutes()} min nullstiller 4t 30m"
                val igjen = Duration.between(data.naa, ferdig)
                if (!igjen.isNegative) bunnBrikke = "${igjen.toMinutes() + 1} min igjen"
            }
        }
        else -> {
            val styrtAvKjoring = aktiv == AktivitetType.KJORING || aktiv == AktivitetType.DISPONIBEL || kjoreigjen <= arbeidIgjen
            val igjen = if (styrtAvKjoring) kjoreigjen else arbeidIgjen
            advarsel = igjen.isNegative
            merkelapp = if (advarsel) "Pause skulle vært tatt" else "Neste påkrevde pause"
            stort = (if (advarsel) "+" else "") + igjen.nedtelling()
            etterStort = if (advarsel) "over grensen" else "gjenstår"
            hoyreEtikett = "Pause senest kl."
            hoyreVerdi = if (aktiv == AktivitetType.DISPONIBEL) "–" else data.naa.plus(igjen).truncatedTo(ChronoUnit.MINUTES).klokke(sone)
            bunntekst = when {
                aktiv == AktivitetType.DISPONIBEL -> "Disponibel tid teller ikke som kjøretid eller pause"
                styrtAvKjoring -> "Styrt av 4t 30m kjøretid (${s.pause.kjortSidenPause.tekst()} kjørt)"
                else -> "Styrt av 6t arbeidstid, FATS (${s.arbeidstid.sammenhengendeArbeid.tekst()} jobbet)"
            }
            if (!advarsel && igjen <= Duration.ofMinutes(30)) bunnBrikke = "${igjen.toMinutes()} min gjenstår"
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
        KortTopp("Kjøretid", Icons.Outlined.Schedule, Kjoring, undertittel = "EU 561/2006 art. 6") {
            Brikke("10t-dager: ${d.tiTimersdagerBrukt} av 2 brukt", if (d.tiTimersdagerBrukt >= 2) Arbeid else MaterialTheme.colorScheme.primary)
        }
        Fremdrift("Daglig kjøretid", d.kjortIDag, d.grense, Kjoring)
        Fremdrift("Ukentlig kjøretid", u.kjortDenneUken, u.ukegrense, Hvile)
        Fremdrift("2-ukers kjøretid", u.kjortToUker, u.toUkersgrense, Disponibel)
        val igjen = if (d.kanUtvides && d.gjenstaaendeMedUtvidelse > d.gjenstaaende) {
            "Igjen i dag: ${d.gjenstaaende.tekst()} (${d.gjenstaaendeMedUtvidelse.tekst()} med 10t-dag)"
        } else {
            "Igjen i dag: ${d.gjenstaaende.tekst()}"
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
        KortTopp("Arbeidstid (FATS)", Icons.Outlined.Work, Disponibel) {
            Brikke(
                "Nattarbeid: " + if (a.nattarbeid) "Ja" else "Nei",
                if (a.nattarbeid) Arbeid else MaterialTheme.colorScheme.onSurfaceVariant,
                fet = a.nattarbeid,
            )
        }
        Fremdrift("Sammenhengende arbeid (maks ${a.sammenhengendeGrense.tekst()})", a.sammenhengendeArbeid, a.sammenhengendeGrense, Disponibel)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Nokkeltall(
                "Arbeidstid i dag", a.arbeidIDag.tekst(), Modifier.weight(1f),
                grense = if (a.nattarbeid) a.nattgrense.tekst() else null,
            )
            Nokkeltall("Pauser i dag", a.pauseIDag.tekst(), Modifier.weight(1f), grense = a.pauseKrav.tekst())
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Nokkeltall("Denne uken", a.arbeidDenneUken.tekst(), Modifier.weight(1f), grense = a.ukegrense.tekst())
            Nokkeltall("Snitt 16 uker", a.snitt16Uker.tekst(), Modifier.weight(1f), grense = a.snittgrense.tekst())
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurfaceVariant))
            Spacer(Modifier.width(6.dp))
            Text(
                "Ved arbeid mellom ${inn.nattStart} og ${inn.nattSlutt} gjelder maks 10t arbeidstid per 24t (FATS § 12).",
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
        val tatt = if (p.forsteDelTatt) "15m / 45m tatt" else if (p.kjortSidenPause.isZero) "Pause tatt" else "0m / 45m tatt"
        KortTopp("Pauser og hviletid", Icons.Outlined.Coffee, Hvile) {
            Text(tatt, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = Hvile)
        }
        Inforad(
            "Pause etter 4t 30m kjøring",
            if (p.forsteDelTatt) "15 min tatt • 30 min gjenstår" else "45 min, eller delt 15 + 30 min",
        ) {
            if (p.forsteDelTatt) Brikke("Delt", Hvile)
        }
        val dognTekst = when {
            dogn.pagaaendeHvile != null -> "Hviler nå: ${dogn.pagaaendeHvile!!.hvile.tekst()}"
            dogn.senestNormal != null && dogn.senestRedusert != null ->
                "Senest ${dogn.senestNormal!!.tidspunkt(data.naa, sone)} (11t) / ${dogn.senestRedusert!!.klokke(sone)} (9t)"
            dogn.senestNormal != null -> "Senest ${dogn.senestNormal!!.tidspunkt(data.naa, sone)} (11t)"
            else -> "Starter når du begynner å jobbe"
        }
        Inforad("Neste døgnhvile", dognTekst) {
            Brikke("9t: ${dogn.reduserteBrukt}/${dogn.maksReduserte} brukt", MaterialTheme.colorScheme.primary)
        }
        val ukeTekst = buildString {
            append(if (uke.kreverNormal) "Normal 45t påkrevd (forrige var redusert)" else "45t, eller redusert 24t")
            uke.senestStart?.let { append(" • senest ${it.tidspunkt(data.naa, sone)}") }
        }
        Inforad("Neste ukehvile", ukeTekst) {
            uke.senestStart?.let { t ->
                val dager = Duration.between(data.naa, t).toDays()
                Text(
                    when {
                        t.isBefore(data.naa) -> "Forfalt"
                        dager == 0L -> "I dag"
                        dager == 1L -> "Om 1 dag"
                        else -> "Om $dager dager"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        uke.sisteNormal?.let { n ->
            val dager = Duration.between(n.blokk.slutt, data.naa).toDays()
            Inforad(
                "Siste normale ukehvile (45t)",
                "Sluttet ${n.blokk.slutt.tidspunkt(data.naa, sone)} • " + when (dager) {
                    0L -> "i dag"
                    1L -> "for 1 dag siden"
                    else -> "for $dager dager siden"
                },
            )
        }
        uke.apneKompensasjoner.forEach { k ->
            Inforad(
                "Kompensasjon for redusert ukehvile",
                "${k.timer.tekst()} må tas samlet innen ${k.frist.tidspunkt(data.naa, sone)}",
            )
        }
        Text(
            "I to påfølgende uker må minst én ukehvile være normal (45t). Normal ukehvile skal ikke tas i bilen.",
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
            "Brudd (siste 28 dager)",
            Icons.Outlined.Warning,
            if (harBrudd) BruddFarge else Hvile,
            undertittel = when (brudd.size) {
                0 -> "Ingen brudd registrert"
                1 -> "1 brudd registrert"
                else -> "${brudd.size} brudd registrert"
            },
        ) {
            if (!harBrudd) {
                Brikke("OK", Hvile)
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
                        "$dato • ${b.kilde}" + if (b.pagaar) " • pågår" else "",
                        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Brikke(b.alvorlighetKode(), b.alvorlighet.farge())
                }
                Text(b.beskrivelse, style = MaterialTheme.typography.bodySmall)
                Text(
                    "Avvik: ${b.avvik.tekst()}" + (b.alvorlighet?.let { " • ${it.navn}" } ?: ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                b.art12Merknad?.let {
                    Text(
                        "Merknad: $it",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        if (brudd.size > 10) {
            Text("… og ${brudd.size - 10} til. Se Logg for alle dager.", style = MaterialTheme.typography.labelSmall)
        }
        Text(
            "Koder etter EU 2016/403: MI (mindre alvorlig), SI (alvorlig), VSI (svært alvorlig), MSI (mest alvorlig). FATS-brudd har ingen kode.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onArt12, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Legg til artikkel 12-merknad (unntak)")
        }
    }
}
