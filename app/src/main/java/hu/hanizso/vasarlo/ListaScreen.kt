package hu.hanizso.vasarlo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
    val s by settings.ui.collectAsState()
    val osszes = lista.sumOf { (it.ar ?: 0L) * it.rendeltDb }
    val arNelkul = lista.count { it.ar == null }
    val megvan = lista.count { it.pipalva }

    Column(modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Lista", style = MaterialTheme.typography.titleLarge)
        Text("$megvan/${lista.size} megvan · Végösszeg: ${formatFt(osszes)}", style = MaterialTheme.typography.titleMedium)
        if (arNelkul > 0) Text("$arNelkul tételnek nincs ára, a végösszegbe nem számít bele.", color = Narancs)
        if (lista.isEmpty()) Text("A lista üres. Keress a Kereső fülön, vagy olvass be egy vonalkódot.")
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(lista, key = { it.id }) { it ->
                Card(
                    Modifier.fillMaxWidth(),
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
                        if (it.pipalva) Text("${it.pipalta}, ${it.pipaltaIdo.drop(11).take(5)} (UTC)", style = MaterialTheme.typography.bodySmall)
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
