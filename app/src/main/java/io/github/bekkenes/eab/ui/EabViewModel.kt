/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.bekkenes.eab.EabApplication
import io.github.bekkenes.eab.data.Bildetype
import io.github.bekkenes.eab.data.Oppsett
import io.github.bekkenes.eab.regelmotor.Aktivitet
import io.github.bekkenes.eab.regelmotor.AktivitetType
import io.github.bekkenes.eab.regelmotor.Brudd
import io.github.bekkenes.eab.regelmotor.Dagsoversikt
import io.github.bekkenes.eab.regelmotor.Periode
import io.github.bekkenes.eab.regelmotor.Sammendrag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/** Alt skjermene trenger, regnet ut på nytt ved hver endring og hvert 15. sekund. */
data class Skjermdata(
    val naa: Instant,
    val tidssone: ZoneId,
    val logg: List<Aktivitet>,
    val sammendrag: Sammendrag,
    val perioder: List<Periode>,
    val historikk: List<Dagsoversikt>,
) {
    /** Aktiviteten som pågår nå (siste åpne i loggen). */
    val pagaaende: Aktivitet? get() = logg.lastOrNull()?.takeIf { it.slutt == null }
}

class EabViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as EabApplication

    private val tikk = flow {
        while (true) {
            emit(Unit)
            delay(15_000)
        }
    }

    val data: StateFlow<Skjermdata?> = combine(app.lager.logg, app.oppsett.oppsett, tikk) { logg, oppsett, _ ->
        val naa = Instant.now()
        val motor = app.motor(oppsett.fats)
        val tidslinje = motor.tidslinje(logg, naa)
        Skjermdata(
            naa = naa,
            tidssone = motor.innstillinger.tidssone,
            logg = logg,
            sammendrag = motor.vurder(tidslinje),
            perioder = tidslinje.perioder,
            historikk = motor.historikk(logg, naa),
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val oppsett: StateFlow<Oppsett?> =
        app.oppsett.oppsett.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun velg(type: AktivitetType) = viewModelScope.launch { app.velgAktivitet(type) }
    fun startFri() = viewModelScope.launch { app.startFri() }
    fun svarGps(type: AktivitetType) = viewModelScope.launch { app.svarGps(type) }
    fun endreStart(indeks: Int, nyStart: Instant) = viewModelScope.launch { app.lager.endreStart(indeks, nyStart) }
    fun slett(indeks: Int) = viewModelScope.launch { app.lager.slett(indeks) }
    fun leggTilMerknad(tekst: String, brudd: Brudd?) = viewModelScope.launch { app.lager.leggTilMerknad(tekst, brudd) }

    fun settFirma(v: String) = viewModelScope.launch { app.oppsett.settFirma(v) }
    fun settSjafor(v: String) = viewModelScope.launch { app.oppsett.settSjafor(v) }
    fun settForhaandsvarsel(v: Boolean) = viewModelScope.launch {
        app.oppsett.settForhaandsvarsel(v)
        app.planleggVarsler()
    }
    fun settAutoGps(v: Boolean) = viewModelScope.launch { app.oppsett.settAutoGps(v) }
    fun settSjekkOppdatering(v: Boolean) = viewModelScope.launch { app.oppsett.settSjekkOppdatering(v) }
    fun settFats(v: Boolean) = viewModelScope.launch {
        app.oppsett.settFats(v)
        app.planleggVarsler()
    }

    // Se etter ny versjon (bare GitHub-versjonen)
    val oppdaterer get() = app.oppdaterer
    val oppdatering = app.oppdaterer.status
    fun sjekkOppdatering() = app.scope.launch { app.oppdaterer.sjekk() }
    /** Bildet som beskjæres nå, eller `null`. */
    val beskjaering = MutableStateFlow<Pair<Bildetype, Bitmap>?>(null)

    /** Leser bildet sjåføren valgte og åpner beskjæringen. */
    fun velgBilde(type: Bildetype, uri: Uri) = viewModelScope.launch {
        val bilde = app.oppsett.lesForBeskjaering(uri) ?: return@launch
        beskjaering.value = type to bilde
    }

    fun lagreBeskaaret(type: Bildetype, bilde: Bitmap) = viewModelScope.launch {
        beskjaering.value = null
        app.oppsett.lagreBilde(type, bilde)
    }

    fun avbrytBeskjaering() {
        beskjaering.value = null
    }
    fun fjernBilder() = viewModelScope.launch { app.oppsett.fjernBilder() }
    suspend fun lesBilde(type: Bildetype): Bitmap? = app.oppsett.lesBilde(type)
    fun planleggVarsler() = app.planleggVarsler()
}
