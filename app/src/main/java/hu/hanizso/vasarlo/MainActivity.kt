package hu.hanizso.vasarlo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val vm: SettingsViewModel by viewModels()
    private val app: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val ui by vm.ui.collectAsState()
            val editor by app.editor.collectAsState()
            val lookup by app.lookup.collectAsState()
            val lista by app.lista.collectAsState()
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale * ui.fontScale)) {
                MaterialTheme {
                    var tab by rememberSaveable { mutableIntStateOf(0) }
                    Scaffold(
                        bottomBar = {
                            NavigationBar {
                                NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Text("📷") }, label = { Text("Olvasás", fontSize = 11.sp, maxLines = 1, softWrap = false) })
                                NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Text("🔍") }, label = { Text("Kereső", fontSize = 11.sp, maxLines = 1, softWrap = false) })
                                NavigationBarItem(selected = tab == 2, onClick = { tab = 2 }, icon = { Text("🛒") }, label = { Text("Lista", fontSize = 11.sp, maxLines = 1, softWrap = false) })
                                NavigationBarItem(selected = tab == 3, onClick = { tab = 3 }, icon = { Text("⚙️") }, label = { Text("Beállítások", fontSize = 11.sp, maxLines = 1, softWrap = false) })
                            }
                        },
                    ) { inner ->
                        Surface(Modifier.fillMaxSize().padding(inner)) {
                            when (tab) {
                                0 -> ScanScreen(onCode = app::onScanned)
                                1 -> KeresoScreen(app, vm)
                                2 -> ListaScreen(app, vm)
                                else -> SettingsScreen(vm)
                            }
                        }
                    }

                    editor?.let { t ->
                        ProductEditor(
                            t, listaDarab = lista.count { it.cikkszam != null && it.cikkszam == t.base?.cikkszam },
                            onDismiss = { app.openEditor(null) }, onConfirm = app::hozzaad)
                    }
                    when (val l = lookup) {
                        is Lookup.NincsMeg -> AlertDialog(
                            onDismissRequest = app::closeLookup,
                            title = { Text("Nincs a katalógusban") },
                            text = { Text("Az EAN ${l.ean} nem szerepel az adatbázisban. Felveszed új termékként?") },
                            confirmButton = {
                                Button(onClick = { app.closeLookup(); app.openEditor(EditorTarget(null, l.ean)) }) { Text("Új termék") }
                            },
                            dismissButton = { TextButton(onClick = app::closeLookup) { Text("Mégse") } },
                        )
                        is Lookup.Talalatok -> AlertDialog(
                            onDismissRequest = app::closeLookup,
                            title = { Text("Több találat ezzel az EAN-nal") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    l.lista.forEach { p ->
                                        OutlinedButton(
                                            onClick = { app.closeLookup(); app.openEditor(EditorTarget(p)) },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text("${p.nevEff} (${p.cikkszam})") }
                                    }
                                }
                            },
                            confirmButton = {},
                            dismissButton = { TextButton(onClick = app::closeLookup) { Text("Mégse") } },
                        )
                        is Lookup.ListanVan -> AlertDialog(
                            onDismissRequest = app::closeLookup,
                            title = { Text("✓ Rajta van a listán!") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    l.kartyak.forEach { k ->
                                        Column {
                                            Text(k.nev, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                mennyisegSzoveg(k.rendeltDb, k.dbKarton) + " · " +
                                                    if (k.pipalva) "már kipipálva (${k.pipalta}, ${helyiIdo(k.pipaltaIdo)})" else "még nincs kipipálva",
                                            )
                                        }
                                    }
                                    Text("A pipálást a Lista fülön végezd el.", style = MaterialTheme.typography.bodySmall)
                                }
                            },
                            confirmButton = { Button(onClick = app::closeLookup) { Text("Rendben") } },
                            dismissButton = {
                                TextButton(onClick = {
                                    app.closeLookup()
                                    app.openEditor(EditorTarget(l.termekek.firstOrNull(), l.kod))
                                }) { Text("Új kártyaként is felveszem") }
                            },
                        )
                        null -> {}
                    }
                }
            }
        }
    }
}

private data class Beolvasas(val kod: String, val ido: String, val forras: String)

/** Az 1. mérföldkő képernyője: kamerás vonalkód-olvasás + kézi/Bluetooth bevitel, az utolsó olvasatok listája. */
@Composable
private fun ScanScreen(onCode: (String) -> Unit) {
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
        onCode(kod)
    }

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
