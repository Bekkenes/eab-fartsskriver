/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.ui.screens

import android.content.res.Resources
import androidx.annotation.StringRes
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.bekkenes.eab.R
import io.github.bekkenes.eab.regelmotor.AktivitetType
import io.github.bekkenes.eab.regelmotor.Alvorlighet
import io.github.bekkenes.eab.regelmotor.Brudd
import io.github.bekkenes.eab.regelmotor.Bruddmelding
import io.github.bekkenes.eab.regelmotor.DognhvileKrav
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

@get:StringRes
val AktivitetType.navnRes: Int
    get() = when (this) {
        AktivitetType.KJORING -> R.string.mode_kjoring
        AktivitetType.ARBEID -> R.string.mode_arbeid
        AktivitetType.DISPONIBEL -> R.string.mode_disponibel
        AktivitetType.HVILE -> R.string.mode_pause
    }

@get:StringRes
val AktivitetType.kortnavnRes: Int
    get() = if (this == AktivitetType.HVILE) R.string.mode_pause_kort else navnRes

@Composable
fun AktivitetType.navn(): String = stringResource(navnRes)

@Composable
fun AktivitetType.kortnavn(): String = stringResource(kortnavnRes)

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

/**
 * Tall, datoer og klokkeslett på appens språk. Settes av [io.github.bekkenes.eab.MainActivity]
 * hver gang skjermen lages (også når språket byttes).
 */
object Format {
    var locale: Locale = Locale.getDefault()
        private set
    private var varighet = "%1\$dt %2\$02dm"
    private var klIdag = "kl. %1\$s"
    private var klDato = "%1\$s kl. %2\$s"
    private var datoKort: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d. MMM", locale)
    private var datoLang: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE d. MMMM", locale)
    internal val klokke: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun oppdater(res: Resources) {
        locale = res.configuration.locales[0]
        varighet = res.getString(R.string.fmt_varighet)
        klIdag = res.getString(R.string.fmt_kl_idag)
        klDato = res.getString(R.string.fmt_kl_dato)
        datoKort = DateTimeFormatter.ofPattern(res.getString(R.string.fmt_dato_kort), locale)
        datoLang = DateTimeFormatter.ofPattern(res.getString(R.string.fmt_dato_lang), locale)
    }

    fun varighet(d: Duration): String {
        val min = d.abs().toMinutes()
        return (if (d.isNegative) "-" else "") + String.format(locale, varighet, min / 60, min % 60)
    }

    fun kort(dato: LocalDate): String = datoKort.format(dato).trimEnd('.')
    fun lang(dato: LocalDate): String = datoLang.format(dato).replaceFirstChar { it.titlecase(locale) }
    fun klIdag(kl: String): String = String.format(locale, klIdag, kl)
    fun klDato(dato: String, kl: String): String = String.format(locale, klDato, dato, kl)
}

fun Instant.klokke(sone: ZoneId): String = Format.klokke.format(atZone(sone))

/** «man. 14. des» / «Mon 14 Dec». */
fun LocalDate.kort(): String = Format.kort(this)

fun LocalDate.lang(): String = Format.lang(this)

/** «kl. 14:30» i dag, ellers «tir. 15. des kl. 14:30». */
fun Instant.tidspunkt(naa: Instant, sone: ZoneId): String {
    val dato = atZone(sone).toLocalDate()
    return if (dato == naa.atZone(sone).toLocalDate()) Format.klIdag(klokke(sone)) else Format.klDato(dato.kort(), klokke(sone))
}

/** Nedtelling som «01:18» (timer:minutter). */
fun Duration.nedtelling(): String {
    val min = abs().toMinutes()
    return "%02d:%02d".format(min / 60, min % 60)
}

fun Duration.tekst(): String = Format.varighet(this)

fun Brudd.alvorlighetKode(): String = alvorlighet?.kode ?: "FATS"

@Composable
fun Alvorlighet.visningsnavn(): String = stringResource(
    when (this) {
        Alvorlighet.MI -> R.string.alv_mi
        Alvorlighet.SI -> R.string.alv_si
        Alvorlighet.VSI -> R.string.alv_vsi
        Alvorlighet.MSI -> R.string.alv_msi
    },
)

