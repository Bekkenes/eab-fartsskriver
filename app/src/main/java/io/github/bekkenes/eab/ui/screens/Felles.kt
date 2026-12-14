/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Hotel
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.bekkenes.eab.regelmotor.AktivitetType
import io.github.bekkenes.eab.regelmotor.Alvorlighet
import io.github.bekkenes.eab.regelmotor.Brudd
import io.github.bekkenes.eab.regelmotor.somTekst
import io.github.bekkenes.eab.ui.theme.Arbeid
import io.github.bekkenes.eab.ui.theme.Brudd as BruddFarge
import io.github.bekkenes.eab.ui.theme.Disponibel
import io.github.bekkenes.eab.ui.theme.Hvile
import io.github.bekkenes.eab.ui.theme.Kjoring
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---------- Aktivitetstyper ----------

val AktivitetType.navn: String
    get() = when (this) {
        AktivitetType.KJORING -> "Kjøring"
        AktivitetType.ARBEID -> "Arbeid"
        AktivitetType.DISPONIBEL -> "Disponibel"
        AktivitetType.HVILE -> "Pause / hvile"
    }

val AktivitetType.kortnavn: String
    get() = if (this == AktivitetType.HVILE) "Pause" else navn

val AktivitetType.farge: Color
    get() = when (this) {
        AktivitetType.KJORING -> Kjoring
        AktivitetType.ARBEID -> Arbeid
        AktivitetType.DISPONIBEL -> Disponibel
        AktivitetType.HVILE -> Hvile
    }

val AktivitetType.ikon: ImageVector
    get() = when (this) {
        AktivitetType.KJORING -> Icons.Outlined.LocalShipping
        AktivitetType.ARBEID -> Icons.Outlined.Build
        AktivitetType.DISPONIBEL -> Icons.Outlined.HourglassEmpty
        AktivitetType.HVILE -> Icons.Outlined.Hotel
    }

/** Rekkefølgen knappene vises i. */
val Knapperekkefolge = listOf(AktivitetType.KJORING, AktivitetType.ARBEID, AktivitetType.DISPONIBEL, AktivitetType.HVILE)

// ---------- Formatering ----------

val Norsk: Locale = Locale.forLanguageTag("nb-NO")
private val klokkeFormat = DateTimeFormatter.ofPattern("HH:mm")
private val datoFormat = DateTimeFormatter.ofPattern("EEE d. MMM", Norsk)
private val langDatoFormat = DateTimeFormatter.ofPattern("EEEE d. MMMM", Norsk)

fun Instant.klokke(sone: ZoneId): String = klokkeFormat.format(atZone(sone))

/** «man. 14. des» (forkortelsene fra Android har selv punktum). */
fun LocalDate.kort(): String = datoFormat.format(this).trimEnd('.')

fun LocalDate.lang(): String = langDatoFormat.format(this).replaceFirstChar { it.titlecase(Norsk) }

/** «kl. 14:30» i dag, ellers «tir. 15. des kl. 14:30». */
fun Instant.tidspunkt(naa: Instant, sone: ZoneId): String {
    val dato = atZone(sone).toLocalDate()
    return if (dato == naa.atZone(sone).toLocalDate()) "kl. ${klokke(sone)}" else "${dato.kort()} kl. ${klokke(sone)}"
}

/** Nedtelling som «01:18» (timer:minutter). */
fun Duration.nedtelling(): String {
    val min = abs().toMinutes()
    return "%02d:%02d".format(min / 60, min % 60)
}

fun Duration.tekst(): String = somTekst()

fun Brudd.alvorlighetKode(): String = alvorlighet?.kode ?: "FATS"

fun Alvorlighet?.farge(): Color = when (this) {
    null, Alvorlighet.MI -> Arbeid
    Alvorlighet.SI -> Color(0xFFF97316)
    Alvorlighet.VSI, Alvorlighet.MSI -> BruddFarge
}

// ---------- Byggeklosser ----------

@Composable
fun FaneSide(
    modifier: Modifier = Modifier,
    tittel: String? = null,
    undertittel: String? = null,
    innhold: @Composable ColumnScope.() -> Unit,
) {
    // På brede skjermer (nettbrett, innerskjermen på Fold) holdes innholdet i en lesbar bredde midt på.
    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter,
    ) {
    Column(
        modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (tittel != null) {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Text(tittel, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (undertittel != null) {
                    Text(undertittel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        innhold()
        Spacer(Modifier.height(8.dp))
    }
    }
}

@Composable
fun Kort(
    modifier: Modifier = Modifier,
    kantfarge: Color? = null,
    innhold: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, kantfarge ?: MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = innhold)
    }
}

/** Korttittel med farget ikonboks til venstre og valgfri brikke til høyre. */
@Composable
fun KortTopp(
    tittel: String,
    ikon: ImageVector,
    farge: Color,
    undertittel: String? = null,
    hoyre: @Composable () -> Unit = {},
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(farge.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(ikon, contentDescription = null, tint = farge, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.padding(start = 10.dp).weight(1f)) {
            Text(tittel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (undertittel != null) {
                Text(undertittel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        hoyre()
    }
}

@Composable
fun Brikke(tekst: String, farge: Color, modifier: Modifier = Modifier, fet: Boolean = true) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = farge.copy(alpha = 0.16f),
        contentColor = farge,
    ) {
        Text(
            tekst,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (fet) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/** Fremdriftslinje med etikett og «verdi / grense». Fargen går mot gult og rødt nær grensen. */
@Composable
fun Fremdrift(etikett: String, verdi: Duration, grense: Duration, grunnfarge: Color = MaterialTheme.colorScheme.primary) {
    val andel = if (grense.isZero) 0f else (verdi.toMillis().toFloat() / grense.toMillis()).coerceAtLeast(0f)
    val farge = when {
        andel > 1f -> BruddFarge
        andel >= 0.85f -> Arbeid
        else -> grunnfarge
    }
    Column {
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
            Text(
                etikett, Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(verdi.tekst(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text(
                " / ${grense.tekst()}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(andel.coerceAtMost(1f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(farge),
            )
        }
    }
}

/** Grå rad med tittel, undertekst og noe til høyre (brukes i flere kort). */
@Composable
fun Inforad(
    tittel: String,
    tekst: String?,
    modifier: Modifier = Modifier,
    markering: Color? = null,
    bakgrunn: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
    hoyre: @Composable () -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bakgrunn)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (markering != null) {
            Box(
                Modifier
                    .width(6.dp)
                    .height(32.dp)
                    .clip(CircleShape)
                    .background(markering),
            )
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(tittel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            if (tekst != null) {
                Text(tekst, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(8.dp))
        hoyre()
    }
}

/** Liten boks med etikett og tall (nøkkeltall i rutenett). */
@Composable
fun Nokkeltall(etikett: String, verdi: String, modifier: Modifier = Modifier, grense: String? = null) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(10.dp),
    ) {
        Text(etikett, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(verdi, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (grense != null) {
                Text(
                    " / $grense",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
