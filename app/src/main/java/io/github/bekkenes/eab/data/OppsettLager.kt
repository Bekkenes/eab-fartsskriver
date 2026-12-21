/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

private val Context.oppsettStore: DataStore<Preferences> by preferencesDataStore(name = "oppsett")

/** Bildene sjåføren kan legge på forsiden. */
/**
 * Bildene sjåføren kan legge på forsiden. [forhold] er bredde/høyde etter beskjæring,
 * og [rund] betyr at bildet vises i en sirkel.
 */
enum class Bildetype(val filnavn: String, val maksPiksler: Int, val png: Boolean, val forhold: Float, val rund: Boolean = false) {
    Banner("banner.jpg", 1800, png = false, forhold = 3f),
    Logo("logo.png", 512, png = true, forhold = 1f), // PNG beholder gjennomsiktig bakgrunn
    Avatar("avatar.jpg", 512, png = false, forhold = 1f, rund = true),
}

data class Oppsett(
    val firma: String = "",
    val sjafor: String = "",
    val forhaandsvarsel: Boolean = true,
    val autoGps: Boolean = false,
    /** Se etter ny versjon på GitHub når appen starter (bare i GitHub-versjonen). */
    val sjekkOppdatering: Boolean = true,
    /** De norske arbeidstidsreglene (FATS). Kan slås av av sjåfører som ikke jobber i Norge. */
    val fats: Boolean = true,
    /** Endres hver gang et bilde byttes, slik at skjermen laster bildene på nytt. */
    val bildeversjon: Long = 0,
)

/** Innstillinger i DataStore og bilder som filer i appens private mappe. Alt blir på telefonen. */
class OppsettLager(private val context: Context) {

    private object N {
        val firma = stringPreferencesKey("firma")
        val sjafor = stringPreferencesKey("sjafor")
        val forhaandsvarsel = booleanPreferencesKey("forhaandsvarsel")
        val autoGps = booleanPreferencesKey("auto_gps")
        val sjekkOppdatering = booleanPreferencesKey("sjekk_oppdatering")
        val bildeversjon = longPreferencesKey("bildeversjon")
        val fats = booleanPreferencesKey("fats")
    }

    val oppsett: Flow<Oppsett> = context.oppsettStore.data.map { p ->
        Oppsett(
            firma = p[N.firma] ?: "",
            sjafor = p[N.sjafor] ?: "",
            forhaandsvarsel = p[N.forhaandsvarsel] ?: true,
            autoGps = p[N.autoGps] ?: false,
            sjekkOppdatering = p[N.sjekkOppdatering] ?: true,
            fats = p[N.fats] ?: true,
            bildeversjon = p[N.bildeversjon] ?: 0L,
        )
    }

    suspend fun settFirma(v: String) = context.oppsettStore.edit { it[N.firma] = v }
    suspend fun settSjafor(v: String) = context.oppsettStore.edit { it[N.sjafor] = v }
    suspend fun settForhaandsvarsel(v: Boolean) = context.oppsettStore.edit { it[N.forhaandsvarsel] = v }
    suspend fun settAutoGps(v: Boolean) = context.oppsettStore.edit { it[N.autoGps] = v }
    suspend fun settSjekkOppdatering(v: Boolean) = context.oppsettStore.edit { it[N.sjekkOppdatering] = v }
    suspend fun settFats(v: Boolean) = context.oppsettStore.edit { it[N.fats] = v }

    private fun bildefil(type: Bildetype) = File(context.filesDir, type.filnavn)

    /**
     * Leser et valgt bilde for beskjæring. Bildet roteres riktig (EXIF) og skaleres ned
     * til høyst [MAKS_BESKJAERING] piksler på lengste side.
     */
    suspend fun lesForBeskjaering(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val kilde = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(kilde) { dekoder, info, _ ->
                    dekoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val storst = maxOf(info.size.width, info.size.height)
                    var skala = 1
                    while (storst / (skala * 2) >= MAKS_BESKJAERING) skala *= 2
                    dekoder.setTargetSampleSize(skala)
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { inn -> dekod(inn.readBytes(), MAKS_BESKJAERING) }
            }
        } catch (e: Exception) {
            null
        }
    }

    /** Lagrer et ferdig beskåret bilde i appens private mappe, nedskalert. */
    suspend fun lagreBilde(type: Bildetype, bilde: Bitmap) {
        withContext(Dispatchers.IO) {
            val skalert = nedskaler(bilde, type.maksPiksler)
            bildefil(type).outputStream().use { ut ->
                skalert.compress(if (type.png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 88, ut)
            }
        }
        okBildeversjon()
    }

    suspend fun fjernBilder() {
        withContext(Dispatchers.IO) { Bildetype.entries.forEach { bildefil(it).delete() } }
        okBildeversjon()
    }

    suspend fun lesBilde(type: Bildetype): Bitmap? = withContext(Dispatchers.IO) {
        val f = bildefil(type)
        if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
    }

    private suspend fun okBildeversjon() = context.oppsettStore.edit {
        it[N.bildeversjon] = (it[N.bildeversjon] ?: 0L) + 1
    }

    companion object {
        const val MAKS_BESKJAERING = 2048
    }

    private fun dekod(bytes: ByteArray, maks: Int): Bitmap? {
        val grenser = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, grenser)
        var skala = 1
        while (grenser.outWidth / (skala * 2) >= maks || grenser.outHeight / (skala * 2) >= maks) skala *= 2
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = skala })
            ?: return null
        return nedskaler(bmp, maks)
    }

    private fun nedskaler(bmp: Bitmap, maks: Int): Bitmap {
        val storst = maxOf(bmp.width, bmp.height)
        if (storst <= maks) return bmp
        val f = maks.toFloat() / storst
        return Bitmap.createScaledBitmap(bmp, (bmp.width * f).toInt().coerceAtLeast(1), (bmp.height * f).toInt().coerceAtLeast(1), true)
    }
}
