package id.hpdealfinder.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration

/**
 * Database lokal MallHunt AI.
 *
 * Aturan saat mengubah [PromoEntity]:
 *  1. Naikkan [DATABASE_VERSION].
 *  2. Tambahkan objek [Migration] baru ke [ALL_MIGRATIONS] (contoh ada di bawah).
 *  3. Skema setiap versi diekspor ke folder `app/schemas/` saat build, simpan ke Git.
 *
 * Dulu database memakai fallbackToDestructiveMigration(), sehingga setiap update skema
 * MENGHAPUS semua promo tersimpan pengguna. Sekarang penghapusan hanya terjadi untuk versi
 * lama (1-3) yang memang tidak punya jalur migrasi, atau saat aplikasi di-downgrade.
 */
@Database(entities = [PromoEntity::class], version = AppDatabase.DATABASE_VERSION, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun promoDao(): PromoDao

    companion object {
        const val DATABASE_VERSION = 4

        /*
         * Contoh migrasi untuk versi berikutnya:
         *
         * private val MIGRATION_4_5 = object : Migration(4, 5) {
         *     override fun migrate(db: SupportSQLiteDatabase) {
         *         db.execSQL("ALTER TABLE promos ADD COLUMN contohKolom TEXT NOT NULL DEFAULT ''")
         *     }
         * }
         */
        internal val ALL_MIGRATIONS: Array<Migration> = arrayOf()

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
