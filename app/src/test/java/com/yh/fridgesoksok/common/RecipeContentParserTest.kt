package com.yh.fridgesoksok.common

import com.yh.fridgesoksok.common.RecipeContentParser.Ingredient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeContentParserTest {

    @Test
    fun `서버 표준 형식의 본문을 구조로 읽어야 한다`() {
        val content = """
            [소개]
            칼칼하고 든든한 한 끼 찌개

            [재료]
            - 돼지고기: 200g
            - 김치: 1/4포기
            - 대파

            [조리 순서]
            1. 돼지고기를 썬다.
            2. 김치와 함께 볶는다.
            3. 물을 붓고 15분간 끓인다.

            [조리 정보]
            - 인분: 2인분
            - 난이도: 쉬움
            - 조리시간: 30분
        """.trimIndent()

        val parsed = RecipeContentParser.parse(content)

        assertEquals("칼칼하고 든든한 한 끼 찌개", parsed.description)
        assertEquals(
            listOf(Ingredient("돼지고기", "200g", ""), Ingredient("김치", "1/4포기", ""), Ingredient("대파", "", "")),
            parsed.ingredients
        )
        assertEquals(listOf("돼지고기를 썬다.", "김치와 함께 볶는다.", "물을 붓고 15분간 끓인다."), parsed.steps)
        assertEquals("2인분", parsed.servings)
        assertEquals("쉬움", parsed.difficulty)
        assertEquals("30분", parsed.cookingTime)
    }

    @Test
    fun `이전 형식의 본문과 재료 그룹을 읽어야 한다`() {
        val content = "[재료]\n- 돼지고기 300g\n- 두부 1모\n  (양념)\n- 고춧가루 2 큰술\n- 소금 약간\n\n" +
            "[조리 순서]\n1. 돼지고기를 썬다.\n2. 양념을 넣고 끓인다.\n\n[조리 정보]\n- 인분: 2인분\n- 조리방법: 끓이기"

        val parsed = RecipeContentParser.parse(content)

        assertEquals(
            listOf(
                Ingredient("돼지고기", "300g", ""),
                Ingredient("두부", "1모", ""),
                Ingredient("고춧가루", "2 큰술", "양념"),
                Ingredient("소금", "약간", "양념")
            ),
            parsed.ingredients
        )
        assertEquals(listOf("돼지고기를 썬다.", "양념을 넣고 끓인다."), parsed.steps)
        assertEquals("", parsed.description)
        assertEquals("2인분", parsed.servings)
        assertEquals("끓이기", parsed.cookingMethod)
    }

    @Test
    fun `섹션 없는 번호 목록은 조리 순서로 읽어야 한다`() {
        val content = "1. 계란 2개를 풀어줍니다.\r\n2. 우유 1컵을 넣고\r\n섞어줍니다.\r\n3) 팬에 굽습니다.\r\n"

        val parsed = RecipeContentParser.parse(content)

        assertEquals(listOf("계란 2개를 풀어줍니다.", "우유 1컵을 넣고 섞어줍니다.", "팬에 굽습니다."), parsed.steps)
        assertTrue(parsed.ingredients.isEmpty())
    }

    @Test
    fun `읽을 수 없는 본문은 예외 없이 빈 구조를 돌려줘야 한다`() {
        listOf(null, "", "   ", "그냥 맛있게 드세요", "[[[\n]]]\n- : \n[재료").forEach { content ->
            val parsed = RecipeContentParser.parse(content)
            assertTrue(parsed.steps.isEmpty())
            assertTrue(parsed.ingredients.isEmpty())
        }
    }

    @Test
    fun `추가 재료 구역은 재료 목록과 섞이지 않고 따로 읽혀야 한다`() {
        val parsed = RecipeContentParser.parse(
            "[재료]\n- 계란: 2개\n[추가 재료]\n- 밥\n-  대파 \n-\n\n[조리 순서]\n1. 볶는다."
        )

        assertEquals(listOf("밥", "대파"), parsed.addedIngredients)
        assertEquals(listOf(Ingredient("계란", "2개", "")), parsed.ingredients)
        assertEquals(listOf("볶는다."), parsed.steps)
    }

    @Test
    fun `추가 재료 구역이 없으면 빈 목록이어야 한다`() {
        assertTrue(RecipeContentParser.parse("[재료]\n- 계란\n\n[조리 순서]\n1. 볶는다.").addedIngredients.isEmpty())
    }
}
