package com.yh.fridgesoksok.presentation.common

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.LineBreak
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yh.fridgesoksok.presentation.common.comp.ConfirmDialog
import com.yh.fridgesoksok.presentation.common.comp.ErrorScreen
import com.yh.fridgesoksok.presentation.common.comp.SearchBar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ComposeUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun confirmDialog_타이틀과_메시지가_표시되어야_한다() {
        // Given
        val title = "테스트 타이틀"
        val message = "테스트 메시지"

        // When
        composeTestRule.setContent {
            ConfirmDialog(
title = title,
                message = message,
                onConfirm = {},
                onDismiss = {}
            )
        }

        // Then
        composeTestRule.onNodeWithText(title).assertIsDisplayed()
        composeTestRule.onNodeWithText(message).assertIsDisplayed()
    }

    // The receipt notice broke "멤버십 번 / 호는" mid-word; dialog text must wrap between words
    // on phones in any language (phrase wrapping needs a Korean text locale).
    @Test
    fun confirmDialog_메시지는_한국어_단어_단위로_줄바꿈해야_한다() {
        // Given
        val message = "카드번호나 멤버십 번호는 가리거나 잘라서 보이지 않게 해 주세요."

        // When
        composeTestRule.setContent {
            ConfirmDialog(
                message = message,
                onConfirm = {},
                onDismiss = {}
            )
        }

        // Then
        val style = composeTestRule.onNodeWithText(message).textLayoutResult().layoutInput.style
        assertEquals(LineBreak.WordBreak.Phrase, style.lineBreak.wordBreak)
        assertEquals("ko", style.localeList?.first()?.language)
    }

    // A message longer than the screen (a long notice at a large font size) must be readable to its end
    @Test
    fun confirmDialog_긴_메시지는_끝까지_스크롤되고_버튼이_보여야_한다() {
        // Given
        val message = List(60) { "사진 속 글자는 모두 읽히니 보이지 않게 해 주세요." }.joinToString("\n\n")

        // When
        composeTestRule.setContent {
            ConfirmDialog(
                message = message,
                onConfirm = {},
                onDismiss = {}
            )
        }

        // Then
        val text = composeTestRule.onNodeWithText(message)
        text.assert(hasScrollAction())
        text.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, Float.MAX_VALUE) }
        composeTestRule.waitForIdle()
        val scroll = text.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue(scroll.maxValue() > 0f)
        assertEquals(scroll.maxValue(), scroll.value(), 1f)
        composeTestRule.onNodeWithText("확인").assertIsDisplayed()
        composeTestRule.onNodeWithText("취소").assertIsDisplayed()
    }

    @Test
    fun confirmDialog_확인_버튼_클릭_시_콜백이_호출되어야_한다() {
        // Given
        var confirmCalled = false

        // When
        composeTestRule.setContent {
            ConfirmDialog(
title = "테스트",
                message = "메시지",
                onConfirm = { confirmCalled = true },
                onDismiss = {}
            )
        }

        // Then
        composeTestRule.onNodeWithText("확인").performClick()
        assert(confirmCalled)
    }

    @Test
    fun errorScreen_에러_메시지가_표시되어야_한다() {
        // Given
        val errorMessage = "오류가 발생했습니다"

        // When
        composeTestRule.setContent {
            ErrorScreen(
                message = errorMessage,
                onRefreshClick = {}
            )
        }

        // Then
        composeTestRule.onNodeWithText(errorMessage).assertIsDisplayed()
    }

    @Test
    fun errorScreen_재시도_버튼이_표시되어야_한다() {
        // When
        composeTestRule.setContent {
            ErrorScreen(
                message = "에러",
                onRefreshClick = {}
            )
        }

        // Then
        composeTestRule.onNodeWithContentDescription("다시 시도").assertIsDisplayed()
    }

    @Test
    fun errorScreen_재시도_버튼_클릭_시_콜백이_호출되어야_한다() {
        // Given
        var retryCalled = false

        // When
        composeTestRule.setContent {
            ErrorScreen(
                message = "에러",
                onRefreshClick = { retryCalled = true }
            )
        }

        // Then
        composeTestRule.onNodeWithContentDescription("다시 시도").performClick()
        assert(retryCalled)
    }

    @Test
    fun searchBar_placeholder가_표시되어야_한다() {
        // When
        composeTestRule.setContent {
            SearchBar(
                value = "",
                onValueChange = {},
                onDone = {}
            )
        }

        // Then
        composeTestRule.onNodeWithText("검색할 내용을 입력해주세요!").assertIsDisplayed()
    }

    @Test
    fun searchBar_입력된_텍스트가_표시되어야_한다() {
        // Given
        val query = "사과"

        // When
        composeTestRule.setContent {
            SearchBar(
                value = query,
                onValueChange = {},
                onDone = {}
            )
        }

        // Then
        composeTestRule.onNodeWithText(query).assertIsDisplayed()
    }

    private fun SemanticsNodeInteraction.textLayoutResult(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.first()
    }
}
