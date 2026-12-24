package com.notkamui.keval

private fun String.pluralize(count: Int): String = if (count == 1) this else "${this}s"

private fun String.isEffectivelyBlank(): Boolean {
    for (ch in this) {
        if (ch != '(' && ch != ')' && !ch.isWhitespace()) return false
    }
    return true
}

private fun <N> KevalOperator<N>?.unaryOrNull(): KevalUnaryOperator<N>? = when (this) {
    is KevalUnaryOperator -> this
    is KevalBothOperator -> unary
    else -> null
}

private fun <N> KevalOperator<N>?.binaryOrNull(): KevalBinaryOperator<N>? = when (this) {
    is KevalBinaryOperator -> this
    is KevalBothOperator -> binary
    else -> null
}

/**
 * Unary and binary operators share one precedence scale: a higher number binds tighter.
 * `null` keeps the historical tightest binding.
 *
 * Tie policy on that shared scale:
 * - equal prefix unary and binary precedence goes to the binary operator
 * - equal postfix unary and binary precedence goes to the postfix operator, which binds
 *   to the adjacent operand
 * - equal prefix and postfix precedence goes to the postfix operator, which binds to the
 *   prefix operand
 *
 * Binary climbing uses minBinaryPrecedence. Postfix binding uses [minPostfixPrecedence].
 * Those floors are independent: on a binary right-hand side the binary floor follows
 * associativity, while the postfix floor equals the binary precedence so a tied postfix
 * still binds to the adjacent operand.
 */
private fun KevalUnaryOperator<*>.postfixBindsAt(minPostfixPrecedence: Long): Boolean =
    precedence == null || precedence.toLong() >= minPostfixPrecedence

