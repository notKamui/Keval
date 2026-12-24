package com.notkamui.keval

import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Unary precedence used by the test harness.
 *
 * [Default] leaves the built-in operator unchanged. [Tightest] re-registers it with `null`.
 * [Level] sets a finite precedence on the shared unary/binary scale.
 */
internal sealed class UnaryPrecedence {
    data object Default : UnaryPrecedence()
    data object Tightest : UnaryPrecedence()
    data class Level(val value: Int) : UnaryPrecedence()

    override fun toString(): String = when (this) {
        Default -> "default"
        Tightest -> "null"
        is Level -> value.toString()
    }

    val isUnsetOrTightest: Boolean
        get() = this is Default || this is Tightest

    val finiteOrNull: Int?
        get() = (this as? Level)?.value
}

internal data class ExtraBinary(
    val symbol: Char,
    val precedence: Int,
    val isLeftAssociative: Boolean,
    val implementation: (Double, Double) -> Double,
)

internal data class ExtraPostfix(
    val symbol: Char,
    val precedence: UnaryPrecedence,
    val implementation: (Double) -> Double,
)

internal data class PrecedenceSetup(
    val minus: UnaryPrecedence = UnaryPrecedence.Default,
    val plus: UnaryPrecedence = UnaryPrecedence.Default,
    val factorial: UnaryPrecedence = UnaryPrecedence.Default,
    val question: UnaryPrecedence? = null,
    val extraPostfix: ExtraPostfix? = null,
    val extraBinary: ExtraBinary? = null,
    val bothQuestionBinaryPrecedence: Int? = null,
) {
    override fun toString(): String = buildString {
        append("minus=").append(minus)
        append(", plus=").append(plus)
        append(", factorial=").append(factorial)
        if (question != null) append(", question=").append(question)
        if (extraPostfix != null) append(", postfix ").append(extraPostfix.symbol)
            .append("=").append(extraPostfix.precedence)
        if (extraBinary != null) append(", binary ").append(extraBinary.symbol)
            .append("=").append(extraBinary.precedence)
        if (bothQuestionBinaryPrecedence != null) {
            append(", binary ?=").append(bothQuestionBinaryPrecedence)
        }
    }
}

internal data class GroupingCase(
    val expression: String,
    val grouped: String,
    val bindings: Map<String, Double> = emptyMap(),
    val tolerance: Double = 0.0,
)

internal val PREFIX_LEVELS: List<UnaryPrecedence> = listOf(
    UnaryPrecedence.Default,
    UnaryPrecedence.Tightest,
    UnaryPrecedence.Level(0),
    UnaryPrecedence.Level(2),
    UnaryPrecedence.Level(3),
    UnaryPrecedence.Level(4),
    UnaryPrecedence.Level(5),
    UnaryPrecedence.Level(Int.MAX_VALUE),
)

internal val POSTFIX_LEVELS: List<UnaryPrecedence> = PREFIX_LEVELS

internal fun precedenceKeval(setup: PrecedenceSetup = PrecedenceSetup()): Keval<Double> =
    Keval.create(KevalNumbers.real) {
        includeDefault()
        registerUnary('-', isPrefix = true, setup.minus) { -it }
        registerUnary('+', isPrefix = true, setup.plus) { it }
        registerUnary('!', isPrefix = false, setup.factorial, ::testFactorial)
        setup.question?.let { precedence ->
            registerUnary('?', isPrefix = false, precedence) { it + 100.0 }
        }
        setup.extraPostfix?.let { postfix ->
            registerUnary(postfix.symbol, isPrefix = false, postfix.precedence, postfix.implementation)
        }
        setup.extraBinary?.let { binary ->
            binaryOperator {
                symbol = binary.symbol
                precedence = binary.precedence
                isLeftAssociative = binary.isLeftAssociative
                implementation = binary.implementation
            }
        }
        setup.bothQuestionBinaryPrecedence?.let { precedence ->
            binaryOperator {
                symbol = '?'
                this.precedence = precedence
                isLeftAssociative = true
                implementation = { a, b -> a + b }
            }
        }
    }

private fun KevalResourcesDsl<Double>.registerUnary(
    symbol: Char,
    isPrefix: Boolean,
    precedence: UnaryPrecedence,
    implementation: (Double) -> Double,
) {
    if (precedence is UnaryPrecedence.Default) return
    unaryOperator {
        this.symbol = symbol
        this.isPrefix = isPrefix
        this.precedence = precedence.finiteOrNull
        this.implementation = implementation
    }
}

