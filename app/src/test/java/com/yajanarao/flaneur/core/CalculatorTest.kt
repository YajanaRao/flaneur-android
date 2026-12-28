package com.yajanarao.flaneur.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CalculatorTest {

    @Test
    fun `evaluates percentage of expression`() {
        val result = Calculator.evaluate("18% of 2400")
        assertNotNull(result)
        assertEquals("432", result!!.formatted)
        assertEquals(432.0, result.value, 1e-6)
    }

    @Test
    fun `evaluates percentage off and additive percentages`() {
        assertEquals("1200", Calculator.evaluate("20% off 1500")?.formatted)
        assertEquals("2832", Calculator.evaluate("2400 + 18%")?.formatted)
        assertEquals("1968", Calculator.evaluate("2400 - 18%")?.formatted)
    }

    @Test
    fun `respects operator precedence and parentheses`() {
        assertEquals("14", Calculator.evaluate("2 + 3 * 4")?.formatted)
        assertEquals("20", Calculator.evaluate("(2 + 3) * 4")?.formatted)
        assertEquals("50", Calculator.evaluate("(120 + 80) / 4")?.formatted)
        assertEquals("2832", Calculator.evaluate("2400 * 1.18")?.formatted)
        assertEquals("10", Calculator.evaluate("((10 + 5) * 2) / 3")?.formatted)
    }

    @Test
    fun `handles unary signs, decimals, and unicode operators`() {
        assertEquals("7", Calculator.evaluate("-5 + 12")?.formatted)
        assertEquals("-30", Calculator.evaluate("-(10 + 5) * 2")?.formatted)
        assertEquals("0.3", Calculator.evaluate("0.1 + 0.2")?.formatted)
        assertEquals("48", Calculator.evaluate("12 × 4")?.formatted)
        assertEquals("25", Calculator.evaluate("100 ÷ 4")?.formatted)
    }

    @Test
    fun `rejects plain numbers without operators`() {
        assertNull(Calculator.evaluate("2400"))
        assertNull(Calculator.evaluate("42"))
        assertNull(Calculator.evaluate("3.14"))
    }

    @Test
    fun `returns null on invalid syntax or division by zero`() {
        assertNull(Calculator.evaluate(""))
        assertNull(Calculator.evaluate("   "))
        assertNull(Calculator.evaluate("10 / 0"))
        assertNull(Calculator.evaluate("2 +"))
        assertNull(Calculator.evaluate("(1 + 2"))
        assertNull(Calculator.evaluate("1 + 2)"))
        assertNull(Calculator.evaluate("hello + 1"))
        assertNull(Calculator.evaluate("18% of"))
    }
}
