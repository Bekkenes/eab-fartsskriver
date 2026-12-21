/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.sprak

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.annotation.StringRes
import io.github.bekkenes.eab.R
import java.util.Locale

/**
 * Språket i appen. Som standard følger appen språket på telefonen. Sjåføren kan velge et annet
 * språk under Oppsett (og på Android 13+ også i telefonens innstillinger for appen).
 *
 * Nytt språk: legg til en mappe `res/values-xx/strings.xml` og en linje i [Stottede].
 * Engelsk ligger i `res/values` og brukes når telefonen har et språk appen ikke kan.
 */
object Sprak {

    /** Et språk appen kan vises på. [kode] er en BCP 47-kode, [navn] står alltid på språket selv. */
    data class Valg(val kode: String, @StringRes val navn: Int)

    val Stottede: List<Valg> = listOf(
        Valg("nb", R.string.sprak_nb),
        Valg("en", R.string.sprak_en),
    )

    private const val PREFS = "sprak"
    private const val NOKKEL = "valgt"

    /** Valgt språkkode, eller `null` når appen følger telefonen. */
    fun valgt(context: Context): String? =
        if (Build.VERSION.SDK_INT >= 33) {
            context.getSystemService(LocaleManager::class.java).applicationLocales
                .takeUnless { it.isEmpty }?.get(0)?.language
        } else {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(NOKKEL, null)
        }

    /** Bytter språk. `null` = følg telefonen. Skjermen tegnes på nytt med det nye språket. */
    fun velg(activity: Activity, kode: String?) {
        if (Build.VERSION.SDK_INT >= 33) {
            // Android lagrer valget selv og starter skjermen på nytt.
            activity.getSystemService(LocaleManager::class.java).applicationLocales =
                if (kode == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(kode)
        } else {
            activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
                if (kode == null) remove(NOKKEL) else putString(NOKKEL, kode)
            }.commit()
            activity.recreate()
        }
    }

    /**
     * Gir en [Context] med valgt språk. Trengs bare før Android 13; fra 13 gjør Android dette selv.
     * Brukes i `attachBaseContext` og der appen lager tekst utenfor skjermen (varsler).
     */
    fun pakk(base: Context): Context {
        if (Build.VERSION.SDK_INT >= 33) return base
        val kode = base.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(NOKKEL, null) ?: return base
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale.forLanguageTag(kode))
        return base.createConfigurationContext(config)
    }

    /** Ressursene på valgt språk, for varsler og annet som lages utenfor skjermen. */
    fun ressurser(context: Context): Resources = pakk(context).resources
}
