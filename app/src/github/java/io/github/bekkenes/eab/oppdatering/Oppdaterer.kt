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
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import io.github.bekkenes.eab.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Oppdatering fra GitHub (versjonen som lastes ned fra GitHub eller eabapp.no).
 *
 * Appen henter `versjon.json` fra forhåndsutgivelsen «utvikling» på GitHub. Er det en nyere
 * versjon, kan sjåføren laste ned APK-en, som sjekkes mot sjekksummen før Android spør om den
 * skal installeres. Ingenting om sjåføren eller loggen sendes med, bare vanlige nettforespørsler
 * til GitHub. F-Droid-versjonen har ikke denne koden; der oppdaterer F-Droid appen.
 */
class Oppdaterer(context: Context) {

    private val context = context.applicationContext
    private val mutex = Mutex()
    private val mappe get() = File(context.cacheDir, "oppdatering")

    private val _status = MutableStateFlow<OppdateringStatus>(OppdateringStatus.Ukjent)
    val status: StateFlow<OppdateringStatus> = _status.asStateFlow()

    /** Er oppdatering inne i appen med i dette bygget? */
    val aktivert: Boolean get() = true

    /** Sjekker om det finnes en nyere versjon. Gjør ingenting om en nedlasting pågår. */
    suspend fun sjekk() {
        if (!mutex.tryLock()) return
        try {
            val forrige = _status.value
            if (forrige is OppdateringStatus.Klar) return
            _status.value = OppdateringStatus.Sjekker
            _status.value = withContext(Dispatchers.IO) {
                try {
                    val info = tolk(String(hent(Oppdateringsregler.VERSJONSFIL, Oppdateringsregler.MAKS_VERSJONSFIL.toLong()), Charsets.UTF_8))
                    when {
                        info == null -> OppdateringStatus.Feil("Fant ikke gyldig versjonsinformasjon på GitHub.")
                        Oppdateringsregler.erNyere(BuildConfig.VERSION_CODE.toLong(), info) -> OppdateringStatus.Tilgjengelig(info)
                        else -> {
                            mappe.deleteRecursively() // gammel nedlasting trengs ikke lenger
                            OppdateringStatus.Nyeste
                        }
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

    /** Laster ned APK-en og sjekker sjekksummen. */
    suspend fun lastNed(info: Versjonsinfo) {
        if (!mutex.tryLock()) return
        try {
            _status.value = OppdateringStatus.LasterNed(info, 0)
            _status.value = withContext(Dispatchers.IO) {
                try {
                    mappe.mkdirs()
                    val del = File(mappe, "nedlasting.del")
                    val ferdig = File(mappe, "eab-oppdatering.apk")
                    del.delete()
                    ferdig.delete()
                    val sha = MessageDigest.getInstance("SHA-256")
                    aapne(Oppdateringsregler.apkAdresse(info)).let { tilkobling ->
                        try {
                            val storrelse = tilkobling.contentLengthLong
                            if (storrelse > Oppdateringsregler.MAKS_APK) throw IOException("APK-en er for stor")
                            var lest = 0L
                            var sistProsent = -1
                            tilkobling.inputStream.use { inn ->
                                del.outputStream().use { ut ->
                                    val buffer = ByteArray(64 * 1024)
                                    while (true) {
                                        val n = inn.read(buffer)
                                        if (n < 0) break
                                        lest += n
                                        if (lest > Oppdateringsregler.MAKS_APK) throw IOException("APK-en er for stor")
                                        sha.update(buffer, 0, n)
                                        ut.write(buffer, 0, n)
                                        val prosent = if (storrelse > 0) (lest * 100 / storrelse).toInt().coerceIn(0, 100) else null
                                        if (prosent != sistProsent) {
                                            sistProsent = prosent ?: -1
                                            _status.value = OppdateringStatus.LasterNed(info, prosent)
                                        }
                                    }
                                }
                            }
                        } finally {
                            tilkobling.disconnect()
                        }
                    }
                    if (!Oppdateringsregler.sammeSjekksum(info.sha256, sha.digest())) {
                        del.delete()
                        OppdateringStatus.Feil("Nedlastingen ble ikke riktig (sjekksummen stemmer ikke). Prøv igjen.", info)
                    } else if (!del.renameTo(ferdig)) {
                        OppdateringStatus.Feil("Kunne ikke lagre oppdateringen på telefonen.", info)
                    } else {
                        OppdateringStatus.Klar(info, ferdig)
                    }
                } catch (e: Exception) {
                    Log.i("EAB", "Nedlasting av oppdatering feilet", e)
                    OppdateringStatus.Feil("Nedlastingen stoppet. Sjekk nettet og prøv igjen.", info)
                }
            }
        } finally {
            mutex.unlock()
        }
    }

    /** Har appen lov til å be Android installere oppdateringer? */
    fun kanInstallere(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    /** Åpner innstillingen der sjåføren gir appen lov til å installere oppdateringer. */
    fun aapneTillatelse(fra: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        fra.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + context.packageName))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /** Lar Android vise «Vil du oppdatere appen?». Dataene beholdes, fordi signaturen er den samme. */
    fun installer(fra: Context, fil: File) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".oppdatering", fil)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        fra.startActivity(intent)
    }

    private fun aapne(adresse: String): HttpURLConnection {
        val tilkobling = URL(adresse).openConnection() as HttpURLConnection
        tilkobling.connectTimeout = 15_000
        tilkobling.readTimeout = 30_000
        tilkobling.useCaches = false
        tilkobling.instanceFollowRedirects = true
        tilkobling.setRequestProperty("User-Agent", "EAB-Fartsskriver")
        val kode = tilkobling.responseCode
        if (kode != HttpURLConnection.HTTP_OK) {
            tilkobling.disconnect()
            throw IOException("HTTP $kode for $adresse")
        }
        return tilkobling
    }

    private fun hent(adresse: String, maks: Long): ByteArray {
        val tilkobling = aapne(adresse)
        try {
            tilkobling.inputStream.use { inn ->
                val bytes = inn.readNBytesKompat(maks + 1)
                if (bytes.size > maks) throw IOException("Svaret er for stort")
                return bytes
            }
        } finally {
            tilkobling.disconnect()
        }
    }

    private fun java.io.InputStream.readNBytesKompat(maks: Long): ByteArray {
        val ut = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (ut.size() < maks) {
            val n = read(buffer, 0, minOf(buffer.size.toLong(), maks - ut.size()).toInt())
            if (n < 0) break
            ut.write(buffer, 0, n)
        }
        return ut.toByteArray()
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
