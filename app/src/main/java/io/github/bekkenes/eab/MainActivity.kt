/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab

import android.content.Context
import io.github.bekkenes.eab.sprak.Sprak
import io.github.bekkenes.eab.ui.screens.Format
import io.github.bekkenes.eab.varsel.Varsler
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.bekkenes.eab.ui.EabApp
import io.github.bekkenes.eab.ui.theme.EabTheme

class MainActivity : ComponentActivity() {
    // Før Android 13 setter appen språket selv (se Sprak).
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Sprak.pakk(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Format.oppdater(resources)
        // Varselkanalene og planlagte varsler får navn og tekst på språket som gjelder nå.
        Varsler.opprettKanaler(this)
        (application as EabApplication).planleggVarsler()
        enableEdgeToEdge()
        setContent {
            EabTheme {
                EabApp()
            }
        }
    }
}
