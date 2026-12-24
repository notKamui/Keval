package com.notkamui.keval

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class UnaryOperatorJvmConstructorTest {

    @Test
    fun unaryOperatorKeepsTheHistoricalJvmConstructor() {
        val constructor = KevalResourcesBuilder.UnaryOperator::class.java.getConstructor(
            Char::class.javaObjectType,
            Boolean::class.javaObjectType,
            Function1::class.java,
        )
        assertNotNull(constructor)
        val operator = constructor.newInstance('-', true, { value: Double -> -value })
        assertNull(operator.precedence)
        assertEquals('-', operator.symbol)
        assertEquals(true, operator.isPrefix)
    }

    @Test
    @Suppress("DEPRECATION")
    fun unaryOperatorBuilderKeepsTheHistoricalJvmConstructor() {
        val constructor = KevalBuilder.UnaryOperatorBuilder::class.java.getConstructor(
            Char::class.javaObjectType,
            Boolean::class.javaObjectType,
            Function1::class.java,
        )
        assertNotNull(constructor)
        val operator = constructor.newInstance('-', true, { value: Double -> -value })
        assertNull(operator.precedence)
        assertEquals('-', operator.symbol)
        assertEquals(true, operator.isPrefix)
    }
}
