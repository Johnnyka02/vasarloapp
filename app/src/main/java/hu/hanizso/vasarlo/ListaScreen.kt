package hu.hanizso.vasarlo

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.platform.LocalLifecycleOwner
import kotlinx.coroutines.delay
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val Narancs = Color(0xFFE65100)
private val Vilagospiros = Color(0xFFFFDAD6)

/** Egyszerű helyi lista (a közös, élő lista a 4–5. lépésben jön). */
@Composable
fun ListaScreen(vm: AppViewModel, settings: SettingsViewModel, modifier: Modifier = Modifier) {
    val lista by vm.lista.collectAsState()
    val sync by vm.syncAllapot.collectAsState()
    val arJelzes by vm.arJelzes.collectAsState()
    var megerosit by remember { mutableStateOf(false) }
    var archivNezet by remember { mutableStateOf(false) }
    if (archivNezet) {
        ArchivScreen(vm, onBack = { archivNezet = false }, modifier = modifier)
        return
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // Amíg a lista nyitva van és az app előtérben, kb. 3 mp-enként szinkronizál.
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) { vm.szinkronKor(); delay(3000) }
        }
    }
    val s by settings.ui.collectAsState()
    val osszes = lista.sumOf { (it.ar ?: 0L) * it.rendeltDb }
    val arNelkul = lista.count { it.ar == null }
    val megvan = lista.count { it.pipalva }

    if (megerosit) {
        AlertDialog(
            onDismissRequest = { megerosit = false },
            title = { Text("Új bevásárlás?") },
            text = { Text("A mostani lista (${lista.size} tétel) archiválódik, és mindkét telefonon üres lista lesz. Ez nem vonható vissza az appból.") },
            confirmButton = { Button(onClick = { megerosit = false; vm.ujBevasarlas() }) { Text("Igen, új lista") } },
            dismissButton = { TextButton(onClick = { megerosit = false }) { Text("Mégse") } },
        )
    }
    Column(modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Lista", style = MaterialTheme.typography.titleLarge)
        if (sync.uzenet.isNotEmpty()) {
            Text(
                sync.uzenet, style = MaterialTheme.typography.bodySmall,
                color = if (sync.rendben) MaterialTheme.colorScheme.primary else Narancs,
            )
        }
        Text("$megvan/${lista.size} megvan · Végösszeg: ${formatFt(osszes)}", style = MaterialTheme.typography.titleMedium)
        if (arNelkul > 0) Text("$arNelkul tételnek nincs ára, a végösszegbe nem számít bele.", color = Narancs)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { megerosit = true }, enabled = lista.isNotEmpty()) { Text("Új bevásárlás") }
            OutlinedButton(onClick = { archivNezet = true }) { Text("Korábbi vásárlások") }
        }
        if (lista.isEmpty()) Text("A lista üres. Keress a Kereső fülön, vagy olvass be egy vonalkódot.")
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(lista, key = { it.id }) { it ->
                Card(
                    Modifier.fillMaxWidth().clickable { vm.editItem(it) },
                    colors = if (it.pipalva) CardDefaults.cardColors(containerColor = Vilagospiros) else CardDefaults.cardColors(),
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = it.pipalva, onCheckedChange = { _ -> vm.togglePipa(it, s.phoneName.ifEmpty { "Ismeretlen" }) })
                            Text(it.nev, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        }
                        Text(
                            mennyisegSzoveg(it.rendeltDb, it.dbKarton) +
                                (it.ar?.let { a -> " × ${formatFt(a)} = ${formatFt(a * it.rendeltDb)}" } ?: " · nincs ár"),
                        )
                        arJelzes[it.id]?.let { uj ->
                            Text("Az árlistában az ár most: ${formatFt(uj)}/db (a listán: ${it.ar?.let(::formatFt)}).", color = Narancs, style = MaterialTheme.typography.bodySmall)
                        }
                        if (it.pipalva) Text("${it.pipalta}, ${helyiIdo(it.pipaltaIdo)}", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { vm.setQty(it, it.rendeltDb - it.dbKarton) }, enabled = it.rendeltDb > it.dbKarton) { Text(if (it.dbKarton <= 1) "− 1 db" else "− karton") }
                            OutlinedButton(onClick = { vm.setQty(it, it.rendeltDb + it.dbKarton) }) { Text(if (it.dbKarton <= 1) "+ 1 db" else "+ karton") }
                            OutlinedButton(onClick = { vm.delete(it) }) { Text("Törlés") }
                        }
                    }
                }
            }
        }
    }
}
