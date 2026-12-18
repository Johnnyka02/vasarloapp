package hu.hanizso.vasarlo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) { ScanScreen() }
            }
        }
    }
}

private data class Beolvasas(val kod: String, val ido: String, val forras: String)

/** Az 1. mérföldkő képernyője: kamerás vonalkód-olvasás + kézi/Bluetooth bevitel, az utolsó olvasatok listája. */
@Composable
private fun ScanScreen() {
    val ctx = LocalContext.current
    val feedback = remember { Feedback(ctx) }
    val lista = remember { mutableStateListOf<Beolvasas>() }
    var kezi by remember { mutableStateOf("") }
    val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    fun felvesz(raw: String, forras: String) {
        val kod = cleanCode(raw)
        if (kod.isEmpty()) return
        feedback.play(true)
        lista.add(0, Beolvasas(kod, fmt.format(Date()), forras))
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Vonalkód-olvasás", style = MaterialTheme.typography.titleLarge)
        CameraScanner(Modifier.fillMaxWidth().padding(vertical = 4.dp).weight(1f)) { felvesz(it, "kamera") }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = kezi,
                onValueChange = { kezi = it },
                label = { Text("Kód kézzel vagy Bluetooth-olvasóval") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { felvesz(kezi, "kézi"); kezi = "" }),
                modifier = Modifier
                    .weight(1f)
                    .onPreviewKeyEvent { e ->
                        // Bluetooth/USB olvasó: billentyűzetként ír, az Enter beküldi
                        if (e.type == KeyEventType.KeyDown && e.key == Key.Enter) {
                            felvesz(kezi, "olvasó"); kezi = ""; true
                        } else false
                    },
            )
            Button(onClick = { felvesz(kezi, "kézi"); kezi = "" }, modifier = Modifier.padding(top = 8.dp)) { Text("Mehet") }
        }
        Text("Utolsó olvasatok (${lista.size})", style = MaterialTheme.typography.titleSmall)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(lista) { b ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(8.dp)) {
                        Text(b.kod, style = MaterialTheme.typography.titleMedium)
                        Text("${b.ido} · ${b.forras}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
