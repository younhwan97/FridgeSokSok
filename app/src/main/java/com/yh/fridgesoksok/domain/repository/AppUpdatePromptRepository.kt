package com.yh.fridgesoksok.domain.repository

/**
 * Remembers the day Play's update dialog was last shown, so it is shown at most once a day.
 * Kept per install (not per user): signing out does not bring the dialog back.
 */
interface AppUpdatePromptRepository {
    /** The day (ISO date, "2026-12-17") the dialog was last shown, or null when it never was. */
    fun lastPromptDay(): String?

    fun savePromptDay(day: String)
}
