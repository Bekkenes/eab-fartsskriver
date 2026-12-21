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
import android.util.AtomicFile
import android.util.Log
import io.github.bekkenes.eab.regelmotor.Aktivitet
import io.github.bekkenes.eab.regelmotor.AktivitetType
import io.github.bekkenes.eab.regelmotor.Brudd
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant

/**
 * Aktivitetsloggen, lagret som en JSON-fil i appens private mappe på telefonen.
 * Filen skrives atomisk, slik at en krasj midt i en skriving ikke ødelegger loggen.
 * Ingenting sendes ut av telefonen.
 */
class AktivitetLager(context: Context) {

    private val fil = AtomicFile(File(context.filesDir, "aktiviteter.json"))
    private val mutex = Mutex()
    private val _logg = MutableStateFlow(les())

    /** Hele loggen, sortert etter start. */
    val logg: StateFlow<List<Aktivitet>> = _logg.asStateFlow()

    /** Kalles etter hver endring (for eksempel for å planlegge varsler på nytt). */
    var vedEndring: ((List<Aktivitet>) -> Unit)? = null

    suspend fun bytt(type: AktivitetType, fra: Instant = Instant.now()) =
        endre { Loggendring.bytt(it, type, fra) }

    suspend fun startFri(fra: Instant = Instant.now()) = endre { Loggendring.startFri(it, fra) }

    suspend fun endreStart(indeks: Int, nyStart: Instant) =
        endre { Loggendring.endreStart(it, indeks, nyStart, Instant.now()) }

    suspend fun slett(indeks: Int) = endre { Loggendring.slett(it, indeks) }

    suspend fun leggTilMerknad(tekst: String, brudd: Brudd?) =
        endre { Loggendring.leggTilMerknad(it, tekst, brudd) }

    private suspend fun endre(endring: (List<Aktivitet>) -> List<Aktivitet>) {
        val ny = mutex.withLock {
            val ny = Loggendring.ryddGammelt(endring(_logg.value), Instant.now())
            withContext(Dispatchers.IO) { skriv(ny) }
            _logg.value = ny
            ny
        }
        vedEndring?.invoke(ny)
    }

    private fun les(): List<Aktivitet> = try {
        if (!fil.baseFile.exists()) emptyList() else {
            val tekst = String(fil.readFully(), Charsets.UTF_8)
            fraJson(tekst)
        }
    } catch (e: Exception) {
        Log.e("EAB", "Kunne ikke lese aktivitetsloggen", e)
        emptyList()
    }

    private fun skriv(logg: List<Aktivitet>) {
        val ut = fil.startWrite()
        try {
            ut.write(tilJson(logg).toByteArray(Charsets.UTF_8))
            fil.finishWrite(ut)
        } catch (e: Exception) {
            fil.failWrite(ut)
            throw e
        }
    }

    companion object {
        private const val VERSJON = 1

        fun tilJson(logg: List<Aktivitet>): String {
            val liste = JSONArray()
            logg.forEach { a ->
                liste.put(
                    JSONObject().apply {
                        put("type", a.type.name)
                        put("start", a.start.toEpochMilli())
                        a.slutt?.let { put("slutt", it.toEpochMilli()) }
                        a.merknad?.let { put("merknad", it) }
                        if (a.ferge) put("ferge", true)
                        if (a.fri) put("fri", true)
                    },
                )
            }
            return JSONObject().put("versjon", VERSJON).put("aktiviteter", liste).toString()
        }

        fun fraJson(tekst: String): List<Aktivitet> {
            val liste = JSONObject(tekst).getJSONArray("aktiviteter")
            return (0 until liste.length()).map { i ->
                val o = liste.getJSONObject(i)
                Aktivitet(
                    type = AktivitetType.valueOf(o.getString("type")),
                    start = Instant.ofEpochMilli(o.getLong("start")),
                    slutt = if (o.has("slutt")) Instant.ofEpochMilli(o.getLong("slutt")) else null,
                    merknad = if (o.has("merknad")) o.getString("merknad") else null,
                    ferge = o.optBoolean("ferge", false),
                    fri = o.optBoolean("fri", false),
                )
            }.sortedBy { it.start }
        }
    }
}
