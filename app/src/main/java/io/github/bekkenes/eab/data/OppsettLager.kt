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
import android.net.Uri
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
enum class Bildetype(val filnavn: String, val maksPiksler: Int, val png: Boolean) {
    Banner("banner.jpg", 1600, png = false),
    Logo("logo.png", 512, png = true), // PNG beholder gjennomsiktig bakgrunn
    Avatar("avatar.jpg", 512, png = false),
}

data class Oppsett(
    val firma: String = "",
    val sjafor: String = "",
    val forhaandsvarsel: Boolean = true,
    val autoGps: Boolean = false,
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
        val bildeversjon = longPreferencesKey("bildeversjon")
    }

    val oppsett: Flow<Oppsett> = context.oppsettStore.data.map { p ->
        Oppsett(
            firma = p[N.firma] ?: "",
            sjafor = p[N.sjafor] ?: "",
            forhaandsvarsel = p[N.forhaandsvarsel] ?: true,
            autoGps = p[N.autoGps] ?: false,
            bildeversjon = p[N.bildeversjon] ?: 0L,
        )
    }

    suspend fun settFirma(v: String) = context.oppsettStore.edit { it[N.firma] = v }
    suspend fun settSjafor(v: String) = context.oppsettStore.edit { it[N.sjafor] = v }
    suspend fun settForhaandsvarsel(v: Boolean) = context.oppsettStore.edit { it[N.forhaandsvarsel] = v }
    suspend fun settAutoGps(v: Boolean) = context.oppsettStore.edit { it[N.autoGps] = v }

    private fun bildefil(type: Bildetype) = File(context.filesDir, type.filnavn)

    /** Kopierer et valgt bilde inn i appens private mappe, nedskalert. */
    suspend fun lagreBilde(type: Bildetype, uri: Uri) {
        withContext(Dispatchers.IO) {
            val bitmap = context.contentResolver.openInputStream(uri)?.use { inn ->
                val bytes = inn.readBytes()
                dekod(bytes, type.maksPiksler)
            } ?: return@withContext
            bildefil(type).outputStream().use { ut -> bitmap.compress(if (type.png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 88, ut) }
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

    private fun dekod(bytes: ByteArray, maks: Int): Bitmap? {
        val grenser = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, grenser)
        var skala = 1
        while (grenser.outWidth / (skala * 2) >= maks || grenser.outHeight / (skala * 2) >= maks) skala *= 2
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = skala })
            ?: return null
        val storst = maxOf(bmp.width, bmp.height)
        if (storst <= maks) return bmp
        val f = maks.toFloat() / storst
        return Bitmap.createScaledBitmap(bmp, (bmp.width * f).toInt().coerceAtLeast(1), (bmp.height * f).toInt().coerceAtLeast(1), true)
    }
}
