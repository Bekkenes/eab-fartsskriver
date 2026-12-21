package io.github.bekkenes.eab.regelmotor

import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** Aktivitetstypene en fartsskriver skiller mellom. Pause og hvile registreres begge som [HVILE]. */
enum class AktivitetType { KJORING, ARBEID, DISPONIBEL, HVILE }

/**
 * En registrert aktivitet.
 *
 * @property slutt `null` betyr at aktiviteten pågår nå.
 * @property merknad fritekst, for eksempel en artikkel 12-begrunnelse. Brudd som overlapper en
 *   aktivitet med merknad, får merknaden med seg slik at sjåføren kan vise den ved kontroll.
 * @property ferge `true` når aktiviteten er kjøring eller arbeid om bord/av og på ferge eller tog
 *   som avbryter en hvileperiode (EU 561/2006 art. 9).
 * @property fri sjåføren har startet hvilen som ukehvile eller friperiode («Start ukehvile / fri»).
 *   Påvirker bare visningen: regelmotoren avgjør selv ut fra lengden om hvilen er døgn- eller ukehvile.
 */
data class Aktivitet(
    val type: AktivitetType,
    val start: Instant,
    val slutt: Instant?,
    val merknad: String? = null,
    val ferge: Boolean = false,
    val fri: Boolean = false,
)

/** Alvorlighetsgrad etter kommisjonsforordning (EU) 2016/403, vedlegg III. */
enum class Alvorlighet(val kode: String, val navn: String) {
    MI("MI", "Mindre alvorlig"),
    SI("SI", "Alvorlig"),
    VSI("VSI", "Svært alvorlig"),
    MSI("MSI", "Mest alvorlig"),
}

enum class Status { OK, VARSEL, BRUDD }

/**
 * Et regelbrudd.
 *
 * @property alvorlighet `null` for regler som ikke er kategorisert i 2016/403 (FATS og manglende kompensasjon).
 * @property melding hva bruddet gjelder, med tallene. Teksten lages av appen på brukerens språk.
 * @property avvik hvor mye grensen er overskredet (eller hvor mye hvile som mangler).
 * @property pagaar bruddet pågår fortsatt (for eksempel kjøring som fortsetter over grensen).
 */
data class Brudd(
    val regelId: String,
    val kilde: String,
    val fra: Instant,
    val til: Instant,
    val melding: Bruddmelding,
    val alvorlighet: Alvorlighet?,
    val avvik: Duration,
    val pagaar: Boolean = false,
    val art12Merknad: String? = null,
) {
    /** Meldingen på norsk. Appen oversetter [melding] selv. */
    val beskrivelse: String get() = melding.norsk()
}

/**
 * Innstillinger for beregningen.
 *
 * @property tidssone brukes for kalenderuke (mandag 00:00 – søndag 24:00) og nattarbeid.
 * @property nattStart/nattSlutt nattarbeid etter FATS § 5 nr. 8 er arbeid mellom 21:00 og 06:00.
 * @property varselFor hvor lenge før en grense statusen går fra OK til VARSEL.
 * @property fats om de norske arbeidstidsreglene (FATS) skal gjelde. FATS gjelder arbeid i Norge; sjåfører
 *   som bare kjører i andre land kan slå dem av. Arbeidstiden regnes fortsatt ut, men gir ingen brudd.
 */
data class Innstillinger(
    val tidssone: ZoneId = ZoneId.of("Europe/Oslo"),
    val nattStart: LocalTime = LocalTime.of(21, 0),
    val nattSlutt: LocalTime = LocalTime.of(6, 0),
    val varselFor: Duration = Duration.ofMinutes(30),
    val fats: Boolean = true,
)
