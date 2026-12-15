package com.yh.fridgesoksok.local.freshfood

/**
 * Freezer times of dictionary names, and the kinds of food nearly always sold frozen.
 *
 * - `assets/frozen_hours.tsv` (name without spaces, TAB, hours, TAB, `1` when preset): the registry's frozen
 *   value of every dictionary name that has one (the server's ShelfLifeMatcher.frozenValue). With it the
 *   storage switch can move a packaged food's date to the freezer and back (김치만두: 5 days ↔ 270 days).
 *   The third column marks the names the server would preset to 냉동 on a receipt: a listed kind whose
 *   freezer value comes from products labelled frozen or is three months or more.
 *   Built by `tools/dictionary/build_frozen_rule.py`.
 * - `assets/usually_frozen.tsv`: a copy of the server's `shelf-life/usually_frozen.tsv`, the product lead's
 *   hand-kept list of name endings (만두 but not 찐만두 or 손만두, 교자, 볶음밥, ...). Comment lines, a header,
 *   then the ending, TAB, longer endings it does not cover split by `|`. Raw meat, fish, 떡 and bakery are
 *   never on the list; adding an ending is the product lead's call, in both repositories at once.
 *
 * A name is suggested as 냉동 when it ends as the list says, is marked preset and does not say 냉장.
 */
class FrozenFoodTimes(
    private val hoursByKey: Map<String, Int>,
    private val presetKeys: Set<String>,
    private val endings: List<Ending>
) {

    data class Ending(val ending: String, val exceptions: List<String>)

    val size: Int get() = hoursByKey.size

    /** The freezer time of this name, or null. Spaces are ignored. */
    fun frozenHours(itemName: String): Int? = hoursByKey[key(itemName)]

    /**
     * True for a kind nearly always sold frozen whose freezer time is good enough to preset 냉동.
     * A name that says 냉장 is taken at its word.
     */
    fun isUsuallyFrozen(itemName: String): Boolean {
        if (itemName.isBlank() || itemName.contains(CHILLED_WORD) || key(itemName) !in presetKeys) return false
        return endsAsListed(itemName)
    }

    /** The server's UsuallyFrozen.matches: the name, without quantities, spaces and bracketed notes, ends in a listed kind. */
    internal fun endsAsListed(itemName: String): Boolean {
        val name = FreshFoodCatalog.stripQuantities(itemName).replace(NOT_NAME, "")
        return endings.any { e -> name.endsWith(e.ending) && e.exceptions.none { name.endsWith(it) } }
    }

    companion object {
        val EMPTY = FrozenFoodTimes(emptyMap(), emptySet(), emptyList())

        private const val CHILLED_WORD = "냉장"
        private val SPACES = Regex("\\s+")
        // Same as the server's UsuallyFrozen.NOT_NAME: a bracketed note ("고기만두(대)") and what is not part of a name
        private val NOT_NAME = Regex("\\([^)]*\\)|\\[[^\\]]*\\]|[\\s()\\[\\]{}.,/·_\\-]")

        private fun key(name: String) = name.replace(SPACES, "")

        /** Lines that do not parse are skipped, so one bad line never takes the whole table away. */
        fun parse(hoursTsv: String, endingsTsv: String): FrozenFoodTimes {
            val hours = HashMap<String, Int>()
            val preset = HashSet<String>()
            hoursTsv.lineSequence().forEach { line ->
                val cells = line.split('\t')
                if (cells.size < 2 || cells[0].isBlank()) return@forEach
                val value = cells[1].trim().toIntOrNull() ?: return@forEach
                if (value <= 0) return@forEach
                val key = key(cells[0])
                hours[key] = value
                if (cells.getOrNull(2)?.trim() == "1") preset.add(key)
            }
            val endings = endingsTsv.lineSequence()
                .filter { it.isNotBlank() && !it.startsWith("#") }
                .drop(1) // header
                .map { line ->
                    val cells = line.split('\t')
                    Ending(
                        ending = cells[0].trim(),
                        exceptions = cells.getOrNull(1).orEmpty().split('|').map { it.trim() }.filter { it.isNotEmpty() }
                    )
                }
                .filter { it.ending.isNotEmpty() }
                .toList()
            return FrozenFoodTimes(hours, preset, endings)
        }
    }
}
