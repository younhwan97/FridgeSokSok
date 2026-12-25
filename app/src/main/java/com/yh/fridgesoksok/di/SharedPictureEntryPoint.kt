package com.yh.fridgesoksok.di

import android.content.Context
import com.yh.fridgesoksok.presentation.share.SharedPictureInbox
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/** For the activities: field injection there needs a Hilt that reads this Kotlin version's metadata. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface SharedPictureEntryPoint {
    fun sharedPictureInbox(): SharedPictureInbox
}

fun Context.sharedPictureInbox(): SharedPictureInbox =
    EntryPointAccessors.fromApplication(applicationContext, SharedPictureEntryPoint::class.java).sharedPictureInbox()
