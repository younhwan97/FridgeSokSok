package com.yh.fridgesoksok.presentation.share

import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.domain.model.ApiUsage
import com.yh.fridgesoksok.domain.repository.UserRepository
import com.yh.fridgesoksok.domain.usecase.GetApiUsageUseCase
import com.yh.fridgesoksok.domain.usecase.GetLocalApiUsageUseCase
import com.yh.fridgesoksok.domain.usecase.GetReceiptNoticeSeenUseCase
import com.yh.fridgesoksok.domain.usecase.MarkReceiptNoticeSeenUseCase
import com.yh.fridgesoksok.domain.usecase.UpdateApiUsageUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import java.lang.reflect.Proxy

fun newInbox() = SharedPictureInbox(CoroutineScope(Dispatchers.IO))

/** The real gate of a shared picture with a made-up account: no server, nothing stored on the device. */
fun sharedPictures(
    inbox: SharedPictureInbox = newInbox(),
    noticeSeen: Boolean = true,
    scansLeft: Int = 5
): SharedPictureViewModel {
    var seen = noticeSeen
    val usage = ApiUsage("RECEIPT_OCR", 5, 5 - scansLeft)
    val users = Proxy.newProxyInstance(
        SharedPictureInbox::class.java.classLoader, arrayOf(UserRepository::class.java)
    ) { _, method, _ ->
        when (method.name) {
            "isReceiptNoticeSeen" -> seen
            "markReceiptNoticeSeen" -> flowOf(Resource.Success(true)).also { seen = true }
            "getApiUsage" -> flowOf(Resource.Success(listOf(usage)))
            "getLocalApiUsage" -> usage
            "updateApiUsage" -> flowOf(Resource.Success(true))
            else -> error("unexpected call: ${method.name}")
        }
    } as UserRepository
    return SharedPictureViewModel(
        inbox, GetReceiptNoticeSeenUseCase(users), MarkReceiptNoticeSeenUseCase(users),
        GetApiUsageUseCase(users), UpdateApiUsageUseCase(users), GetLocalApiUsageUseCase(users)
    )
}
