package com.notkamui.keval

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class UnaryOperatorPrecedenceTest {

    @Test
    fun defaultUnaryMinusStillBindsTighterThanPower() {
        assertEquals(4.0, "-2^2".keval())
        assertEquals(-4.0, "-(2^2)".keval())
        assertEquals(0.25, "2^-2".keval())
        assertEquals(-6.0, "-2*3".keval())
        assertEquals(-5.0, "-2-3".keval())
        assertEquals(1.0, "-2+3".keval())
        assertEquals(5.0, "2--3".keval())
        assertEquals(-6.0, "-2(3)".keval())
        assertEquals(-0.7568024953079282, "sin(-2^2)".keval(), absoluteTolerance = 1e-12)
    }

    @Test
    fun defaultFactorialStillBindsTighterThanPower() {
        assertEquals(64.0, "2^3!".keval())
        assertEquals(8.0, "2!^3".keval())
        assertEquals(12.0, "2*3!".keval())
        assertEquals(2.0, "2!!".keval())
        assertFailsWith<KevalInvalidArgumentException> { "-2!".keval() }
        assertFailsWith<KevalInvalidArgumentException> { "-4!".keval() }
        assertFailsWith<KevalInvalidArgumentException> { "2^-2!".keval() }
        assertEquals(4.0, "-2^2!".keval())
    }

    @Test
    fun explicitNullPrecedenceKeepsTightBinding() {
        val keval = kevalWithUnaryMinus(precedence = null)
        assertEquals(4.0, keval.eval("-2^2"))
        assertEquals(-6.0, keval.eval("-2*3"))
        assertEquals(1.0, keval.eval("-2+3"))
        assertFailsWith<KevalInvalidArgumentException> { keval.eval("-2!") }
    }

    @Test
    fun unaryMinusAtPowerPrecedenceTiesWithPowerAndStillBeatsAddition() {
        val keval = kevalWithUnaryMinus(precedence = 4)
        assertEquals(-4.0, keval.eval("-2^2"))
        assertEquals(-4.0, keval.eval("-(2^2)"))
        assertEquals(4.0, keval.eval("(-2)^2"))
        assertEquals(-6.0, keval.eval("-2*3"))
        assertEquals(0.25, keval.eval("2^-2"))
        assertEquals(-0.125, keval.eval("-2^-3"))
        assertEquals(-3.0, keval.eval("-1-2"))
        assertEquals(-3.0, keval.eval("1+-2^2"))
        assertEquals(1.0, keval.eval("-2+3"))
        assertEquals(-5.0, keval.eval("-2-3"))
        assertEquals(5.0, keval.eval("2--3"))
        assertEquals(-8.0, keval.eval("2*-2^2"))
        assertEquals(-512.0, keval.eval("-2^3^2"))
        assertEquals(-6.0, keval.eval("-2(3)"))
        assertEquals(0.7568024953079282, keval.eval("sin(-2^2)"), absoluteTolerance = 1e-12)
    }

    @Test
    fun prefixUnaryTighterThanPowerKeepsTheDefaultGrouping() {
        val keval = kevalWithUnaryMinus(precedence = 5)
        assertEquals(4.0, keval.eval("-2^2")) // (-2)^2
        assertEquals(1.0, keval.eval("-2+3")) // (-2)+3
        assertEquals(-6.0, keval.eval("-2*3"))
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
        assertEquals(5.0, keval.eval("+2+3"))
    }

    @Test
    fun nestedPrefixUnaryOperatorsWithPrecedence() {
        val keval = kevalWithUnaryMinus(precedence = 4)
        assertEquals(4.0, keval.eval("--2^2"))
        assertEquals(-8.0, keval.eval("-2^3"))
        assertEquals(2.0, keval.eval("--2"))
    }

    @Test
    fun prefixPrecedenceLetsDefaultFactorialBindFirst() {
        val keval = kevalWithUnaryMinus(precedence = 4)
        assertEquals(-2.0, keval.eval("-2!"))
        assertEquals(-24.0, keval.eval("-4!"))
        assertEquals(0.25, keval.eval("2^-2!"))
        assertEquals(-4.0, keval.eval("-2^2!"))
    }

    @Test
    fun prefixUnaryAtAdditionPrecedenceTiesWithAddition() {
        val keval = kevalWithUnaryMinus(precedence = 2)
        assertEquals(-5.0, keval.eval("-2+3"))
        assertEquals(1.0, keval.eval("-2-3"))
        assertEquals(-4.0, keval.eval("-2^2"))
        assertEquals(-6.0, keval.eval("-2*3"))
    }

    @Test
    fun prefixUnaryAtMultiplicationPrecedenceTiesWithMultiplication() {
        val keval = kevalWithUnaryMinus(precedence = 3)
        assertEquals(-4.0, keval.eval("-2^2"))
        assertEquals(-6.0, keval.eval("-2*3"))
        assertEquals(1.0, keval.eval("-2+3"))
    }

    @Test
    fun zeroUnaryPrecedenceIsAcceptedAndLoosestForPrefix() {
        val keval = kevalWithUnaryMinus(precedence = 0)
        assertEquals(-5.0, keval.eval("-2+3"))
        assertEquals(-4.0, keval.eval("-2^2"))
        assertEquals(-1.0, keval.eval("1+-2"))
    }

    @Test
    fun postfixEqualToMultiplicationBindsToTheAdjacentOperand() {
        val keval = kevalWithFactorial(precedence = 3)
        assertEquals(12.0, keval.eval("2*3!")) // 2*(3!)
        assertEquals(4.0, keval.eval("8/2!")) // 8/(2!)
        assertEquals(5.0, keval.eval("5%3!")) // 5%(3!)
        assertEquals(40320.0, keval.eval("2^3!")) // (2^3)!
        assertEquals(8.0, keval.eval("2+3!")) // 2+(3!)
        assertEquals(6.0, keval.eval("2!*3")) // (2!)*3
        assertEquals(24.0, keval.eval("4!"))
        assertEquals(48.0, keval.eval("2*4!")) // 2*(4!)
        assertEquals(2.0, keval.eval("2!!"))
    }

    @Test
    fun postfixEqualToPowerBindsToTheAdjacentOperand() {
        val keval = kevalWithFactorial(precedence = 4)
        assertEquals(12.0, keval.eval("2*3!")) // 2*(3!)
        assertEquals(4.0, keval.eval("8/2!")) // 8/(2!)
        assertEquals(64.0, keval.eval("2^3!")) // 2^(3!)
        assertEquals(8.0, keval.eval("2!^3")) // (2!)^3
    }

    @Test
    fun postfixStrictlyAbovePowerBindsFirst() {
        val keval = kevalWithFactorial(precedence = 5)
        assertEquals(64.0, keval.eval("2^3!"))
        assertEquals(8.0, keval.eval("2!^3"))
        assertEquals(12.0, keval.eval("2*3!"))
    }

    @Test
    fun postfixZeroPrecedenceAppliesOnlyWhenNoBinaryCompetes() {
        val keval = kevalWithFactorial(precedence = 0)
        assertEquals(24.0, keval.eval("4!"))
        assertEquals(120.0, keval.eval("2+3!")) // (2+3)!
        assertEquals(720.0, keval.eval("2*3!")) // (2*3)!
    }

    @Test
    fun postfixNullPrecedenceStillBindsTightestAfterRedefinition() {
        val keval = kevalWithFactorial(precedence = null)
        assertEquals(12.0, keval.eval("2*3!"))
        assertEquals(64.0, keval.eval("2^3!"))
        assertEquals(8.0, keval.eval("2!^3"))
    }

    @Test
    fun prefixUnaryKeepsPostfixBoundToItsOwnOperand() {
        val tied = Keval.create(KevalNumbers.real) {
            includeDefault()
            unaryOperator {
                symbol = '-'
                isPrefix = true
                precedence = 4
                implementation = { -it }
            }
            unaryOperator {
                symbol = '!'
                isPrefix = false
                precedence = 4
                implementation = ::factorial
            }
        }
        assertEquals(64.0, tied.eval("2^3!")) // 2^(3!)
        assertEquals(-6.0, tied.eval("-3!")) // -(3!)
        assertEquals(0.125, tied.eval("2^-3"))
        assertEquals(0.015625, tied.eval("2^-3!")) // 2^(-(3!))
        assertEquals(-64.0, tied.eval("-2^3!")) // -(2^(3!))

        val factorialWins = Keval.create(KevalNumbers.real) {
            includeDefault()
            unaryOperator {
                symbol = '-'
                isPrefix = true
                precedence = 4
                implementation = { -it }
            }
            unaryOperator {
                symbol = '!'
                isPrefix = false
                precedence = 5
                implementation = ::factorial
            }
        }
        assertEquals(64.0, factorialWins.eval("2^3!"))
        assertEquals(0.015625, factorialWins.eval("2^-3!"))
        assertEquals(-6.0, factorialWins.eval("-3!"))
        assertEquals(-64.0, factorialWins.eval("-2^3!"))
    }

    @Test
    fun tighterPrefixAndFinitePostfixCompeteOnTheSharedScale() {
        val keval = Keval.create(KevalNumbers.real) {
            includeDefault()
            unaryOperator {
                symbol = '-'
                isPrefix = true
                precedence = 4
                implementation = { -it }
            }
            unaryOperator {
                symbol = '!'
                isPrefix = false
                precedence = 3
                implementation = ::factorial
            }
        }
        assertFailsWith<KevalInvalidArgumentException> { keval.eval("-4!") } // (-4)!
        assertEquals(-4.0, keval.eval("-2^2"))
        assertEquals(40320.0, keval.eval("2^3!")) // (2^3)!
        assertFailsWith<KevalInvalidArgumentException> { keval.eval("2^-3!") } // (2^-3)!
    }

    @Test
    fun tighterPrefixThanPostfixKeepsFactorialOutsideTheMinus() {
        val keval = Keval.create(KevalNumbers.real) {
            includeDefault()
            unaryOperator {
                symbol = '-'
                isPrefix = true
                precedence = 5
                implementation = { -it }
            }
            unaryOperator {
                symbol = '!'
                isPrefix = false
                precedence = 4
                implementation = ::factorial
            }
        }
        assertFailsWith<KevalInvalidArgumentException> { keval.eval("-3!") } // (-3)!
        assertEquals(64.0, keval.eval("2^3!")) // 2^(3!)
        assertFailsWith<KevalInvalidArgumentException> { keval.eval("2^-3!") } // 2^((-3)!)
    }

    @Test
    fun defaultMinusKeepsFinitePostfixOnTheUnaryResult() {
        val postfixAtThree = kevalWithPostfixIncrement(precedence = 3)
        assertEquals(97.0, postfixAtThree.eval("-3?")) // (-3)?
        assertEquals(100.125, postfixAtThree.eval("2^-3?")) // (2^-3)?
        assertEquals(194.0, postfixAtThree.eval("2*-3?")) // 2*((-3)?)

        val postfixAtFour = kevalWithPostfixIncrement(precedence = 4)
        assertEquals(97.0, postfixAtFour.eval("-3?")) // (-3)?
        assertEquals(1.5845632502852868E29, postfixAtFour.eval("2^-3?")) // 2^((-3)?)
        assertEquals(1.0141204801825835E31, postfixAtFour.eval("2^3?")) // 2^(3?)

        val defaultMinusFactorialAtFour = kevalWithFactorial(precedence = 4)
        assertFailsWith<KevalInvalidArgumentException> { defaultMinusFactorialAtFour.eval("-3!") }
        assertFailsWith<KevalInvalidArgumentException> { defaultMinusFactorialAtFour.eval("2^-3!") }
        assertEquals(64.0, defaultMinusFactorialAtFour.eval("2^3!"))
    }

    @Test
    fun finiteMinusAndWeakerPostfixKeepTheUnaryGroupingOnAPower() {
        val keval = Keval.create(KevalNumbers.real) {
            includeDefault()
            unaryOperator {
                symbol = '-'
                isPrefix = true
                precedence = 4
                implementation = { -it }
            }
            unaryOperator {
                symbol = '?'
                isPrefix = false
                precedence = 3
                implementation = { it + 100 }
            }
        }
        assertEquals(97.0, keval.eval("-3?")) // (-3)?
        assertEquals(100.125, keval.eval("2^-3?")) // (2^-3)?
        assertEquals(194.0, keval.eval("2*-3?")) // 2*((-3)?)
    }

    @Test
    fun finiteMinusAndEqualPostfixBindPostfixInsideThePrefix() {
        val keval = Keval.create(KevalNumbers.real) {
            includeDefault()
            unaryOperator {
                symbol = '-'
                isPrefix = true
                precedence = 4
                implementation = { -it }
            }
            unaryOperator {
                symbol = '?'
                isPrefix = false
                precedence = 4
                implementation = { it + 100 }
            }
        }
        assertEquals(-103.0, keval.eval("-3?")) // -(3?)
        assertEquals(9.860761315262648E-32, keval.eval("2^-3?"), absoluteTolerance = 1e-40) // 2^(-(3?))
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
        // Postfix `?` at 3 loses to `^` at 4, then applies to the power: (2^3)?
        assertEquals(9.0, keval.eval("2^3?"))
        assertEquals(4.0, keval.eval("3?"))
        assertFailsWith<KevalInvalidExpressionException> { keval.eval("3?4") }
        assertFailsWith<KevalInvalidExpressionException> { keval.eval("2^3?1") }
    }

    @Test
    fun maxValuePrecedenceDoesNotOverflowThePostfixFloor() {
        val equal = Keval.create(KevalNumbers.real) {
            includeDefault()
            binaryOperator {
                symbol = '#'
                precedence = Int.MAX_VALUE
                isLeftAssociative = true
                implementation = { a, b -> a * b }
            }
            unaryOperator {
                symbol = '?'
                isPrefix = false
                precedence = Int.MAX_VALUE
                implementation = { it + 100 }
            }
        }
        assertEquals(206.0, equal.eval("2#3?")) // 2#(3?)
        assertEquals(24.0, equal.eval("2#3#4")) // (2#3)#4

        val weakerPostfix = Keval.create(KevalNumbers.real) {
            includeDefault()
            binaryOperator {
                symbol = '#'
                precedence = Int.MAX_VALUE
                isLeftAssociative = true
                implementation = { a, b -> a * b }
            }
            unaryOperator {
                symbol = '?'
                isPrefix = false
                precedence = Int.MAX_VALUE - 1
                implementation = { it + 100 }
            }
        }
        assertEquals(106.0, weakerPostfix.eval("2#3?")) // (2#3)?
    }

    @Test
    fun withUnaryOperatorAcceptsPrecedence() {
        val keval = Keval.create(KevalNumbers.real) { includeDefault() }
            .withUnaryOperator('-', true, 4) { -it }
        assertEquals(-4.0, keval.eval("-2^2"))
        assertEquals(1.0, keval.eval("-2+3"))
        assertEquals(-6.0, keval.eval("-2*3"))
    }

    @Test
    fun withUnaryOperatorAcceptsPostfixPrecedence() {
        val keval = Keval.create(KevalNumbers.real) { includeDefault() }
            .withUnaryOperator('!', false, 4, ::factorial)
        assertEquals(64.0, keval.eval("2^3!"))
        assertEquals(12.0, keval.eval("2*3!"))
    }

    @Test
    fun threeArgumentWithUnaryOperatorKeepsTightBinding() {
        val keval = Keval.create(KevalNumbers.real) { includeDefault() }
            .withUnaryOperator('-', true) { -it }
        assertEquals(4.0, keval.eval("-2^2"))
        assertEquals(1.0, keval.eval("-2+3"))
    }

    @Test
    fun kevalResourcesAcceptsUnaryPrecedence() {
        val resources = kevalResources<Double> {
            unaryOperator {
                symbol = '-'
                isPrefix = true
                precedence = 4
                implementation = { -it }
            }
        }
        assertEquals(4, (resources.getValue("-") as KevalUnaryOperator<Double>).precedence)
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
        assertFailsWith<IllegalArgumentException> {
            Keval.create(KevalNumbers.real) { includeDefault() }
                .withUnaryOperator('-', true, -1) { -it }
        }
    }

    @Test
    fun mismatchedParenthesesStillThrow() {
        val extraClosing = assertFailsWith<KevalInvalidExpressionException> { "(3+1)) - 2".keval() }
        assertTrue(extraClosing.message!!.contains("unexpected closing parenthesis"))
        assertFailsWith<KevalInvalidExpressionException> { "(1+2".keval() }
        assertFailsWith<KevalInvalidExpressionException> { "1+2)".keval() }
        assertFailsWith<KevalInvalidExpressionException> { "((2)".keval() }
        assertFailsWith<KevalInvalidExpressionException> { "(() )".keval() }
        assertFailsWith<KevalInvalidExpressionException> { "(())".keval() }
        assertFailsWith<KevalInvalidExpressionException> { ")2".keval() }
        assertFailsWith<KevalInvalidExpressionException> { "()".keval() }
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

    private fun kevalWithFactorial(precedence: Int?): Keval<Double> =
        Keval.create(KevalNumbers.real) {
            includeDefault()
            unaryOperator {
                symbol = '!'
                isPrefix = false
                this.precedence = precedence
                implementation = ::factorial
            }
        }

    private fun kevalWithPostfixIncrement(precedence: Int): Keval<Double> =
        Keval.create(KevalNumbers.real) {
            includeDefault()
            unaryOperator {
                symbol = '?'
                isPrefix = false
                this.precedence = precedence
                implementation = { it + 100 }
            }
        }
}

private fun factorial(value: Double): Double {
    if (value < 0) throw KevalInvalidArgumentException("factorial of a negative number")
    if (value % 1.0 != 0.0) throw KevalInvalidArgumentException("factorial of a non-integer")
    var result = 1.0
    for (i in 2..value.toInt()) {
        result *= i
    }
    return result
}
