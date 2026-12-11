package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CustomerEntity::class,
        StbConnectionEntity::class,
        LedgerTransactionEntity::class,
        CablePackageEntity::class,
        ProductServiceEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(LedgerTypeConverters::class)
abstract class CableKhataDatabase : RoomDatabase() {
    abstract fun ledgerDao(): LedgerDao

    companion object {
        @Volatile
        private var INSTANCE: CableKhataDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cable_packages` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `providerName` TEXT NOT NULL,
                        `monthlyPrice` REAL NOT NULL,
                        `channelInfo` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cable_packages_name` ON `cable_packages` (`name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cable_packages_providerName` ON `cable_packages` (`providerName`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `products_services` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `itemType` TEXT NOT NULL,
                        `price` REAL NOT NULL,
                        `unit` TEXT NOT NULL,
                        `stockQty` INTEGER NOT NULL,
                        `description` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_products_services_name` ON `products_services` (`name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_products_services_itemType` ON `products_services` (`itemType`)")
            }
        }

        fun getInstance(context: Context): CableKhataDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CableKhataDatabase::class.java,
                    "cable_khata_offline.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
