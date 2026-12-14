package com.yh.fridgesoksok.presentation.model

import androidx.annotation.StringRes
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.domain.model.Storage

@get:StringRes
val Storage.labelRes: Int
    get() = when (this) {
        Storage.FRIDGE -> R.string.storage_fridge
        Storage.FREEZER -> R.string.storage_freezer
        Storage.PANTRY -> R.string.storage_pantry
    }
