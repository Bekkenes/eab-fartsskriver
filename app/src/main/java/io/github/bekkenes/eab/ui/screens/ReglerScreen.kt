/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.ui.screens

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

private data class Regelpunkt(val overskrift: String, val tekst: String)

private data class Regelkort(
    val tittel: String,
    val merke: String,
    val sokeord: String,
    val punkter: List<Regelpunkt>,
)

private val Regelkortene = listOf(
    Regelkort(
        "Kjøretid (EU 561/2006)", "4t 30m • 9t/10t • 56t • 90t",
        "kjøretid daglig ukentlig to uker art 6",
        listOf(
            Regelpunkt("Sammenhengende kjøretid", "Høyst 4 timer og 30 minutter før påkrevd pause (art. 7)."),
            Regelpunkt("Daglig kjøretid", "Normalt høyst 9 timer mellom to døgnhviler. Kan utvides til 10 timer høyst 2 ganger per kalenderuke (art. 6 nr. 1)."),
            Regelpunkt("Ukentlig kjøretid", "Høyst 56 timer fra mandag 00:00 til søndag 24:00 (art. 6 nr. 2)."),
            Regelpunkt("To uker", "Høyst 90 timer til sammen i to påfølgende uker (art. 6 nr. 3)."),
        ),
    ),
    Regelkort(
        "Pauser i kjøretiden", "45 min eller 15 + 30 min",
        "pause 45 15 30 delt art 7",
        listOf(
            Regelpunkt("Normal pause", "Minst 45 minutter etter høyst 4t 30m kjøring."),
            Regelpunkt("Delt pause", "Kan deles: først minst 15 minutter, deretter minst 30 minutter, i den rekkefølgen."),
            Regelpunkt("Hva er pause", "Under pausen skal du ikke kjøre eller utføre annet arbeid. Disponibel tid regnes ikke som pause."),
        ),
    ),
    Regelkort(
        "Døgnhvile", "11t • 3 + 9t • redusert 9t (maks 3)",
        "døgnhvile hvile 11 9 3+9 redusert 24 timer art 8",
        listOf(
            Regelpunkt("Normal døgnhvile", "Minst 11 sammenhengende timer innen 24 timer etter forrige døgn- eller ukehvile."),
            Regelpunkt("Delt døgnhvile", "Først minst 3 timer, deretter minst 9 timer (til sammen minst 12 timer)."),
            Regelpunkt("Redusert døgnhvile", "Minst 9, men under 11 timer. Høyst 3 ganger mellom to ukehviler."),
        ),
    ),
    Regelkort(
        "Ukehvile", "45t normal • 24t redusert",
        "ukehvile 45 24 kompensasjon seks døgn art 8",
        listOf(
            Regelpunkt("Normal ukehvile", "Minst 45 sammenhengende timer. Skal starte senest etter seks 24-timersperioder fra slutten av forrige ukehvile."),
            Regelpunkt("Redusert ukehvile", "Minst 24 timer. I to påfølgende uker (mandag 00:00 til søndag 24:00) skal det være minst to ukehviler: to normale, eller én normal og én redusert. Du kan altså ikke ha to reduserte ukehviler på rad."),
            Regelpunkt("Ukehvile over to uker", "En ukehvile som går over to uker, kan regnes i den ene eller den andre uken, men ikke i begge (art. 8 nr. 9). Appen velger det som gir færrest brudd."),
            Regelpunkt("Kompensasjon", "Det som mangler på en redusert ukehvile, må tas samlet før utgangen av tredje uke etter, knyttet til en annen hvile på minst 9 timer (art. 8 nr. 6b og 7)."),
            Regelpunkt("Hvor ukehvilen tas", "Normal ukehvile, og hvile over 45 timer som kompensasjon, skal ikke tas i bilen, men på et egnet sted med gode sove- og sanitærforhold (art. 8 nr. 8). Redusert ukehvile kan tas i en bil som står stille og har køye."),
            Regelpunkt("Hjem hver fjerde uke", "Arbeidsgiveren skal legge opp arbeidet slik at du kan komme hjem (eller til firmaets base) for en normal ukehvile minst én gang i hver fireukersperiode (art. 8 nr. 8a)."),
            Regelpunkt("Internasjonal godstransport", "Kjører du internasjonalt og tar ukehvilen utenfor landet der firmaet holder til, kan du ha to reduserte ukehviler på rad, om du i fire påfølgende uker har minst fire ukehviler, hvorav minst to normale, og kompenserer før neste normale. Dette unntaket regner ikke appen med ennå."),
            Regelpunkt("Start ukehvile / fri", "Knappen på Oversikt starter hvile og viser når den holder som redusert (24t) og normal (45t) ukehvile, og når eventuell kompensasjon er tatt. En hel uke med fri eller ferie regnes ikke som brudd."),
        ),
    ),
    Regelkort(
        "Arbeidstid (FATS)", "Maks 6t • 48t/60t • 10t natt",
        "arbeidstid fats 6t 30 45 48 60 nattarbeid 10t 21 06 pause",
        listOf(
            Regelpunkt("Pause i arbeidstiden", "Høyst 6 timer sammenhengende arbeid (kjøring og annet arbeid). Ved 6–9 timer arbeid til sammen kreves minst 30 minutter pause, over 9 timer minst 45 minutter. Pausen kan deles i deler på minst 15 minutter (§ 15)."),
            Regelpunkt("Ukentlig arbeidstid", "Høyst 60 timer i én uke, og i gjennomsnitt høyst 48 timer. Appen viser snittet over de siste 16 ukene (§ 13)."),
            Regelpunkt("Nattarbeid", "Arbeid mellom kl. 21:00 og 06:00 er nattarbeid. Da er arbeidstiden høyst 10 timer i løpet av 24 timer (§ 5 nr. 8 og § 12)."),
            Regelpunkt("Disponibel tid", "Tid du må være tilgjengelig, men ikke arbeider, er verken arbeidstid eller pause."),
        ),
    ),
    Regelkort(
        "Unntak (artikkel 12 og ferge/tog)", "Art. 12 • Ferge/tog",
        "unntak artikkel 12 art 12 ferge tog parkering nødsituasjon art 9",
        listOf(
            Regelpunkt("Artikkel 12", "Du kan avvike fra reglene for å nå et egnet stoppested når det trengs for sikkerheten til personer, kjøretøy eller last. Årsaken skal skrives ned straks du stopper, for eksempel på utskriften fra fartsskriveren. Appen lar deg lagre merknaden sammen med bruddet."),
            Regelpunkt("Ferge og tog", "Normal døgnhvile eller ukehvile kan avbrytes høyst 2 ganger, til sammen høyst 1 time, for å kjøre av eller på ferge eller tog, når du har tilgang til køye eller sovekabin (art. 9)."),
        ),
    ),
    Regelkort(
        "Om appen og regelverket", "Hjelpemiddel",
        "om appen ansvar fartsskriver versjon",
        listOf(
            Regelpunkt("Hjelpemiddel", "Appen erstatter ikke fartsskriveren i bilen. Ved kontroll er det fartsskriveren og regelverket som gjelder."),
            Regelpunkt("Alvorlighet", "Brudd på EU 561/2006 merkes MI, SI, VSI eller MSI etter kommisjonsforordning (EU) 2016/403. FATS-brudd har ingen slik kode."),
        ),
    ),
)

