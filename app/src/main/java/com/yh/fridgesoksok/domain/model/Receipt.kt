package com.yh.fridgesoksok.domain.model

import java.time.LocalDate

/**
 * 영수증 인식 결과
 * @param id 유통기한 DB 의 id (신선식품은 음수, 미매칭 항목은 null)
 * @param shelfLifeHours 보관 가능 시간. null 이면 유통기한 정보를 찾지 못한 항목(사용자 입력 필요)
 * @param dateBasis 보관 기간 근거. LABEL 은 제조일 기준이라 구입일로 계산하면 실제보다 늦어질 수 있음
 * @param storage shelfLifeHours 가 전제하는 보관 방법. 등록 정보에 적혀 있지 않으면 null
 * @param frozenShelfLifeHours 신선식품의 냉동 보관 시간 (냉동실로 옮길 때 사용). 없으면 null
 * @param receivedOn the day the order arrived; null for a paper receipt or when the screen names no day
 * @param dateStandIn whether shelfLifeHours is that of a similar product, because the food itself was not found
 * @param chilledShelfLifeHours the time in the fridge of a food the server puts in the freezer; null when unknown
 */
data class Receipt(
    val id: Long?,
    val itemName: String,
    val expirationDescription: String,
    val foodType: String,
    val shelfLifeHours: Int?,
    val categoryId: Int,
    val count: Int,
    val dateBasis: DateBasis? = null,
    val storage: Storage? = null,
    val frozenShelfLifeHours: Int? = null,
    val receivedOn: LocalDate? = null,
    val dateStandIn: Boolean = false,
    val chilledShelfLifeHours: Int? = null
)
