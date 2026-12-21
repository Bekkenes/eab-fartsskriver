/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.varsel

import android.content.res.Resources
import io.github.bekkenes.eab.R
import java.time.Duration
import java.util.Locale

/** Varseltekstene fra strings.xml, på appens språk. */
class RessursVarseltekster(private val r: Resources) : Varseltekster {
    private val locale: Locale = r.configuration.locales[0]

    private fun varighet(d: Duration): String {
        val min = d.abs().toMinutes()
        return String.format(locale, r.getString(R.string.fmt_varighet), min / 60, min % 60)
    }

    override fun pauseTittel(min: Long) = r.getString(R.string.varsel_pause_tittel, min.toInt())
    override fun pauseTekst(kl: String, delt: Boolean) = r.getString(
        R.string.varsel_pause_tekst,
        kl,
        r.getString(if (delt) R.string.varsel_pause_delt else R.string.varsel_pause_hel),
    )
    override fun arbeidTittel(min: Long) = r.getString(R.string.varsel_arbeid_tittel, min.toInt())
    override fun arbeidTekst(grense: Duration, kl: String) = r.getString(R.string.varsel_arbeid_tekst, varighet(grense), kl)
}
