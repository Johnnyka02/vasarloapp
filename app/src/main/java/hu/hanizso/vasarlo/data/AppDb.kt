package hu.hanizso.vasarlo.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [Product::class, ListItem::class], version = 2, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun products(): ProductDao
    abstract fun list(): ListDao

    companion object {
        @Volatile private var inst: AppDb? = null
        fun get(ctx: Context): AppDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(ctx.applicationContext, AppDb::class.java, "vasarlo.db")
                // Kiadás előtti állapot: a katalógus újratölthető. A 4. lépéstől valódi migráció kell.
                .fallbackToDestructiveMigration().build().also { inst = it }
        }
    }
}
