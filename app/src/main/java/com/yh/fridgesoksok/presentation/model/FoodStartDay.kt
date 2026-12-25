package com.yh.fridgesoksok.presentation.model

import com.yh.fridgesoksok.presentation.common.extension.DateFormatter
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * Counts this food's dates from the day its order arrived, or from the day it was added.
 * A shelf life counts whole days from its start day, so a counted date moves by the days between the two starts:
 * the same date as counting again with the hours of the storage it is in. The date kept for going back to the first
 * storage moves too. A date the user set stays, and so does a food without an arrival day.
 */
fun FoodModel.countedFrom(arrival: Boolean): FoodModel {
    if (arrivalDate == null) return this
    val newStart = if (arrival) arrivalDate else null
    if (newStart == startDate) return this
    val days = ChronoUnit.DAYS.between((startDate ?: createdAt).toDate(), (newStart ?: createdAt).toDate())
    return copy(
        startDate = newStart,
        expiryDate = if (isDateCounted) expiryDate.plusDays(days) else expiryDate,
        originalExpiryDate = if (isOriginalDateCounted) originalExpiryDate?.plusDays(days) else originalExpiryDate
    )
}

/**
 * Whether the food came with an order and its date is already past, and the user has not seen that date in the edit
 * screen yet. The date is never moved to today: the server deletes expired foods for users with auto-delete on.
 */
fun FoodModel.needsPastDateLook(today: LocalDate = LocalDate.now()): Boolean =
    arrivalDate != null && !needsExpiryInput && expiryDate != seenDate && expiryDate.toDate().isBefore(today)

/**
 * Whether a storage change on this screen gave an order's food a date that is already past.
 * Unlike [needsPastDateLook] it does not matter whether the user has seen that date before.
 */
fun FoodModel.isPastAfterStorageChange(today: LocalDate = LocalDate.now()): Boolean =
    arrivalDate != null && originalStorage != null && isDateCounted && !needsDateCheck && expiryDate.toDate().isBefore(today)

/** Whether the list cannot be saved yet because of this food. */
fun FoodModel.holdsSaving(today: LocalDate = LocalDate.now()): Boolean = needsExpiryInput || needsPastDateLook(today)

/** The different days on which the foods of this list arrived. Empty when none came with one. */
fun List<FoodModel>.arrivalDays(): List<LocalDate> = mapNotNull { it.arrivalDate }.distinct().map { it.toDate() }

/** 12/20 */
fun LocalDate.monthAndDay(): String = format(monthAndDayFormat)

private val monthAndDayFormat = DateTimeFormatter.ofPattern("M/d")

private fun String.toDate(): LocalDate = LocalDate.parse(this, DateFormatter.yyyyMMdd)

private fun String.plusDays(days: Long): String = toDate().plusDays(days).format(DateFormatter.yyyyMMdd)
