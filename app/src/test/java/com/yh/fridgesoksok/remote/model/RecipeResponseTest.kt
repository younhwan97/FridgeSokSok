package com.yh.fridgesoksok.remote.model

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.yh.fridgesoksok.data.model.RecipeIngredientEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 서버(SokSokServer) RecipeResponseDTO 응답 예시 기준 파싱 검증
 */
class RecipeResponseTest {

    private val gson = Gson()

    private fun parse(json: String) =
        gson.fromJson<CommonResponse<RecipeResponse>>(json, object : TypeToken<CommonResponse<RecipeResponse>>() {}.type)
            .data!!.toEntity()

    @Test
    fun `구조화 필드가 있는 응답은 서버 값을 그대로 써야 한다`() {
        val recipe = parse(
            """
            {"message":"Success","status":200,"data":{"id":"r1","recipeImageUrl":null,"recipeName":"돼지고기 김치찌개",
            "recipeContent":"[소개]\n칼칼한 찌개\n\n[재료]\n- 돼지고기: 200g\n\n[조리 순서]\n1. 썬다.\n2. 끓인다.",
            "createdAt":"2026-12-09T10:00:00.123","ingredientNames":["돼지고기","김치"],"ingredientTypes":[11,10],
            "description":"칼칼하고 든든한 한 끼 찌개","servings":"2인분","cookingTime":"30분","difficulty":"쉬움","cookingMethod":null,
            "ingredients":[{"name":"돼지고기","amount":"200g","group":null},{"name":"김치","amount":"1/4포기","group":null},
            {"name":"소금","amount":null,"group":"양념"}],
            "steps":["돼지고기를 한입 크기로 썬다.","물을 붓고 15분간 끓인다."]}}
            """.trimIndent()
        )

        assertEquals("돼지고기 김치찌개", recipe.recipeName)
        assertEquals("", recipe.recipeImageUrl)
        assertEquals(listOf("돼지고기", "김치"), recipe.ingredients)
        assertEquals("칼칼하고 든든한 한 끼 찌개", recipe.description)
        assertEquals("2인분", recipe.servings)
        assertEquals("30분", recipe.cookingTime)
        assertEquals("쉬움", recipe.difficulty)
        assertEquals("", recipe.cookingMethod)
        assertEquals(
            listOf(
                RecipeIngredientEntity("돼지고기", "200g", ""),
                RecipeIngredientEntity("김치", "1/4포기", ""),
                RecipeIngredientEntity("소금", "", "양념")
            ),
            recipe.ingredientItems
        )
        assertEquals(listOf("돼지고기를 한입 크기로 썬다.", "물을 붓고 15분간 끓인다."), recipe.steps)
    }

    @Test
    fun `구조화 필드가 없는 이전 서버 응답은 본문에서 읽어야 한다`() {
        val recipe = parse(
            """
            {"message":"Success","status":200,"data":{"id":"r2","recipeImageUrl":null,"recipeName":"김치볶음",
            "recipeContent":"[재료]\n- 돼지고기\n- 김치 1개\n\n[조리 순서]\n1. 돼지고기를 볶는다.\n2. 김치를 넣는다.",
            "createdAt":"2026-11-13T20:19:04.99","ingredientNames":["돼지고기","김치 1개"],"ingredientTypes":[11,10]}}
            """.trimIndent()
        )

        assertEquals(listOf("돼지고기를 볶는다.", "김치를 넣는다."), recipe.steps)
        assertEquals(
            listOf(RecipeIngredientEntity("돼지고기", "", ""), RecipeIngredientEntity("김치", "1개", "")),
            recipe.ingredientItems
        )
        assertEquals("", recipe.description)
        assertEquals("", recipe.servings)
    }

    @Test
    fun `비어 있거나 깨진 구조화 필드는 걸러내고 본문으로 대신해야 한다`() {
        val recipe = parse(
            """
            {"message":"Success","status":200,"data":{"id":"r3","recipeName":"국",
            "recipeContent":"[재료]\n- 무: 1/2개\n\n[조리 순서]\n1. 무를 썬다.\n2. 끓인다.",
            "description":"   ","ingredients":[null,{"name":" ","amount":"1개"},{"amount":"2개"}],"steps":[null,"","  "]}}
            """.trimIndent()
        )

        assertEquals(listOf("무를 썬다.", "끓인다."), recipe.steps)
        assertEquals(listOf(RecipeIngredientEntity("무", "1/2개", "")), recipe.ingredientItems)
        assertEquals("", recipe.description)
    }

