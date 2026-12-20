package hu.hanizso.vasarlo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(vm: SettingsViewModel, modifier: Modifier = Modifier) {
    val ui by vm.ui.collectAsState()
    var qrMutat by remember { mutableStateOf(false) }
    var qrOlvas by remember { mutableStateOf(false) }
    if (qrMutat) {
        val szoveg = remember { vm.setupQrSzoveg() }
        AlertDialog(
            onDismissRequest = { qrMutat = false },
            title = { Text("Beállítás átadása") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (szoveg != null) QrKep(szoveg, Modifier.fillMaxWidth().aspectRatio(1f))
                    Text("A másik telefonon: Beállítások → „Beállítás beolvasása QR-kódról”. A kód a kulcsot tartalmazza: ne fotózd le, ne küldd el, és használat után zárd be.")
                }
            },
            confirmButton = { TextButton(onClick = { qrMutat = false }) { Text("Bezár") } },
        )
    }
    if (qrOlvas) {
        AlertDialog(
            onDismissRequest = { qrOlvas = false },
            title = { Text("Olvasd be a másik telefon QR-kódját") },
            text = {
                CameraScanner(Modifier.fillMaxWidth().height(320.dp)) { kod ->
                    if (kod.startsWith("vasarlo://setup")) { qrOlvas = false; vm.setupQrAlkalmaz(kod) }
                }
            },
            confirmButton = { TextButton(onClick = { qrOlvas = false }) { Text("Mégse") } },
        )
    }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Beállítások", style = MaterialTheme.typography.titleLarge)

        Text("Szinkron", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = ui.url, onValueChange = vm::setUrl, singleLine = true,
            label = { Text("Apps Script URL") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = ui.key, onValueChange = vm::setKey, singleLine = true,
            label = { Text("Kulcs") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = ui.phoneName, onValueChange = vm::setPhoneName, singleLine = true,
            label = { Text("Ennek a telefonnak a neve (pl. Zsolt)") },
            modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = vm::save, enabled = !ui.busy) { Text("Mentés") }

        Text("Másik telefon beállítása", style = MaterialTheme.typography.titleMedium)
        OutlinedButton(onClick = {
            if (vm.setupQrSzoveg() != null) qrMutat = true
            else vm.hianyosBeallitas()
        }, modifier = Modifier.fillMaxWidth()) { Text("QR-kód megjelenítése (átadáshoz)") }
        OutlinedButton(onClick = { qrOlvas = true }, enabled = !ui.busy, modifier = Modifier.fillMaxWidth()) {
            Text("Beállítás beolvasása QR-kódról")
        }

        Button(onClick = vm::ping, enabled = !ui.busy, modifier = Modifier.fillMaxWidth()) { Text("Kapcsolat ellenőrzése") }
        OutlinedButton(onClick = vm::katalogFrissit, enabled = !ui.busy, modifier = Modifier.fillMaxWidth()) {
            Text("Katalógus letöltése / frissítése")
        }
        Button(onClick = vm::arlistaFrissit, enabled = !ui.busy, modifier = Modifier.fillMaxWidth()) {
            Text("Árlista adatbázis frissítése")
        }
        if (ui.arFrissStatus.isNotEmpty()) {
            Text(
                ui.arFrissStatus,
                color = if (ui.arFrissHiba) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
        }
        if (ui.busy) Text("Dolgozom… (az első letöltés fél percig is eltarthat)")
        if (ui.status.isNotEmpty()) {
            Text(
                ui.status,
                color = if (ui.hiba) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        if (ui.arlista.isNotEmpty()) Text(ui.arlista)
        if (ui.ujabbArlista.isNotEmpty()) Text(ui.ujabbArlista, color = MaterialTheme.colorScheme.error)
        Text("Helyi katalógus: ${ui.termekSzam} termék")

        Text("Hang és rezgés (olvasáskor)", style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = ui.hangBe, onCheckedChange = vm::setHangBe)
            Text("  Hang", modifier = Modifier.padding(start = 4.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = ui.rezgesBe, onCheckedChange = vm::setRezgesBe)
            Text("  Rezgés", modifier = Modifier.padding(start = 4.dp))
        }
        if (ui.hangBe) {
            Text("Hangerő: ${ui.hangero}%")
            Slider(
                value = ui.hangero.toFloat(), onValueChange = { vm.setHangero(it.toInt()) }, onValueChangeFinished = vm::saveHangero,
                valueRange = HANGERO_MIN.toFloat()..HANGERO_MAX.toFloat(),
            )
            Text("Hang fajtája")
            HANGOK.forEachIndexed { i, h ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().selectable(
                    selected = ui.hangTipus == i, onClick = { vm.setHangTipus(i) }, role = Role.RadioButton)) {
                    RadioButton(selected = ui.hangTipus == i, onClick = null)
                    Text(h.nev, modifier = Modifier.padding(start = 8.dp))
                }
            }
            Text("Az app saját sípjának hangereje a telefon médiahangerejétől is függ.", style = MaterialTheme.typography.bodySmall)
        }
        OutlinedButton(onClick = vm::proba, modifier = Modifier.fillMaxWidth()) { Text("Próbahang") }

        Text("Betűméret", style = MaterialTheme.typography.titleMedium)
        Slider(
            value = ui.fontScale, onValueChange = vm::setFontScale, onValueChangeFinished = vm::saveFontScale,
            valueRange = 0.8f..1.6f, steps = 7,
        )
        Text("Így néz ki a szöveg ezen a betűméreten (${(ui.fontScale * 100).toInt()}%).")

        Text("App frissítése", style = MaterialTheme.typography.titleMedium)
        Text("Telepített verzió: ${ui.verzio}")
        OutlinedButton(onClick = vm::frissitesKeres, enabled = !ui.frissBusy, modifier = Modifier.fillMaxWidth()) {
            Text("Frissítés keresése")
        }
        if (ui.ujRelease != null) {
            Button(onClick = vm::frissitesTelepit, enabled = !ui.frissBusy, modifier = Modifier.fillMaxWidth()) {
                Text("Letöltés és telepítés (${ui.ujRelease!!.tag})")
            }
        }
        if (ui.frissStatus.isNotEmpty()) {
            Text(
                ui.frissStatus,
                color = if (ui.frissHiba) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** QR-kód kirajzolása (fehér háttéren, hogy sötét témában is olvasható legyen). */
@Composable
private fun QrKep(szoveg: String, modifier: Modifier = Modifier) {
    val m = remember(szoveg) { qrMatrix(szoveg) }
    Canvas(modifier) {
        drawRect(Color.White)
        val cell = size.width / m.size
        for (y in m.indices) for (x in m[y].indices) {
            if (m[y][x]) drawRect(Color.Black, Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
        }
    }
}
