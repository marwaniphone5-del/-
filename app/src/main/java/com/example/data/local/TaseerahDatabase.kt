package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SupplierEntity::class,
        ProductEntity::class,
        ProductUnitEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class TaseerahDatabase : RoomDatabase() {
    abstract fun dao(): TaseerahDao

    companion object {
        @Volatile
        private var INSTANCE: TaseerahDatabase? = null

        fun getInstance(context: Context): TaseerahDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TaseerahDatabase::class.java,
                    "taseerah_retail.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
