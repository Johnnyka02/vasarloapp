package hu.hanizso.vasarlo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

private val Narancs = Color(0xFFE65100)

/** Termékkártya: minden mező szerkeszthető; a módosítás alapból csak a listatételre vonatkozik. */
@Composable
fun ProductEditor(target: EditorTarget, onDismiss: () -> Unit, onConfirm: (Draft) -> Unit) {
    val b = target.base
    var cikkszam by remember { mutableStateOf(b?.cikkszam ?: "") }
    var nev by remember { mutableStateOf(b?.nevEff ?: "") }
    var ean by remember { mutableStateOf(b?.eanEff ?: target.ean) }
    var dbKarton by remember { mutableStateOf((b?.dbKartonEff ?: 1).toString()) }
    var ar by remember { mutableStateOf(b?.arEff?.toString() ?: "") }
    var db by remember { mutableStateOf((b?.dbKartonEff ?: 1).toString()) }
    var ment by remember { mutableStateOf(false) }
    var darabaru by remember { mutableStateOf(false) }
    // -5% kedvezmény darabáru esetén: a gombot a felhasználó nyomja meg, ha aktuális. Az eredeti ár megmarad.
    var eredetiAr by remember { mutableStateOf<String?>(null) }

    val dbK = if (darabaru) 1 else (dbKarton.toIntOrNull()?.takeIf { it > 0 } ?: 1)
    val mennyiseg = db.toIntOrNull() ?: 0
    val arFt = parseFt(ar)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(b?.nevEff ?: "Új termék") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (b != null && !b.aktualis) Text("Nincs az aktuális árlistában.", color = Narancs)
                if (b != null && b.dbKartonHianyzik) Text("Hiányzik a DB/karton, 1 db-bal számolok. Javítsd, ha tudod.", color = Narancs)
                if (arFt == null) Text("Nincs ár: a végösszegbe nem számít bele.", color = Narancs)
                if (b != null && b.keszlet.isNotEmpty()) Text("Készlet: ${b.keszlet}", style = MaterialTheme.typography.bodySmall)

                OutlinedTextField(cikkszam, { cikkszam = it }, label = { Text("Cikkszám") }, singleLine = true,
                    enabled = b == null, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(nev, { nev = it }, label = { Text("Terméknév") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(ean, { ean = it }, label = { Text("EAN") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(dbKarton, { dbKarton = it }, label = { Text("DB/karton") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(ar, { ar = it }, label = { Text("Ár (Ft/db)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = darabaru,
                        onCheckedChange = { on ->
                            darabaru = on
                            if (!on) eredetiAr?.let { ar = it; eredetiAr = null } // kedvezmény vissza
                            db = if (on) "1" else (dbKarton.toIntOrNull()?.takeIf { it > 0 } ?: 1).toString()
                        },
                    )
                    Text("  Darabáru (darabra vásárlok, nincs karton)", modifier = Modifier.padding(start = 4.dp))
                }
                if (darabaru) {
                    val kedv = eredetiAr != null
                    OutlinedButton(
                        onClick = {
                            val e = eredetiAr
                            if (e != null) { ar = e; eredetiAr = null }
                            else parseFt(ar)?.let { eredetiAr = ar; ar = kedvezmenyesAr(it, 5).toString() }
                        },
                        enabled = kedv || arFt != null,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (kedv) "−5% alkalmazva (eredeti: ${eredetiAr?.let { parseFt(it)?.let(::formatFt) }}), koppints a visszavonáshoz" else "−5%") }
                }
                Text("Mennyiség (darab)", style = MaterialTheme.typography.titleSmall)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { db = (mennyiseg - dbK).coerceAtLeast(1).toString() }) { Text("−") }
                    OutlinedTextField(db, { db = it }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { db = (mennyiseg + dbK).toString() }) { Text("+") }
                }
                Text(
                    "= ${mennyisegSzoveg(mennyiseg, dbK)}" + (arFt?.let { " · ${formatFt(it * mennyiseg)}" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = ment, onCheckedChange = { ment = it }, enabled = cikkszam.isNotBlank())
                    Text("  Mentés az adatbázisba is", modifier = Modifier.padding(start = 4.dp))
                }
                if (cikkszam.isBlank()) Text("(Az adatbázisba mentéshez cikkszám kell.)", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(Draft(b, cikkszam, nev, ean, dbKarton, ar, db, ment && cikkszam.isNotBlank(), darabaru, eredetiAr ?: ar)) }) {
                Text("Hozzáadás a listához")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Mégse") } },
    )
}
