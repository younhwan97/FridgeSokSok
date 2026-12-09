package com.yh.fridgesoksok.presentation.recipe_detail

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.sp
import com.yh.fridgesoksok.presentation.recipe_detail.comp.recipeText
import org.junit.Assert.assertEquals
import org.junit.Test

class RecipeTextStyleTest {

    // Android applies phrase (word) wrapping to Korean only when the text locale is Korean,
    // so the style must carry it instead of relying on the phone's language.
    @Test
    fun `레시피 글은 기기 언어와 상관없이 한국어 단어 단위로 줄바꿈해야 한다`() {
        val style = TextStyle().recipeText(15.sp, 24.sp)

        assertEquals(LineBreak.WordBreak.Phrase, style.lineBreak.wordBreak)
        assertEquals("ko", style.localeList?.first()?.language)
    }
}
