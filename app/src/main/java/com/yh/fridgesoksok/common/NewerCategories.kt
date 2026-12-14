package com.yh.fridgesoksok.common

import com.yh.fridgesoksok.BuildConfig

/**
 * The server's newer food categories (ids 18-22) this build shows. Vegetables (18) and fruits (19) are
 * always shown; eggs (20), alcohol (21) and baby food (22) only with EXTENDED_CATEGORIES.
 * Sent as receipts/upload's `categories`, so the server keeps those ids on matching items and sends any
 * other newer category as its older one. Kept in step with Type.selectable (TypeTest).
 */
object NewerCategories {
    private val ALWAYS = listOf(18, 19)
    private val EXTENDED = listOf(20, 21, 22)

    fun shown(extendedEnabled: Boolean = BuildConfig.EXTENDED_CATEGORIES): List<Int> =
        if (extendedEnabled) ALWAYS + EXTENDED else ALWAYS

    fun queryValue(extendedEnabled: Boolean = BuildConfig.EXTENDED_CATEGORIES): String =
        shown(extendedEnabled).joinToString(",")
}