internal fun testFactorial(value: Double): Double {
    if (value < 0) throw KevalInvalidArgumentException("factorial of a negative number")
    if (value % 1.0 != 0.0) throw KevalInvalidArgumentException("factorial of a non-integer")
    var result = 1.0
    for (i in 2..value.toInt()) {
        result *= i
    }
    return result
}

internal fun unaryRank(precedence: UnaryPrecedence): Long = when (precedence) {
    UnaryPrecedence.Default, UnaryPrecedence.Tightest -> Int.MAX_VALUE.toLong() + 1L
    is UnaryPrecedence.Level -> precedence.value.toLong()
}

internal fun prefixWinsOverBinary(prefix: UnaryPrecedence, binaryPrecedence: Int): Boolean =
    unaryRank(prefix) > binaryPrecedence.toLong()

internal fun postfixBindsAgainstBinary(postfix: UnaryPrecedence, binaryPrecedence: Int): Boolean =
    unaryRank(postfix) >= binaryPrecedence.toLong()

internal fun postfixBindsInsidePrefix(postfix: UnaryPrecedence, prefix: UnaryPrecedence): Boolean {
    if (prefix.isUnsetOrTightest) return false
    return unaryRank(postfix) >= unaryRank(prefix)
}

internal fun Keval<Double>.assertGrouped(
    expression: String,
    grouped: String,
    setup: PrecedenceSetup = PrecedenceSetup(),
    bindings: Map<String, Double> = emptyMap(),
    tolerance: Double = 0.0,
) {
    val actual = runCatching { eval(expression, bindings) }
    val expected = runCatching { eval(grouped, bindings) }
    val context = "setup=[$setup] expression=`$expression` grouped=`$grouped`"
    when {
        actual.isSuccess && expected.isSuccess -> {
            val actualValue = actual.getOrThrow()
            val expectedValue = expected.getOrThrow()
            if (tolerance == 0.0) {
                assertEquals(expectedValue, actualValue, context)
            } else {
                assertTrue(
                    abs(expectedValue - actualValue) <= tolerance,
                    "$context expected $expectedValue ± $tolerance but was $actualValue",
                )
            }
        }
        actual.isFailure && expected.isFailure -> {
            val actualError = actual.exceptionOrNull()!!
            val expectedError = expected.exceptionOrNull()!!
            assertEquals(
                expectedError::class,
                actualError::class,
                "$context expected ${expectedError::class.simpleName} but was ${actualError::class.simpleName}: ${actualError.message}",
            )
        }
        else -> fail(
            "$context expected ${describe(expected)} but was ${describe(actual)}",
        )
    }
}

internal fun Keval<Double>.assertGrouped(
    case: GroupingCase,
    setup: PrecedenceSetup = PrecedenceSetup(),
) {
    assertGrouped(
        expression = case.expression,
        grouped = case.grouped,
        setup = setup,
        bindings = case.bindings,
        tolerance = case.tolerance,
    )
}

internal fun Keval<Double>.assertGroupedAll(
    cases: Iterable<GroupingCase>,
    setup: PrecedenceSetup = PrecedenceSetup(),
) {
    for (case in cases) {
        assertGrouped(case, setup)
        assertGrouped("(${case.expression})", case.grouped, setup, case.bindings, case.tolerance)
    }
}

internal fun Keval<Double>.assertValue(
    expression: String,
    expected: Double,
    setup: PrecedenceSetup = PrecedenceSetup(),
    bindings: Map<String, Double> = emptyMap(),
    tolerance: Double = 0.0,
) {
    val actual = eval(expression, bindings)
    val context = "setup=[$setup] expression=`$expression`"
    if (tolerance == 0.0) {
        assertEquals(expected, actual, context)
    } else {
        assertTrue(abs(expected - actual) <= tolerance, "$context expected $expected ± $tolerance but was $actual")
    }
}

private fun describe(result: Result<Double>): String =
    result.fold(
        onSuccess = { "value $it" },
        onFailure = { "${it::class.simpleName}: ${it.message}" },
    )

internal fun groupPrefixOverBinary(
    prefix: UnaryPrecedence,
    binaryPrecedence: Int,
    unaryExpression: String,
    binaryExpression: String,
): String = if (prefixWinsOverBinary(prefix, binaryPrecedence)) unaryExpression else binaryExpression

internal fun groupPostfixOverBinary(
    postfix: UnaryPrecedence,
    binaryPrecedence: Int,
    postfixExpression: String,
    binaryExpression: String,
): String = if (postfixBindsAgainstBinary(postfix, binaryPrecedence)) postfixExpression else binaryExpression

