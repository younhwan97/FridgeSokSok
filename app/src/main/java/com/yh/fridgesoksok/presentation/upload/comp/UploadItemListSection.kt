package com.yh.fridgesoksok.presentation.upload.comp

import com.yh.fridgesoksok.domain.model.Storage
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.yh.fridgesoksok.presentation.model.FoodModel
import com.yh.fridgesoksok.presentation.model.ReceiptSource
import com.yh.fridgesoksok.presentation.model.arrivalDays
import com.yh.fridgesoksok.presentation.upload.ScanFailure
import com.yh.fridgesoksok.presentation.upload.ScanFailureAction
import com.yh.fridgesoksok.presentation.upload.guide

@Composable
fun UploadItemListSection(
    innerPadding: PaddingValues,
    foods: List<FoodModel>,
    receiptPreviews: List<Bitmap> = emptyList(),
    onReceiptClick: () -> Unit = {},
    onEdit: (FoodModel) -> Unit,
    onDelete: (String) -> Unit,
    onIncrease: (String) -> Unit,
    onDecrease: (String) -> Unit,
    onStorageChange: (String, Storage) -> Unit = { _, _ -> },
    countsFromArrival: Boolean = true,
    onCountStartChange: (Boolean) -> Unit = {},
    scanFailure: ScanFailure? = null,
    scanSource: ReceiptSource = ReceiptSource.CAMERA,
    canRetryScan: Boolean = true,
    onScanFailureAction: (ScanFailureAction) -> Unit = {}
) {
    val listState = rememberLazyListState()

    // The list keeps its place when a line is put above it: without this a failure on top of a filled list is not seen
    LaunchedEffect(scanFailure) {
        if (scanFailure != null) listState.scrollToItem(0)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 20.dp),
        state = listState
    ) {
        // 인식 실패 안내 (목록이 비어 있으면 화면 가운데, 직접 추가한 식품이 있으면 그 위에)
        if (scanFailure != null) {
            item(key = "scan_failure") {
                UploadScanFailure(
                    modifier = if (foods.isEmpty()) Modifier.fillParentMaxHeight() else Modifier,
                    guide = scanFailure.guide(scanSource, canRetryScan),
                    onAction = onScanFailureAction
                )
            }
        }

        // 원본 영수증 (인식 결과와 비교)
        if (receiptPreviews.isNotEmpty() && foods.isNotEmpty()) {
            item(key = "receipt_preview") {
                UploadReceiptPreviewCard(receipts = receiptPreviews, onClick = onReceiptClick)
            }
        }

        // Only when an order on the list came with the day it arrived
        val arrivalDays = foods.arrivalDays()
        if (arrivalDays.isNotEmpty()) {
            item(key = "count_start") {
                UploadCountStart(
                    arrivalDays = arrivalDays,
                    countsFromArrival = countsFromArrival,
                    onChange = onCountStartChange
                )
            }
        }

        items(foods, key = { it.id }) { food ->
            UploadItem(
                food = food,
                onEdit = { onEdit(food) },
                onDelete = { onDelete(food.id) },
                onIncrease = { onIncrease(food.id) },
                onDecrease = { onDecrease(food.id) },
                onStorageChange = { storage -> onStorageChange(food.id, storage) }
            )
        }
    }
}