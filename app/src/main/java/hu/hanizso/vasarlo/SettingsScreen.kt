package hu.hanizso.vasarlo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
