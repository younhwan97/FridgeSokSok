package com.yh.fridgesoksok.local.freshfood

/**
 * Freezer times of dictionary names, and the kinds of food nearly always sold frozen.
 *
 * - `assets/frozen_hours.tsv` (name without spaces, TAB, hours): the registry's frozen value of every
 *   dictionary name that has one (the frozen branch of the server's ShelfLifeMatcher.pick). With it the
 *   storage switch can move a packaged food's date to the freezer and back (김치만두: 5 days ↔ 270 days).
 *   Built by `tools/dictionary/build_frozen_rule.py`.
 * - `assets/frozen_name_endings.tsv` (ending, TAB, comma-separated exceptions): the hand-kept list of name
 *   endings the server uses too (만두 but not 찐만두 or 손만두, 교자, 볶음밥, ...). A name that ends this way
 *   and has a freezer time is suggested as 냉동. Raw meat, fish, 떡 and bakery are never on the list;
 *   adding an ending is the product lead's call, in both repositories at once.
 */
class FrozenFoodTimes(
    private val hoursByKey: Map<String, Int>,
    private val endings: List<Ending>
) {

    data class Ending(val ending: String, val exceptions: List<String>)

    val size: Int get() = hoursByKey.size

    /** The freezer time of this name, or null. Spaces are ignored. */
    fun frozenHours(itemName: String): Int? = hoursByKey[key(itemName)]

    /**
     * True for a kind nearly always sold frozen that has a freezer time. A name that says 냉장 is taken
     * at its word.
     */
    fun isUsuallyFrozen(itemName: String): Boolean {
        val key = key(itemName)
        if (key.isEmpty() || key.contains(CHILLED_WORD) || key !in hoursByKey) return false
        return endings.any { e -> key.endsWith(e.ending) && e.exceptions.none { key.endsWith(it) } }
    }

    companion object {
        val EMPTY = FrozenFoodTimes(emptyMap(), emptyList())

        private const val CHILLED_WORD = "냉장"
        private val SPACES = Regex("\\s+")

        private fun key(name: String) = name.replace(SPACES, "")

        /** Lines that do not parse are skipped, so one bad line never takes the whole table away. */
        fun parse(hoursTsv: String, endingsTsv: String): FrozenFoodTimes {
            val hours = HashMap<String, Int>()
            hoursTsv.lineSequence().forEach { line ->
                val tab = line.indexOf('\t')
                if (tab <= 0) return@forEach
                val value = line.substring(tab + 1).trim().toIntOrNull() ?: return@forEach
                if (value > 0) hours[key(line.substring(0, tab))] = value
            }
            val endings = endingsTsv.lineSequence()
                .filter { it.isNotBlank() && !it.startsWith("#") }
                .map { line ->
                    val parts = line.split('\t')
                    Ending(
                        ending = parts[0].trim(),
                        exceptions = parts.getOrNull(1).orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
                    )
                }
                .filter { it.ending.isNotEmpty() }
                .toList()
            return FrozenFoodTimes(hours, endings)
        }
    }
}