@Composable
fun ReglerScreen(modifier: Modifier = Modifier) {
    var sok by rememberSaveable { mutableStateOf("") }
    val q = sok.trim().lowercase()
    val treff = Regelkortene.filter { k ->
        q.isEmpty() || k.tittel.lowercase().contains(q) || k.merke.lowercase().contains(q) || k.sokeord.contains(q) ||
            k.punkter.any { it.overskrift.lowercase().contains(q) || it.tekst.lowercase().contains(q) }
    }
    FaneSide(modifier, "Regelverk", "EU 561/2006 (kjøre- og hviletid) og FATS (arbeidstid)") {
        OutlinedTextField(
            value = sok,
            onValueChange = { sok = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(50),
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            placeholder = { Text("Søk i regler (f.eks. ferge, 90t, nattarbeid, art 12)") },
        )
        if (treff.isEmpty()) {
            Text("Ingen regler passet med «$sok».", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        treff.forEachIndexed { i, k -> RegelkortVisning(k, startApen = i == 0 || q.isNotEmpty()) }
        Kilder()
    }
}

@Composable
private fun RegelkortVisning(k: Regelkort, startApen: Boolean) {
    var apen by rememberSaveable(k.tittel, startApen) { mutableStateOf(startApen) }
    Kort(Modifier.clickable { apen = !apen }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(k.tittel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(k.merke, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            Icon(if (apen) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = if (apen) "Lukk" else "Åpne")
        }
        AnimatedVisibility(apen) {
            Column {
                k.punkter.forEach { p ->
                    Text(
                        buildAnnotatedString {
                            append("• ")
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(p.overskrift + ": ") }
                            append(p.tekst)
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
        Text("Regelverk ${Regelverk.VERSJON}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(
            "Beregningene bygger på reglene under, kontrollert ${Regelverk.kontrollertPer.kort()} ${Regelverk.kontrollertPer.year}. " +
                "Reglene oppdateres med nye versjoner av appen.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Regelverk.kilder.forEach { k ->
            Column(Modifier.clickable { uri.openUri(k.url) }) {
                Text(k.kortnavn, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    k.tittel,
                    style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.Underline),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
