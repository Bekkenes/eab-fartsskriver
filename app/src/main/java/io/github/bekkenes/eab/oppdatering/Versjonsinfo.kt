/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.oppdatering

/**
 * Innholdet i `versjon.json`, som GitHub Actions legger ved siden av APK-en på
 * forhåndsutgivelsen «utvikling».
 *
 * @property versjonskode Androids versionCode for bygget (byggnummeret i GitHub Actions).
 * @property apk filnavnet til APK-en på den samme utgivelsen.
 * @property sha256 sjekksummen til APK-en, som sjekkes etter nedlasting.
 */
data class Versjonsinfo(
    val versjonskode: Long,
    val versjonsnavn: String,
    val apk: String,
    val sha256: String,
    val commit: String = "",
)

/** Ren logikk for oppdateringen, uten Android, slik at den kan testes. */
object Oppdateringsregler {
    /** Alt hentes herfra. Appen laster aldri ned fra andre adresser. */
    const val UTGIVELSE = "https://github.com/Bekkenes/eab-fartsskriver/releases/download/utvikling/"
    const val VERSJONSFIL = UTGIVELSE + "versjon.json"

    /** Hvor mye vi godtar å lese av versjon.json og APK-en. */
    const val MAKS_VERSJONSFIL = 64 * 1024
    const val MAKS_APK = 100L * 1024 * 1024

    private val gyldigApkNavn = Regex("[A-Za-z0-9._-]{1,100}\\.apk")
    private val gyldigSha256 = Regex("[0-9a-f]{64}")

    fun erGyldig(info: Versjonsinfo): Boolean =
        info.versjonskode > 0 &&
            info.versjonsnavn.isNotBlank() && info.versjonsnavn.length <= 60 &&
            gyldigApkNavn.matches(info.apk) &&
            gyldigSha256.matches(info.sha256)

    /** Er [info] en nyere versjon enn den som er installert? */
    fun erNyere(installertKode: Long, info: Versjonsinfo): Boolean =
        erGyldig(info) && info.versjonskode > installertKode

    fun apkAdresse(info: Versjonsinfo): String {
        require(erGyldig(info)) { "Ugyldig versjonsinfo" }
        return UTGIVELSE + info.apk
    }

    fun hex(bytes: ByteArray): String = buildString(bytes.size * 2) {
        for (b in bytes) {
            val v = b.toInt() and 0xff
            append(HEX[v ushr 4])
            append(HEX[v and 0x0f])
        }
    }

    fun sammeSjekksum(forventet: String, faktisk: ByteArray): Boolean = forventet.lowercase() == hex(faktisk)

    private const val HEX = "0123456789abcdef"
}
