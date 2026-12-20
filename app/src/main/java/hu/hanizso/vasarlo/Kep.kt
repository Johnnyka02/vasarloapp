package hu.hanizso.vasarlo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

/**
 * Kis termékkép. Koppintásra a teljes méretű kép megnyílik a böngészőben.
 * Ha a kép nem tölthető be (nincs térerő, törölt kép), a hely nem marad üresen: a kép egyszerűen nem jelenik meg.
 */
@Composable
fun TermekKep(url: String, meret: Dp, modifier: Modifier = Modifier) {
    if (url.isEmpty()) return
    val uriHandler = LocalUriHandler.current
    var hiba by remember(url) { mutableStateOf(false) }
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
            .clickable { try { uriHandler.openUri(url) } catch (_: Exception) { /* nincs böngésző */ } },
    )
}
