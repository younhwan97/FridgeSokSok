package com.yh.fridgesoksok.presentation.account

import com.yh.fridgesoksok.R
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.yh.fridgesoksok.common.Constants
import com.yh.fridgesoksok.presentation.Screen
import com.yh.fridgesoksok.presentation.account.comp.SettingActionRow
import com.yh.fridgesoksok.presentation.account.comp.SettingSection
import com.yh.fridgesoksok.presentation.account.comp.SettingSwitchRow
import com.yh.fridgesoksok.presentation.common.comp.BlockingLoadingOverlay
import com.yh.fridgesoksok.presentation.common.comp.ConfirmDialog
import com.yh.fridgesoksok.presentation.common.comp.Snackbar
import com.yh.fridgesoksok.presentation.common.extension.launchNotificationSettings
import com.yh.fridgesoksok.presentation.common.extension.launchUrl
import com.yh.fridgesoksok.presentation.common.util.rememberActionCooldown
import com.yh.fridgesoksok.presentation.common.util.rememberNotificationPermissionState
import com.yh.fridgesoksok.presentation.theme.CustomErrorColor
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor3
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor5
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@Composable
fun AccountScreen(
    navController: NavController,
    homeNavController: NavController,
    viewModel: AccountViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // OS 시스템 알림권한
    val hasSystemNotificationPermission by rememberNotificationPermissionState()
    // 유저 개인 설정값 (기한알림, 자동삭제, 레시피재료)
    val userSetting by viewModel.userSetting.collectAsStateWithLifecycle()
    // 다이얼로그 표시 상태 (로그아웃, 회원탈퇴, 권한설정)
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showWithdrawDialog by remember { mutableStateOf(false) }
    var showPermissionDialog by remember { mutableStateOf(false) }
    // 중복처리 제어
    val (canTrigger, triggerCooldown) = rememberActionCooldown(delayMillis = 800)

    // ViewModel 이벤트 구독 (병렬 처리)
    LaunchedEffect(Unit) {
        // 서버처리 실패 시 스낵바 메시징
        launch {
            viewModel.errorMessage.collectLatest {
                snackbarHostState.showSnackbar(context.getString(it))
            }
        }

        // 로그아웃, 회원탈퇴 성공 시 로그인 화면으로 이동
        launch {
            viewModel.successServerRequest.collectLatest {
                navController.navigate(Screen.LoginScreen.route) {
                    // 백스택 전체 제거
                    popUpTo(0) {
                        inclusive = true // (의미X)
                    }
                    launchSingleTop = true
                }
            }
        }
    }

    // 화면
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp)
        ) {
            // 냉장고 섹션
            SettingSection(Constants.FRIDGE) {
                SettingSwitchRow(
                    label = stringResource(R.string.account_setting_expiry_alert),
                    checked = userSetting?.receiveNotification?.let { hasSystemNotificationPermission && it }
                ) {
                    if (hasSystemNotificationPermission) {
                        triggerCooldown()
                        viewModel.updateReceiveNotification(userSetting?.receiveNotification)
                    } else {
                        // 시스템 권한이 없을 때
                        showPermissionDialog = true
                    }
                }

                SettingSwitchRow(
                    label = stringResource(R.string.account_setting_auto_delete),
                    checked = userSetting?.autoDeleteExpiredFoods
                ) {
                    triggerCooldown()
                    viewModel.updateAutoDeleteExpired(userSetting?.autoDeleteExpiredFoods)
                }
            }

            // 레시피 섹션
            /*
            SettingSection(Constants.RECIPE) {
                SettingSwitchRow(
                    label = stringResource(R.string.account_setting_use_all_ingredients),
                    checked = userSetting?.useAllIngredients
                ) {
                    triggerCooldown()
                    viewModel.updateUseAllIngredients(userSetting?.useAllIngredients)
                }
            }
            */

            // 서비스 섹션
            SettingSection(Constants.SERVICE) {
                SettingActionRow(
                    label = stringResource(R.string.account_setting_subscription),
                    enabled = false,
                    showArrow = true,
                    textColor = CustomGreyColor3
                ) {

                }

                // Opens soksok.io/privacy in the browser
                SettingActionRow(
                    label = stringResource(R.string.account_privacy_policy),
                    showArrow = true
                ) {
                    if (!launchUrl(context, Constants.PRIVACY_POLICY_URL)) {
                        scope.launch {
                            snackbarHostState.showSnackbar(context.getString(R.string.error_open_browser))
                        }
                    }
                }
            }

            // 기타 섹션
            SettingSection(Constants.ETC) {
                SettingActionRow(stringResource(R.string.account_withdraw), textColor = CustomGreyColor5) {
                    showWithdrawDialog = true
                }

                SettingActionRow(stringResource(R.string.account_logout)) {
                    showLogoutDialog = true
                }
            }
        }

        // 알림권한 확인 다이얼로그
        if (showPermissionDialog) {
            ConfirmDialog(
                message = stringResource(R.string.dialog_notification_permission),
                confirmText = stringResource(R.string.button_go_to_settings),
                onConfirm = {
                    showPermissionDialog = false
                    // 알림 설정 화면 이동
                    launchNotificationSettings(context)
                },
                onDismiss = {
                    showPermissionDialog = false
                }
            )
        }

        // 로그아웃 확인 다이얼로그
        if (showLogoutDialog) {
            val onConfirm = {
                triggerCooldown()
                viewModel.clearUser()
                showLogoutDialog = false
            }
            if (viewModel.isGuest) {
                // 게스트 계정은 다시 로그인할 수 없어, 탈퇴처럼 되돌릴 수 없는 동작으로 보여준다
                ConfirmDialog(
                    message = stringResource(R.string.dialog_logout_guest_confirm),
                    confirmText = stringResource(R.string.account_logout),
                    confirmTextColor = CustomErrorColor,
                    confirmContainerColor = MaterialTheme.colorScheme.errorContainer,
                    onConfirm = onConfirm,
                    onDismiss = { showLogoutDialog = false }
                )
            } else {
                ConfirmDialog(
                    message = stringResource(R.string.dialog_logout_confirm),
                    onConfirm = onConfirm,
                    onDismiss = { showLogoutDialog = false }
                )
            }
        }

        // 회원탈퇴 확인 다이얼로그
        if (showWithdrawDialog) {
            ConfirmDialog(
                message = stringResource(R.string.dialog_withdraw_confirm),
                confirmText = stringResource(R.string.button_withdraw),
                confirmTextColor = CustomErrorColor,
                confirmContainerColor = MaterialTheme.colorScheme.errorContainer,
                onConfirm = {
                    triggerCooldown()
                    viewModel.deleteUser()
                    showWithdrawDialog = false
                },
                onDismiss = { showWithdrawDialog = false }
            )
        }

        // Blocking 화면을 이용해 터치 제어
        if (!canTrigger) {
            BlockingLoadingOverlay(showLoading = false)
        }

        // 스낵바
        Snackbar(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(vertical = 16.dp),
            snackBarHostState = snackbarHostState
        )
    }
}