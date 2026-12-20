package hu.hanizso.vasarlo.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(list: List<Product>)

    @Query("SELECT COUNT(*) FROM termek")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM termek")
    fun countFlow(): Flow<Int>

    @Query("SELECT MAX(modositva) FROM termek")
    suspend fun maxModositva(): String?

    /** Változik, ha a katalógus módosul (a listakártyák ár-jelzése ebből frissül). */
    @Query("SELECT MAX(modositva) FROM termek")
    fun maxModositvaFlow(): Flow<String?>

    /** Legfeljebb 3 keresőszó (az üres szó mindent elfogad); a pontos cikkszám/EAN találat elöl. */
    @Query(
        "SELECT * FROM termek WHERE kereso LIKE '%' || :a || '%' AND kereso LIKE '%' || :b || '%' " +
            "AND kereso LIKE '%' || :c || '%' " +
            "ORDER BY (cikkszam = :a OR ean = :a OR keziEan = :a) DESC, aktualis DESC, nev LIMIT 60"
    )
    suspend fun search(a: String, b: String, c: String): List<Product>

    @Query("SELECT * FROM termek WHERE ean = :ean OR keziEan = :ean ORDER BY aktualis DESC")
    suspend fun byEan(ean: String): List<Product>

    /** Cikkszám -> képcím (csak a képpel rendelkező termékek); a listakártyák ebből mutatnak képet. */
    @Query("SELECT cikkszam, kep FROM termek WHERE kep != ''")
    fun kepekFlow(): Flow<List<KepSor>>

    @Query("SELECT * FROM termek WHERE cikkszam = :cikkszam")
    suspend fun byCikkszam(cikkszam: String): Product?
}

data class KepSor(val cikkszam: String, val kep: String)
