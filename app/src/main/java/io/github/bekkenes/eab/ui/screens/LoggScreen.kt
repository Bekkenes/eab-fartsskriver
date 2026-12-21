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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.bekkenes.eab.regelmotor.Aktivitet
import io.github.bekkenes.eab.regelmotor.Dagsoversikt
import io.github.bekkenes.eab.ui.Skjermdata
import io.github.bekkenes.eab.ui.theme.Brudd as BruddFarge
import io.github.bekkenes.eab.ui.theme.Hvile
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoggScreen(
    data: Skjermdata?,
    onNyStart: (indeks: Int, Instant) -> Unit,
    onSlett: (indeks: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (data == null) {
        FaneSide(modifier, stringResource(R.string.aktivitetslogg)) {}
        return
    }
    val sone = data.tidssone
    val idag = data.naa.atZone(sone).toLocalDate()
    var valgtDagTekst by rememberSaveable { mutableStateOf<String?>(null) }
    val valgtDag = valgtDagTekst?.let { LocalDate.parse(it) } ?: idag
    var redigerer by remember { mutableStateOf<Int?>(null) }

    val dagStart = valgtDag.atStartOfDay(sone).toInstant()
    val dagSlutt = valgtDag.plusDays(1).atStartOfDay(sone).toInstant()

    FaneSide(
        modifier,
        tittel = stringResource(R.string.aktivitetslogg),
        undertittel = stringResource(R.string.tidslinje_24, valgtDag.lang()),
    ) {
        // Tidslinje 00–24 for valgt dag
        Kort {
            Row {
                Text(
                    if (valgtDag == idag) stringResource(R.string.dagens_fordeling) else stringResource(R.string.fordeling_dato, valgtDag.kort()),
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (valgtDag != idag) {
                    Text(
                        stringResource(R.string.til_i_dag),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { valgtDagTekst = null },
                    )
                } else {
                    Text("00:00 – 24:00", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Tidslinjestolpe(data, dagStart, dagSlutt)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("00:00", "06:00", "12:00", "18:00", "24:00").forEach {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Knapperekkefolge.forEach { t ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(t.farge))
                        Spacer(Modifier.width(4.dp))
                        Text(t.navn(), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            val dag = data.historikk.firstOrNull { it.dato == valgtDag }
            if (dag != null) {
                Text(
                    stringResource(R.string.dag_sum, dag.kjoring.tekst(), dag.arbeid.tekst(), dag.disponibel.tekst(), dag.hvile.tekst()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Hendelser
        Kort {
            Text(
                if (valgtDag == idag) stringResource(R.string.hendelser_idag) else stringResource(R.string.hendelser_dato, valgtDag.kort()),
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
            )
            val hendelser = data.logg.withIndex()
                .filter { (_, a) -> a.start.isBefore(dagSlutt) && (a.slutt ?: data.naa).isAfter(dagStart) }
                .reversed()
            if (hendelser.isEmpty()) {
                Text(
                    stringResource(R.string.ingen_registrerte),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            hendelser.forEach { (i, a) -> Hendelse(a, data, Modifier.clickable { redigerer = i }) }
            if (hendelser.isNotEmpty()) {
                Text(
                    stringResource(R.string.trykk_hendelse),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 28-dagers historikk
        Kort {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.historikk_28), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.kontrollperiode), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            data.historikk.forEach { d ->
                Historikkrad(d, d.dato == valgtDag, Modifier.clickable { valgtDagTekst = d.dato.toString() })
            }
        }
    }

    redigerer?.let { i ->
        val a = data.logg.getOrNull(i)
        if (a != null) {
            EndreAktivitetDialog(
                aktivitet = a,
                sone = sone,
                onNyStart = { onNyStart(i, it); redigerer = null },
                onSlett = { onSlett(i); redigerer = null },
                onLukk = { redigerer = null },
            )
        }
    }
}

@Composable
private fun Tidslinjestolpe(data: Skjermdata, fra: Instant, til: Instant) {
    val tom = MaterialTheme.colorScheme.surfaceVariant
    val naaFarge = MaterialTheme.colorScheme.onSurface
    val total = Duration.between(fra, til).toMillis().toFloat()
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(28.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(tom),
    ) {
        data.perioder
            .filter { it.slutt.isAfter(fra) && it.start.isBefore(til) }
            .forEach { p ->
                val s = maxOf(p.start, fra)
                val e = minOf(p.slutt, til)
                val x0 = Duration.between(fra, s).toMillis() / total * size.width
                val x1 = Duration.between(fra, e).toMillis() / total * size.width
                val farge = if (p.utfylt) p.type.farge.copy(alpha = 0.35f) else p.type.farge
                drawRect(farge, topLeft = Offset(x0, 0f), size = Size((x1 - x0).coerceAtLeast(1f), size.height))
            }
        if (data.naa.isAfter(fra) && data.naa.isBefore(til)) {
            val x = Duration.between(fra, data.naa).toMillis() / total * size.width
            drawRect(naaFarge, topLeft = Offset(x - 1f, 0f), size = Size(2f, size.height))
        }
    }
}

private fun maxOf(a: Instant, b: Instant) = if (a.isAfter(b)) a else b
private fun minOf(a: Instant, b: Instant) = if (a.isBefore(b)) a else b

@Composable
private fun Hendelse(a: Aktivitet, data: Skjermdata, modifier: Modifier) {
    val sone = data.tidssone
    val pagaar = a.slutt == null
    val slutt = a.slutt ?: data.naa
    val navn = if (a.fri) stringResource(R.string.ukehvile_fri) else a.type.navn()
    val tittel = if (pagaar) stringResource(R.string.pagar_parentes, navn) else navn
    val tid = "${a.start.klokke(sone)} – ${if (pagaar) stringResource(R.string.naa) else slutt.klokke(sone)}" +
        if (a.start.atZone(sone).toLocalDate() != slutt.atZone(sone).toLocalDate()) " (${a.start.atZone(sone).toLocalDate().kort()})" else ""
    Column(modifier) {
        Inforad(tittel, tid + (a.merknad?.let { "\n$it" } ?: ""), markering = a.type.farge) {
            Text(Duration.between(a.start, slutt).tekst(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun Historikkrad(d: Dagsoversikt, valgt: Boolean, modifier: Modifier) {
    val arbeidet = !d.kjoring.isZero || !d.arbeid.isZero || !d.disponibel.isZero
    val tekst = if (!arbeidet) {
        stringResource(R.string.hvile_fri)
    } else {
        listOfNotNull(
            stringResource(R.string.hist_kjoring_arbeid, d.kjoring.tekst(), d.arbeid.tekst()),
            if (!d.disponibel.isZero) stringResource(R.string.hist_disponibel, d.disponibel.tekst()) else null,
        ).joinToString(" ")
    }
    val harBrudd = d.brudd.isNotEmpty()
    val bakgrunn = when {
        harBrudd -> BruddFarge.copy(alpha = 0.08f)
        valgt -> MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    }
    Column(modifier) {
        Inforad(d.dato.lang(), tekst, bakgrunn = bakgrunn) {
            if (harBrudd) {
                val verst = d.brudd.mapNotNull { it.alvorlighet }.maxOrNull()
                Brikke("${d.brudd.size} ${verst?.kode ?: "FATS"}", verst.farge())
            } else if (arbeidet) {
                Brikke(stringResource(R.string.ok), Hvile)
            }
        }
    }
}
