package com.notkamui.keval

import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withTests
import kotlin.test.assertFailsWith

class UnaryOperatorPrecedenceBothOperatorTest : FunSpec({
    withTests(
        POSTFIX_LEVELS.filterNot { it is UnaryPrecedence.Default }.associateBy { "question=$it" },
    ) { postfix ->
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
})
