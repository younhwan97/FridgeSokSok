package com.yh.fridgesoksok.presentation.recipe_detail.comp

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.skydoves.landscapist.ImageOptions
import com.skydoves.landscapist.animation.crossfade.CrossfadePlugin
import com.skydoves.landscapist.components.rememberImageComponent
import com.skydoves.landscapist.coil.CoilImage
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.presentation.common.comp.shimmer
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor5

private const val IMAGE_CROSSFADE_MS = 300

@Composable
fun RecipeImage(
    recipeImageUrl: String,
    recipeImageSource: String = ""
) {
    Column {
        CoilImage(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp),
            imageModel = { recipeImageUrl },
            imageOptions = ImageOptions(
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center
            ),
            // 로딩 중엔 shimmer, 완료되면 부드럽게 나타남
            component = rememberImageComponent {
                +CrossfadePlugin(duration = IMAGE_CROSSFADE_MS)
            },
            loading = {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .shimmer()
                )
            },
            failure = {
                // No address, offline or a failed load: our own bundled illustration
                Image(
                    modifier = Modifier.matchParentSize(),
                    painter = painterResource(R.drawable.recipe_image_fallback),
                    contentScale = ContentScale.Crop,
                    contentDescription = null
                )
            },
        )
        // Credit for a photo from an outside source (the server names it); illustrations have none
        if (recipeImageSource.isNotBlank()) {
            Text(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                text = stringResource(R.string.recipe_image_source, recipeImageSource),
                style = MaterialTheme.typography.bodySmall,
                color = CustomGreyColor5,
                textAlign = TextAlign.End
            )
        }
    }
}
