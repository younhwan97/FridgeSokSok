package com.yh.fridgesoksok.presentation.common.comp

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.yh.fridgesoksok.presentation.common.extension.koreanBalancedWrap

// Light blue of the recipe wait screen's disc, readable on the dark pill
private val SnackbarActionColor = Color(0xFF9CD3FF)

@Composable
fun Snackbar(
    modifier: Modifier = Modifier,
    snackBarHostState: SnackbarHostState
) {
    SnackbarHost(
        // The pill never touches the screen's edges
        modifier = modifier.padding(horizontal = 16.dp),
        hostState = snackBarHostState
    ) {
        val actionLabel = it.visuals.actionLabel
        Row(
            modifier = Modifier
                .wrapContentWidth()
                .background(
                    color = Color(0xFF333333),
                    shape = RoundedCornerShape(24.dp)
                )
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(vertical = 8.dp),
                text = it.visuals.message,
                style = MaterialTheme.typography.bodyMedium.koreanBalancedWrap(),
                color = Color.White,
            )
            // An action (the update snackbar's 다시 시작) sits in the same pill, with a 48dp touch target
            if (actionLabel != null) {
                Box(
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(role = Role.Button, onClick = it::performAction)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = SnackbarActionColor,
                    )
                }
            }
        }
    }
}