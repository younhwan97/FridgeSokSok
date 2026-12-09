package com.yh.fridgesoksok.domain.usecase

import com.yh.fridgesoksok.data.repository.FakeUserRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class GetReceiptNoticeSeenUseCaseTest {

    private lateinit var getReceiptNoticeSeen: GetReceiptNoticeSeenUseCase
    private lateinit var fakeUserRepository: FakeUserRepository

    @Before
    fun setUp() {
        fakeUserRepository = FakeUserRepository()
        getReceiptNoticeSeen = GetReceiptNoticeSeenUseCase(fakeUserRepository)
    }

    @Test
    fun `notice is not seen on a fresh install`() {
        assertFalse(getReceiptNoticeSeen())
    }

    @Test
    fun `notice is seen after it was marked`() = runBlocking {
        fakeUserRepository.markReceiptNoticeSeen().first()

        assertTrue(getReceiptNoticeSeen())
    }
}
