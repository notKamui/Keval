package com.notkamui.keval

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class UnaryOperatorPrecedenceTest {

    @Test
    fun defaultUnaryMinusStillBindsTighterThanPower() {
        assertEquals(4.0, "-2^2".keval())
        assertEquals(-4.0, "-(2^2)".keval())
        assertEquals(0.25, "2^-2".keval())
        assertEquals(-6.0, "-2*3".keval())
    }

    @Test
    fun defaultFactorialStillBindsTighterThanPower() {
        assertEquals(64.0, "2^3!".keval())
        assertEquals(8.0, "2!^3".keval())
        assertFailsWith<KevalInvalidArgumentException> { "-2!".keval() }
    }

    @Test
    fun explicitNullPrecedenceKeepsTightBinding() {
        val keval = kevalWithUnaryMinus(precedence = null)
        assertEquals(4.0, keval.eval("-2^2"))
        assertEquals(-6.0, keval.eval("-2*3"))
    }

    @Test
    fun prefixPrecedenceLetsPowerBindFirst() {
        val keval = kevalWithUnaryMinus(precedence = 4)
        assertEquals(-4.0, keval.eval("-2^2"))
        assertEquals(-4.0, keval.eval("-(2^2)"))
        assertEquals(4.0, keval.eval("(-2)^2"))
        assertEquals(-6.0, keval.eval("-2*3"))
        assertEquals(0.25, keval.eval("2^-2"))
        assertEquals(-0.125, keval.eval("-2^-3"))
        assertEquals(-3.0, keval.eval("-1-2"))
        assertEquals(-3.0, keval.eval("1+-2^2"))
    }

    @Test
    fun prefixPrecedenceAppliesToUnaryPlus() {
        val keval = Keval.create(KevalNumbers.real) {
            includeDefault()
            unaryOperator {
                symbol = '+'
                isPrefix = true
                precedence = 4
                implementation = { it }
            }
        }
        assertEquals(4.0, keval.eval("+2^2"))
        assertEquals(6.0, keval.eval("+2*3"))
    }

    @Test
    fun nestedPrefixUnaryOperatorsWithPrecedence() {
        val keval = kevalWithUnaryMinus(precedence = 4)
        assertEquals(4.0, keval.eval("--2^2"))
        assertEquals(-8.0, keval.eval("-2^3"))
    }

    @Test
    fun prefixPrecedenceStillLetsFactorialBindTightestByDefault() {
        val keval = kevalWithUnaryMinus(precedence = 4)
        assertEquals(-24.0, keval.eval("-4!"))
        assertEquals(-4.0, keval.eval("-2^2!"))
    }

    @Test
    fun postfixPrecedenceCompetesWithBinaryOperators() {
        val keval = Keval.create(KevalNumbers.real) {
            includeDefault()
            unaryOperator {
                symbol = '!'
                isPrefix = false
                precedence = 3
                implementation = { value ->
                    if (value < 0) throw KevalInvalidArgumentException("factorial of a negative number")
                    var result = 1.0
                    for (i in 2..value.toInt()) {
                        result *= i
                    }
                    result
                }
            }
        }
        // `*` is left-associative, so its right-hand side is parsed at precedence 4.
        // Factorial at precedence 3 therefore applies after the product: `2*3!` = `(2*3)!`.
        assertEquals(720.0, keval.eval("2*3!"))
        assertEquals(24.0, keval.eval("4!"))
        assertEquals(40320.0, keval.eval("2*4!"))
    }

    @Test
    fun postfixPrecedenceAboveMultiplicationBindsToTheRightOperand() {
        val keval = Keval.create(KevalNumbers.real) {
            includeDefault()
            unaryOperator {
                symbol = '!'
                isPrefix = false
                precedence = 4
                implementation = { value ->
                    var result = 1.0
                    for (i in 2..value.toInt()) {
                        result *= i
                    }
                    result
                }
            }
        }
        assertEquals(12.0, keval.eval("2*3!"))
        assertEquals(64.0, keval.eval("2^3!"))
    }

    @Test
    fun postfixHigherPrecedenceThanPowerStillBindsFirst() {
        val keval = Keval.create(KevalNumbers.real) {
            includeDefault()
            unaryOperator {
                symbol = '!'
                isPrefix = false
                precedence = 5
                implementation = { value ->
                    var result = 1.0
                    for (i in 2..value.toInt()) {
                        result *= i
                    }
                    result
                }
            }
        }
        assertEquals(64.0, keval.eval("2^3!"))
        assertEquals(8.0, keval.eval("2!^3"))
    }

    @Test
    fun postfixFormWinsOverBinaryFormOfTheSameSymbol() {
        val keval = Keval.create(KevalNumbers.real) {
            includeDefault()
            unaryOperator {
                symbol = '?'
                isPrefix = false
                precedence = 3
                implementation = { it + 1 }
            }
            binaryOperator {
                symbol = '?'
                precedence = 4
                isLeftAssociative = true
                implementation = { a, b -> a + b }
            }
        }
        // `^` parses its right-hand side at precedence 4, so postfix `?` at 3 does not bind there.
        // The postfix form still wins over binary `?`, so `2^3?` is `(2^3)?`.
        assertEquals(9.0, keval.eval("2^3?"))
    }

    @Test
    fun withUnaryOperatorAcceptsPrecedence() {
        val keval = Keval.create(KevalNumbers.real) { includeDefault() }
            .withUnaryOperator('-', true, 4) { -it }
        assertEquals(-4.0, keval.eval("-2^2"))
        assertEquals(-6.0, keval.eval("-2*3"))
    }

    @Test
    fun negativeUnaryPrecedenceIsRejected() {
        assertFailsWith<IllegalArgumentException> {
            Keval.create(KevalNumbers.real) {
                unaryOperator {
                    symbol = '-'
                    isPrefix = true
                    precedence = -1
                    implementation = { -it }
                }
            }
        }
    }

    private fun kevalWithUnaryMinus(precedence: Int?): Keval<Double> =
        Keval.create(KevalNumbers.real) {
            includeDefault()
            unaryOperator {
                symbol = '-'
                isPrefix = true
                this.precedence = precedence
                implementation = { -it }
            }
        }
}
