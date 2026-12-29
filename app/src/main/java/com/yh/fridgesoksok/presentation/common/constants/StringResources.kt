package com.yh.fridgesoksok.presentation.common.constants

import androidx.annotation.StringRes
import com.yh.fridgesoksok.R

/**
 * 앱 공용 문구의 리소스 ID 모음 (실제 문구는 res/values/strings.xml)
 * ViewModel 은 Context 없이 ID(@StringRes Int)만 내보내고, 화면에서 getString / stringResource 로 바꾼다.
 */
object StringResources {
    // 에러 메시지
    object ErrorMessages {
        @StringRes val RECIPE_GENERATION_FAILED = R.string.error_recipe_generation_failed
        @StringRes val RECIPE_GENERATION_QUOTA_EXCEEDED = R.string.error_recipe_generation_quota_exceeded
        @StringRes val SELECT_INGREDIENTS = R.string.error_select_ingredients
        @StringRes val RECIPE_DELETE_FAILED = R.string.error_recipe_delete_failed
        @StringRes val RECIPE_REPORT_FAILED = R.string.error_recipe_report_failed

        @StringRes val RECEIPT_RECOGNITION_FAILED = R.string.error_receipt_recognition_failed
        @StringRes val PICTURE_RECOGNITION_FAILED = R.string.error_picture_recognition_failed
        @StringRes val RECEIPT_QUOTA_EXCEEDED = R.string.error_receipt_quota_exceeded
        @StringRes val FOOD_ADD_FAILED = R.string.error_food_add_failed
        @StringRes val EXPIRY_INPUT_REQUIRED = R.string.error_expiry_input_required
        @StringRes val EXPIRY_DATE_CHECK_REQUIRED = R.string.error_expiry_date_check_required

        @StringRes val FOOD_NAME_REQUIRED = R.string.error_food_name_required
        @StringRes val FOOD_UPDATE_FAILED = R.string.error_food_update_failed
        @StringRes val FOOD_DELETE_FAILED = R.string.error_food_delete_failed
        @StringRes val FOOD_LOAD_FAILED = R.string.error_food_load_failed
        @StringRes val FOOD_LOAD_OFFLINE = R.string.error_food_load_offline

        @StringRes val RECIPE_LOAD_FAILED = R.string.error_recipe_load_failed

        @StringRes val LOGIN_FAILED = R.string.error_login_failed
        @StringRes val LOGIN_TOO_MANY_REQUESTS = R.string.error_login_too_many_requests
        @StringRes val NETWORK_ERROR = R.string.error_network
        @StringRes val SERVER_ERROR = R.string.error_server

        @StringRes val LOGOUT_FAILED = R.string.error_logout_failed
        @StringRes val WITHDRAW_FAILED = R.string.error_withdraw_failed
    }

    // 안내 메시지 (스낵바)
    object InfoMessages {
        /** 형식 인자: 추가한 식품 개수 */
        @StringRes val FOODS_ADDED = R.string.info_foods_added
    }

    // 확인 다이얼로그 메시지
    object DialogMessages {
        @StringRes val DELETE_RECIPE_CONFIRM = R.string.dialog_delete_recipe_confirm
        @StringRes val DELETE_FOOD_CONFIRM = R.string.dialog_delete_food_confirm
    }

    // 버튼 텍스트
    object ButtonText {
        @StringRes val DELETE = R.string.button_delete
        @StringRes val CONFIRM = R.string.button_confirm
        @StringRes val CANCEL = R.string.button_cancel
        @StringRes val SAVE = R.string.button_save
        @StringRes val ADD = R.string.button_add
        @StringRes val EDIT = R.string.button_edit
    }
}
