package com.yh.fridgesoksok.domain.model

data class ApiUsage(
    val feature: String,
    val max: Int,
    val used: Int
)

/** 남은 횟수. 한도 정보가 없으면(max 0) 모르는 것으로 취급해 null */
fun ApiUsage.remainingOrNull(): Int? = if (max <= 0) null else (max - used).coerceAtLeast(0)
