package app.tehrawidg.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.net.toUri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.tehrawidg.FakeClock
import app.tehrawidg.data.db.TehraDatabase
import app.tehrawidg.domain.design.Background
import app.tehrawidg.domain.design.Preset
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.domain.design.WidgetKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
class DesignRepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clock = FakeClock()
    private val photos = PhotoStore(context, clock)
    private var database = Room.inMemoryDatabaseBuilder(context, TehraDatabase::class.java).build()
    private val designs = DesignRepository(database.designs(), photos, clock)
    private val dusk = Preset.DUSK.design(WidgetKind.CLOCK)
    private val taxi = Preset.TAXI_STAND.design(WidgetKind.CLOCK)

    @After
    fun tearDown() = database.close()

    @Test
    fun `two widgets of one kind keep their own designs`() = runBlocking {
        designs.place(1, dusk)
        designs.place(2, taxi)
        designs.place(1, dusk.copy(bold = true))
        assertEquals(mapOf(1 to dusk.copy(bold = true), 2 to taxi), designs.placed.first())
        designs.forget(setOf(1))
        assertEquals(mapOf(2 to taxi), designs.placed.first())
    }

    /** Smart Switch and backups give widgets new IDs, which can be the old ID of another one. */
    @Test
    fun `designs follow their widgets to new ids, even swapped ones`() = runBlocking {
        designs.place(1, dusk)
        designs.place(2, taxi)
        designs.place(9, taxi)
        designs.move(mapOf(1 to 2, 2 to 1, 5 to 6))
        assertEquals(mapOf(1 to taxi, 2 to dusk, 9 to taxi), designs.placed.first())
    }

    /** What a backup brings to a new phone, whose own widget IDs start from 1 again. */
    @Test
    fun `widgets of an old phone wait to be placed again`() = runBlocking {
        designs.place(1, dusk)
        designs.place(2, taxi)
        designs.place(3, dusk)
        val phone = object : DesignRepository.Phone {
            override var isKnown = false
            override fun remember() {
                isKnown = true
            }
            override fun widgetIds() = setOf(3)
        }
        val here = DesignRepository(database.designs(), photos, clock, phone)
        assertEquals(mapOf(-1 to dusk, -2 to taxi, 3 to dusk), here.placed.first())
        here.place(1, taxi)
        assertEquals("a new widget doesn't take an old design over", mapOf(-1 to dusk, -2 to taxi, 1 to taxi, 3 to dusk), here.placed.first())
        here.move(mapOf(2 to 8))
        assertEquals("the launcher restored one late", mapOf(-1 to dusk, 8 to taxi, 1 to taxi, 3 to dusk), here.placed.first())
        here.forget(setOf(-1))
        assertEquals(setOf(1, 3, 8), here.placed.first().keys)
    }

    @Test
    fun `saved designs can be renamed, deleted and brought back`() = runBlocking {
        val first = designs.save("  First\n", dusk)
        clock += Duration.ofMinutes(1)
        val second = designs.save("Second", taxi)
        assertEquals(listOf("Second", "First"), designs.saved.first().map { it.name })
        designs.save("Renamed", first.design, first.id)
        designs.delete(second.id)
        assertEquals(listOf("Renamed"), designs.saved.first().map { it.name })
        designs.put(second)
        assertEquals(setOf("Renamed", "Second"), designs.saved.first().map { it.name }.toSet())
    }

    private fun picture(width: Int, height: Int): Uri {
        val file = File(context.cacheDir, "photo.png")
        file.outputStream().use { Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file.toUri()
    }

    @Test
    @Config(sdk = [26, 37])
    fun `a photo is copied small and kept while a design uses it`() = runBlocking {
        val used = photos.add(picture(3000, 1500))!!
        val unused = photos.add(picture(300, 200))!!
        photos.load(used)!!.let { assertEquals(640 to 320, it.width to it.height) }
        designs.place(1, WidgetDesign(WidgetKind.CLOCK, Background.Photo(used)))
        // The file times come from the real clock, so the test moves its own clock two days past it.
        clock.now = java.time.Instant.now()
        designs.cleanUpPhotos()
        assertNotNull("may belong to a design that isn't saved yet", photos.load(unused))
        clock += Duration.ofDays(2)
        designs.cleanUpPhotos()
        assertNull(photos.load(unused))
        assertNotNull(photos.load(used))
    }

    @Test
    fun `a photo name can't point outside the photo folder`() {
        File(context.filesDir, "other.jpg").writeBytes(ByteArray(1))
        for (name in listOf("../other.jpg", "/etc/hosts", "", "..")) assertNull(name, photos.load(name))
    }

    @Test
    fun `something that is not a picture is refused`() = runBlocking {
        val file = File(context.cacheDir, "text.txt").apply { writeText("hello") }
        assertNull(photos.add(file.toUri()))
        assertNull(photos.add(File(context.cacheDir, "missing.png").toUri()))
    }

    /** Builds the first version's database from its exported schema, as it is on phones that update. */
    @Test
    fun `places survive the update from the first database version`() = runBlocking {
        val name = "old.db"
        val schema = Json.parseToJsonElement(File("schemas/app.tehrawidg.data.db.TehraDatabase/1.json").readText()).jsonObject["database"]!!.jsonObject
        context.getDatabasePath(name).parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name), null).use { old ->
            for (table in schema["entities"]!!.jsonArray.map { it.jsonObject }) {
                val sql = { text: String -> text.replace("\${TABLE_NAME}", table["tableName"]!!.jsonPrimitive.content) }
                old.execSQL(sql(table["createSql"]!!.jsonPrimitive.content))
                table["indices"]?.jsonArray?.forEach { old.execSQL(sql(it.jsonObject["createSql"]!!.jsonPrimitive.content)) }
            }
            schema["setupQueries"]!!.jsonArray.forEach { old.execSQL(it.jsonPrimitive.content) }
            old.execSQL("INSERT INTO places (id, name, latitude, longitude, zone_id, is_current_location, position) VALUES ('a', 'Tehran', 35.7, 51.4, 'Asia/Tehran', 0, 0)")
            old.version = 1
        }
        database.close()
        database = Room.databaseBuilder(context, TehraDatabase::class.java, name).build()
        assertEquals(listOf("Tehran"), database.places().observeAll().first().map { it.name })
        DesignRepository(database.designs(), photos, clock).run {
            place(1, dusk)
            assertEquals(mapOf(1 to dusk), placed.first())
        }
    }
}
