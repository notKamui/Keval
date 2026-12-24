package com.notkamui.keval

import kotlin.test.Test

class UnaryOperatorPrecedenceMatrixTest {

    @Test
    fun prefixLevelsMatchDocumentedBinaryGrouping() {
        for (minus in PREFIX_LEVELS) {
            val setup = PrecedenceSetup(minus = minus)
            val keval = precedenceKeval(setup)
            keval.assertGroupedAll(
                listOf(
                    GroupingCase("-2^2", documentedMinusPower(minus)),
                    GroupingCase("-2+3", documentedMinusPlus(minus)),
                    GroupingCase("-2*3", documentedMinusTimes(minus)),
                    GroupingCase("-2-3", documentedMinusBinaryMinus(minus)),
                    GroupingCase("2^-2", "2^(-2)"),
                    GroupingCase(
                        "-2^-3",
                        if (prefixWinsOverBinary(minus, 4)) "(-2)^(-3)" else "-(2^(-3))",
                    ),
                    GroupingCase("1+-2", "1+(-2)"),
                    GroupingCase("2--3", "2-(-3)"),
                    GroupingCase("-2(3)", if (prefixWinsOverBinary(minus, 3)) "(-2)*3" else "-(2*3)"),
                ),
                setup,
            )
        }
    }

    @Test
    fun unaryPlusFollowsTheSamePrefixRulesAsUnaryMinus() {
        for (plus in PREFIX_LEVELS) {
            val setup = PrecedenceSetup(plus = plus)
            val keval = precedenceKeval(setup)
            keval.assertGrouped("+2^2", groupPrefixOverBinary(plus, 4, "(+2)^2", "+(2^2)"), setup)
            keval.assertGrouped("+2+3", groupPrefixOverBinary(plus, 2, "(+2)+3", "+(2+3)"), setup)
            keval.assertGrouped("+2*3", groupPrefixOverBinary(plus, 3, "(+2)*3", "+(2*3)"), setup)
        }
    }

    @Test
    fun postfixLevelsMatchDocumentedBinaryGrouping() {
        for (factorial in POSTFIX_LEVELS) {
            val setup = PrecedenceSetup(factorial = factorial)
            val keval = precedenceKeval(setup)
            keval.assertGroupedAll(
                listOf(
                    GroupingCase("2^3!", documentedFactorialPower(factorial)),
                    GroupingCase("2*3!", documentedFactorialTimes(factorial)),
                    GroupingCase("2+3!", documentedFactorialPlus(factorial)),
                    GroupingCase("8/2!", groupPostfixOverBinary(factorial, 3, "8/(2!)", "(8/2)!")),
                    GroupingCase("5%3!", groupPostfixOverBinary(factorial, 3, "5%(3!)", "(5%3)!")),
                    GroupingCase("2!^3", "(2!)^3"),
                    GroupingCase("2!*3", "(2!)*3"),
                    GroupingCase("2!!", "(2!)!"),
                    GroupingCase("4!", "4!"),
                ),
                setup,
            )
        }
    }

    @Test
    fun prefixAndPostfixPairsMatchDocumentedGrouping() {
        for (minus in PREFIX_LEVELS) {
            for (factorial in POSTFIX_LEVELS) {
                val setup = PrecedenceSetup(minus = minus, factorial = factorial)
                val keval = precedenceKeval(setup)
                keval.assertGroupedAll(
                    listOf(
                        GroupingCase("-2^2", documentedMinusPower(minus)),
                        GroupingCase("-2+3", documentedMinusPlus(minus)),
                        GroupingCase("-3!", documentedMinusFactorial(minus, factorial)),
                        GroupingCase("2^3!", documentedFactorialPower(factorial)),
                        GroupingCase("2*3!", documentedFactorialTimes(factorial)),
                        GroupingCase("2^-3!", documentedPowerMinusFactorial(minus, factorial)),
                        GroupingCase("-2^3!", documentedMinusPowerFactorial(minus, factorial)),
                        GroupingCase(
                            "2*-3!",
                            documentedTimesMinusFactorial(minus, factorial),
                        ),
                    ),
                    setup,
                )
            }
        }
    }

    @Test
    fun unambiguousPostfixPairsMatchDocumentedGrouping() {
        for (minus in PREFIX_LEVELS) {
            for (question in POSTFIX_LEVELS) {
                val setup = PrecedenceSetup(minus = minus, question = question)
                val keval = precedenceKeval(setup)
                val expressions = listOf("-3?", "2^3?", "2*3?", "2+3?", "2^-3?", "2*-3?")
                keval.assertGroupedAll(
                    expressions.map { expression ->
                        GroupingCase(expression, documentedQuestionGrouping(minus, question, expression))
                    },
                    setup,
                )
            }
        }
    }

    @Test
    fun nestedPrefixFollowsTheSamePowerRule() {
        for (minus in PREFIX_LEVELS) {
            val setup = PrecedenceSetup(minus = minus)
            val keval = precedenceKeval(setup)
            val grouped = if (prefixWinsOverBinary(minus, 4)) "(--2)^2" else "--(2^2)"
            keval.assertGrouped("--2^2", grouped, setup)
            keval.assertGrouped("---2", "---2", setup)
        }
    }
}

internal fun documentedTimesMinusFactorial(
    minus: UnaryPrecedence,
    factorial: UnaryPrecedence,
): String {
    if (minus.isUnsetOrTightest) {
        return if (postfixBindsAgainstBinary(factorial, 3)) "2*((-3)!)" else "(2*(-3))!"
    }
    return if (postfixBindsInsidePrefix(factorial, minus)) {
        "2*(-(3!))"
    } else if (postfixBindsAgainstBinary(factorial, 3)) {
        "2*((-3)!)"
    } else {
        "(2*(-3))!"
    }
}
