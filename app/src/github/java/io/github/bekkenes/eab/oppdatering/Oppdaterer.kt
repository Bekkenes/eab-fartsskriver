/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.oppdatering

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import io.github.bekkenes.eab.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Ser etter ny versjon på GitHub (versjonen som lastes ned fra GitHub eller eabapp.no).
 *
 * Appen henter `versjon.json` fra forhåndsutgivelsen «utvikling» på GitHub. Er det en nyere
 * versjon, åpner «Oppdater» nedlastingen i nettleseren, og Android installerer den derfra som
 * første gang. Appen installerer ikke noe selv og har ikke tillatelse til det, fordi Google Play
 * Protect blokkerer apper som kan installere andre apper. Ingenting om sjåføren sendes med.
 * F-Droid-versjonen har ikke denne koden.
 */
class Oppdaterer(context: Context) {

    private val context = context.applicationContext
    private val mutex = Mutex()

    private val _status = MutableStateFlow<OppdateringStatus>(OppdateringStatus.Ukjent)
    val status: StateFlow<OppdateringStatus> = _status.asStateFlow()

    /** Er oppdateringssjekken med i dette bygget? */
    val aktivert: Boolean get() = true

    /** Sjekker om det finnes en nyere versjon. */
    suspend fun sjekk() {
        if (!mutex.tryLock()) return
        try {
            _status.value = OppdateringStatus.Sjekker
            _status.value = withContext(Dispatchers.IO) {
                try {
                    val tekst = String(hent(Oppdateringsregler.VERSJONSFIL), Charsets.UTF_8)
                    val info = tolk(tekst)
                    when {
                        info == null -> OppdateringStatus.Feil("Fant ikke gyldig versjonsinformasjon på GitHub.")
                        Oppdateringsregler.erNyere(BuildConfig.VERSION_CODE.toLong(), info) -> OppdateringStatus.Tilgjengelig(info)
                        else -> OppdateringStatus.Nyeste
                    }
                } catch (e: Exception) {
                    Log.i("EAB", "Kunne ikke se etter oppdatering", e)
                    OppdateringStatus.Feil("Fikk ikke kontakt med GitHub. Sjekk nettet og prøv igjen.")
                }
            }
        } finally {
            mutex.unlock()
        }
    }

    /** Åpner nedlastingen av den nye versjonen i nettleseren. */
    fun lastNed(fra: Context, info: Versjonsinfo) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(Oppdateringsregler.apkAdresse(info)))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        fra.startActivity(intent)
    }

    private fun hent(adresse: String): ByteArray {
        val tilkobling = URL(adresse).openConnection() as HttpURLConnection
        try {
            tilkobling.connectTimeout = 15_000
            tilkobling.readTimeout = 30_000
            tilkobling.useCaches = false
            tilkobling.instanceFollowRedirects = true
            tilkobling.setRequestProperty("User-Agent", "EAB-Fartsskriver")
            val kode = tilkobling.responseCode
            if (kode != HttpURLConnection.HTTP_OK) throw IOException("HTTP $kode for $adresse")
            val maks = Oppdateringsregler.MAKS_VERSJONSFIL
            tilkobling.inputStream.use { inn ->
                val ut = ByteArrayOutputStream()
                val buffer = ByteArray(8 * 1024)
                while (true) {
                    val n = inn.read(buffer)
                    if (n < 0) break
                    ut.write(buffer, 0, n)
                    if (ut.size() > maks) throw IOException("Svaret er for stort")
                }
                return ut.toByteArray()
            }
        } finally {
            tilkobling.disconnect()
        }
    }

    private fun tolk(tekst: String): Versjonsinfo? = try {
        val j = JSONObject(tekst)
        Versjonsinfo(
            versjonskode = j.getLong("versjonskode"),
            versjonsnavn = j.getString("versjonsnavn"),
            apk = j.getString("apk"),
            sha256 = j.getString("sha256"),
            commit = j.optString("commit", ""),
        ).takeIf { Oppdateringsregler.erGyldig(it) }
    } catch (e: Exception) {
        null
    }
}
