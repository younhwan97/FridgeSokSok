package com.yh.fridgesoksok.presentation.recipe_detail.comp

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.presentation.recipe_detail.RecipeReportState
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor6

/** The quiet last line of a recipe. One tap reports it; there is no reason to pick and nothing to type. */
@Composable
fun RecipeReportButton(
    state: RecipeReportState,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = RecipeSectionHorizontalPadding),
        contentAlignment = Alignment.Center
    ) {
        TextButton(
            modifier = Modifier.heightIn(min = 48.dp),
            onClick = onClick,
            enabled = state == RecipeReportState.Idle,
            colors = ButtonDefaults.textButtonColors(
                contentColor = CustomGreyColor6,
                disabledContentColor = CustomGreyColor6
            )
        ) {
            Text(
                text = stringResource(
                    if (state == RecipeReportState.Reported) R.string.recipe_reported else R.string.recipe_report
                ),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp)
            )
        }
    }
}
