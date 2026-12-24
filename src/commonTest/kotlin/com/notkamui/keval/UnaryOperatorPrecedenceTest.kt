package com.notkamui.keval

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class UnaryOperatorPrecedenceTest {

    @Test
    fun defaultUnaryMinusStillBindsTighterThanPower() {
        val keval = precedenceKeval()
        keval.assertGroupedAll(
            listOf(
                GroupingCase("-2^2", "(-2)^2"),
                GroupingCase("-(2^2)", "-(2^2)"),
                GroupingCase("2^-2", "2^(-2)"),
                GroupingCase("-2*3", "(-2)*3"),
                GroupingCase("-2-3", "(-2)-3"),
                GroupingCase("-2+3", "(-2)+3"),
                GroupingCase("2--3", "2-(-3)"),
                GroupingCase("-2(3)", "(-2)*3"),
                GroupingCase("sin(-2^2)", "sin((-2)^2)", tolerance = 1e-12),
            ),
        )
        keval.assertValue("-2^2", 4.0)
        keval.assertValue("-2+3", 1.0)
    }

    @Test
    fun defaultFactorialStillBindsTighterThanPower() {
        val keval = precedenceKeval()
        keval.assertGroupedAll(
            listOf(
                GroupingCase("2^3!", "2^(3!)"),
                GroupingCase("2!^3", "(2!)^3"),
                GroupingCase("2*3!", "2*(3!)"),
                GroupingCase("2!!", "(2!)!"),
                GroupingCase("-2!", "(-2)!"),
                GroupingCase("-4!", "(-4)!"),
                GroupingCase("2^-2!", "2^((-2)!)"),
                GroupingCase("-2^2!", "(-2)^(2!)"),
            ),
        )
        keval.assertValue("2^3!", 64.0)
        keval.assertValue("2*3!", 12.0)
    }

    @Test
    fun explicitNullPrecedenceKeepsTightBinding() {
        val setup = PrecedenceSetup(minus = UnaryPrecedence.Tightest)
        val keval = precedenceKeval(setup)
        keval.assertGrouped("-2^2", "(-2)^2", setup)
        keval.assertGrouped("-2*3", "(-2)*3", setup)
        keval.assertGrouped("-2+3", "(-2)+3", setup)
        keval.assertGrouped("-2!", "(-2)!", setup)
    }

    @Test
    fun unaryMinusAtPowerPrecedenceTiesWithPowerAndStillBeatsAddition() {
        val setup = PrecedenceSetup(minus = UnaryPrecedence.Level(4))
        val keval = precedenceKeval(setup)
        keval.assertGroupedAll(
            listOf(
                GroupingCase("-2^2", "-(2^2)"),
                GroupingCase("-(2^2)", "-(2^2)"),
                GroupingCase("(-2)^2", "(-2)^2"),
                GroupingCase("-2*3", "-(2*3)"),
                GroupingCase("2^-2", "2^(-2)"),
                GroupingCase("-2^-3", "-(2^(-3))"),
                GroupingCase("-1-2", "(-1)-2"),
                GroupingCase("1+-2^2", "1+(-(2^2))"),
                GroupingCase("-2+3", "(-2)+3"),
                GroupingCase("-2-3", "(-2)-3"),
                GroupingCase("2--3", "2-(-3)"),
                GroupingCase("2*-2^2", "2*(-(2^2))"),
                GroupingCase("-2^3^2", "-(2^(3^2))"),
                GroupingCase("-2(3)", "(-2)*3"),
                GroupingCase("sin(-2^2)", "sin(-(2^2))", tolerance = 1e-12),
            ),
            setup,
        )
        keval.assertValue("-2^2", -4.0, setup)
        keval.assertValue("-2+3", 1.0, setup)
    }

    @Test
    fun prefixUnaryTighterThanPowerKeepsTheDefaultGrouping() {
        val setup = PrecedenceSetup(minus = UnaryPrecedence.Level(5))
        val keval = precedenceKeval(setup)
        keval.assertGrouped("-2^2", "(-2)^2", setup)
        keval.assertGrouped("-2+3", "(-2)+3", setup)
        keval.assertGrouped("-2*3", "(-2)*3", setup)
    }

    @Test
    fun prefixPrecedenceAppliesToUnaryPlus() {
        val setup = PrecedenceSetup(plus = UnaryPrecedence.Level(4))
        val keval = precedenceKeval(setup)
        keval.assertGrouped("+2^2", "+(2^2)", setup)
        keval.assertGrouped("+2*3", "+(2*3)", setup)
        keval.assertGrouped("+2+3", "(+2)+3", setup)
        keval.assertValue("+2^2", 4.0, setup)
        keval.assertValue("+2+3", 5.0, setup)
    }

    @Test
    fun nestedPrefixUnaryOperatorsWithPrecedence() {
        val setup = PrecedenceSetup(minus = UnaryPrecedence.Level(4))
        val keval = precedenceKeval(setup)
        keval.assertGrouped("--2^2", "--(2^2)", setup)
        keval.assertGrouped("-2^3", "-(2^3)", setup)
        keval.assertValue("--2", 2.0, setup)
        keval.assertValue("--2^2", 4.0, setup)
    }

    @Test
    fun prefixPrecedenceLetsDefaultFactorialBindFirst() {
        val setup = PrecedenceSetup(minus = UnaryPrecedence.Level(4))
        val keval = precedenceKeval(setup)
        keval.assertGrouped("-2!", "-(2!)", setup)
        keval.assertGrouped("-4!", "-(4!)", setup)
        keval.assertGrouped("2^-2!", "2^(-(2!))", setup)
        keval.assertGrouped("-2^2!", "-(2^(2!))", setup)
        keval.assertValue("-2!", -2.0, setup)
        keval.assertValue("2^-2!", 0.25, setup)
    }

    @Test
    fun prefixUnaryAtAdditionPrecedenceTiesWithAddition() {
        val setup = PrecedenceSetup(minus = UnaryPrecedence.Level(2))
        val keval = precedenceKeval(setup)
        keval.assertGrouped("-2+3", "-(2+3)", setup)
        keval.assertGrouped("-2-3", "-(2-3)", setup)
        keval.assertGrouped("-2^2", "-(2^2)", setup)
        keval.assertGrouped("-2*3", "-(2*3)", setup)
        keval.assertValue("-2+3", -5.0, setup)
        keval.assertValue("-2-3", 1.0, setup)
    }

    @Test
    fun prefixUnaryAtMultiplicationPrecedenceTiesWithMultiplication() {
        val setup = PrecedenceSetup(minus = UnaryPrecedence.Level(3))
        val keval = precedenceKeval(setup)
        keval.assertGrouped("-2^2", "-(2^2)", setup)
        keval.assertGrouped("-2*3", "-(2*3)", setup)
        keval.assertGrouped("-2+3", "(-2)+3", setup)
    }

    @Test
    fun zeroUnaryPrecedenceIsAcceptedAndLoosestForPrefix() {
        val setup = PrecedenceSetup(minus = UnaryPrecedence.Level(0))
        val keval = precedenceKeval(setup)
        keval.assertGrouped("-2+3", "-(2+3)", setup)
        keval.assertGrouped("-2^2", "-(2^2)", setup)
        keval.assertGrouped("1+-2", "1+(-2)", setup)
        keval.assertValue("1+-2", -1.0, setup)
    }

    @Test
    fun postfixEqualToMultiplicationBindsToTheAdjacentOperand() {
        val setup = PrecedenceSetup(factorial = UnaryPrecedence.Level(3))
        val keval = precedenceKeval(setup)
        keval.assertGroupedAll(
            listOf(
                GroupingCase("2*3!", "2*(3!)"),
                GroupingCase("8/2!", "8/(2!)"),
                GroupingCase("5%3!", "5%(3!)"),
                GroupingCase("2^3!", "(2^3)!"),
                GroupingCase("2+3!", "2+(3!)"),
                GroupingCase("2!*3", "(2!)*3"),
                GroupingCase("4!", "4!"),
                GroupingCase("2*4!", "2*(4!)"),
                GroupingCase("2!!", "(2!)!"),
            ),
            setup,
        )
        keval.assertValue("2*3!", 12.0, setup)
        keval.assertValue("2^3!", 40320.0, setup)
    }

    @Test
    fun postfixEqualToPowerBindsToTheAdjacentOperand() {
        val setup = PrecedenceSetup(factorial = UnaryPrecedence.Level(4))
        val keval = precedenceKeval(setup)
        keval.assertGrouped("2*3!", "2*(3!)", setup)
        keval.assertGrouped("8/2!", "8/(2!)", setup)
        keval.assertGrouped("2^3!", "2^(3!)", setup)
        keval.assertGrouped("2!^3", "(2!)^3", setup)
        keval.assertValue("2^3!", 64.0, setup)
    }

    @Test
    fun postfixStrictlyAbovePowerBindsFirst() {
        val setup = PrecedenceSetup(factorial = UnaryPrecedence.Level(5))
        val keval = precedenceKeval(setup)
        keval.assertGrouped("2^3!", "2^(3!)", setup)
        keval.assertGrouped("2!^3", "(2!)^3", setup)
        keval.assertGrouped("2*3!", "2*(3!)", setup)
    }

    @Test
    fun postfixZeroPrecedenceAppliesOnlyWhenNoBinaryCompetes() {
        val setup = PrecedenceSetup(factorial = UnaryPrecedence.Level(0))
        val keval = precedenceKeval(setup)
        keval.assertGrouped("4!", "4!", setup)
        keval.assertGrouped("2+3!", "(2+3)!", setup)
        keval.assertGrouped("2*3!", "(2*3)!", setup)
        keval.assertValue("2+3!", 120.0, setup)
        keval.assertValue("2*3!", 720.0, setup)
    }

    @Test
    fun postfixNullPrecedenceStillBindsTightestAfterRedefinition() {
        val setup = PrecedenceSetup(factorial = UnaryPrecedence.Tightest)
        val keval = precedenceKeval(setup)
        keval.assertGrouped("2*3!", "2*(3!)", setup)
        keval.assertGrouped("2^3!", "2^(3!)", setup)
        keval.assertGrouped("2!^3", "(2!)^3", setup)
    }

    @Test
    fun prefixUnaryKeepsPostfixBoundToItsOwnOperand() {
        val tied = PrecedenceSetup(
            minus = UnaryPrecedence.Level(4),
            factorial = UnaryPrecedence.Level(4),
        )
        val tiedKeval = precedenceKeval(tied)
        tiedKeval.assertGrouped("2^3!", "2^(3!)", tied)
        tiedKeval.assertGrouped("-3!", "-(3!)", tied)
        tiedKeval.assertGrouped("2^-3", "2^(-3)", tied)
        tiedKeval.assertGrouped("2^-3!", "2^(-(3!))", tied)
        tiedKeval.assertGrouped("-2^3!", "-(2^(3!))", tied)
        tiedKeval.assertValue("2^-3!", 0.015625, tied)

        val factorialWins = PrecedenceSetup(
            minus = UnaryPrecedence.Level(4),
            factorial = UnaryPrecedence.Level(5),
        )
        val factorialWinsKeval = precedenceKeval(factorialWins)
        factorialWinsKeval.assertGrouped("2^3!", "2^(3!)", factorialWins)
        factorialWinsKeval.assertGrouped("2^-3!", "2^(-(3!))", factorialWins)
        factorialWinsKeval.assertGrouped("-3!", "-(3!)", factorialWins)
        factorialWinsKeval.assertGrouped("-2^3!", "-(2^(3!))", factorialWins)
    }

    @Test
    fun tighterPrefixAndFinitePostfixCompeteOnTheSharedScale() {
        val setup = PrecedenceSetup(
            minus = UnaryPrecedence.Level(4),
            factorial = UnaryPrecedence.Level(3),
        )
        val keval = precedenceKeval(setup)
        keval.assertGrouped("-4!", "(-4)!", setup)
        keval.assertGrouped("-2^2", "-(2^2)", setup)
        keval.assertGrouped("2^3!", "(2^3)!", setup)
        keval.assertGrouped("2^-3!", "(2^(-3))!", setup)
    }

    @Test
    fun tighterPrefixThanPostfixKeepsFactorialOutsideTheMinus() {
        val setup = PrecedenceSetup(
            minus = UnaryPrecedence.Level(5),
            factorial = UnaryPrecedence.Level(4),
        )
        val keval = precedenceKeval(setup)
        keval.assertGrouped("-3!", "(-3)!", setup)
        keval.assertGrouped("2^3!", "2^(3!)", setup)
        keval.assertGrouped("2^-3!", "2^((-3)!)", setup)
    }

    @Test
    fun defaultMinusKeepsFinitePostfixOnTheUnaryResult() {
        val postfixAtThree = PrecedenceSetup(question = UnaryPrecedence.Level(3))
        val kevalAtThree = precedenceKeval(postfixAtThree)
        kevalAtThree.assertGrouped("-3?", "(-3)?", postfixAtThree)
        kevalAtThree.assertGrouped("2^-3?", "(2^(-3))?", postfixAtThree)
        kevalAtThree.assertGrouped("2*-3?", "2*((-3)?)", postfixAtThree)

        val postfixAtFour = PrecedenceSetup(question = UnaryPrecedence.Level(4))
        val kevalAtFour = precedenceKeval(postfixAtFour)
        kevalAtFour.assertGrouped("-3?", "(-3)?", postfixAtFour)
        kevalAtFour.assertGrouped("2^-3?", "2^((-3)?)", postfixAtFour)
        kevalAtFour.assertGrouped("2^3?", "2^(3?)", postfixAtFour)

        val factorialAtFour = PrecedenceSetup(factorial = UnaryPrecedence.Level(4))
        val factorialKeval = precedenceKeval(factorialAtFour)
        factorialKeval.assertGrouped("-3!", "(-3)!", factorialAtFour)
        factorialKeval.assertGrouped("2^-3!", "2^((-3)!)", factorialAtFour)
        factorialKeval.assertGrouped("2^3!", "2^(3!)", factorialAtFour)
    }

    @Test
    fun finiteMinusAndWeakerPostfixKeepTheUnaryGroupingOnAPower() {
        val setup = PrecedenceSetup(
            minus = UnaryPrecedence.Level(4),
            question = UnaryPrecedence.Level(3),
        )
        val keval = precedenceKeval(setup)
        keval.assertGrouped("-3?", "(-3)?", setup)
        keval.assertGrouped("2^-3?", "(2^(-3))?", setup)
        keval.assertGrouped("2*-3?", "2*((-3)?)", setup)
    }

    @Test
    fun finiteMinusAndEqualPostfixBindPostfixInsideThePrefix() {
        val setup = PrecedenceSetup(
            minus = UnaryPrecedence.Level(4),
            question = UnaryPrecedence.Level(4),
        )
        val keval = precedenceKeval(setup)
        keval.assertGrouped("-3?", "-(3?)", setup)
        keval.assertGrouped("2^-3?", "2^(-(3?))", setup)
        keval.assertValue("-3?", -103.0, setup)
    }

    @Test
    fun postfixFormWinsOverBinaryFormOfTheSameSymbol() {
        val setup = PrecedenceSetup(
            question = UnaryPrecedence.Level(3),
            bothQuestionBinaryPrecedence = 4,
        )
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
        keval.assertGrouped("2^3?", "(2^3)?", setup)
        keval.assertValue("3?", 4.0, setup)
        assertFailsWith<KevalInvalidExpressionException> { keval.eval("3?4") }
        assertFailsWith<KevalInvalidExpressionException> { keval.eval("2^3?1") }
    }

    @Test
    fun maxValuePrecedenceDoesNotOverflowThePostfixFloor() {
        val equal = precedenceKeval(
            PrecedenceSetup(
                extraBinary = ExtraBinary('#', Int.MAX_VALUE, true) { a, b -> a * b },
                extraPostfix = ExtraPostfix('?', UnaryPrecedence.Level(Int.MAX_VALUE)) { it + 100 },
            ),
        )
        equal.assertValue("2#3?", 206.0)
        equal.assertValue("2#3#4", 24.0)

        val weakerPostfix = precedenceKeval(
            PrecedenceSetup(
                extraBinary = ExtraBinary('#', Int.MAX_VALUE, true) { a, b -> a * b },
                extraPostfix = ExtraPostfix('?', UnaryPrecedence.Level(Int.MAX_VALUE - 1)) { it + 100 },
            ),
        )
        weakerPostfix.assertValue("2#3?", 106.0)
    }

    @Test
    fun withUnaryOperatorAcceptsPrecedence() {
        val keval = Keval.create(KevalNumbers.real) { includeDefault() }
            .withUnaryOperator('-', true, 4) { -it }
        keval.assertValue("-2^2", -4.0)
        keval.assertValue("-2+3", 1.0)
        keval.assertValue("-2*3", -6.0)
    }

    @Test
    fun withUnaryOperatorAcceptsPostfixPrecedence() {
        val keval = Keval.create(KevalNumbers.real) { includeDefault() }
            .withUnaryOperator('!', false, 4, ::testFactorial)
        keval.assertValue("2^3!", 64.0)
        keval.assertValue("2*3!", 12.0)
    }

    @Test
    fun threeArgumentWithUnaryOperatorKeepsTightBinding() {
        val keval = Keval.create(KevalNumbers.real) { includeDefault() }
            .withUnaryOperator('-', true) { -it }
        keval.assertValue("-2^2", 4.0)
        keval.assertValue("-2+3", 1.0)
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
        assertFailsWith<IllegalArgumentException> {
            Keval.create(KevalNumbers.real) {
                unaryOperator {
                    symbol = '!'
                    isPrefix = false
                    precedence = -1
                    implementation = ::testFactorial
                }
            }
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
}
