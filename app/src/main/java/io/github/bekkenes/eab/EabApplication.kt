/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab

import io.github.bekkenes.eab.regelmotor.Innstillinger
import io.github.bekkenes.eab.sprak.Sprak
import io.github.bekkenes.eab.varsel.RessursVarseltekster
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import io.github.bekkenes.eab.data.AktivitetLager
import io.github.bekkenes.eab.data.OppsettLager
import io.github.bekkenes.eab.gps.GpsTilstand
import io.github.bekkenes.eab.oppdatering.Oppdaterer
import io.github.bekkenes.eab.regelmotor.AktivitetType
import io.github.bekkenes.eab.regelmotor.Regelmotor
import io.github.bekkenes.eab.varsel.VarselPlan
import io.github.bekkenes.eab.varsel.Varsler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant

/** Holder på lagrene som deles av skjermene, varslene og GPS-tjenesten. */
class EabApplication : Application() {

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    /** Regelmotoren med sjåførens innstillinger (FATS av eller på). */
    fun motor(fats: Boolean): Regelmotor = Regelmotor(Innstillinger(fats = fats))
    lateinit var lager: AktivitetLager
        private set
    lateinit var oppsett: OppsettLager
        private set
    lateinit var oppdaterer: Oppdaterer
        private set

    override fun onCreate() {
        super.onCreate()
        lager = AktivitetLager(this)
        oppsett = OppsettLager(this)
        oppdaterer = Oppdaterer(this)
        Varsler.opprettKanaler(this)
        lager.vedEndring = { planleggVarsler() }
        planleggVarsler()
    }

    /** Regner ut og planlegger forhåndsvarslene på nytt (eller fjerner dem om de er slått av). */
    fun planleggVarsler() {
        scope.launch {
            val o = oppsett.oppsett.first()
            val paa = o.forhaandsvarsel
            val motor = motor(o.fats)
            val plan = if (!paa) emptyList() else withContext(Dispatchers.Default) {
                VarselPlan.lag(
                    motor.vurder(lager.logg.value, Instant.now()),
                    motor.innstillinger.tidssone,
                    RessursVarseltekster(Sprak.ressurser(this@EabApplication)),
                )
            }
            Varsler.planlegg(this@EabApplication, plan)
        }
    }

    /** Sjåføren trykket på en aktivitetsknapp. */
    suspend fun velgAktivitet(type: AktivitetType) {
        GpsTilstand.logikk.manueltValg(type)
        if (GpsTilstand.sporsmal.value != null) lukkGpsSporsmal()
        lager.bytt(type)
    }

    /** Sjåføren trykket «Start ukehvile / fri». */
    suspend fun startFri() {
        GpsTilstand.logikk.manueltValg(AktivitetType.HVILE)
        if (GpsTilstand.sporsmal.value != null) lukkGpsSporsmal()
        lager.startFri()
    }

    /** Svar på «Jobber du, eller har du pause?». Gjelder fra da bilen stoppet. */
    suspend fun svarGps(type: AktivitetType) {
        val fra = GpsTilstand.sporsmal.value ?: Instant.now()
        GpsTilstand.logikk.manueltValg(type)
        lukkGpsSporsmal()
        lager.bytt(type, fra)
    }

    private fun lukkGpsSporsmal() {
        GpsTilstand.sporsmal.value = null
        NotificationManagerCompat.from(this).cancel(GpsTilstand.VARSEL_SPORSMAL)
    }
}

/** Planlegger varslene på nytt etter omstart av telefonen. */
class OppstartMottaker : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        (context.applicationContext as EabApplication).planleggVarsler()
    }
}