internal class Parser<N>(
    private val number: KevalNumber<N>,
    private val tokens: Iterator<String>,
    private val tokensToString: String,
    private val operators: Map<String, KevalOperator<N>>
) {
    private var currentTokenOrNull: String? = tokens.next()
    private var currentOperator: KevalOperator<N>? = currentTokenOrNull?.let(operators::get)
    private val currentToken: String
        get() = currentTokenOrNull ?: throw KevalMalformedExpressionException(tokensToString, -1)

    private var currentPos = 0

    private fun advance() {
        currentPos += currentTokenOrNull?.length ?: 0
        currentTokenOrNull = if (tokens.hasNext()) tokens.next() else null
        currentOperator = currentTokenOrNull?.let(operators::get)
    }

    private fun consume(expected: String) {
        if (currentTokenOrNull != expected) {
            throw KevalMalformedExpressionException(
                tokensToString,
                currentPos,
                "expected $expected but found ${currentTokenOrNull ?: "end of expression"}",
            )
        }
        advance()
    }

    // Null prefix: next primary only. Default `-2^2` stays `(-2)^2`, and default `-3!` stays `(-3)!`.
    // Finite prefix P: parse the operand at P, so binaries with precedence >= P are included in
    // the unary operand. Unary `-` at 4 still beats `+` at 2 (`-2+3` = `(-2)+3`) and ties with `^`.
    // Postfix inside a finite prefix operand uses that prefix precedence as its floor, including
    // when the prefix sits on a binary right-hand side. After the unary node is complete, a
    // remaining postfix uses the outer expression floor.
    private fun parsePrefixUnary(op: KevalUnaryOperator<N>): Node<N> {
        advance()
        val operand = if (op.precedence == null) {
            primary()
        } else {
            val prefixPrecedence = op.precedence.toLong()
            expression(
                minBinaryPrecedence = prefixPrecedence,
                minPostfixPrecedence = prefixPrecedence,
            )
        }
        return UnaryOperatorNode(op.implementation, operand)
    }

    private fun parsePostfixUnary(op: KevalUnaryOperator<N>, operand: Node<N>): Node<N> {
        advance()
        return UnaryOperatorNode(op.implementation, operand)
    }

    private fun parseBinary(left: Node<N>, op: KevalBinaryOperator<N>): Node<N> {
        advance()
        val rightMinBinaryPrecedence =
            op.precedence.toLong() + if (op.isLeftAssociative) 1L else 0L
        // Postfix binds to the adjacent operand on a tie, including when `^` is right-associative.
        val rightMinPostfixPrecedence = op.precedence.toLong()
        return BinaryOperatorNode(
            left,
            op.implementation,
            expression(
                minBinaryPrecedence = rightMinBinaryPrecedence,
                minPostfixPrecedence = rightMinPostfixPrecedence,
            ),
        )
    }

    private fun parseFunction(op: KevalFunction<N>): Node<N> {
        advance()
        consume("(")
        val args = mutableListOf<Node<N>>()
        while (currentTokenOrNull != ")") {
            args.add(expression())
            if (op.arity != null && args.size > op.arity) {
                throw KevalMalformedExpressionException(
                    tokensToString,
                    currentPos,
                    "expected ${op.arity} ${"argument".pluralize(op.arity)} but found ${args.size}",
                )
            }
            if (currentTokenOrNull == ",") consume(",")
        }
        consume(")")
        if (op.arity != null && args.size < op.arity) {
            throw KevalMalformedExpressionException(
                tokensToString,
                currentPos,
                "expected ${op.arity} ${"argument".pluralize(op.arity)} but found ${args.size}",
            )
        }
        return createFunctionNode(op.implementation, args)
    }

    private fun parseConstant(op: KevalConstant<N>): Node<N> {
        advance()
        return ValueNode(op.value)
    }

    private fun expression(
        minBinaryPrecedence: Long = 0,
        minPostfixPrecedence: Long = 0,
    ): Node<N> {
        var node = primary()
        while (true) {
            val unary = currentOperator.unaryOrNull()
            if (unary != null && !unary.isPrefix && unary.postfixBindsAt(minPostfixPrecedence)) {
                node = parsePostfixUnary(unary, node)
                continue
            }
            // A postfix token is never parsed as binary, even when this precedence level cannot consume it.
            // Returning here keeps both-operator symbols such as `?` on the postfix path:
            // `2^3?` with postfix `?` at 3 is `(2^3)?`.
            if (unary != null && !unary.isPrefix) return node
            val binary = currentOperator.binaryOrNull()
            if (binary != null && binary.precedence.toLong() >= minBinaryPrecedence) {
                node = parseBinary(node, binary)
                continue
            }
            return node
        }
    }

    private fun primary(): Node<N> {
        val token = currentToken
        val op = currentOperator
        val unary = op.unaryOrNull()
        when {
            unary != null && unary.isPrefix -> return parsePrefixUnary(unary)

            token == "(" -> {
                consume("(")
                val node = expression()
                consume(")")
                return node
            }

            token == ")" -> throw KevalMalformedExpressionException(
                tokensToString,
                currentPos,
                "unexpected closing parenthesis",
            )

            op is KevalFunction -> return parseFunction(op)
            op is KevalConstant -> return parseConstant(op)
        }
        if (number.isValidLiteral(token)) {
            advance()
            return ValueNode(number.parseLiteral(token))
        }
        if (token.isIdentifierName()) {
            advance()
            return VariableNode(token)
        }
        throw KevalMalformedExpressionException(
            tokensToString,
            currentPos,
            "expected number or symbol but found $token",
        )
    }

    fun parse(): Node<N> {
        val node = expression()
        if (currentTokenOrNull != null) {
            throw KevalMalformedExpressionException(
                tokensToString,
                currentPos,
                if (currentTokenOrNull == ")") {
                    "unexpected closing parenthesis"
                } else {
                    "unexpected token $currentTokenOrNull"
                },
            )
        }
        return node
    }
}

/**
 * Converts an infix mathematical expression into an abstract syntax tree,
 * The operators that are supported are defined in the operators map.
 * Binary operators have a precedence and associativity; unary operators may optionally declare a precedence
 * on the same scale. Higher binds tighter. Equal prefix/binary precedence goes to the binary operator.
 * Equal postfix/binary or prefix/postfix precedence goes to the postfix operator.
 *
 * @receiver the string to convert
 * @return the abstract syntax tree
 * @throws KevalInvalidSymbolException if the expression contains an invalid symbol
 * @throws KevalMalformedExpressionException if the expression is invalid (i.e. mismatched parenthesis, missing operand, or empty expression)
 */
internal fun <N> String.toAST(
    number: KevalNumber<N>,
    operators: Map<String, KevalOperator<N>>,
): Node<N> {
    if (isEffectivelyBlank())
        throw KevalMalformedExpressionException("", -1)

    val tokens = this.tokenize(number, operators)
    val tokensToString = tokens.joinToString("")

    val parser = Parser(number, tokens.iterator(), tokensToString, operators)
    return parser.parse()
}
