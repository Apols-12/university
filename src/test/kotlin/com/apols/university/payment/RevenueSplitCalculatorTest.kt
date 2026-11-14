package com.apols.university.payment

import com.apols.university.config.AppProperties
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RevenueSplitCalculatorTest {
    private fun calculator(bps: Int = 7_000): RevenueSplitCalculator =
        RevenueSplitCalculator(AppProperties(revenue = AppProperties.Revenue(authorShareBps = bps)))

    @Test
    fun `splits a 500 XAF sale 70 30`() {
        val split = calculator().split(500)
        assertEquals(350, split.authorXaf)
        assertEquals(150, split.platformXaf)
        assertEquals(500, split.totalXaf)
    }

    @Test
    fun `never creates or loses a franc when rounding`() {
        val split = calculator().split(333)
        assertEquals(233, split.authorXaf)
        assertEquals(100, split.platformXaf)
        assertEquals(333, split.totalXaf)
    }

    @Test
    fun `honours a different configured share`() {
        val split = calculator(8_000).split(450)
        assertEquals(360, split.authorXaf)
        assertEquals(90, split.platformXaf)
    }

    @Test
    fun `rejects non-positive amounts`() {
        assertFailsWith<IllegalArgumentException> { calculator().split(0) }
    }
}
