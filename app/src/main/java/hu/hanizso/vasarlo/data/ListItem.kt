package hu.hanizso.vasarlo.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** Egy tétel a közös bevásárló listán. A listatétel a termék SAJÁT másolata (szerkeszthető). */
@Entity(tableName = "lista")
data class ListItem(
    @PrimaryKey val id: String,
    val cikkszam: String?,
    val nev: String,
    val ean: String,
    val dbKarton: Int,
    val ar: Long?,
    /** Rendelt mennyiség darabban; a karton ebből számolt (törtkarton megengedett). */
    val rendeltDb: Int,
    val pipalva: Boolean = false,
    val pipalta: String = "",
    val pipaltaIdo: String = "",
    val sorrend: Long,
    val modositva: String,
    val torolve: Boolean = false,
)

@Dao
interface ListDao {
    @Query("SELECT * FROM lista WHERE torolve = 0 ORDER BY pipalva ASC, sorrend DESC")
    fun observeActive(): Flow<List<ListItem>>

    @Query("SELECT * FROM lista WHERE torolve = 0 AND cikkszam = :cikkszam LIMIT 1")
    suspend fun findActive(cikkszam: String): ListItem?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ListItem)

    @Update
    suspend fun update(item: ListItem)

    /** Új bevásárlás: minden aktív tétel eltűnik a listáról (a szerver archiválja). */
    @Query("UPDATE lista SET torolve = 1, modositva = :ido WHERE torolve = 0")
    suspend fun torolMindet(ido: String)

    @Query("SELECT * FROM lista WHERE id = :id")
    suspend fun get(id: String): ListItem?
}
