package com.yh.fridgesoksok.presentation.upload.comp

import com.yh.fridgesoksok.presentation.common.extension.keepLastWordsTogether
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.domain.model.Storage
import com.yh.fridgesoksok.presentation.common.comp.StorageSelector
import com.yh.fridgesoksok.presentation.common.comp.SuggestedStorageText
import com.yh.fridgesoksok.presentation.common.extension.DateFormatter
import com.yh.fridgesoksok.presentation.common.extension.koreanWordWrap
import com.yh.fridgesoksok.presentation.common.extension.toFormattedDate
import com.yh.fridgesoksok.presentation.model.FoodModel
import com.yh.fridgesoksok.presentation.model.Type
import com.yh.fridgesoksok.presentation.model.needsPastDateLook
import com.yh.fridgesoksok.presentation.theme.CustomErrorColor
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor2
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor6
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor7

@Composable
fun UploadItem(
    food: FoodModel,
    onDelete: () -> Unit,
    onIncrease: () -> Unit,
    onDecrease: () -> Unit,
    onEdit: () -> Unit,
    onStorageChange: (Storage) -> Unit = {}
) {
    // The date was kept after a storage change, or an order's date is already past
    val needsDateLook = food.needsDateCheck || food.needsPastDateLook()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            .background(color = MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                modifier = Modifier
                    .widthIn(min = 64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(CustomGreyColor2)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                text = stringResource(Type.fromId(food.categoryId).label),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
            Image(
                modifier = Modifier.clickable { onDelete() },
                painter = painterResource(R.drawable.close),
                contentDescription = null,
                contentScale = ContentScale.None
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth()
        ) {
            // A tap on the picture, the name or the date opens the edit screen, as the message under the list says.
            // Screen readers get it once, from the name and date
            Box(
                modifier = Modifier
                    .size(90.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clearAndSetSemantics {}
                    .clickable { onEdit() },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(Type.fromId(food.categoryId).icon),
                    contentDescription = null,
                    contentScale = ContentScale.None
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .clickable(onClickLabel = stringResource(R.string.upload_change_option)) { onEdit() }
                ) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = food.itemName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CustomGreyColor7,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = when {
                            food.needsExpiryInput -> stringResource(R.string.upload_expiry_input_required)
                            needsDateLook -> stringResource(
                                R.string.upload_expiry_date_check,
                                food.expiryDate.toFormattedDate(DateFormatter.yyyyMMddDot)
                            ).keepLastWordsTogether()
                            food.dateStandIn -> stringResource(
                                R.string.upload_expiry_stand_in,
                                food.expiryDate.toFormattedDate(DateFormatter.yyyyMMddDot)
                            ).keepLastWordsTogether()
                            food.needsLabelCheck -> stringResource(
                                R.string.upload_expiry_max_check,
                                food.expiryDate.toFormattedDate(DateFormatter.yyyyMMddDot)
                            ).keepLastWordsTogether()
                            else -> stringResource(
                                R.string.upload_expiry,
                                food.expiryDate.toFormattedDate(DateFormatter.yyyyMMddDot)
                            )
                        },
                        style = MaterialTheme.typography.bodySmall.koreanWordWrap(),
                        fontWeight = FontWeight.Normal,
                        color = if (food.needsExpiryInput || needsDateLook) CustomErrorColor else CustomGreyColor6,
                        // The similar product's line ends in 포장 확인, which is shown whole at any font size
                        maxLines = if (food.dateStandIn) Int.MAX_VALUE else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 30.dp),
                    contentAlignment = Alignment.BottomEnd
                ) {
                    Row(
                        modifier = Modifier
                            .width(120.dp)
                            // Grows with the number at a large font size
                            .heightIn(min = 30.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            modifier = Modifier.clickable { onDecrease() },
                            painter = painterResource(R.drawable.minus_primary),
                            contentDescription = null,
                            contentScale = ContentScale.None
                        )

                        Text(
                            text = food.count.toString(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CustomGreyColor7
                        )

                        Image(
                            modifier = Modifier.clickable { onIncrease() },
                            painter = painterResource(R.drawable.plus_primary),
                            contentDescription = null,
                            contentScale = ContentScale.None
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        // 보관 장소: 냉동실로 옮기면 신선식품은 냉동 기간으로 소비기한이 다시 계산됨
        StorageSelector(selected = food.storage, onSelect = onStorageChange, height = 40.dp)
        // On the card the suggestion is named only once the user picked another storage (the edit screen always shows it)
        food.suggestedStorage?.takeIf { it != food.storage }?.let {
            Spacer(modifier = Modifier.height(4.dp))
            SuggestedStorageText(it)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable { onEdit() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.upload_change_option),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
