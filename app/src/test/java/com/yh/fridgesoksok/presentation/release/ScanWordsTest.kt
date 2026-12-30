package com.yh.fridgesoksok.presentation.release

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * The words around a scan: the picture can be a paper receipt or an online order screen,
 * and the notice before a scan says what is sent where and what to keep out of the picture.
 */
class ScanWordsTest {

    private val strings = Regex("""<string name="([^"]+)">(.*?)</string>""")
        .findAll(File("src/main/res/values/strings.xml").readText())
        .associate { it.groupValues[1] to it.groupValues[2] }

    @Test
    fun `the add menu offers receipts and order screens`() {
        assertEquals("영수증·주문내역 올리기", strings["menu_upload_receipt"])
        assertEquals("한 번에 %1\$d장까지", strings["menu_upload_limit"])
    }

    @Test
    fun `pictures a scan goes without are told`() {
        assertEquals("사진은 한 번에 %1\$d장까지 올릴 수 있어요. 앞의 %1\$d장만 읽을게요.", strings["info_pictures_cut"])
        assertEquals("사진 %1\$d장을 열지 못했어요. 나머지만 읽을게요.", strings["info_pictures_not_opened"])
    }

    @Test
    fun `the reading step speaks of a picture`() {
        assertEquals("사진을 읽고 있어요", strings["upload_step_reading"])
    }

    @Test
    fun `the original picture's card and its description do not say receipt`() {
        assertEquals("원본 사진 보기", strings["upload_view_receipt"])
        assertEquals("원본 사진 %1\$d장 보기", strings["upload_view_receipts"])
        assertEquals("AI가 읽은 결과가 맞는지 확인해보세요", strings["upload_check_receipt"])
        assertEquals("원본 사진", strings["cd_original_receipt"])
    }

    @Test
    fun `the notice names both kinds of picture and what to leave out of an order screen`() {
        assertEquals(
            listOf(
                "영수증이나 주문내역 사진은 글자를 읽기 위해 네이버(CLOVA OCR)로, 읽은 글자는 식품을 고르기 위해 AI(OpenAI, 미국)로 보내요. 사진은 저장하지 않아요.",
                "사진 속 글자는 모두 읽히니, 카드번호나 멤버십 번호는 가리거나 잘라서 보이지 않게 해 주세요.",
                "온라인 주문내역 화면(쿠팡, 마켓컬리 등)도 올릴 수 있어요. 받는 사람 이름·주소·전화번호가 보이지 않게 상품 목록만 캡처하거나 잘라서 올려 주세요."
            ),
            strings.getValue("dialog_receipt_notice").split("""\n\n""")
        )
    }

    @Test
    fun `the notice's title and the used-up line stay`() {
        assertEquals("영수증 인식 안내", strings["dialog_receipt_notice_title"])
        assertEquals("영수증 인식 횟수를 모두 소진하였습니다.", strings["error_receipt_quota_exceeded"])
    }

    @Test
    fun `the choice of the start day and the message for a past date`() {
        assertEquals("예상 소비기한을 언제부터 계산할까요?", strings["upload_count_start_label"])
        assertEquals("도착일(%1\$s)부터", strings["upload_count_start_arrival_day"])
        assertEquals("도착일부터", strings["upload_count_start_arrival"])
        assertEquals("오늘부터", strings["upload_count_start_today"])
        assertEquals("날짜를 확인해야 할 식품이 있어요. 눌러서 확인해 주세요.", strings["error_expiry_date_check_required"])
    }
}
