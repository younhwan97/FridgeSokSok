package com.yh.fridgesoksok.local.impl

import android.content.Context
import com.yh.fridgesoksok.domain.repository.AppUpdatePromptRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

private const val PREFS = "app_update"
private const val KEY_LAST_PROMPT_DAY = "last_prompt_day"

class AppUpdatePromptRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : AppUpdatePromptRepository {

    private val prefs by lazy { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

    override fun lastPromptDay(): String? = prefs.getString(KEY_LAST_PROMPT_DAY, null)

    override fun savePromptDay(day: String) {
        prefs.edit().putString(KEY_LAST_PROMPT_DAY, day).apply()
    }
}
