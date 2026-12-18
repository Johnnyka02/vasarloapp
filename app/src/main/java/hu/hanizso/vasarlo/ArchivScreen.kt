package hu.hanizso.vasarlo

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import hu.hanizso.vasarlo.data.ArchivedList

/** Korábbi (archivált) bevásárlások: dátum szerint, rákoppintva a tételekkel. */
@Composable
fun ArchivScreen(vm: AppViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val ui by vm.archiv.collectAsState()
    var kivalasztott by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { vm.archivBetolt() }
    // A rendszer „vissza” gombja előbb a részletből a listára, aztán a Lista képernyőre lép.
    BackHandler { if (kivalasztott != null) kivalasztott = null else onBack() }

    val sel = ui.listak.firstOrNull { it.archivalva == kivalasztott }
    Column(modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { if (sel != null) kivalasztott = null else onBack() }) {
            Text(if (sel != null) "← Vissza a korábbi vásárlásokhoz" else "← Vissza a listához")
        }
        if (sel == null) Lista(ui, onSelect = { kivalasztott = it }, onRetry = vm::archivBetolt)
        else Reszletek(sel)
    }
}

@Composable
private fun Lista(ui: ArchivUi, onSelect: (String) -> Unit, onRetry: () -> Unit) {
    Text("Korábbi vásárlások", style = MaterialTheme.typography.titleLarge)
    when {
        ui.betolt -> Text("Betöltés…")
        ui.hiba.isNotEmpty() -> {
            Text(ui.hiba, color = MaterialTheme.colorScheme.error)
            Button(onClick = onRetry) { Text("Újra") }
        }
        ui.listak.isEmpty() -> Text("Még nincs archivált bevásárlás. Az Új bevásárlás gombbal archiválódik a mostani lista.")
        else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(ui.listak, key = { it.archivalva }) { l ->
                Card(Modifier.fillMaxWidth().clickable { onSelect(l.archivalva) }) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(helyiDatumIdo(l.archivalva), style = MaterialTheme.typography.titleMedium)
                        Text("${l.tetelek.size} tétel · ${l.megvan} megvan · ${formatFt(l.osszeg)}")
                    }
                }
            }
        }
    }
}

@Composable
private fun Reszletek(l: ArchivedList) {
    Text(helyiDatumIdo(l.archivalva), style = MaterialTheme.typography.titleLarge)
    Text("${l.tetelek.size} tétel · ${l.megvan} megvan · Végösszeg: ${formatFt(l.osszeg)}", style = MaterialTheme.typography.titleMedium)
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(l.tetelek) { t ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text((if (t.pipalva) "✓ " else "") + t.nev, style = MaterialTheme.typography.titleMedium)
                    Text(
                        mennyisegSzoveg(t.rendeltDb, t.dbKarton) +
                            (t.ar?.let { a -> " × ${formatFt(a)} = ${formatFt(a * t.rendeltDb)}" } ?: " · nincs ár"),
                    )
                    if (t.pipalva && t.pipalta.isNotEmpty()) Text("Pipálta: ${t.pipalta}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
