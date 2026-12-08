package com.yh.fridgesoksok.presentation.home.comp

import com.yh.fridgesoksok.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import com.yh.fridgesoksok.presentation.Screen
import com.yh.fridgesoksok.presentation.fridge.RecipeGenerationState
import com.yh.fridgesoksok.presentation.home.HomeUiMode
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor5
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor7

@Composable
fun HomeBottomBar(
    mode: HomeUiMode,
    currentRoute: String,
    homeNavController: NavHostController,
    recipeGenerationState: RecipeGenerationState,
    isRecipeGenerationAvailable: Boolean = false,
    onClickGenerateRecipe: () -> Unit = {},
    onClickGenerateRecipeFromFridge: () -> Unit = {},
) {
    Surface(
        Modifier
            .fillMaxWidth()
            .height(64.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
            .windowInsetsPadding(WindowInsets.navigationBars),
        tonalElevation = 6.dp,
        shadowElevation = 6.dp,
        color = MaterialTheme.colorScheme.background
    ) {
        // 홈 UI 모드 & 라우팅에 따라 바텀바 분기
        when {
            currentRoute == Screen.FridgeTab.route && mode == HomeUiMode.DEFAULT ->
                BottomNavigationBar(currentRoute, homeNavController)

            currentRoute == Screen.FridgeTab.route && mode == HomeUiMode.RECIPE_SELECT ->
                GenerateRecipeBar(
                    onClickGenerateRecipe = onClickGenerateRecipe,
                    onClickGenerateRecipeFromFridge = onClickGenerateRecipeFromFridge,
                    recipeGenerationState = recipeGenerationState,
                    isRecipeGenerationAvailable = isRecipeGenerationAvailable
                )

            currentRoute == Screen.RecipeTab.route ->
                BottomNavigationBar(currentRoute, homeNavController)

            currentRoute == Screen.AccountTab.route ->
                BottomNavigationBar(currentRoute, homeNavController)
        }
    }
}

// 네비게이션바
@Composable
private fun BottomNavigationBar(
    currentRoute: String,
    homeNavController: NavHostController
) {
    Row(
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Screen.bottomNavItems.forEach { screen ->
            val selected = currentRoute == screen.route
            Column(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .clickable {
                        if (!selected) {
                            homeNavController.navigate(screen.route) {
                                popUpTo(homeNavController.graph.findStartDestination().id) {
                                    saveState = true
                                    inclusive = false
                                }
                                restoreState = true
                                launchSingleTop = true
                            }
                        }
                    }
                    .padding(vertical = 8.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val iconRes = if (selected) screen.selectedIcon else screen.unselectedIcon
                iconRes?.let {
                    Image(
                        painter = painterResource(it),
                        contentDescription = null,
                        contentScale = ContentScale.None
                    )
                }
                screen.label?.let {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(it),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selected) CustomGreyColor7 else CustomGreyColor5
                    )
                }
            }
        }
    }
}

// 레시피 생성바
@Composable
private fun GenerateRecipeBar(
    onClickGenerateRecipe: () -> Unit,
    onClickGenerateRecipeFromFridge: () -> Unit,
    recipeGenerationState: RecipeGenerationState,
    isRecipeGenerationAvailable: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 알아서 생성 버튼
        Button(
            modifier = Modifier.weight(1f),
            onClick = onClickGenerateRecipeFromFridge,
            shape = RoundedCornerShape(12.dp),
            enabled = recipeGenerationState != RecipeGenerationState.Loading && isRecipeGenerationAvailable,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                disabledContainerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.66f),
                disabledContentColor = Color.White.copy(alpha = 0.8f)
            )
        ) {
            when {
                recipeGenerationState == RecipeGenerationState.Loading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                }

                !isRecipeGenerationAvailable -> {
                    Text(
                        text = stringResource(R.string.quota_exceeded_short),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                else -> {
                    Text(
                        text = stringResource(R.string.recipe_generate_auto),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // 골라서 생성 버튼
        Button(
            modifier = Modifier.weight(1f),
            onClick = onClickGenerateRecipe,
            shape = RoundedCornerShape(12.dp),
            enabled = recipeGenerationState != RecipeGenerationState.Loading && isRecipeGenerationAvailable,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.66f),
                disabledContentColor = Color.White.copy(alpha = 0.8f)
            )
        ) {
            when {
                recipeGenerationState == RecipeGenerationState.Loading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                }

                !isRecipeGenerationAvailable -> {
                    Text(
                        text = stringResource(R.string.quota_exceeded_short),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                else -> {
                    Text(
                        text = stringResource(R.string.recipe_generate_selected),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}