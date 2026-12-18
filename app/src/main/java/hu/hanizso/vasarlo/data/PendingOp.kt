package hu.hanizso.vasarlo.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Szinkron-sor: a még el nem küldött változtatások (offline-first). A tartalmat küldéskor olvassuk
 * ki a helyi listatételből, így mindig a legfrissebb állapot megy el.
 */
@Entity(tableName = "pending_op")
data class PendingOp(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** UPSERT | CHECK | DELETE */
    val typ: String,
    val itemId: String,
    val letrehozva: String,
)

@Dao
interface PendingOpDao {
    @Insert
    suspend fun insert(op: PendingOp)

    @Query("SELECT * FROM pending_op ORDER BY id")
    suspend fun all(): List<PendingOp>

    @Query("DELETE FROM pending_op WHERE typ = :typ AND itemId = :itemId AND id <= :maxId")
    suspend fun deleteUpTo(typ: String, itemId: String, maxId: Long)

    @Query("SELECT COUNT(*) FROM pending_op WHERE itemId = :itemId")
    suspend fun countFor(itemId: String): Int

    /** Azok a cikkszámok, amelyeknek még el nem küldött helyi módosítása van. */
    @Query("SELECT itemId FROM pending_op WHERE typ = 'PRODUCT'")
    suspend fun pendingProductIds(): List<String>

    @Query("SELECT COUNT(*) FROM pending_op")
    fun countFlow(): Flow<Int>
}
