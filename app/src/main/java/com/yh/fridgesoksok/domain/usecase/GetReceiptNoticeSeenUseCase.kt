package com.yh.fridgesoksok.domain.usecase

import com.yh.fridgesoksok.domain.repository.UserRepository
import javax.inject.Inject

class GetReceiptNoticeSeenUseCase @Inject constructor(
    private val userRepository: UserRepository
) {

    operator fun invoke(): Boolean =
        userRepository.isReceiptNoticeSeen()
}
