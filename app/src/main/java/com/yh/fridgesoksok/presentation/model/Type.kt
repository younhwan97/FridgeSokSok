package com.yh.fridgesoksok.presentation.model

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.yh.fridgesoksok.BuildConfig
import com.yh.fridgesoksok.R

/**
 * 식품 카테고리 (id 는 서버 FoodCategory 와 동일)
 * @param isExtended 서버에 추가된 카테고리(18~22). EXTENDED_CATEGORIES 가 켜져야 선택지에 노출
 */
enum class Type(
    val id: Int,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
    @DrawableRes val iconLarge: Int,
    val isExtended: Boolean = false
) {
    All(0, R.string.type_all, R.drawable.ingredients, R.drawable.ingredients_large),
    Others(1, R.string.type_others, R.drawable.ingredients, R.drawable.ingredients_large),
    SideDish(14, R.string.type_side_dish, R.drawable.side, R.drawable.side_large),
    Dairy(6, R.string.type_dairy, R.drawable.daily, R.drawable.daily_large),
    Eggs(20, R.string.type_eggs, R.drawable.daily, R.drawable.daily_large, isExtended = true), // TODO: 전용 아이콘
    Meat(11, R.string.type_meat, R.drawable.meat, R.drawable.meat_large),
    Seafood(15, R.string.type_seafood, R.drawable.seafood, R.drawable.seafood_large),
    Vegetables(18, R.string.type_vegetables, R.drawable.ingredients, R.drawable.ingredients_large, isExtended = true), // TODO: 전용 아이콘
    Fruits(19, R.string.type_fruits, R.drawable.ingredients, R.drawable.ingredients_large, isExtended = true), // TODO: 전용 아이콘
    Bakery(3, R.string.type_bakery, R.drawable.bakery, R.drawable.bakery_large),
    Sauces(5, R.string.type_sauces, R.drawable.sauces, R.drawable.sauces_large),
    Health(8, R.string.type_health, R.drawable.health, R.drawable.health_large),
    BabyFood(22, R.string.type_baby_food, R.drawable.health, R.drawable.health_large, isExtended = true), // TODO: 전용 아이콘
    Beverages(2, R.string.type_beverages, R.drawable.beverages, R.drawable.beverages_large),
    Alcohol(21, R.string.type_alcohol, R.drawable.beverages, R.drawable.beverages_large, isExtended = true), // TODO: 전용 아이콘
    Canned(4, R.string.type_canned, R.drawable.canned, R.drawable.canned_large),
    Frozen(7, R.string.type_frozen, R.drawable.frozen, R.drawable.frozen_large),
    Instant(9, R.string.type_instant, R.drawable.instant, R.drawable.instant_large),
    Kimchi(10, R.string.type_kimchi, R.drawable.kimchi, R.drawable.kimchi_large),
    Noodle(12, R.string.type_noodle, R.drawable.noodle, R.drawable.noodle_large),
    Ingredients(13, R.string.type_ingredients, R.drawable.ingredients, R.drawable.ingredients_large),
    Snack(16, R.string.type_snack, R.drawable.snack, R.drawable.snack_large),
    Tofu(17, R.string.type_tofu, R.drawable.tofu, R.drawable.tofu_large);

    companion object {
        private val idMap = entries.associateBy { it.id }
        fun fromId(id: Int): Type = idMap[id] ?: All

        // 필터·편집 화면에 노출할 카테고리 (서버 미지원 카테고리 선택 방지)
        val selectableEntries: List<Type>
            get() = selectable(BuildConfig.EXTENDED_CATEGORIES)

        internal fun selectable(extendedEnabled: Boolean): List<Type> =
            entries.filter { extendedEnabled || !it.isExtended }
    }
}

val FoodModel.type: Type
    get() = Type.fromId(categoryId)
