package com.yh.fridgesoksok.presentation.common.extension

import org.junit.Assert.assertEquals
import org.junit.Test

class ScaleRatioTest {

    @Test
    fun `작은 이미지는 축소하지 않는다`() {
        assertEquals(1f, scaleRatioForMaxSide(1000, 800, 2000), 0f)
        assertEquals(1f, scaleRatioForMaxSide(2000, 1500, 2000), 0f)
    }

    @Test
    fun `긴 변 기준으로 축소한다 - 세로로 긴 영수증`() {
        // 3000x6000 영수증 → 긴 변(세로) 6000 을 2000 으로
        assertEquals(1f / 3f, scaleRatioForMaxSide(3000, 6000, 2000), 1e-6f)
    }

    @Test
    fun `긴 변 기준으로 축소한다 - 가로 사진`() {
        assertEquals(0.5f, scaleRatioForMaxSide(4000, 3000, 2000), 1e-6f)
    }

    @Test
    fun `잘못된 크기는 그대로 둔다`() {
        assertEquals(1f, scaleRatioForMaxSide(0, 0, 2000), 0f)
    }

    @Test
    fun `a huge picture is read in steps of two, never smaller than needed`() {
        assertEquals(1, sampleSizeForMaxSide(2560, 100, 2560))
        assertEquals(1, sampleSizeForMaxSide(5119, 100, 2560))
        assertEquals(2, sampleSizeForMaxSide(5120, 5120, 2560))
        assertEquals(4, sampleSizeForMaxSide(100, 12000, 2560))
        assertEquals(1, sampleSizeForMaxSide(-1, -1, 2560))
    }
}
