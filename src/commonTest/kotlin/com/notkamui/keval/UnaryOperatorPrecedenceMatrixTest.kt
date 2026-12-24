package com.notkamui.keval

import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withTests

class UnaryOperatorPrecedenceMatrixTest : FunSpec({
    context("prefix levels match documented binary grouping") {
        withTests(PREFIX_LEVELS.associateBy { "minus=$it" }) { minus ->
            val setup = PrecedenceSetup(minus = minus)
            precedenceKeval(setup).assertGroupedAll(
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

    context("unary plus follows the same prefix rules as unary minus") {
        withTests(PREFIX_LEVELS.associateBy { "plus=$it" }) { plus ->
            val setup = PrecedenceSetup(plus = plus)
            val keval = precedenceKeval(setup)
            keval.assertGrouped("+2^2", groupPrefixOverBinary(plus, 4, "(+2)^2", "+(2^2)"), setup)
            keval.assertGrouped("+2+3", groupPrefixOverBinary(plus, 2, "(+2)+3", "+(2+3)"), setup)
            keval.assertGrouped("+2*3", groupPrefixOverBinary(plus, 3, "(+2)*3", "+(2*3)"), setup)
        }
    }

    context("postfix levels match documented binary grouping") {
        withTests(POSTFIX_LEVELS.associateBy { "factorial=$it" }) { factorial ->
            val setup = PrecedenceSetup(factorial = factorial)
            precedenceKeval(setup).assertGroupedAll(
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

    context("prefix and postfix pairs match documented grouping") {
        withTests(
            prefixFactorialCases().associateBy { "minus=${it.minus}, factorial=${it.factorial}" },
        ) { case ->
            val setup = PrecedenceSetup(minus = case.minus, factorial = case.factorial)
            precedenceKeval(setup).assertGroupedAll(
                listOf(
                    GroupingCase("-2^2", documentedMinusPower(case.minus)),
                    GroupingCase("-2+3", documentedMinusPlus(case.minus)),
                    GroupingCase("-3!", documentedMinusFactorial(case.minus, case.factorial)),
                    GroupingCase("2^3!", documentedFactorialPower(case.factorial)),
                    GroupingCase("2*3!", documentedFactorialTimes(case.factorial)),
                    GroupingCase("2^-3!", documentedPowerMinusFactorial(case.minus, case.factorial)),
                    GroupingCase("-2^3!", documentedMinusPowerFactorial(case.minus, case.factorial)),
                    GroupingCase("2*-3!", documentedTimesMinusFactorial(case.minus, case.factorial)),
                ),
                setup,
            )
        }
    }

    context("unambiguous postfix pairs match documented grouping") {
        withTests(
            prefixQuestionCases().associateBy { "minus=${it.minus}, question=${it.question}" },
        ) { case ->
            val setup = PrecedenceSetup(minus = case.minus, question = case.question)
            val keval = precedenceKeval(setup)
            val expressions = listOf("-3?", "2^3?", "2*3?", "2+3?", "2^-3?", "2*-3?")
            keval.assertGroupedAll(
                expressions.map { expression ->
                    GroupingCase(
                        expression,
                        documentedQuestionGrouping(case.minus, case.question, expression),
                    )
                },
                setup,
            )
        }
    }

    context("nested prefix follows the same power rule") {
        withTests(PREFIX_LEVELS.associateBy { "nested minus=$it" }) { minus ->
            val setup = PrecedenceSetup(minus = minus)
            val keval = precedenceKeval(setup)
            val grouped = if (prefixWinsOverBinary(minus, 4)) "(--2)^2" else "--(2^2)"
            keval.assertGrouped("--2^2", grouped, setup)
            keval.assertGrouped("---2", "---2", setup)
        }
    }
})

internal data class PrefixFactorialCase(
    val minus: UnaryPrecedence,
    val factorial: UnaryPrecedence,
)

internal data class PrefixQuestionCase(
    val minus: UnaryPrecedence,
    val question: UnaryPrecedence,
)

internal fun prefixFactorialCases(): List<PrefixFactorialCase> =
    PREFIX_LEVELS.flatMap { minus ->
        POSTFIX_LEVELS.map { factorial -> PrefixFactorialCase(minus, factorial) }
    }

internal fun prefixQuestionCases(): List<PrefixQuestionCase> =
    PREFIX_LEVELS.flatMap { minus ->
        POSTFIX_LEVELS.map { question -> PrefixQuestionCase(minus, question) }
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
