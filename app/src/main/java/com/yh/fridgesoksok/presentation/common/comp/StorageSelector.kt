package com.yh.fridgesoksok.presentation.common.comp

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.domain.model.Storage
import com.yh.fridgesoksok.presentation.common.extension.koreanWordWrap
import com.yh.fridgesoksok.presentation.model.labelRes
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor6

/**
 * 보관 장소 선택 (냉장 / 냉동 / 실온). 영수증 결과 카드와 식품 추가·수정 화면에서 함께 쓴다.
 */
@Composable
fun StorageSelector(
    selected: Storage,
    onSelect: (Storage) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 54.dp
) {
    ChoiceSelector(
        options = Storage.entries.map { stringResource(it.labelRes) },
        selectedIndex = Storage.entries.indexOf(selected),
        onSelect = { onSelect(Storage.entries[it]) },
        modifier = modifier,
        height = height
    )
}

/**
 * One choice out of a few short options side by side, at least [height] high and higher when a large font needs it.
 * [weights] shares the width out when one option is longer than the others; equal when left out.
 */
@Composable
fun ChoiceSelector(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 54.dp,
    weights: List<Float> = options.map { 1f }
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = height)
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(weights[index])
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) MaterialTheme.colorScheme.background else Color.Transparent)
                    .then(
                        if (isSelected) {
                            Modifier.border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                        } else {
                            Modifier
                        }
                    )
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(index) }),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = option,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else CustomGreyColor6
                )
            }
        }
    }
}

/**
 * The storage the app suggested for a food ("추천 보관: 냉장"), shown under the selector so the user can
 * still see it after picking another one.
 */
@Composable
fun SuggestedStorageText(suggested: Storage, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.storage_suggested, stringResource(suggested.labelRes)),
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall.koreanWordWrap(),
        color = CustomGreyColor6
    )
}
