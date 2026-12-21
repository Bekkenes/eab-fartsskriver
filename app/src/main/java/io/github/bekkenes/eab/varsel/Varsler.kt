/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.varsel

import io.github.bekkenes.eab.sprak.Sprak
import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.bekkenes.eab.MainActivity
import io.github.bekkenes.eab.R

/** Varselkanaler, planlegging med AlarmManager og visning av varsler. */
object Varsler {
    const val KANAL_PAUSE = "pausevarsel"
    const val KANAL_GPS = "gps_sporing"
    const val KANAL_GPS_SPORSMAL = "gps_sporsmal"

    private const val EKSTRA_ID = "id"
    private const val EKSTRA_TITTEL = "tittel"
    private const val EKSTRA_TEKST = "tekst"

    fun opprettKanaler(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java)
        // Navnene oppdateres hver gang appen starter, så de følger språket.
        val r = Sprak.ressurser(context)
        nm.createNotificationChannel(
            NotificationChannel(KANAL_PAUSE, r.getString(R.string.kanal_pause), NotificationManager.IMPORTANCE_HIGH).apply {
                description = r.getString(R.string.kanal_pause_tekst)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(KANAL_GPS_SPORSMAL, r.getString(R.string.kanal_sporsmal), NotificationManager.IMPORTANCE_HIGH).apply {
                description = r.getString(R.string.kanal_sporsmal_tekst)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(KANAL_GPS, r.getString(R.string.auto_gps), NotificationManager.IMPORTANCE_LOW).apply {
                description = r.getString(R.string.kanal_gps_tekst)
            },
        )
    }

    fun harTillatelse(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Om varslene kan komme på minuttet. Uten dette kan Android forsinke dem noen minutter. */
    fun kanVarslePresist(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    }

    /** Erstatter alle planlagte forhåndsvarsler med [plan]. Tom plan fjerner alle. */
    fun planlegg(context: Context, plan: List<PlanlagtVarsel>) {
        val am = context.getSystemService(AlarmManager::class.java)
        VarselPlan.ALLE_ID.forEach { id -> am.cancel(alarmIntent(context, id, null)) }
        val presist = kanVarslePresist(context)
        plan.forEach { v ->
            val pi = alarmIntent(context, v.id, v)
            val ms = v.tid.toEpochMilli()
            try {
                if (presist) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
            } catch (e: SecurityException) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
            }
        }
    }

    private fun alarmIntent(context: Context, id: Int, v: PlanlagtVarsel?): PendingIntent {
        val intent = Intent(context, VarselMottaker::class.java).apply {
            action = "io.github.bekkenes.eab.VARSEL_$id"
            if (v != null) {
                putExtra(EKSTRA_ID, v.id)
                putExtra(EKSTRA_TITTEL, v.tittel)
                putExtra(EKSTRA_TEKST, v.tekst)
            }
        }
        return PendingIntent.getBroadcast(
            context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun aapneAppIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    @SuppressLint("MissingPermission")
    fun vis(context: Context, id: Int, tittel: String, tekst: String) {
        if (!harTillatelse(context)) return
        val n = NotificationCompat.Builder(context, KANAL_PAUSE)
            .setSmallIcon(R.drawable.ic_varsel)
            .setContentTitle(tittel)
            .setContentText(tekst)
            .setStyle(NotificationCompat.BigTextStyle().bigText(tekst))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(aapneAppIntent(context))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(id, n)
    }

    internal fun fraIntent(context: Context, intent: Intent) {
        val id = intent.getIntExtra(EKSTRA_ID, -1)
        val tittel = intent.getStringExtra(EKSTRA_TITTEL) ?: return
        val tekst = intent.getStringExtra(EKSTRA_TEKST) ?: return
        if (id >= 0) vis(context, id, tittel, tekst)
    }
}

/** Tar imot alarmene fra [Varsler.planlegg] og viser varselet. */
class VarselMottaker : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Varsler.fraIntent(context, intent)
    }
}
