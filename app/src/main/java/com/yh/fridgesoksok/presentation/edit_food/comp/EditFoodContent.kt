package com.yh.fridgesoksok.presentation.edit_food.comp

import com.yh.fridgesoksok.presentation.model.isPastAfterStorageChange
import com.yh.fridgesoksok.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import com.yh.fridgesoksok.domain.model.Storage
import com.yh.fridgesoksok.presentation.common.comp.StorageSelector
import com.yh.fridgesoksok.presentation.common.comp.SuggestedStorageText
import com.yh.fridgesoksok.presentation.common.extension.DateFormatter
import com.yh.fridgesoksok.presentation.common.extension.koreanWordWrap
import com.yh.fridgesoksok.presentation.model.FoodModel
import com.yh.fridgesoksok.presentation.model.Type
import com.yh.fridgesoksok.presentation.theme.CustomErrorColor
import java.time.LocalDate

@Composable
fun EditFoodContent(
    food: FoodModel,
    nameError: Boolean,
    onFoodChange: (FoodModel) -> Unit,
    onNameChange: (String) -> Unit,
    onStorageChange: (Storage) -> Unit,
    onDateEditRequest: () -> Unit,
    onSuggestionUpdate: (String) -> Unit,
    onSuggestionClear: () -> Unit,
    onSuggestionAnchorPositioned: (LayoutCoordinates) -> Unit
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        EditFoodLabeledField(stringResource(R.string.label_food_name), fieldError = nameError) {
            EditFoodName(
                foodName = food.itemName,
                onUserInput = { input ->
                    onNameChange(input)
                    if (input.isNotBlank()) onSuggestionUpdate(input) else onSuggestionClear()
                },
                onDone = {
                    keyboardController?.hide()
                    focusManager.clearFocus()
                    onSuggestionClear()
                },
                onPositioned = onSuggestionAnchorPositioned,
            )
        }

        EditFoodLabeledField(stringResource(R.string.label_food_type)) {
            EditFoodType(Type.fromId(food.categoryId)) {
                onFoodChange(food.copy(categoryId = it.id))
            }
        }

        EditFoodLabeledField(stringResource(R.string.label_storage)) {
            StorageSelector(selected = food.storage, onSelect = onStorageChange)
            // What the app suggested, kept on screen whatever the user picks
            food.suggestedStorage?.let { SuggestedStorageText(it) }
        }

        EditFoodLabeledField(stringResource(R.string.label_expiry_date)) {
            EditFoodDateInput(LocalDate.parse(food.expiryDate, DateFormatter.yyyyMMdd).format(DateFormatter.yyyyMMddDot)) {
                onDateEditRequest()
            }
            // The date was kept after a storage change (no time known for the new place), or the change gave an
            // order's food a date already past: ask the user to check it
            val notice = when {
                food.needsDateCheck -> R.string.storage_date_check_notice
                food.isPastAfterStorageChange() -> R.string.storage_date_past_notice
                else -> null
            }
            if (notice != null) {
                Text(
                    text = stringResource(notice),
                    style = MaterialTheme.typography.bodySmall.koreanWordWrap(),
                    color = CustomErrorColor
                )
            }
        }

        EditFoodLabeledField(stringResource(R.string.label_count)) {
            EditFoodCount(food.count) {
                onFoodChange(food.copy(count = it))
            }
        }

        EditFoodImage(Type.fromId(food.categoryId).iconLarge)
    }
}