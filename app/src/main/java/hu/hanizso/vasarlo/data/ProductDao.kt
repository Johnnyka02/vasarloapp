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
}
