package com.yh.fridgesoksok.presentation.recipe_detail.comp

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor5
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor7

/** Space above and below the content of every recipe detail section. */
internal val RecipeSectionVerticalPadding = 24.dp
internal val RecipeSectionHorizontalPadding = 16.dp

// Korean wraps between words instead of mid-word. Android 13+ honours wordBreak; older versions keep their wrapping.
private val RecipeLineBreak = LineBreak.Paragraph.copy(wordBreak = LineBreak.WordBreak.Phrase)

// Phrase wrapping only applies to text in a Korean locale; without this, phones set to another language split words.
private val RecipeLocale = LocaleList("ko-KR")

// Every line gets the full line height (first and last included), so spacing adds up as designed
private val RecipeLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None
)

/** Text style for recipe detail text: explicit size, line height and weight, wrapping between words. */
internal fun TextStyle.recipeText(
    fontSize: TextUnit,
    lineHeight: TextUnit,
    fontWeight: FontWeight = FontWeight.Normal,
): TextStyle = copy(
    fontSize = fontSize,
    lineHeight = lineHeight,
    fontWeight = fontWeight,
    lineBreak = RecipeLineBreak,
    lineHeightStyle = RecipeLineHeightStyle,
    localeList = RecipeLocale
)

/** The one separator between recipe detail sections: a full-width grey band. */
@Composable
fun RecipeSectionBand() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    )
}

/** Section heading, with the gap to the section's content below it. */
@Composable
fun RecipeSectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    // Small note at the right end of the heading (e.g. 2인분 기준); blank for none
    trailing: String = "",
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            modifier = Modifier
                .weight(1f)
                .alignByBaseline(),
            text = text,
            style = MaterialTheme.typography.bodyLarge.recipeText(18.sp, 26.sp, FontWeight.SemiBold),
            color = CustomGreyColor7
        )
        if (trailing.isNotBlank()) {
            Text(
                modifier = Modifier.alignByBaseline(),
                text = trailing,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                fontWeight = FontWeight.Normal,
                color = CustomGreyColor5,
                maxLines = 1
            )
        }
    }
}
