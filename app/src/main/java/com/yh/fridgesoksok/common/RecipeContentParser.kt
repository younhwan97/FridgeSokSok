package com.yh.fridgesoksok.common

/**
 * Reads a recipe's plain text (`recipeContent`) into its parts.
 *
 * The server sends the same parts as structured fields; this is the fallback for responses
 * without them (an older server, a cached or malformed response). It understands the server's
 * sectioned text ([소개] / [재료] / [조리 순서] / [조리 정보]) and the oldest bare numbered list.
 * Text it cannot read gives empty lists, never an exception; the screen then shows the text as is.
 */
object RecipeContentParser {

    data class Ingredient(val name: String, val amount: String, val group: String)

    data class Parsed(
        val description: String = "",
        val servings: String = "",
        val cookingTime: String = "",
        val difficulty: String = "",
        val cookingMethod: String = "",
        val ingredients: List<Ingredient> = emptyList(),
        val steps: List<String> = emptyList(),
        // Ingredients the recipe needs beyond the user's own and basic condiments ([추가 재료])
        val addedIngredients: List<String> = emptyList()
    )

    private enum class Section { NONE, DESCRIPTION, INGREDIENTS, STEPS, INFO, ADDED, OTHER }

    private val SECTION = Regex("""^\[(.+)]$""")
    private val GROUP = Regex("""^\((.+)\)$""")
    private val BULLET = Regex("""^[-*•·]\s*""")
    private val NUMBERED = Regex("""^\d{1,2}[.)]\s*(.*)$""")
    private val KEY_VALUE = Regex("""^([^:]+):\s*(.+)$""")

    // "돼지고기 300g", "간장 2 큰술", "소금 약간": the trailing part that reads as an amount
    private val TRAILING_AMOUNT =
        Regex("""^(.*\S)\s+((?:약\s*)?\d[\d./~-]*\s*[^\s\d]*|약간|조금|적당량|적당히|한\s?줌|반\s?개|넉넉히)$""")

    fun parse(content: String?): Parsed {
        if (content.isNullOrBlank()) return Parsed()

        val ingredients = mutableListOf<Ingredient>()
        val steps = mutableListOf<String>()
        val added = mutableListOf<String>()
        val description = StringBuilder()
        var servings = ""
        var cookingTime = ""
        var difficulty = ""
        var cookingMethod = ""
        var section = Section.NONE
        var group = ""
        var sawSection = false

        for (rawLine in content.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            val sectionMatch = SECTION.matchEntire(line)
            if (sectionMatch != null) {
                val next = when (sectionMatch.groupValues[1].replace(" ", "")) {
                    "소개" -> Section.DESCRIPTION
                    "재료" -> Section.INGREDIENTS
                    "조리순서", "조리방법", "만드는법" -> Section.STEPS
                    "조리정보" -> Section.INFO
                    "추가재료" -> Section.ADDED
                    else -> Section.OTHER
                }
                if (next == Section.OTHER && section == Section.INGREDIENTS) {
                    // "[양념]" inside the ingredient list is a sub-heading, not a new section
                    group = sectionMatch.groupValues[1].trim()
                } else {
                    section = next
                    group = ""
                }
                sawSection = true
                continue
            }

            when (section) {
                Section.DESCRIPTION -> {
                    if (description.isNotEmpty()) description.append(' ')
                    description.append(line)
                }

                Section.INGREDIENTS -> {
                    val groupMatch = GROUP.matchEntire(line)
                    if (groupMatch != null) {
                        group = groupMatch.groupValues[1].trim()
                    } else {
                        parseIngredient(line.replaceFirst(BULLET, ""), group)?.let(ingredients::add)
                    }
                }

                Section.STEPS -> addStep(steps, line)

                Section.INFO -> KEY_VALUE.matchEntire(line.replaceFirst(BULLET, ""))?.let { match ->
                    val value = match.groupValues[2].trim()
                    when (match.groupValues[1].replace(" ", "")) {
                        "인분" -> servings = value
                        "난이도" -> difficulty = value
                        "조리시간" -> cookingTime = value
                        "조리방법" -> cookingMethod = value
                    }
                }

                // Oldest recipes: a bare numbered list with no sections at all
                Section.NONE -> if (!sawSection && (NUMBERED.matches(line) || steps.isNotEmpty())) addStep(steps, line)

                Section.ADDED -> line.replaceFirst(BULLET, "").trim().takeIf(String::isNotEmpty)?.let(added::add)

                Section.OTHER -> Unit
            }
        }

        return Parsed(
            description = description.toString(),
            servings = servings,
            cookingTime = cookingTime,
            difficulty = difficulty,
            cookingMethod = cookingMethod,
            ingredients = ingredients,
            steps = steps,
            addedIngredients = added
        )
    }

    private fun addStep(steps: MutableList<String>, line: String) {
        val numbered = NUMBERED.matchEntire(line)
        when {
            numbered != null -> {
                val text = numbered.groupValues[1].trim()
                if (text.isNotEmpty() && text != "조리법 정보가 없습니다.") steps.add(text)
            }

            steps.isEmpty() -> steps.add(line)

            // A wrapped line belongs to the step above it
            else -> steps[steps.lastIndex] = steps.last() + " " + line
        }
    }

    private fun parseIngredient(text: String, group: String): Ingredient? {
        val line = text.trim()
        if (line.isEmpty() || line == "재료 정보 없음") return null

        val colon = line.indexOf(": ")
        if (colon > 0 && colon < line.length - 2) {
            return Ingredient(line.substring(0, colon).trim(), line.substring(colon + 2).trim(), group)
        }
        TRAILING_AMOUNT.matchEntire(line)?.let {
            return Ingredient(it.groupValues[1].trim(), it.groupValues[2].trim(), group)
        }
        return Ingredient(line, "", group)
    }
}
