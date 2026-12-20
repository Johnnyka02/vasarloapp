package hu.hanizso.vasarlo.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Egy termék a Táblázat `Termékek` lapjáról. A pénz Long Ft (darabár), sosem Double. */
@Entity(tableName = "termek", indices = [Index("ean")])
data class Product(
    @PrimaryKey val cikkszam: String,
    val nev: String,
    val ean: String,
    val dbKarton: Int?,
    val kartonRaklap: Int?,
    val ar: Long?,
    val keszlet: String,
    val keziNev: String?,
    val keziEan: String?,
    val keziDbKarton: Int?,
    val keziAr: Long?,
    val elozoAr: Long?,
    val aktualis: Boolean,
    val utolsoArlista: String,
    val forras: String,
    val modositva: String,
    /** Ékezet- és kisbetű-független keresőszöveg: cikkszám + név + EAN. */
    val kereso: String,
    /** A termékkép (előlnézet) internetes címe az árlistából; üres, ha nincs kép. */
    @ColumnInfo(defaultValue = "") val kep: String = "",
) {
    // A kézi felülírás az érvényes, ha ki van töltve.
    val nevEff get() = keziNev ?: nev
    val eanEff get() = keziEan ?: ean
    val arEff get() = keziAr ?: ar
    /** DB/karton: üres vagy 0 esetén 1 (a terv szerint), `dbKartonHianyzik` jelzi a narancs figyelmeztetést. */
    val dbKartonEff get() = (keziDbKarton ?: dbKarton)?.takeIf { it > 0 } ?: 1
    val dbKartonHianyzik get() = (keziDbKarton ?: dbKarton).let { it == null || it <= 0 }
}
