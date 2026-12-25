package com.yh.fridgesoksok.presentation.upload

import com.yh.fridgesoksok.presentation.model.FoodModel
import com.yh.fridgesoksok.presentation.model.arrivalDays
import com.yh.fridgesoksok.presentation.model.monthAndDay
import java.time.LocalDate
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.presentation.model.ReceiptSource
import com.yh.fridgesoksok.presentation.upload.ScanFailureAction.PICK_ANOTHER
import com.yh.fridgesoksok.presentation.upload.ScanFailureAction.RETAKE
import com.yh.fridgesoksok.presentation.upload.ScanFailureAction.RETRY
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Each scan failure by each source of the picture: the line, the big button and the small one. */
class ScanFailureGuideTest {

    private val strings = Regex("""<string name="([^"]+)">(.*?)</string>""")
        .findAll(File("src/main/res/values/strings.xml").readText())
        .associate { it.groupValues[1] to it.groupValues[2] }

    @Test
    fun `a photo that read nothing is taken again, and can still be sent again`() {
        assertEquals(
            ScanFailureGuide(R.string.error_receipt_recognition_failed, primary = RETAKE, secondary = RETRY),
            ScanFailure.EMPTY.guide(ReceiptSource.CAMERA)
        )
    }

    @Test
    fun `a picture that was not photographed here is swapped for another one`() {
        for (source in listOf(ReceiptSource.GALLERY, ReceiptSource.SHARE)) {
            assertEquals(
                source.name,
                ScanFailureGuide(R.string.error_picture_recognition_failed, primary = PICK_ANOTHER, secondary = null),
                ScanFailure.EMPTY.guide(source)
            )
        }
    }

    @Test
    fun `without a connection or with a server fault the same picture is sent again`() {
        for (source in ReceiptSource.entries) {
            assertEquals(
                source.name,
                ScanFailureGuide(R.string.error_network, primary = RETRY, secondary = null),
                ScanFailure.NETWORK.guide(source)
            )
            assertEquals(
                source.name,
                ScanFailureGuide(R.string.error_server, primary = RETRY, secondary = null),
                ScanFailure.SERVER.guide(source)
            )
        }
    }

    @Test
    fun `the words of the line and the buttons`() {
        // Not from the camera: "a brighter place" would be wrong advice for a screenshot, and the line must not
        // ask for the whole screen, which may show more than the products.
        assertEquals(
            "사진에서 식품을 찾지 못했어요. 상품 이름이 잘 보이는 사진으로 다시 올리거나, 오른쪽 위 + 버튼으로 직접 추가해 보세요.",
            strings["error_picture_recognition_failed"]
        )
        assertEquals("다른 사진 올리기", strings["button_receipt_pick_another"])
        assertEquals("다시 찍기", strings["button_receipt_retake"])
        assertEquals("다시 시도", strings["button_retry"])
    }

    @Test
    fun `each sentence of the failure line starts on its own line`() {
        assertEquals("찾지 못했어요.\n다시 올리거나, 추가해 보세요.", "찾지 못했어요. 다시 올리거나, 추가해 보세요.".withSentenceBreak())
        assertEquals("다시 시도해주세요.", "다시 시도해주세요.".withSentenceBreak())
    }

    @Test
    fun `the arrival choice names the day only when the list has one`() {
        fun food(arrival: String?) = FoodModel(
            id = "", fridgeId = "", itemName = "", expiryDate = "20270101", categoryId = 1, createdAt = "20270103",
            arrivalDate = arrival
        )
        assertEquals(emptyList<LocalDate>(), listOf(food(null)).arrivalDays())
        assertEquals(listOf(LocalDate.of(2026, 12, 20)), listOf(food("20261220"), food(null), food("20261220")).arrivalDays())
        assertEquals(2, listOf(food("20261220"), food("20270102")).arrivalDays().size)
        assertEquals("12/20", LocalDate.of(2026, 12, 20).monthAndDay())
        assertEquals("1/2", LocalDate.of(2027, 1, 2).monthAndDay())
    }

    @Test
    fun `without the picture there is no button to send it again`() {
        assertEquals(
            ScanFailureGuide(R.string.error_receipt_recognition_failed, primary = RETAKE, secondary = null),
            ScanFailure.EMPTY.guide(ReceiptSource.CAMERA, canRetry = false)
        )
    }
}
