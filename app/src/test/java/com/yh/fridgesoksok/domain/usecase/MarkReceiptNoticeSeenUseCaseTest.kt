package com.yh.fridgesoksok.domain.usecase

import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.data.repository.FakeUserRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MarkReceiptNoticeSeenUseCaseTest {

    private lateinit var markReceiptNoticeSeen: MarkReceiptNoticeSeenUseCase
    private lateinit var fakeUserRepository: FakeUserRepository

    @Before
    fun setUp() {
        fakeUserRepository = FakeUserRepository()
        markReceiptNoticeSeen = MarkReceiptNoticeSeenUseCase(fakeUserRepository)
    }

    @Test
    fun `marking the notice stores it as seen`() = runBlocking {
        val result = markReceiptNoticeSeen().first()

        assertTrue(result is Resource.Success)
        assertEquals(true, (result as Resource.Success).data)
        assertTrue(fakeUserRepository.isReceiptNoticeSeen())
    }
}
