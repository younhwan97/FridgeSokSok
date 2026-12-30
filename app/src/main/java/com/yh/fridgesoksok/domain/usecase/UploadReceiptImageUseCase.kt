package com.yh.fridgesoksok.domain.usecase

import com.yh.fridgesoksok.domain.repository.FoodRepository
import javax.inject.Inject

class UploadReceiptImageUseCase @Inject constructor(
    private val foodRepository: FoodRepository
) {
    /**
     * @param images 한 번에 인식할 사진 1~3장 (JPEG 인코딩)
     */
    operator fun invoke(images: List<ByteArray>) =
        foodRepository.uploadReceiptImages(images)
}