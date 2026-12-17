package com.yh.fridgesoksok.local.freshfood

import com.yh.fridgesoksok.data.model.LocalFoodEntity

/**
 * SokSokServer's fresh-food shelf-life table (produce, raw meat, fish, eggs, tofu; USDA FoodKeeper).
 *
 * The server looks a receipt item up in this table before the product registry (shelf_life_data).
 * The local suggestion dictionary (initial.csv) does not have it, so a typed 삼겹살 used to get a
 * packaged product's value while a scanned one got this table's. Suggestions now follow the server's
 * rules (ShelfLifeMatcher, FreshFoodCatalog).
 *
 * Source: the item_name, category_id, shelf_life_hours, frozen_shelf_life_hours and storage columns of
 * SokSokServer src/main/resources/shelf-life/fresh_foods.tsv, copied to assets/fresh_foods.tsv (see CLAUDE.md).
 */
class FreshFoodCatalog(
    foods: List<FreshFood>,
    private val extendedCategories: Boolean
) {

    data class FreshFood(
        val name: String,
        val categoryId: Int,
        val shelfLifeHours: Int,
        // Freezer time (a quality limit); null when FoodKeeper gives none (eggs, leafy greens)
        val frozenShelfLifeHours: Int?,
        // The server keeps this food at room temperature (storage 실온: 감자, 양파, 바나나 ...)
        val roomTemperature: Boolean = false
    )

    private val foods = foods.sortedBy { it.name.length }
    private val byKey = foods.associateBy { key(it.name) }

    val size: Int get() = foods.size

    /**
     * The value the server gives a receipt line with this name from the fresh table, or null when the
     * name is not in it (the dictionary value then applies).
     * - Spaces and quantities ("300g", "30구", "한모") are ignored; the name itself is kept as given.
     * - A name with 냉동 gets the freezer time, and no match when the food has none.
     * - frozenHours carries the freezer time (null when the food has none), so the app can move the food
     *   to the freezer later.
     * - roomTemperature marks a food the server keeps at 실온, so the screen can preset it; a name with 냉동
     *   is never marked.
     */
    fun match(itemName: String): LocalFoodEntity? {
        if (itemName.isBlank()) return null
        val frozen = itemName.contains(FROZEN_WORD)
        val food = byKey[key(itemName)]
            ?: if (frozen) byKey[key(itemName.replace(FROZEN_WORD, " "))] else null
        if (food == null) return null
        if (!frozen) {
            return LocalFoodEntity(
                itemName,
                categoryIdForApp(food.categoryId),
                food.shelfLifeHours,
                food.frozenShelfLifeHours,
                roomTemperature = food.roomTemperature
            )
        }
        val frozenHours = food.frozenShelfLifeHours ?: return null
        return LocalFoodEntity(itemName, categoryIdForApp(food.categoryId), frozenHours, frozenHours)
    }

    /** Fresh foods whose names start with the query, ignoring spaces (as FoodDao does), shortest first. */
    fun search(query: String, limit: Int): List<LocalFoodEntity> {
        val prefix = query.replace(" ", "")
        return foods.asSequence()
            .filter { it.name.replace(" ", "").startsWith(prefix) }
            .mapNotNull { match(it.name) }
            .take(limit)
            .toList()
    }

    /**
     * Same rule as the server's FoodCategory.idForApp. Vegetables (18) and fruits (19) are shown by the app
     * and kept; until the app turns on categories 20-22, they are sent as their older category
     * (eggs → Dairy, alcohol → Beverages, baby food → Health).
     */
    fun categoryIdForApp(categoryId: Int): Int =
        if (extendedCategories) categoryId else OLDER_CATEGORY[categoryId] ?: categoryId

    companion object {
        val EMPTY = FreshFoodCatalog(emptyList(), extendedCategories = false)

        private const val FROZEN_WORD = "냉동"

        private val OLDER_CATEGORY = mapOf(20 to 6, 21 to 2, 22 to 8)

        // Same pattern as the server's FreshFoodCatalog.QUANTITY: "500g", "1.5kg", "30구", "1단", "한모"
        private val QUANTITY = Regex(
            "\\d+(?:\\.\\d+)?\\s*(?:kg|g|ml|l|입|개|구|팩|봉|매|단|송이|모|마리)?" +
                "|(?<![가-힣])[한두세네]\\s*(?:모|단|개|팩|봉|송이|마리)(?![가-힣])",
            RegexOption.IGNORE_CASE
        )
        private val SPACE = Regex("\\s+")

        private fun key(name: String): String =
            stripQuantities(name).trim().replace(SPACE, "")

        /** The name with quantities ("500g", "30구", "한모") replaced by a space, as the server's stripQuantities. */
        internal fun stripQuantities(name: String): String = name.replace(QUANTITY, " ")

        // The server's word for room temperature (Storage.PANTRY.value)
        private const val ROOM_TEMPERATURE = "실온"

        /**
         * A header line, then "name\tcategory\thours\tfrozen hours\tstorage" lines. Malformed lines are skipped;
         * a line without the storage cell (the table before 1.12) is a food kept in the fridge.
         */
        fun parse(tsv: String, extendedCategories: Boolean): FreshFoodCatalog {
            val foods = tsv.lineSequence()
                .drop(1)
                .filter { it.isNotBlank() }
                .mapNotNull { line ->
                    val cells = line.split("\t")
                    if (cells.size < 3) return@mapNotNull null
                    FreshFood(
                        name = cells[0].trim().takeIf { it.isNotEmpty() } ?: return@mapNotNull null,
                        categoryId = cells[1].trim().toIntOrNull() ?: return@mapNotNull null,
                        shelfLifeHours = cells[2].trim().toIntOrNull() ?: return@mapNotNull null,
                        frozenShelfLifeHours = cells.getOrNull(3)?.trim()?.toIntOrNull(),
                        roomTemperature = cells.getOrNull(4)?.trim() == ROOM_TEMPERATURE
                    )
                }
                .toList()
            return FreshFoodCatalog(foods, extendedCategories)
        }
    }
}
