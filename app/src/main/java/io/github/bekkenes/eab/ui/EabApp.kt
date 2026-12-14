/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import io.github.bekkenes.eab.R
import io.github.bekkenes.eab.ui.screens.LoggScreen
import io.github.bekkenes.eab.ui.screens.OppsettScreen
import io.github.bekkenes.eab.ui.screens.OversiktScreen
import io.github.bekkenes.eab.ui.screens.ReglerScreen
import io.github.bekkenes.eab.ui.theme.EabTheme

enum class Fane(@StringRes val tittel: Int, val ikon: ImageVector) {
    Oversikt(R.string.tab_oversikt, Icons.Outlined.Dashboard),
    Logg(R.string.tab_logg, Icons.Outlined.Description),
    Regler(R.string.tab_regler, Icons.AutoMirrored.Outlined.MenuBook),
    Oppsett(R.string.tab_oppsett, Icons.Outlined.Settings),
}

@Composable
fun EabApp() {
    var valgt by rememberSaveable { mutableStateOf(Fane.Oversikt) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Fane.entries.forEach { fane ->
                    NavigationBarItem(
                        selected = valgt == fane,
                        onClick = { valgt = fane },
                        icon = { Icon(fane.ikon, contentDescription = null) },
                        label = { Text(stringResource(fane.tittel)) },
                    )
                }
            }
        },
    ) { innerPadding ->
        val modifier = Modifier.padding(innerPadding)
        when (valgt) {
            Fane.Oversikt -> OversiktScreen(modifier)
            Fane.Logg -> LoggScreen(modifier)
            Fane.Regler -> ReglerScreen(modifier)
            Fane.Oppsett -> OppsettScreen(modifier)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun EabAppPreview() {
    EabTheme { EabApp() }
}
