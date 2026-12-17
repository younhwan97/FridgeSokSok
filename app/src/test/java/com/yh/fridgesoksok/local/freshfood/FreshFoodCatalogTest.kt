package com.yh.fridgesoksok.local.freshfood

import com.yh.fridgesoksok.data.model.LocalFoodEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class FreshFoodCatalogTest {

    // Same columns as app/src/main/assets/fresh_foods.tsv (values taken from SokSokServer's fresh_foods.tsv)
    private val tsv = """
        item_name	category_id	shelf_life_hours	frozen_shelf_life_hours	storage
        삼겹살	11	72	2880	냉장
        콩나물	18	240		냉장
        계란	20	504		냉장
        새우	15	24	4320	냉장
        두부	17	168	3600	냉장
        닭다리살	11	24	6480	냉장
        닭다리	11	24	6480	냉장
        바나나	19	120	2160	실온
        고구마	18	504		실온
    """.trimIndent()

    private val catalog = FreshFoodCatalog.parse(tsv, extendedCategories = false)

    @Test
    fun `a name in the table gets the server's fresh-food hours and category`() {
        assertEquals(LocalFoodEntity("삼겹살", 11, 72, 2880), catalog.match("삼겹살"))
    }

    @Test
    fun `spaces and quantities are ignored as on the server and the name is kept`() {
        // 콩나물 is a vegetable (18), a category the app now shows
        assertEquals(LocalFoodEntity("콩나물 300g", 18, 240), catalog.match("콩나물 300g"))
        assertEquals(LocalFoodEntity("계란 30구", 6, 504), catalog.match("계란 30구"))
        assertEquals(LocalFoodEntity("두부 한모", 17, 168, 3600), catalog.match("두부 한모"))
    }

    @Test
    fun `a name with 냉동 gets the freezer time`() {
        assertEquals(LocalFoodEntity("냉동 새우", 15, 4320, 4320), catalog.match("냉동 새우"))
        assertEquals(LocalFoodEntity("냉동새우", 15, 4320, 4320), catalog.match("냉동새우"))
    }

    @Test
    fun `a name with 냉동 does not match a food without a freezer time`() {
        assertNull(catalog.match("냉동 계란"))
    }

    @Test
    fun `a name not in the table does not match`() {
        assertNull(catalog.match("서울우유"))
        assertNull(catalog.match("삼겹살 양념구이"))
        assertNull(catalog.match(""))
    }

    @Test
    fun `vegetables and fruits keep their category and 20 to 22 become their older one unless extended categories are on`() {
        assertEquals(listOf(18, 19, 6, 2, 8, 11), listOf(18, 19, 20, 21, 22, 11).map(catalog::categoryIdForApp))

        val extended = FreshFoodCatalog.parse(tsv, extendedCategories = true)
        assertEquals(listOf(18, 19, 20, 21, 22, 11), listOf(18, 19, 20, 21, 22, 11).map(extended::categoryIdForApp))
        assertEquals(LocalFoodEntity("콩나물", 18, 240), extended.match("콩나물"))
    }

    @Test
    fun `search matches the start of the name ignoring spaces, shortest first`() {
        assertEquals(listOf("삼겹살"), catalog.search("삼겹", limit = 20).map { it.itemName })
        assertEquals(listOf("닭다리", "닭다리살"), catalog.search("닭 다리", limit = 20).map { it.itemName })
        assertEquals(listOf("닭다리"), catalog.search("닭", limit = 1).map { it.itemName })
        assertEquals(emptyList<LocalFoodEntity>(), catalog.search("우유", limit = 20))
    }

    @Test
    fun `the bundled table gives the values of the server's receipt API examples`() {
        // Gradle runs unit tests from the app module directory
        val asset = File("src/main/assets/fresh_foods.tsv").readText()
        val real = FreshFoodCatalog.parse(asset, extendedCategories = false)

        // 296 since the server added 요거트, 요구르트 and 그릭요거트 (FoodKeeper) on 15 Dec 2026
        assertEquals(296, real.size)
        assertEquals(LocalFoodEntity("요거트", 6, 168, 720), real.match("요거트"))
        assertEquals(LocalFoodEntity("삼겹살", 11, 72, 2880), real.match("삼겹살"))
        assertEquals(LocalFoodEntity("두부", 17, 168, 3600), real.match("두부"))
        assertEquals(LocalFoodEntity("계란 30구", 6, 504), real.match("계란 30구"))
        assertEquals(LocalFoodEntity("냉동 새우", 15, 4320, 4320), real.match("냉동 새우"))
    }

    @Test
    fun `a match carries the freezer time so the app can move the food to the freezer`() {
        assertEquals(2880, catalog.match("삼겹살")?.frozenHours)
        assertNull(catalog.match("계란")?.frozenHours)
        assertEquals(4320, catalog.match("냉동 새우")?.frozenHours)
    }

    @Test
    fun `a food the server keeps at room temperature is marked, and no other food is`() {
        assertEquals(LocalFoodEntity("바나나", 19, 120, 2160, roomTemperature = true), catalog.match("바나나"))
        assertEquals(LocalFoodEntity("고구마 1kg", 18, 504, roomTemperature = true), catalog.match("고구마 1kg"))
        assertEquals(listOf("바나나"), catalog.search("바나", limit = 20).filter { it.roomTemperature }.map { it.itemName })
        assertEquals(false, catalog.match("삼겹살")?.roomTemperature)
        assertEquals(false, catalog.match("콩나물")?.roomTemperature)
    }

    @Test
    fun `a name with 냉동 is not marked for room temperature and gets the freezer time`() {
        assertEquals(LocalFoodEntity("냉동 바나나", 19, 2160, 2160), catalog.match("냉동 바나나"))
        // 고구마 has no freezer time, so 냉동 고구마 is not this table's food
        assertNull(catalog.match("냉동 고구마"))
    }

    @Test
    fun `a table without the storage column marks nothing`() {
        val older = FreshFoodCatalog.parse(
            "item_name\tcategory_id\tshelf_life_hours\tfrozen_shelf_life_hours\n바나나\t19\t72\t2160\n고구마\t18\t504\n",
            extendedCategories = false
        )
        assertEquals(LocalFoodEntity("바나나", 19, 72, 2160), older.match("바나나"))
        assertEquals(LocalFoodEntity("고구마", 18, 504), older.match("고구마"))
    }

    @Test
    fun `the bundled table keeps exactly the server's ten foods at room temperature and 바나나 for five days`() {
        val asset = File("src/main/assets/fresh_foods.tsv").readText()
        val real = FreshFoodCatalog.parse(asset, extendedCategories = false)

        val roomTemperature = asset.lineSequence().drop(1).filter { it.isNotBlank() }
            .map { it.split("\t")[0] }
            .filter { real.match(it)?.roomTemperature == true }
            .toSet()
        assertEquals(
            setOf("감자", "고구마", "양파", "적양파", "마늘", "통마늘", "단호박", "늙은호박", "토란", "바나나"),
            roomTemperature
        )
        // SokSokServer dev 838020e, row -133: 실온 5 days (72 h before), freezer time kept
        assertEquals(LocalFoodEntity("바나나", 19, 120, 2160, roomTemperature = true), real.match("바나나"))
        assertEquals(LocalFoodEntity("감자", 18, 1440, 8640, roomTemperature = true), real.match("감자"))
        assertEquals(LocalFoodEntity("사과", 19, real.match("사과")!!.hours, real.match("사과")!!.frozenHours), real.match("사과"))
    }
}
