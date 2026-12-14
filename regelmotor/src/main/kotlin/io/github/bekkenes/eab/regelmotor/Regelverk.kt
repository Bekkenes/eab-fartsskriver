package io.github.bekkenes.eab.regelmotor

import java.time.LocalDate

/** En rettskilde regelmotoren bygger på. */
data class Rettskilde(val kortnavn: String, val tittel: String, val url: String)

/**
 * Hvilken versjon av regelverket motoren implementerer. Reglene ligger i koden og oppdateres
 * med nye appversjoner. Appen viser dette i Regler-fanen.
 */
object Regelverk {
    /** Øk ved hver endring i regler eller tall. */
    const val VERSJON = "2026.1"

    /** Datoen tallene sist ble kontrollert mot kildene. */
    val kontrollertPer: LocalDate = LocalDate.of(2026, 12, 14)

    val EU_561 = Rettskilde(
        kortnavn = "EU 561/2006",
        tittel = "Forordning (EF) nr. 561/2006 om kjøre- og hviletid, som endret ved forordning (EU) 2020/1054",
        url = "https://eur-lex.europa.eu/eli/reg/2006/561/oj",
    )
    val EU_2016_403 = Rettskilde(
        kortnavn = "EU 2016/403",
        tittel = "Kommisjonsforordning (EU) 2016/403 om klassifisering av alvorlige overtredelser (MI, SI, VSI, MSI)",
        url = "https://eur-lex.europa.eu/eli/reg/2016/403/oj",
    )
    val FATS = Rettskilde(
        kortnavn = "FATS",
        tittel = "Forskrift om arbeidstid innenfor vegtransport",
        url = "https://arbeidstilsynet.no/regelverk/forskrifter/forskrift-om-arbeidstid-innenfor-vegtransport/",
    )

    val kilder: List<Rettskilde> = listOf(EU_561, EU_2016_403, FATS)

    /** Kort tekst for visning, for eksempel i Regler-fanen. */
    val beskrivelse: String =
        "Regelverk $VERSJON: EU 561/2006 som endret ved 2020/1054, alvorlighet etter 2016/403, " +
            "FATS (forskrift om arbeidstid innenfor vegtransport). Kontrollert $kontrollertPer."
}