/** Bruddet som tekst på appens språk. */
@Composable
fun Brudd.tekst(): String {
    val r = LocalContext.current.resources
    return bruddtekst(r, melding)
}

fun bruddtekst(r: Resources, m: Bruddmelding): String = when (m) {
    is Bruddmelding.SammenhengendeKjoring -> r.getString(R.string.bm_sammenhengende_kjoring, m.kjort.tekst())
    is Bruddmelding.DagligKjoringOver10 -> r.getString(R.string.bm_daglig_over_10, m.kjort.tekst())
    is Bruddmelding.DagligKjoringOver9 -> r.getString(R.string.bm_daglig_over_9, m.kjort.tekst())
    is Bruddmelding.UkentligKjoring -> r.getString(R.string.bm_ukentlig_kjoring, m.kjort.tekst())
    is Bruddmelding.ToUkersKjoring -> r.getString(R.string.bm_to_ukers_kjoring, m.kjort.tekst())
    is Bruddmelding.DognhvileForKort -> r.getString(
        R.string.bm_dognhvile_for_kort,
        m.hvile.tekst(),
        r.getString(
            when (m.type) {
                DognhvileKrav.DELT -> R.string.bm_krav_delt
                DognhvileKrav.REDUSERT -> R.string.bm_krav_redusert
                DognhvileKrav.NORMAL -> R.string.bm_krav_normal
            },
        ),
        m.krav.tekst(),
    )
    is Bruddmelding.DognhvileReduserteBrukt -> r.getString(R.string.bm_reduserte_brukt, m.hvile.tekst())
    is Bruddmelding.UkehvileForSent -> r.getString(R.string.bm_ukehvile_for_sent, m.forSent.tekst())
    is Bruddmelding.UkehvileOvertid -> r.getString(R.string.bm_ukehvile_overtid, m.forSent.tekst())
    is Bruddmelding.KompensasjonMangler -> r.getString(R.string.bm_kompensasjon_mangler, m.behov.tekst())
    is Bruddmelding.IngenNormalUkehvile -> m.lengste?.let {
        r.getString(R.string.bm_ingen_normal_lengste, m.uke1, m.uke2, it.tekst())
    } ?: r.getString(R.string.bm_ingen_normal, m.uke1, m.uke2)
    is Bruddmelding.BareEnUkehvile -> r.getString(R.string.bm_bare_en_ukehvile, m.uke1, m.uke2)
    is Bruddmelding.ArbeidUtenPause -> r.getString(R.string.bm_arbeid_uten_pause, m.arbeid.tekst())
    is Bruddmelding.ForLitePause -> r.getString(R.string.bm_for_lite_pause, m.pauser.tekst(), m.arbeid.tekst(), m.krav.tekst())
    is Bruddmelding.Nattarbeid -> r.getString(R.string.bm_nattarbeid, m.arbeid.tekst())
    is Bruddmelding.UkentligArbeid -> r.getString(R.string.bm_ukentlig_arbeid, m.arbeid.tekst())
}

private val ArtNrOg = Regex("""art\. (\d+) nr\. (\w+) og (\w+)""")
private val ArtNr = Regex("""art\. (\d+) nr\. (\w+)""")
private val Art = Regex("""art\. (\d+)""")

/** Henvisningen fra regelmotoren («EU 561/2006 art. 8 nr. 6») på appens språk. */
@Composable
fun Brudd.kildeTekst(): String {
    val r = LocalContext.current.resources
    ArtNrOg.find(kilde)?.let { m ->
        val (a, b, c) = m.destructured
        return kilde.replaceRange(m.range, r.getString(R.string.kilde_art_nr_og, a, b, c))
    }
    ArtNr.find(kilde)?.let { m ->
        val (a, b) = m.destructured
        return kilde.replaceRange(m.range, r.getString(R.string.kilde_art_nr, a, b))
    }
    Art.find(kilde)?.let { m ->
        return kilde.replaceRange(m.range, r.getString(R.string.kilde_art, m.groupValues[1]))
    }
    return kilde
}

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
