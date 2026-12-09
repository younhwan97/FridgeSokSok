package com.yh.fridgesoksok.presentation.common.util

import java.time.LocalDate

/**
 * Expiry date for a shelf life in hours (the server's shelfLifeHours), counted from today 00:00.
 * Receipt items and picked suggestions both use it, so the same food gets the same date either way.
 */
fun shelfLifeExpiryDate(shelfLifeHours: Int, today: LocalDate = LocalDate.now()): LocalDate =
    today.atStartOfDay().plusHours(shelfLifeHours.toLong()).toLocalDate()
