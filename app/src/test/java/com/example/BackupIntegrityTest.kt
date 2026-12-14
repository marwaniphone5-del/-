package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.*
import com.example.domain.Supplier
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupIntegrityTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    // SHA-256 of "abc".
    private val name = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad.img"
    private val json = """{"version":2,"bills":[{"draft":{"files":["$name"]}}]}"""

    private fun archive(vararg entries: Pair<String, String>) = ByteArrayOutputStream().also { bytes ->
        ZipOutputStream(bytes).use { zip ->
            entries.forEach { (path, content) ->
                zip.putNextEntry(ZipEntry(path))
                zip.write(content.toByteArray())
            }
        }
    }.toByteArray().inputStream()

    @Test fun rejectsMissingExtraDamagedOrUnsafeEntriesWithoutInstallingThem() {
        val files = ShopFiles(context)
        val original = File(context.filesDir, "invoices/$name")
        val catalog = "catalog.json" to json
        listOf(
            archive(catalog),
            archive("catalog.json" to """{"version":2,"bills":[]}""", name to "abc"),
            archive(catalog, name to "wrong"),
            archive(name to "abc", catalog, "../outside" to "invalid")
        ).forEach { input ->
            assertTrue(runCatching { files.restore(input) }.isFailure)
            assertFalse(original.exists())
            assertFalse(context.cacheDir.listFiles().orEmpty().any { it.name.startsWith("restore-") })
        }
    }

    @Test fun verifiesAttachmentOnExportAndRestore() {
        val files = ShopFiles(context)
        val original = File(context.filesDir, "invoices/$name")
        original.writeText("abc")
        val out = ByteArrayOutputStream()
        files.backup(out, json)
        original.writeText("damage")
        assertTrue(runCatching { files.backup(ByteArrayOutputStream(), json) }.isFailure)
        assertEquals(json, files.restore(out.toByteArray().inputStream()))
        assertEquals("abc", original.readText())
    }

    @Test fun invalidCurrencyRateCannotReplaceCurrentCatalog() {
        val db = Room.inMemoryDatabaseBuilder(context, TaseerahDatabase::class.java).build()
        try {
            runBlocking {
                val repo = TaseerahRepository(db, SettingsDataStore(context))
                repo.saveSupplier(Supplier(name = "تجربة"))
                val root = JSONObject(repo.exportBackupJson())
                root.getJSONArray("suppliers").remove(0)
                val unknown = JSONObject(root.toString())
                unknown.getJSONObject("settings").put("active_currency", "UNKNOWN")
                assertTrue(repo.importBackupJson(unknown.toString()).isFailure)
                assertEquals(1, db.dao().getSupplierCount())
                for (bad in listOf("NaN", "Infinity", "-1", "0", "invalid")) {
                    root.getJSONObject("settings").put("sar_to_yer_rate", bad)
                    assertTrue(repo.importBackupJson(root.toString()).isFailure)
                    assertEquals(1, db.dao().getSupplierCount())
                }
            }
        } finally {
            db.close()
        }
    }
}
