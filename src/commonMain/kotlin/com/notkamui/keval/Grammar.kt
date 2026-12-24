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

private fun KevalUnaryOperator<*>.bindsAt(minPrecedence: Int): Boolean =
    precedence == null || precedence >= minPrecedence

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

    private fun parsePrefixUnary(op: KevalUnaryOperator<N>): Node<N> {
        advance()
        val operand = if (op.precedence == null) primary() else expression(op.precedence)
        return UnaryOperatorNode(op.implementation, operand)
    }

    private fun parsePostfixUnary(op: KevalUnaryOperator<N>, operand: Node<N>): Node<N> {
        advance()
        return UnaryOperatorNode(op.implementation, operand)
    }

    private fun parseBinary(left: Node<N>, op: KevalBinaryOperator<N>): Node<N> {
        advance()
        val rightMinPrecedence = op.precedence + if (op.isLeftAssociative) 1 else 0
        return BinaryOperatorNode(left, op.implementation, expression(rightMinPrecedence))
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

    private fun expression(minPrecedence: Int = 0): Node<N> {
        var node = primary()
        while (true) {
            val unary = currentOperator.unaryOrNull()
            if (unary != null && !unary.isPrefix && unary.bindsAt(minPrecedence)) {
                node = parsePostfixUnary(unary, node)
                continue
            }
            // After a value, a postfix form wins over a binary form of the same symbol.
            if (unary != null && !unary.isPrefix) return node
            val binary = currentOperator.binaryOrNull()
            if (binary != null && binary.precedence >= minPrecedence) {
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
                "unexpected token $currentTokenOrNull"
            )
        }
        return node
    }
}

/**
 * Converts an infix mathematical expression into an abstract syntax tree,
 * The operators that are supported are defined in the operators map.
 * Binary operators have a precedence and associativity; unary operators may optionally declare a precedence.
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
