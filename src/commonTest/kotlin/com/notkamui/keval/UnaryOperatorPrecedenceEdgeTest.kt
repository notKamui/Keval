package com.notkamui.keval

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class UnaryOperatorPrecedenceEdgeTest {

    @Test
    fun whitespaceDoesNotChangeUnaryGrouping() {
        val setup = PrecedenceSetup(
            minus = UnaryPrecedence.Level(4),
            factorial = UnaryPrecedence.Level(4),
        )
        val keval = precedenceKeval(setup)
        keval.assertGrouped("- 2 ^ 2", "-(2^2)", setup)
        keval.assertGrouped("2 ^ - 3 !", "2^(-(3!))", setup)
        keval.assertGrouped("- 3 !", "-(3!)", setup)
        keval.assertGrouped("2 * 3 !", "2*(3!)", setup)
    }

    @Test
    fun parenthesesOverrideEveryUnaryTie() {
        val setup = PrecedenceSetup(
            minus = UnaryPrecedence.Level(4),
            factorial = UnaryPrecedence.Level(4),
        )
        val keval = precedenceKeval(setup)
        keval.assertValue("(-2)^2", 4.0, setup)
        keval.assertValue("-(2^2)", -4.0, setup)
        keval.assertValue("(2^3)!", 40320.0, setup)
        keval.assertValue("2^(3!)", 64.0, setup)
        keval.assertGrouped("(-3)!", "(-3)!", setup)
        keval.assertGrouped("(2^-3)!", "(2^(-3))!", setup)
        keval.assertGrouped("-(3!)", "-(3!)", setup)
    }

    @Test
    fun functionsConstantsAndVariablesKeepUnaryGrouping() {
        val setup = PrecedenceSetup(
            minus = UnaryPrecedence.Level(4),
            factorial = UnaryPrecedence.Level(4),
        )
        val keval = precedenceKeval(setup)
        keval.assertGrouped("sin(-2^2)", "sin(-(2^2))", setup, tolerance = 1e-12)
        keval.assertGrouped("-PI^2", "-(PI^2)", setup, tolerance = 1e-12)
        keval.assertGrouped(
            "-x^2",
            "-(x^2)",
            setup,
            bindings = mapOf("x" to 2.0),
        )
        keval.assertGrouped(
            "2^-x!",
            "2^(-(x!))",
            setup,
            bindings = mapOf("x" to 3.0),
        )
        keval.assertValue("abs(-2^2)", 4.0, setup)
    }

    @Test
    fun compiledExpressionsKeepUnaryGrouping() {
        val setup = PrecedenceSetup(
            minus = UnaryPrecedence.Level(4),
            factorial = UnaryPrecedence.Level(4),
        )
        val keval = precedenceKeval(setup)
        assertEquals(keval.eval("-(2^2)"), keval.compile("-2^2").eval())
        assertEquals(keval.eval("2^(-(3!))"), keval.compile("2^-3!").eval())
        assertEquals(keval.eval("(-2)+3"), keval.compile("-2+3").eval())
        assertEquals(-4.0, keval.compile("-x^2").eval(mapOf("x" to 2.0)))
    }

    @Test
    fun implicitMultiplicationKeepsUnaryGrouping() {
        val defaultKeval = precedenceKeval()
        defaultKeval.assertGrouped("-2(3)", "(-2)*3")
        defaultKeval.assertGrouped("2(-3)", "2*(-3)")
        defaultKeval.assertGrouped("(2)(-3)!", "2*((-3)!)")

        val finite = PrecedenceSetup(minus = UnaryPrecedence.Level(4))
        val finiteKeval = precedenceKeval(finite)
        finiteKeval.assertGrouped("-2(3)", "(-2)*3", finite)
        finiteKeval.assertGrouped("2*-3^2", "2*(-(3^2))", finite)
        finiteKeval.assertGrouped("-2(3)!", "(-2)*(3!)", finite)
        finiteKeval.assertValue("2*-3^2", -18.0, finite)
    }

    @Test
    fun rightAssociativePowerKeepsUnaryAndPostfixTies() {
        val setup = PrecedenceSetup(
            minus = UnaryPrecedence.Level(4),
            factorial = UnaryPrecedence.Level(4),
        )
        val keval = precedenceKeval(setup)
        keval.assertGrouped("2^3^2", "2^(3^2)", setup)
        keval.assertGrouped("-2^3^2", "-(2^(3^2))", setup)
        keval.assertGrouped("2^3!^2", "2^((3!)^2)", setup)
        keval.assertGrouped("2^-3!^2", "2^(-((3!)^2))", setup)
        keval.assertValue("2^3^2", 512.0, setup)
        keval.assertValue("-2^3^2", -512.0, setup)
    }

    @Test
    fun customBinaryPrecedenceUsesTheSameUnaryScale() {
        val setup = PrecedenceSetup(
            minus = UnaryPrecedence.Level(4),
            factorial = UnaryPrecedence.Level(4),
            extraBinary = ExtraBinary('#', 4, false) { a, b -> a + b },
        )
        val keval = precedenceKeval(setup)
        keval.assertGrouped("-2#3", "-(2#3)", setup)
        keval.assertGrouped("2#3!", "2#(3!)", setup)
        keval.assertGrouped("2#-3!", "2#(-(3!))", setup)
        keval.assertValue("-2#3", -5.0, setup)
        keval.assertValue("2#3!", 8.0, setup)
    }

    @Test
    fun leftAssociativeCustomBinaryAtMaxValueStaysLeftAssociative() {
        val keval = precedenceKeval(
            PrecedenceSetup(
                extraBinary = ExtraBinary('#', Int.MAX_VALUE, true) { a, b -> a - b },
            ),
        )
        keval.assertValue("8#3#2", 3.0)
        keval.assertGrouped("8#3#2", "(8#3)#2")
    }

    @Test
    fun rightAssociativeCustomBinaryAtMaxValueStaysRightAssociative() {
        val keval = precedenceKeval(
            PrecedenceSetup(
                extraBinary = ExtraBinary('#', Int.MAX_VALUE, false) { a, b -> a - b },
            ),
        )
        keval.assertValue("8#3#2", 7.0)
        keval.assertGrouped("8#3#2", "8#(3#2)")
    }

    @Test
    fun prefixAndPostfixAtMaxValueFollowTheSameTieRules() {
        val setup = PrecedenceSetup(
            minus = UnaryPrecedence.Level(Int.MAX_VALUE),
            factorial = UnaryPrecedence.Level(Int.MAX_VALUE),
            extraBinary = ExtraBinary('#', Int.MAX_VALUE, true) { a, b -> a * b },
        )
        val keval = precedenceKeval(setup)
        keval.assertGrouped("-2#3", "(-2)#3", setup)
        keval.assertGrouped("2#3!", "2#(3!)", setup)
        keval.assertGrouped("-3!", "-(3!)", setup)
        keval.assertValue("-2#3", -6.0, setup)
        keval.assertValue("2#3!", 12.0, setup)
        keval.assertValue("-3!", -6.0, setup)
    }

    @Test
    fun weakerPostfixAtMaxValueBinaryDoesNotBindOnTheRightHandSide() {
        val keval = precedenceKeval(
            PrecedenceSetup(
                extraBinary = ExtraBinary('#', Int.MAX_VALUE, false) { a, b -> a * b },
                extraPostfix = ExtraPostfix('?', UnaryPrecedence.Level(Int.MAX_VALUE - 1)) { it + 100 },
            ),
        )
        keval.assertValue("2#3?", 106.0)
        keval.assertGrouped("2#3?", "(2#3)?")
    }

    @Test
    fun bothOperatorPostfixWinsAfterAValueAndBlocksTheBinaryForm() {
        for (postfix in POSTFIX_LEVELS.filterNot { it is UnaryPrecedence.Default }) {
            val setup = PrecedenceSetup(
                question = postfix,
                bothQuestionBinaryPrecedence = 4,
            )
            val keval = precedenceKeval(setup)
            keval.assertValue("3?", 103.0, setup)
            keval.assertGrouped(
                "2^3?",
                documentedQuestionGrouping(UnaryPrecedence.Default, postfix, "2^3?"),
                setup,
            )
            assertFailsWith<KevalInvalidExpressionException> { keval.eval("3?4") }
        }
    }

    @Test
    fun chainedUnaryOperatorsStayStable() {
        val setup = PrecedenceSetup(
            minus = UnaryPrecedence.Level(4),
            plus = UnaryPrecedence.Level(4),
            factorial = UnaryPrecedence.Level(5),
        )
        val keval = precedenceKeval(setup)
        keval.assertGrouped("+-2^2", "+(-(2^2))", setup)
        keval.assertGrouped("-+2^2", "-(+(2^2))", setup)
        keval.assertGrouped("3!!", "(3!)!", setup)
        keval.assertGrouped("-3!!", "-((3!)!)", setup)
        keval.assertValue("3!!", 720.0, setup)
    }

    @Test
    fun zeroAndMaxFiniteLevelsAreAccepted() {
        val zero = PrecedenceSetup(
            minus = UnaryPrecedence.Level(0),
            factorial = UnaryPrecedence.Level(0),
        )
        precedenceKeval(zero).assertGrouped("-2+3!", "-((2+3)!)", zero)

        val max = PrecedenceSetup(
            minus = UnaryPrecedence.Level(Int.MAX_VALUE),
            factorial = UnaryPrecedence.Level(Int.MAX_VALUE),
        )
        val maxKeval = precedenceKeval(max)
        maxKeval.assertGrouped("-2^2", "(-2)^2", max)
        maxKeval.assertGrouped("2^3!", "2^(3!)", max)
        maxKeval.assertGrouped("-3!", "-(3!)", max)
        maxKeval.assertGrouped("2^-3!", "2^(-(3!))", max)
    }

    @Test
    fun unaryPrecedenceCanBeRegisteredThroughKevalResourcesAndBuilder() {
        val resources = kevalResources<Double> {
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
                implementation = ::testFactorial
            }
        }
        assertEquals(4, (resources.getValue("-") as KevalUnaryOperator<Double>).precedence)
        assertEquals(4, (resources.getValue("!") as KevalUnaryOperator<Double>).precedence)

        val built = Keval.create(KevalNumbers.real) {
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
                implementation = ::testFactorial
            }
        }
        built.assertValue("-2^2", -4.0)
        built.assertValue("2^-3!", 0.015625)
    }

    @Test
    fun omittedUnaryPrecedenceStaysNullInTheDsl() {
        val resources = kevalResources<Double> {
            unaryOperator {
                symbol = '-'
                isPrefix = true
                implementation = { -it }
            }
        }
        assertNull((resources.getValue("-") as KevalUnaryOperator<Double>).precedence)
    }

    @Test
    fun malformedUnaryExpressionsStillThrow() {
        val keval = precedenceKeval(
            PrecedenceSetup(
                minus = UnaryPrecedence.Level(4),
                factorial = UnaryPrecedence.Level(4),
            ),
        )
        assertFailsWith<KevalInvalidExpressionException> { keval.eval("-") }
        assertFailsWith<KevalInvalidExpressionException> { keval.eval("2^") }
        assertFailsWith<KevalInvalidExpressionException> { keval.eval("!") }
        assertFailsWith<KevalInvalidExpressionException> { keval.eval("2!") .let { keval.eval("2!^") } }
        assertFailsWith<KevalInvalidExpressionException> { keval.eval("--") }
        assertFailsWith<KevalInvalidExpressionException> { keval.eval("2^-") }
    }
}
