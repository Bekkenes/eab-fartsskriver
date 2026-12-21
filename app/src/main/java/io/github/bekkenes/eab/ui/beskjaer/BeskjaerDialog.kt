/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.ui.beskjaer

import io.github.bekkenes.eab.R
import androidx.compose.ui.res.stringResource
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Fullskjerm for å beskjære et bilde: dra for å flytte, knip for å zoome.
 * Rammen har forholdet [forhold] (bredde/høyde), og vises som sirkel når [rund] er satt.
 */
@Composable
fun BeskjaerDialog(
    tittel: String,
    bilde: Bitmap,
    forhold: Float,
    rund: Boolean,
    onBruk: (Bitmap) -> Unit,
    onAvbryt: () -> Unit,
) {
    val imageBitmap = remember(bilde) { bilde.asImageBitmap() }
    Dialog(
        onDismissRequest = onAvbryt,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .safeDrawingPadding(),
        ) {
            Text(
                tittel,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 20.dp, top = 16.dp, end = 20.dp),
            )
            Text(
                stringResource(R.string.dra_zoom),
                color = Color.White.copy(alpha = 0.7f),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
            var utsnitt by remember(bilde) { mutableStateOf<Utsnitt?>(null) }
            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val tetthet = LocalDensity.current
                val boksB = with(tetthet) { maxWidth.toPx() }
                val boksH = with(tetthet) { maxHeight.toPx() }
                val rammeB = min(boksB * 0.9f, boksH * 0.85f * forhold)
                val rammeH = rammeB / forhold
                if (utsnitt == null || utsnitt!!.rammeB != rammeB) {
                    utsnitt = Utsnitt(bilde.width, bilde.height, rammeB, rammeH)
                }
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(bilde) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                utsnitt = utsnitt?.endre(pan.x, pan.y, zoom)
                            }
                        },
                ) {
                    val u = utsnitt ?: return@Canvas
                    val midt = Offset(size.width / 2, size.height / 2)
                    val venstre = midt.x + u.dx - u.visningB / 2
                    val topp = midt.y + u.dy - u.visningH / 2
                    drawImage(
                        imageBitmap,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(bilde.width, bilde.height),
                        dstOffset = IntOffset(venstre.roundToInt(), topp.roundToInt()),
                        dstSize = IntSize(u.visningB.roundToInt(), u.visningH.roundToInt()),
                    )
                    val ramme = Rect(
                        Offset(midt.x - u.rammeB / 2, midt.y - u.rammeH / 2),
                        Size(u.rammeB, u.rammeH),
                    )
                    val maske = Path().apply {
                        fillType = PathFillType.EvenOdd
                        addRect(Rect(Offset.Zero, size))
                        if (rund) addOval(ramme) else addRect(ramme)
                    }
                    drawPath(maske, Color.Black.copy(alpha = 0.6f))
                    val strek = Stroke(width = 2.dp.toPx())
                    if (rund) {
                        drawOval(Color.White, ramme.topLeft, ramme.size, style = strek)
                    } else {
                        drawRect(Color.White, ramme.topLeft, ramme.size, style = strek)
                    }
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            ) {
                OutlinedButton(onClick = onAvbryt) { Text(stringResource(R.string.avbryt), color = Color.White) }
                Button(onClick = {
                    val r = utsnitt?.kilde() ?: return@Button
                    onBruk(Bitmap.createBitmap(bilde, r.x, r.y, r.bredde, r.hoyde))
                }) { Text(stringResource(R.string.bruk)) }
            }
        }
    }
}