    @Test
    fun `읽을 수 없는 본문은 빈 구조와 원문을 남겨야 한다`() {
        val recipe = parse(
            """{"message":"Success","status":200,"data":{"id":"r4","recipeName":"메모","recipeContent":"그냥 맛있게 드세요"}}"""
        )

        assertTrue(recipe.steps.isEmpty())
        assertTrue(recipe.ingredientItems.isEmpty())
        assertEquals("그냥 맛있게 드세요", recipe.recipeContent)
        assertEquals(emptyList<String>(), recipe.ingredients)
    }

    @Test
    fun `추가 재료가 있는 응답은 이름과 표시 여부를 담아야 한다`() {
        val recipe = parse(
            """
            {"message":"Success","status":200,"data":{"id":"r5","recipeName":"계란볶음밥",
            "recipeContent":"[재료]\n- 계란: 2개\n- 밥: 1공기\n\n[조리 순서]\n1. 볶는다.\n\n[추가 재료]\n- 밥",
            "ingredientNames":["계란"],"ingredientTypes":[3],
            "ingredients":[{"name":"계란","amount":"2개"},{"name":"밥","amount":"1공기"}],"steps":["볶는다."],
            "hasAddedIngredients":true,"addedIngredients":[" 밥 ",null,"","대파"]}}
            """.trimIndent()
        )

        assertEquals(listOf("밥", "대파"), recipe.addedIngredients)
        assertTrue(recipe.hasAddedIngredients)
    }

    @Test
    fun `추가 재료 필드가 없는 이전 서버 응답은 표시하지 않아야 한다`() {
        val recipe = parse(
            """
            {"message":"Success","status":200,"data":{"id":"r6","recipeName":"김치볶음",
            "recipeContent":"[재료]\n- 김치\n\n[조리 순서]\n1. 볶는다.",
            "ingredientNames":["김치"],"ingredientTypes":[10],"steps":["볶는다."]}}
            """.trimIndent()
        )

        assertTrue(recipe.addedIngredients.isEmpty())
        assertFalse(recipe.hasAddedIngredients)
    }

    @Test
    fun `추가 재료 필드가 없으면 본문의 추가 재료 구역에서 읽어야 한다`() {
        val recipe = parse(
            """
            {"message":"Success","status":200,"data":{"id":"r7","recipeName":"계란볶음밥",
            "recipeContent":"[재료]\n- 계란: 2개\n\n[조리 순서]\n1. 볶는다.\n\n[조리 정보]\n- 인분: 1인분\n\n[추가 재료]\n- 밥\n- 대파",
            "ingredientNames":["계란"],"ingredientTypes":[3],"steps":["볶는다."]}}
            """.trimIndent()
        )

        assertEquals(listOf("밥", "대파"), recipe.addedIngredients)
        assertTrue(recipe.hasAddedIngredients)
        assertEquals(listOf("볶는다."), recipe.steps)
    }

    @Test
    fun `서버가 표시만 보내고 이름이 없어도 표시는 남아야 한다`() {
        val recipe = parse(
            """{"message":"Success","status":200,"data":{"id":"r8","recipeName":"국","recipeContent":"1. 끓인다.","hasAddedIngredients":true,"addedIngredients":[]}}"""
        )

        assertTrue(recipe.addedIngredients.isEmpty())
        assertTrue(recipe.hasAddedIngredients)
    }

    @Test
    fun `사진 주소와 출처가 오면 그대로 전달해야 한다`() {
        val recipe = parse(
            """
            {"message":"Success","status":200,"data":{"id":"r5","recipeName":"새우 두부 계란찜",
            "recipeImageUrl":"https://soksok.io/recipe-images/mfds-28.png","recipeImageSource":" 식품의약품안전처 ",
            "recipeContent":"[조리 순서]\n1. 찐다."}}
            """.trimIndent()
        )

        assertEquals("https://soksok.io/recipe-images/mfds-28.png", recipe.recipeImageUrl)
        assertEquals("식품의약품안전처", recipe.recipeImageSource)
    }

    @Test
    fun `사진 출처가 없거나 비어 있으면 빈 값이어야 한다`() {
        val illustration = parse(
            """
            {"message":"Success","status":200,"data":{"id":"r6","recipeName":"김치찌개",
            "recipeImageUrl":"https://soksok.io/recipe-images/stew.webp","recipeContent":"[조리 순서]\n1. 끓인다."}}
            """.trimIndent()
        )
        val blank = parse(
            """{"message":"Success","status":200,"data":{"id":"r7","recipeName":"국","recipeContent":"x","recipeImageSource":"  "}}"""
        )

        assertEquals("https://soksok.io/recipe-images/stew.webp", illustration.recipeImageUrl)
        assertEquals("", illustration.recipeImageSource)
        assertEquals("", blank.recipeImageSource)
    }
}
