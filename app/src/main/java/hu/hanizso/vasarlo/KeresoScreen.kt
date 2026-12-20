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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import hu.hanizso.vasarlo.data.Product

private val Narancs = Color(0xFFE65100)

@Composable
fun KeresoScreen(vm: AppViewModel, settings: SettingsViewModel, modifier: Modifier = Modifier) {
    val q by vm.query.collectAsState()
    val res by vm.results.collectAsState()
    val s by settings.ui.collectAsState()

    Column(modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Kereső", style = MaterialTheme.typography.titleLarge)
        Text(
            s.arlista.ifEmpty { "Árlista: még nem ellenőrizted a kapcsolatot (Beállítások)." },
            style = MaterialTheme.typography.bodySmall,
        )
        if (s.ujabbArlista.isNotEmpty()) Text(s.ujabbArlista, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = settings::arlistaFrissit, enabled = !s.busy) { Text("Árlista adatbázis frissítése") }
        if (s.arFrissStatus.isNotEmpty()) {
            Text(
                s.arFrissStatus, style = MaterialTheme.typography.bodySmall,
                color = if (s.arFrissHiba) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
        }
        OutlinedTextField(
            value = q, onValueChange = vm::setQuery, singleLine = true,
            label = { Text("Cikkszám, EAN vagy terméknév") }, modifier = Modifier.fillMaxWidth(),
        )
        when {
            s.termekSzam == 0 -> Text("A katalógus még üres: töltsd le a Beállításokban.", color = Narancs)
            q.isBlank() -> Text("${s.termekSzam} termék között keresel, térerő nélkül is.")
            res.isEmpty() -> {
                Text("Nincs találat.")
                Button(onClick = { vm.openEditor(EditorTarget(null)) }) { Text("Új termék felvétele") }
            }
            else -> Text("${res.size}${if (res.size >= 60) "+" else ""} találat")
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(res, key = { it.cikkszam }) { p -> TermekKartya(p) { vm.openEditor(EditorTarget(p)) } }
        }
    }
}

@Composable
private fun TermekKartya(p: Product, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        TermekKep(p.kep, 64.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(p.nevEff, style = MaterialTheme.typography.titleMedium)
            Text("Cikkszám: ${p.cikkszam} · EAN: ${p.eanEff.ifEmpty { "–" }}", style = MaterialTheme.typography.bodySmall)
            Text(
                (p.arEff?.let { formatFt(it) + "/db" } ?: "nincs ár") + " · ${p.dbKartonEff} db/karton" +
                    (if (p.keszlet.isNotEmpty()) " · készlet: ${p.keszlet}" else ""),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (!p.aktualis) Text("Nincs az aktuális árlistában", color = Narancs, style = MaterialTheme.typography.bodySmall)
            if (p.dbKartonHianyzik) Text("Hiányzik a DB/karton", color = Narancs, style = MaterialTheme.typography.bodySmall)
            if (p.arEff == null) Text("Nincs ár", color = Narancs, style = MaterialTheme.typography.bodySmall)
        }
        }
    }
}
