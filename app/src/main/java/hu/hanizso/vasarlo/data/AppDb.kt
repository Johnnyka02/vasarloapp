package hu.hanizso.vasarlo.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [Product::class, ListItem::class, PendingOp::class], version = 4, exportSchema = true)
abstract class AppDb : RoomDatabase() {
    abstract fun products(): ProductDao
    abstract fun list(): ListDao
    abstract fun pending(): PendingOpDao

    companion object {
        @Volatile private var inst: AppDb? = null
        fun get(ctx: Context): AppDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(ctx.applicationContext, AppDb::class.java, "vasarlo.db")
                .addMigrations(MIGRATION_2_3, MIGRATION_3_4)
                .fallbackToDestructiveMigrationFrom(1) // csak a legelső, kiadás előtti séma
                .build().also { inst = it }
        }
    }
}

/**
 * 2 -> 3: létrejön a szinkron-sor. A már meglévő (még sosem szinkronizált) listatételek bekerülnek a sorba,
 * így az első szinkronnál felkerülnek a Táblázatba. A katalógus és a lista érintetlen marad.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `pending_op` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`typ` TEXT NOT NULL, `itemId` TEXT NOT NULL, `letrehozva` TEXT NOT NULL)"
        )
        db.execSQL("INSERT INTO pending_op (typ, itemId, letrehozva) SELECT 'UPSERT', id, modositva FROM lista WHERE torolve = 0")
        db.execSQL("INSERT INTO pending_op (typ, itemId, letrehozva) SELECT 'CHECK', id, modositva FROM lista WHERE torolve = 0 AND pipalva = 1")
    }
}

/** 3 -> 4: a termékeknek képcíme lesz (üres, amíg az árlista-frissítés le nem tölti). */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `termek` ADD COLUMN `kep` TEXT NOT NULL DEFAULT ''")
    }
}
