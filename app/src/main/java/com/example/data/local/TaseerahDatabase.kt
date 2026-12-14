package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SupplierEntity::class,
        ProductEntity::class,
        ProductUnitEntity::class, BillRecord::class
    ],
    version = 2,
    exportSchema = false
)
abstract class TaseerahDatabase : RoomDatabase() {
    abstract fun dao(): TaseerahDao

    companion object {
        val UPGRADE = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS bills (id TEXT NOT NULL PRIMARY KEY, saved INTEGER NOT NULL, payload TEXT NOT NULL)")
            }
        }

        @Volatile
        private var INSTANCE: TaseerahDatabase? = null

        fun getInstance(context: Context): TaseerahDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TaseerahDatabase::class.java,
                    "taseerah_retail.db"
                ).addMigrations(UPGRADE).build().also { INSTANCE = it }
            }
        }
    }
}