internal fun documentedMinusPower(minus: UnaryPrecedence): String =
    groupPrefixOverBinary(minus, 4, "(-2)^2", "-(2^2)")

internal fun documentedMinusPlus(minus: UnaryPrecedence): String =
    groupPrefixOverBinary(minus, 2, "(-2)+3", "-(2+3)")

internal fun documentedMinusTimes(minus: UnaryPrecedence): String =
    groupPrefixOverBinary(minus, 3, "(-2)*3", "-(2*3)")

internal fun documentedMinusBinaryMinus(minus: UnaryPrecedence): String =
    groupPrefixOverBinary(minus, 2, "(-2)-3", "-(2-3)")

internal fun documentedFactorialPower(factorial: UnaryPrecedence): String =
    groupPostfixOverBinary(factorial, 4, "2^(3!)", "(2^3)!")

internal fun documentedFactorialTimes(factorial: UnaryPrecedence): String =
    groupPostfixOverBinary(factorial, 3, "2*(3!)", "(2*3)!")

internal fun documentedFactorialPlus(factorial: UnaryPrecedence): String =
    groupPostfixOverBinary(factorial, 2, "2+(3!)", "(2+3)!")

internal fun documentedMinusFactorial(minus: UnaryPrecedence, factorial: UnaryPrecedence): String =
    if (postfixBindsInsidePrefix(factorial, minus)) "-(3!)" else "(-3)!"

internal fun documentedPowerMinusFactorial(minus: UnaryPrecedence, factorial: UnaryPrecedence): String {
    if (minus.isUnsetOrTightest) {
        return if (postfixBindsAgainstBinary(factorial, 4)) "2^((-3)!)" else "(2^(-3))!"
    }
    return if (postfixBindsInsidePrefix(factorial, minus)) {
        "2^(-(3!))"
    } else if (postfixBindsAgainstBinary(factorial, 4)) {
        "2^((-3)!)"
    } else {
        "(2^(-3))!"
    }
}

internal fun documentedMinusPowerFactorial(minus: UnaryPrecedence, factorial: UnaryPrecedence): String {
    if (minus.isUnsetOrTightest || !prefixIncludesBinary(minus, 4)) {
        return groupPostfixOverBinary(factorial, 4, "(-2)^(3!)", "((-2)^3)!")
    }
    val prefixFloor = (minus as UnaryPrecedence.Level).value
    return when {
        postfixBindsAgainstBinary(factorial, 4) -> "-(2^(3!))"
        unaryRank(factorial) >= prefixFloor.toLong() -> "-((2^3)!)"
        else -> "(-(2^3))!"
    }
}

internal fun prefixIncludesBinary(prefix: UnaryPrecedence, binaryPrecedence: Int): Boolean =
    prefix is UnaryPrecedence.Level && binaryPrecedence >= prefix.value

internal fun documentedQuestionGrouping(
    minus: UnaryPrecedence,
    question: UnaryPrecedence,
    expression: String,
): String = when (expression) {
    "-3?" -> if (postfixBindsInsidePrefix(question, minus)) "-(3?)" else "(-3)?"
    "2^3?" -> groupPostfixOverBinary(question, 4, "2^(3?)", "(2^3)?")
    "2*3?" -> groupPostfixOverBinary(question, 3, "2*(3?)", "(2*3)?")
    "2+3?" -> groupPostfixOverBinary(question, 2, "2+(3?)", "(2+3)?")
    "2^-3?" -> {
        if (minus.isUnsetOrTightest) {
            if (postfixBindsAgainstBinary(question, 4)) "2^((-3)?)" else "(2^(-3))?"
        } else if (postfixBindsInsidePrefix(question, minus)) {
            "2^(-(3?))"
        } else if (postfixBindsAgainstBinary(question, 4)) {
            "2^((-3)?)"
        } else {
            "(2^(-3))?"
        }
    }
    "2*-3?" -> {
        if (minus.isUnsetOrTightest) {
            if (postfixBindsAgainstBinary(question, 3)) "2*((-3)?)" else "(2*(-3))?"
        } else if (postfixBindsInsidePrefix(question, minus)) {
            "2*(-(3?))"
        } else if (postfixBindsAgainstBinary(question, 3)) {
            "2*((-3)?)"
        } else {
            "(2*(-3))?"
        }
    }
    else -> error("no documented grouping for $expression")
}
