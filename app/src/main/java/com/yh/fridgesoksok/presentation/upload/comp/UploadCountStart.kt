package com.yh.fridgesoksok.presentation.upload.comp

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.presentation.common.comp.ChoiceSelector
import com.yh.fridgesoksok.presentation.common.extension.koreanWordWrap
import com.yh.fridgesoksok.presentation.model.monthAndDay
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor7
import java.time.LocalDate

/**
 * The one choice above the list: count shelf lives from the day the order arrived, or from today.
 * The day is named when every order on the list arrived on the same one.
 */
@Composable
fun UploadCountStart(
    arrivalDays: List<LocalDate>,
    countsFromArrival: Boolean,
    onChange: (Boolean) -> Unit
) {
    val arrivalOption = arrivalDays.singleOrNull()
        ?.let { stringResource(R.string.upload_count_start_arrival_day, it.monthAndDay()) }
        ?: stringResource(R.string.upload_count_start_arrival)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            .background(color = MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = stringResource(R.string.upload_count_start_label),
            style = MaterialTheme.typography.bodyMedium.koreanWordWrap(),
            color = CustomGreyColor7
        )
        ChoiceSelector(
            options = listOf(arrivalOption, stringResource(R.string.upload_count_start_today)),
            selectedIndex = if (countsFromArrival) 0 else 1,
            onSelect = { onChange(it == 0) },
            height = 40.dp,
            weights = listOf(3f, 2f)
        )
    }
}
