/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.gps

import io.github.bekkenes.eab.sprak.Sprak
import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import io.github.bekkenes.eab.EabApplication
import io.github.bekkenes.eab.R
import io.github.bekkenes.eab.regelmotor.AktivitetType
import io.github.bekkenes.eab.varsel.Varsler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Delt tilstand for «Automatisk med GPS» i appens prosess. */
object GpsTilstand {
    val logikk = AutoGpsLogikk()

    /** Tidspunktet bilen stoppet, når appen venter på svar om arbeid eller pause. */
    val sporsmal = MutableStateFlow<Instant?>(null)

    /** Tjenesten kjører og mottar posisjon. */
    val aktiv = MutableStateFlow(false)

    /** Siste fart i km/t, eller `null` før første måling. */
    val fart = MutableStateFlow<Float?>(null)

    const val VARSEL_TJENESTE = 2001
    const val VARSEL_SPORSMAL = 2002

    fun harTillatelse(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun start(context: Context) {
        if (!harTillatelse(context)) return
        ContextCompat.startForegroundService(context, Intent(context, GpsTjeneste::class.java))
    }

    fun stopp(context: Context) {
        context.stopService(Intent(context, GpsTjeneste::class.java))
        sporsmal.value = null
        NotificationManagerCompat.from(context).cancel(VARSEL_SPORSMAL)
    }
}

/**
 * Forgrunnstjeneste som følger farten mens «Automatisk med GPS» er på.
 * Bare farten brukes. Posisjonen lagres ikke og sendes aldri ut av telefonen
 * (appen har ikke nettverkstilgang).
 */
class GpsTjeneste : Service(), LocationListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var forrige: Location? = null
    private var lytter = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Varsler.opprettKanaler(this)
        if (!GpsTilstand.harTillatelse(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            ServiceCompat.startForeground(
                this, GpsTilstand.VARSEL_TJENESTE, tjenestevarsel(),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0,
            )
        } catch (e: Exception) {
            // Android kan nekte oppstart fra bakgrunnen. Tjenesten startes igjen når appen åpnes.
            Log.w("EAB", "Kunne ikke starte GPS-tjenesten", e)
            stopSelf()
            return START_NOT_STICKY
        }
        startLytting()
        GpsTilstand.aktiv.value = true
        return START_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun startLytting() {
        if (lytter) return
        val lm = getSystemService(LocationManager::class.java) ?: return
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000L, 0f, this, Looper.getMainLooper())
            lytter = true
        } catch (e: Exception) {
            Log.w("EAB", "GPS er ikke tilgjengelig", e)
        }
    }

    override fun onLocationChanged(location: Location) {
        val fart = fartKmt(location)
        forrige = location
        GpsTilstand.fart.value = fart
        val app = application as EabApplication
        val aktivitet = app.lager.logg.value.lastOrNull()?.takeIf { it.slutt == null }?.type
        for (h in GpsTilstand.logikk.maaling(fart, Instant.now(), aktivitet)) {
            when (h) {
                is GpsHandling.ByttTilKjoring -> scope.launch { app.lager.bytt(AktivitetType.KJORING, h.fra) }
                is GpsHandling.Spor -> {
                    GpsTilstand.sporsmal.value = h.stoppetFra
                    visSporsmal(h.stoppetFra)
                }
                GpsHandling.AvbrytSporsmal -> {
                    GpsTilstand.sporsmal.value = null
                    NotificationManagerCompat.from(this).cancel(GpsTilstand.VARSEL_SPORSMAL)
                }
            }
        }
    }

    private fun fartKmt(l: Location): Float {
        if (l.hasSpeed()) return l.speed * 3.6f
        val f = forrige ?: return 0f
        val sek = (l.time - f.time) / 1000f
        return if (sek <= 0f) 0f else l.distanceTo(f) / sek * 3.6f
    }

    // Eldre Android-versjoner kaller disse; de trengs ikke her.
    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
    override fun onProviderEnabled(provider: String) = Unit
    override fun onProviderDisabled(provider: String) = Unit

    private fun tjenestevarsel(): Notification =
        NotificationCompat.Builder(this, Varsler.KANAL_GPS)
            .setSmallIcon(R.drawable.ic_varsel)
            .setContentTitle(Sprak.ressurser(this).getString(R.string.gps_varsel_tittel))
            .setContentText(Sprak.ressurser(this).getString(R.string.gps_varsel_tekst))
            .setOngoing(true)
            .setContentIntent(Varsler.aapneAppIntent(this))
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()

    @SuppressLint("MissingPermission")
    private fun visSporsmal(stoppetFra: Instant) {
        if (!Varsler.harTillatelse(this)) return
        val kl = DateTimeFormatter.ofPattern("HH:mm").format(stoppetFra.atZone(ZoneId.systemDefault()))
        val r = Sprak.ressurser(this)
        val n = NotificationCompat.Builder(this, Varsler.KANAL_GPS_SPORSMAL)
            .setSmallIcon(R.drawable.ic_varsel)
            .setContentTitle(r.getString(R.string.gps_sporsmal_tittel, kl))
            .setContentText(r.getString(R.string.gps_sporsmal_tekst))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(Varsler.aapneAppIntent(this))
            .addAction(0, r.getString(R.string.mode_arbeid), svarIntent(AktivitetType.ARBEID))
            .addAction(0, r.getString(R.string.mode_pause_kort), svarIntent(AktivitetType.HVILE))
            .setOngoing(true)
            .build()
        NotificationManagerCompat.from(this).notify(GpsTilstand.VARSEL_SPORSMAL, n)
    }

    private fun svarIntent(type: AktivitetType): PendingIntent = PendingIntent.getBroadcast(
        this, type.ordinal,
        Intent(this, GpsSvarMottaker::class.java).setAction("io.github.bekkenes.eab.GPS_SVAR_${type.name}"),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    override fun onDestroy() {
        getSystemService(LocationManager::class.java)?.removeUpdates(this)
        lytter = false
        GpsTilstand.aktiv.value = false
        GpsTilstand.fart.value = null
        scope.cancel()
        super.onDestroy()
    }
}

/** Svar fra knappene «Arbeid» og «Pause» i varselet. */
class GpsSvarMottaker : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val type = when (intent.action?.substringAfterLast("GPS_SVAR_")) {
            AktivitetType.ARBEID.name -> AktivitetType.ARBEID
            AktivitetType.HVILE.name -> AktivitetType.HVILE
            else -> return
        }
        val app = context.applicationContext as EabApplication
        val ferdig = goAsync()
        app.scope.launch {
            try {
                app.svarGps(type)
            } finally {
                ferdig.finish()
            }
        }
    }
}
