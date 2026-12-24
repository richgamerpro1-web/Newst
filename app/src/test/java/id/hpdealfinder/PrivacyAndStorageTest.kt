package id.hpdealfinder

import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import id.hpdealfinder.data.SortMode
import id.hpdealfinder.data.local.ActivityDatabase
import id.hpdealfinder.data.local.AppDatabase
import id.hpdealfinder.data.local.UserPrefsRepository
import id.hpdealfinder.data.local.mallHuntPrefs
import id.hpdealfinder.discovery.VerificationStatus
import id.hpdealfinder.location.LocationMode
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Janji privasi di manifest dan backup, serta data pengguna lama yang tidak boleh hilang saat aplikasi diperbarui. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PrivacyAndStorageTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test
    fun tidakAdaIzinLokasiLatarDanLayananLokasi() {
        val info = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES)
        val permissions = info.requestedPermissions.orEmpty().toList()
        assertFalse("ACCESS_BACKGROUND_LOCATION" in permissions.joinToString())
        assertFalse("FOREGROUND_SERVICE_LOCATION" in permissions.joinToString())
        val locationServices = info.services.orEmpty().filter { it.foregroundServiceType and android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION != 0 }
        assertEquals(emptyList<String>(), locationServices.map { it.name })
    }

    /** Hanya satu berkas yang boleh menyentuh layanan lokasi, dan bukan pekerjaan latar atau notifikasi. */
    @Test
    fun lokasiHanyaDibacaDariSatuTempat() {
        val users = File("src/main/java").walkTopDown().filter { it.extension == "kt" }
            .filter { "LocationManager" in it.readText() || "FusedLocation" in it.readText() }.map { it.name }.toList()
        assertEquals(listOf("LocationController.kt"), users)
        listOf("worker", "notify").forEach { folder ->
            File("src/main/java/id/hpdealfinder/$folder").walkTopDown().filter { it.extension == "kt" }.forEach {
                assertFalse(it.name, "LocationController" in it.readText())
            }
        }
    }

    @Test
    fun riwayatAktivitasTidakIkutBackup() {
        listOf("backup_rules.xml", "data_extraction_rules.xml").forEach { name ->
            val rules = File("src/main/res/xml/$name").readText()
            val expected = if (name.startsWith("data")) 2 else 1
            assertEquals(name, expected, Regex("path=\"${Regex.escape(ActivityDatabase.FILE_NAME)}\"").findAll(rules).count())
        }
    }

    /** Membuat database versi 4 dari skema yang diekspor, lalu membukanya dengan kode sekarang. */
    @Test
    fun promoTersimpanSelamatSaatDatabaseNaikKeVersi5() = runBlocking {
        val name = "migrasi.db"
        val file = app.getDatabasePath(name).apply { parentFile?.mkdirs(); delete() }
        val schema = JSONObject(File("schemas/id.hpdealfinder.data.local.AppDatabase/4.json").readText()).getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            val fields = entities.getJSONObject(0).getJSONArray("fields")
            val columns = (0 until fields.length()).map { fields.getJSONObject(it) }.filter { it.optBoolean("notNull") }
            val values = columns.map { column ->
                when {
                    column.getString("columnName") == "id" -> "'lama'"
                    column.getString("columnName") == "isSaved" || column.getString("columnName") == "isInFeed" -> "1"
                    column.getString("columnName") == "namaEvent" -> "'Promo tersimpan lama'"
                    column.getString("affinity") == "TEXT" -> "''"
                    else -> "0"
                }
            }
            db.execSQL("INSERT INTO promos (${columns.joinToString { "`${it.getString("columnName")}`" }}) VALUES (${values.joinToString()})")
            db.version = 4
        }

        val db = Room.databaseBuilder(app, AppDatabase::class.java, name).addMigrations(*AppDatabase.ALL_MIGRATIONS).build()
        val row = db.promoDao().getById("lama")!!
        assertEquals("Promo tersimpan lama", row.namaEvent)
        assertTrue(row.isSaved)
        assertEquals(VerificationStatus.UNVERIFIED.name, row.verificationStatus)
        assertEquals("", row.regionIds)
        assertEquals(5, db.openHelper.readableDatabase.version)
        db.close()
    }

    @Test
    fun pilihanKotaDanUrutanLamaTetapBerlaku() = runBlocking {
        val store = app.mallHuntPrefs
        store.edit {
            it.clear()
            it[stringPreferencesKey("selected_city")] = "Bali"
            it[stringPreferencesKey("mall_sort_mode")] = SortMode.MOST_ENGAGED.name
            it[stringPreferencesKey("promo_sort_mode")] = SortMode.NEWEST.name
        }
        val repository = UserPrefsRepository(app)
        val prefs = repository.getSnapshot()
        assertEquals(LocationMode.MANUAL, prefs.location.mode)
        assertEquals("bali", prefs.location.regionId)
        assertEquals("pilihan sadar dihormati", SortMode.MOST_ENGAGED, prefs.mallSortMode)
        assertEquals("bawaan lama ikut naik ke Untukmu", SortMode.RECOMMENDED, prefs.promoSortMode)

        repository.updateLocation({ "" }) { it.copy(mode = LocationMode.OFF) }
        repository.setCategorySortMode("PROMO", SortMode.NEWEST)
        val after = repository.getSnapshot()
        assertEquals("", after.location.regionId)
        assertEquals("Terbaru yang dipilih sendiri tidak diubah lagi", SortMode.NEWEST, after.promoSortMode)
    }
}
