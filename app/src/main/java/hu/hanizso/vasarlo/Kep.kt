package hu.hanizso.vasarlo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage

/**
 * Kis termékkép. Koppintásra a kép teljes méretben, az appon belül nyílik meg (két ujjal nagyítható).
 * A böngészőben nem nyitjuk meg: a képszerver csak http-n érhető el, a böngésző pedig https-re cseréli a címet.
 * Ha a kép nem tölthető be (nincs térerő, törölt kép), a kép egyszerűen nem jelenik meg.
 */
@Composable
fun TermekKep(url: String, meret: Dp, modifier: Modifier = Modifier) {
    if (url.isEmpty()) return
    var hiba by remember(url) { mutableStateOf(false) }
    var nagy by remember(url) { mutableStateOf(false) }
    if (hiba) return
    AsyncImage(
        model = url,
        contentDescription = "Termékkép (koppints a teljes mérethez)",
        contentScale = ContentScale.Fit,
        onError = { hiba = true },
        modifier = modifier
            .size(meret)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFFF2F2F2))
            .clickable { nagy = true },
    )
    if (nagy) TeljesKep(url) { nagy = false }
}

@Composable
private fun TeljesKep(url: String, onClose: () -> Unit) {
    var skala by remember { mutableFloatStateOf(1f) }
    var eltolas by remember { mutableStateOf(Offset.Zero) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.92f)).clickable(onClick = onClose)) {
            AsyncImage(
                model = url,
                contentDescription = "Termékkép teljes méretben",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            skala = (skala * zoom).coerceIn(1f, 5f)
                            eltolas = if (skala == 1f) Offset.Zero else eltolas + pan
                        }
                    }
                    .graphicsLayer(scaleX = skala, scaleY = skala, translationX = eltolas.x, translationY = eltolas.y),
            )
            Text(
                "Koppints a bezáráshoz · két ujjal nagyíthatod",
                color = Color.White,
                modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
            )
        }
    }
}
