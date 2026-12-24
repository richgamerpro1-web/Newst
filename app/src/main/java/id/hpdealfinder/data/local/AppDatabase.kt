package id.hpdealfinder.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Database lokal MallHunt AI.
 *
 * Aturan saat mengubah [PromoEntity]:
 *  1. Naikkan [DATABASE_VERSION].
 *  2. Tambahkan objek [Migration] baru ke [ALL_MIGRATIONS] (contoh: [MIGRATION_4_5]).
 *  3. Skema setiap versi diekspor ke folder `app/schemas/` saat build, simpan ke Git.
 *
 * Dulu database memakai fallbackToDestructiveMigration(), sehingga setiap update skema
 * MENGHAPUS semua promo tersimpan pengguna. Sekarang penghapusan hanya terjadi untuk versi
 * lama (1-3) yang memang tidak punya jalur migrasi, atau saat aplikasi di-downgrade.
 */
@Database(
    entities = [
        PromoEntity::class,
        PromotionVerificationEntity::class
    ],
    version = AppDatabase.DATABASE_VERSION,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun promoDao(): PromoDao
    abstract fun verificationDao(): VerificationDao

    companion object {
        const val DATABASE_VERSION = 5

        /** Feed pintar: wilayah, mall, sumber, dan status verifikasi per promo, plus jejak pemeriksaannya. */
        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `promos` ADD COLUMN `regionIds` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `promos` ADD COLUMN `mallId` TEXT")
                db.execSQL("ALTER TABLE `promos` ADD COLUMN `sourceId` TEXT")
                db.execSQL("ALTER TABLE `promos` ADD COLUMN `verificationStatus` TEXT NOT NULL DEFAULT 'UNVERIFIED'")
                db.execSQL("ALTER TABLE `promos` ADD COLUMN `lastCheckedAtMillis` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `promotion_verifications` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`promoId` TEXT NOT NULL, `status` TEXT NOT NULL, `reason` TEXT NOT NULL, `sourceId` TEXT, " +
                        "`sourceUrl` TEXT NOT NULL, `checkedAtMillis` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_promotion_verifications_promoId_checkedAtMillis` " +
                        "ON `promotion_verifications` (`promoId`, `checkedAtMillis`)"
                )
            }
        }

        internal val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_4_5)

        @Volatile
        private var INSTANCE: AppDatabase? = null

        @Suppress("DEPRECATION")
        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "mallhunt_ai.db"
                )
                    .addMigrations(*ALL_MIGRATIONS)
                    // Versi 1-3 tidak pernah punya migrasi; hanya dari versi itu data boleh dibuang.
                    .fallbackToDestructiveMigrationFrom(1, 2, 3)
                    .fallbackToDestructiveMigrationOnDowngrade()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
