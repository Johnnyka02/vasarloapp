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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.rememberCoroutineScope
import hu.hanizso.vasarlo.data.ListItem
import kotlinx.coroutines.launch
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
private val Vilagoszold = Color(0xFFC8E6C9)

/** Egyszerű helyi lista (a közös, élő lista a 4–5. lépésben jön). */
@Composable
fun ListaScreen(vm: AppViewModel, settings: SettingsViewModel, modifier: Modifier = Modifier) {
    val lista by vm.lista.collectAsState()
    val sync by vm.syncAllapot.collectAsState()
    val arJelzes by vm.arJelzes.collectAsState()
    val kepek by vm.kepek.collectAsState()
    val keszlet by vm.keszlet.collectAsState()
    val keszletAllapot by vm.keszletAllapot.collectAsState()
    val feltoltesek by vm.feltoltesek.collectAsState()
    var feltoltCel by remember { mutableStateOf<ListItem?>(null) }
    var feltoltSzoveg by remember { mutableStateOf("") }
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
            while (true) { vm.szinkronKor(); vm.raktarSor(); delay(3000) }
        }
    }
    // Raktár-készlet: a lista EAN-jaira, 30 mp-enként és a lista EAN-készletének változásakor.
    val eanok = lista.map { eanNorm(it.ean) }.filter { it.isNotEmpty() }.distinct().sorted()
    LaunchedEffect(lifecycle, eanok) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) { vm.keszletFrissit(eanok); delay(30000) }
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
    feltoltCel?.let { t ->
        val db = feltoltesDb(feltoltSzoveg)
        AlertDialog(
            onDismissRequest = { feltoltCel = null },
            title = { Text("Feltöltés a raktárba") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(t.nev)
                    if (mixKarton(t.nev)) Text("Mix karton: add meg, hány darab van ténylegesen a megvett kartonokban (a lista 1 db-ot mutat).", color = Narancs)
                    else Text("A kártyán lévő mennyiség van előtöltve; írd át, ha a ténylegesen megvett darabszám más.", style = MaterialTheme.typography.bodySmall)
                    androidx.compose.material3.OutlinedTextField(
                        value = feltoltSzoveg, onValueChange = { v -> feltoltSzoveg = v.filter { c -> c.isDigit() }.take(6) },
                        label = { Text("Darabszám") }, singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    )
                }
            },
            confirmButton = { Button(enabled = db != null, onClick = { vm.raktarbaFeltolt(t, db!!); feltoltCel = null }) { Text("Feltöltés") } },
            dismissButton = { TextButton(onClick = { feltoltCel = null }) { Text("Mégse") } },
        )
    }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun torol(t: ListItem) {
        vm.delete(t)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar("Törölve: ${t.nev}", actionLabel = "Visszavonás", duration = SnackbarDuration.Long)
            if (r == SnackbarResult.ActionPerformed) vm.visszaallit(t)
        }
    }
    Box(modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Lista", style = MaterialTheme.typography.titleLarge)
        if (sync.uzenet.isNotEmpty()) {
            Text(
                sync.uzenet, style = MaterialTheme.typography.bodySmall,
                color = if (sync.rendben) MaterialTheme.colorScheme.primary else Narancs,
            )
        }
        if (keszletAllapot.isNotEmpty()) {
            Text(keszletAllapot, style = MaterialTheme.typography.bodySmall,
                color = if (keszlet != null) MaterialTheme.colorScheme.primary else Narancs)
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
                val i = lista.indexOf(it)
                val feljebb = i > 0 && lista[i - 1].pipalva == it.pipalva
                val lejjebb = i < lista.lastIndex && lista[i + 1].pipalva == it.pipalva
                val swipe = rememberSwipeToDismissBoxState(confirmValueChange = { v ->
                    if (v == SwipeToDismissBoxValue.EndToStart) { torol(it); true } else false
                })
                SwipeToDismissBox(
                    state = swipe,
                    enableDismissFromStartToEnd = false,
                    backgroundContent = {
                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 20.dp), contentAlignment = Alignment.CenterEnd) {
                            Text("Törlés", color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.titleMedium)
                        }
                    },
                ) {
                Card(
                    Modifier.fillMaxWidth().clickable { vm.editItem(it) },
                    colors = when {
                        ujARaktarhoz(keszlet, it.ean) -> CardDefaults.cardColors(containerColor = Vilagoszold)
                        it.pipalva -> CardDefaults.cardColors(containerColor = Vilagospiros)
                        else -> CardDefaults.cardColors()
                    },
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = it.pipalva, onCheckedChange = { _ -> vm.togglePipa(it, s.phoneName.ifEmpty { "Ismeretlen" }) })
                            it.cikkszam?.let { cs -> kepek[cs] }?.let { k -> TermekKep(k, 48.dp, Modifier.padding(end = 8.dp)) }
                            Text(it.nev, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            TextButton(onClick = { vm.mozgatTetel(it.id, true) }, enabled = feljebb, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(40.dp)) { Text("▲") }
                            TextButton(onClick = { vm.mozgatTetel(it.id, false) }, enabled = lejjebb, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(40.dp)) { Text("▼") }
                        }
                        Text(
                            mennyisegSzoveg(it.rendeltDb, it.dbKarton) +
                                (it.ar?.let { a -> " × ${formatFt(a)} = ${formatFt(a * it.rendeltDb)}" } ?: " · nincs ár"),
                        )
                        if (ujARaktarhoz(keszlet, it.ean)) {
                            Text("Új termék a Raktárhoz képest", style = MaterialTheme.typography.bodySmall)
                        } else keszlet?.get(eanNorm(it.ean))?.let { t ->
                            Text(keszletSzoveg(t), style = MaterialTheme.typography.bodySmall)
                        }
                        arJelzes[it.id]?.let { uj ->
                            Text("Az árlistában az ár most: ${formatFt(uj)}/db (a listán: ${it.ar?.let(::formatFt)}).", color = Narancs, style = MaterialTheme.typography.bodySmall)
                        }
                        if (it.pipalva) Text("${it.pipalta}, ${helyiIdo(it.pipaltaIdo)}", style = MaterialTheme.typography.bodySmall)
                        val f = feltoltesek[it.id]
                        when (f?.allapot) {
                            FeltoltesAllapot.KESZ -> Text(
                                "Feltöltve a raktárba: ${f.db} db" + (if (f.cel.isNotEmpty()) " (${f.cel})" else ""),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                            )
                            FeltoltesAllapot.VARAKOZIK -> Text("Feltöltés várakozik (${f.db} db): nincs kapcsolat vagy még küldés alatt.", style = MaterialTheme.typography.bodySmall, color = Narancs)
                            FeltoltesAllapot.HIBA -> Text("Feltöltési hiba: ${f.uzenet}", style = MaterialTheme.typography.bodySmall, color = Narancs)
                            null -> {}
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    when (f?.allapot) {
                                        FeltoltesAllapot.HIBA -> vm.feltoltesUjra(it.id)
                                        null -> { feltoltCel = it; feltoltSzoveg = feltoltesAlapDb(it.rendeltDb, it.nev) }
                                        else -> {}
                                    }
                                },
                                enabled = f == null || f.allapot == FeltoltesAllapot.HIBA,
                            ) {
                                Text(when (f?.allapot) {
                                    FeltoltesAllapot.KESZ -> "Feltöltve ✓"
                                    FeltoltesAllapot.VARAKOZIK -> "Küldés…"
                                    FeltoltesAllapot.HIBA -> "Újra"
                                    null -> "Feltöltés a raktárba"
                                })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { vm.setQty(it, it.rendeltDb - it.dbKarton) }, enabled = it.rendeltDb > it.dbKarton) { Text(if (it.dbKarton <= 1) "− 1 db" else "− karton") }
                            OutlinedButton(onClick = { vm.setQty(it, it.rendeltDb + it.dbKarton) }) { Text(if (it.dbKarton <= 1) "+ 1 db" else "+ karton") }
                            OutlinedButton(onClick = { torol(it) }) { Text("Törlés") }
                        }
                    }
                }
                }
            }
        }
    }
    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(8.dp))
    }
}
