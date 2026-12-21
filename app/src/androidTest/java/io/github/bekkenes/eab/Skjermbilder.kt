/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab

import android.app.LocaleManager
import android.os.LocaleList
import android.content.ContentValues
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.bekkenes.eab.regelmotor.AktivitetType
import io.github.bekkenes.eab.regelmotor.AktivitetType.ARBEID
import io.github.bekkenes.eab.regelmotor.AktivitetType.DISPONIBEL
import io.github.bekkenes.eab.regelmotor.AktivitetType.HVILE
import io.github.bekkenes.eab.regelmotor.AktivitetType.KJORING
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Tar skjermbilder av appen med oppdiktede eksempeldata, til nettsiden og README.
 * Kjøres av .github/workflows/skjermbilder.yml på en emulator. Bildene lagres i
 * Pictures/eab-skjermbilder på emulatoren.
 */
@RunWith(AndroidJUnit4::class)
class Skjermbilder {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val instrumentasjon = InstrumentationRegistry.getInstrumentation()
    private val app get() = instrumentasjon.targetContext.applicationContext as EabApplication
    private val sone = ZoneId.of("Europe/Oslo")

    @Test
    fun taSkjermbilder() {
        runBlocking { leggInnEksempeldata() }
        // Norsk får de vanlige filnavnene (nettsiden og F-Droid bruker dem), engelsk får «en-» foran.
        listOf("nb" to "", "en" to "en-").forEach { (sprak, prefiks) ->
            settSprak(sprak)
            ActivityScenario.launch(MainActivity::class.java).use {
                vent()
                ta(prefiks + "oversikt")
                listOf("Logg" to "logg", "Regler" to "regler", "Oppsett" to "oppsett").forEach { (fane, navn) ->
                    compose.onNodeWithTag("fane_$fane").performClick()
                    vent()
                    ta(prefiks + navn)
                }
            }
        }
        settSprak(null)
    }

    /** Språket i appen (emulatoren kjører Android 14, så LocaleManager finnes). */
    private fun settSprak(kode: String?) {
        instrumentasjon.runOnMainSync {
            instrumentasjon.targetContext.getSystemService(LocaleManager::class.java).applicationLocales =
                if (kode == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(kode)
        }
        Thread.sleep(500)
    }

    /** En vanlig arbeidsuke for en oppdiktet sjåfør. Ingen ekte personer eller firma. */
    private suspend fun leggInnEksempeldata() {
        app.oppsett.settFirma("Eksempel Transport AS")
        app.oppsett.settSjafor("Kari Nordmann")
        app.oppsett.settForhaandsvarsel(false)
        app.oppsett.settAutoGps(false)
        app.oppsett.settSjekkOppdatering(false)

        val naa = Instant.now()
        val idag = naa.atZone(sone).toLocalDate()
        val dag: List<Pair<AktivitetType, Long>> = listOf(
            ARBEID to 20, KJORING to 150, HVILE to 45, KJORING to 140,
            ARBEID to 30, DISPONIBEL to 20, KJORING to 120, ARBEID to 25,
        )
        for (n in 7L downTo 1L) {
            val dato: LocalDate = idag.minusDays(n)
            if (dato.dayOfWeek == DayOfWeek.SATURDAY || dato.dayOfWeek == DayOfWeek.SUNDAY) continue
            var t = dato.atTime(LocalTime.of(6, 0)).atZone(sone).toInstant()
            for ((type, min) in dag) {
                app.lager.bytt(type, t)
                t = t.plus(Duration.ofMinutes(min))
            }
            app.lager.bytt(HVILE, t)
        }
        // I dag: underveis i andre kjøreøkt.
        var t = naa.minus(Duration.ofMinutes(15 + 140 + 45 + 50))
        for ((type, min) in listOf(ARBEID to 15L, KJORING to 140L, HVILE to 45L)) {
            app.lager.bytt(type, t)
            t = t.plus(Duration.ofMinutes(min))
        }
        app.lager.bytt(KJORING, t)
    }

    private fun vent() {
        compose.waitForIdle()
        Thread.sleep(1500)
        compose.waitForIdle()
    }

    private fun ta(navn: String) {
        val bilde: Bitmap = instrumentasjon.uiAutomation.takeScreenshot() ?: error("Fikk ikke skjermbilde")
        val resolver = instrumentasjon.targetContext.contentResolver
        val verdier = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$navn.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/eab-skjermbilder")
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, verdier) ?: error("Kunne ikke lagre $navn")
        resolver.openOutputStream(uri)!!.use { bilde.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
