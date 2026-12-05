package plc.project;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The parser takes the sequence of tokens emitted by the lexer and turns that
 * into a structured representation of the program, called the Abstract Syntax
 * Tree (AST).
 *
 * The parser has a similar architecture to the lexer, just with {@link Token}s
 * instead of characters. As before, {@link #peek(Object...)} and {@link
 * #match(Object...)} are helpers to make the implementation easier.
 *
 * This type of parser is called <em>recursive descent</em>. Each rule in our
 * grammar will have it's own function, and reference to other rules correspond
 * to calling those functions.
 */
public final class Parser {

    private final TokenStream tokens;

    public Parser(List<Token> tokens) {
        this.tokens = new TokenStream(tokens);
    }

    /**
     * Parses the {@code source} rule.
     */
    public Ast.Source parseSource() throws ParseException {
        List<Ast.Field> fields = new ArrayList<>();
        List<Ast.Method> methods = new ArrayList<>();

        while (peek("LET")) {
            fields.add(parseField());
        }

        while (peek("DEF")) {
            methods.add(parseMethod());
        }

        if (tokens.has(0)) {
            throw new ParseException("Expected field or method.", -1);
        }

        return new Ast.Source(fields, methods);
    }

    /**
     * Parses the {@code field} rule. This method should only be called if the
     * next tokens start a field, aka {@code LET}.
     */
    public Ast.Field parseField() throws ParseException {
        match("LET");
        boolean constant = match("CONST");

        if (!match(Token.Type.IDENTIFIER)) {
            throw new ParseException("Expected identifier.", -1);
        }

        String name = tokens.get(-1).getLiteral();
        if (!match(":")) {
            throw new ParseException("Expected ':'.", -1);
        }
        if (!match(Token.Type.IDENTIFIER)) {
            throw new ParseException("Expected type name.", -1);
        }
        String typeName = tokens.get(-1).getLiteral();
        Optional<Ast.Expression> value = Optional.empty();

        if (match("=")) {
            value = Optional.of(parseExpression());
        }

        if (!match(";")) {
            throw new ParseException("Expected ';'.", -1);
        }

        return new Ast.Field(name, typeName, constant, value);
    }

    /**
     * Parses the {@code method} rule. This method should only be called if the
     * next tokens start a method, aka {@code DEF}.
     */
    public Ast.Method parseMethod() throws ParseException {
        match("DEF");

        if (!match(Token.Type.IDENTIFIER)) {
            throw new ParseException("Expected identifier.", -1);
        }

        String name = tokens.get(-1).getLiteral();

        if (!match("(")) {
            throw new ParseException("Expected '('.", -1);
        }

        List<String> parameters = new ArrayList<>();
        List<String> parameterTypeNames = new ArrayList<>();

        if (!peek(")")) {
            do {
                if (!match(Token.Type.IDENTIFIER)) {
                    throw new ParseException("Expected identifier.", -1);
                }

                parameters.add(tokens.get(-1).getLiteral());
                if (!match(":")) {
                    throw new ParseException("Expected ':'.", -1);
                }
                if (!match(Token.Type.IDENTIFIER)) {
                    throw new ParseException("Expected parameter type.", -1);
                }
                parameterTypeNames.add(tokens.get(-1).getLiteral());
            } while (match(","));
        }

        if (!match(")")) {
            throw new ParseException("Expected ')'.", -1);
        }

        Optional<String> returnTypeName = Optional.empty();
        if (match(":")) {
            if (!match(Token.Type.IDENTIFIER)) {
                throw new ParseException("Expected return type.", -1);
            }
            returnTypeName = Optional.of(tokens.get(-1).getLiteral());
        }

        if (!match("DO")) {
            throw new ParseException("Expected 'DO'.", -1);
        }

        List<Ast.Statement> statements = new ArrayList<>();

        while (tokens.has(0) && !peek("END")) {
            statements.add(parseStatement());
        }

        if (!match("END")) {
            throw new ParseException("Expected 'END'.", -1);
        }

        return new Ast.Method(name, parameters, parameterTypeNames, returnTypeName, statements);
    }

    /**
     * Parses the {@code statement} rule and delegates to the necessary method.
     * If the next tokens do not start a declaration, if, for, while, or return
     * statement, then it is an expression/assignment statement.
     */
    public Ast.Statement parseStatement() throws ParseException {
        if (peek("LET")) {
            return parseDeclarationStatement();
        } else if (peek("IF")) {
            return parseIfStatement();
        } else if (peek("FOR")) {
            return parseForStatement();
        } else if (peek("WHILE")) {
            return parseWhileStatement();
        } else if (peek("RETURN")) {
            return parseReturnStatement();
        }

        Ast.Expression receiver = parseExpression();

        if (match("=")) {
            Ast.Expression value = parseExpression();

            if (!match(";")) {
                throw new ParseException("Expected ';'", -1);
            }

            return new Ast.Statement.Assignment(receiver, value);
        }
        if (!match(";")) {
            throw new ParseException("Expected ';'", -1);
        }

        return new Ast.Statement.Expression(receiver);
    }

    /**
     * Parses a declaration statement from the {@code statement} rule. This
     * method should only be called if the next tokens start a declaration
     * statement, aka {@code LET}.
     */
    public Ast.Statement.Declaration parseDeclarationStatement() throws ParseException {
        match("LET");

        if (!match(Token.Type.IDENTIFIER)) {
            throw new ParseException("Expected identifier.", -1);
        }

        String name = tokens.get(-1).getLiteral();
        Optional<String> typeName = Optional.empty();
        if (match(":")) {
            if (!match(Token.Type.IDENTIFIER)) {
                throw new ParseException("Expected type name.", -1);
            }
            typeName = Optional.of(tokens.get(-1).getLiteral());
        }
        Optional<Ast.Expression> value = Optional.empty();

        if (match("=")) {
            value = Optional.of(parseExpression());
        }
        if (!match(";")) {
            throw new ParseException("Expected semicolon.", -1);
        }

        return new Ast.Statement.Declaration(name, typeName, value);

    }

    /**
     * Parses an if statement from the {@code statement} rule. This method
     * should only be called if the next tokens start an if statement, aka
     * {@code IF}.
     */
    public Ast.Statement.If parseIfStatement() throws ParseException {
        match("IF");
        Ast.Expression condition = parseExpression();

        if (!match("DO")) {
            throw new ParseException("Expected 'DO'.", -1);
        }

        List<Ast.Statement> thenStatements = new ArrayList<>();

        while (tokens.has(0) && !peek("ELSE") && !peek("END")) {
            thenStatements.add(parseStatement());
        }

        List<Ast.Statement> elseStatements = new ArrayList<>();

        if (match("ELSE")) {
            while (tokens.has(0) && !peek("END")) {
                elseStatements.add(parseStatement());
            }
        }

        if (!match("END")) {
            throw new ParseException("Expected 'END'.", -1);
        }

        return new Ast.Statement.If(condition, thenStatements, elseStatements);

    }

    /**
     * Parses a for statement from the {@code statement} rule. This method
     * should only be called if the next tokens start a for statement, aka
     * {@code FOR}.
     */
    public Ast.Statement.For parseForStatement() throws ParseException {
        match("FOR");

        if (!match("(")) {
            throw new ParseException("Expected '('.", -1);
        }

        Ast.Statement initialization = null;

        if (!peek(";")) {
            if (!match(Token.Type.IDENTIFIER)) {
                throw new ParseException("Expected identifier.", -1);
            }

            String name = tokens.get(-1).getLiteral();
            Ast.Expression receiver = new Ast.Expression.Access(Optional.empty(), name);

            if (!match("=")) {
                throw new ParseException("Expected '='.", -1);
            }

            Ast.Expression value = parseExpression();
            initialization = new Ast.Statement.Assignment(receiver, value);
        }

        if (!match(";")) {
            throw new ParseException("Expected ';'.", -1);
        }

        Ast.Expression condition = parseExpression();

        if (!match(";")) {
            throw new ParseException("Expected ';'.", -1);
        }

        Ast.Statement increment = null;

        if (!peek(")")) {
            if (!match(Token.Type.IDENTIFIER)) {
                throw new ParseException("Expected identifier.", -1);
            }

            String name = tokens.get(-1).getLiteral();
            Ast.Expression receiver = new Ast.Expression.Access(Optional.empty(), name);

            if (!match("=")) {
                throw new ParseException("Expected '='.", -1);
            }

            Ast.Expression value = parseExpression();
            increment = new Ast.Statement.Assignment(receiver, value);
        }

        if (!match(")")) {
            throw new ParseException("Expected ')'.", -1);
        }

        List<Ast.Statement> statements = new ArrayList<>();

        while (tokens.has(0) && !peek("END")) {
            statements.add(parseStatement());
        }

        if (!match("END")) {
            throw new ParseException("Expected 'END'.", -1);
        }

        return new Ast.Statement.For(initialization, condition, increment, statements);
    }

    /**
     * Parses a while statement from the {@code statement} rule. This method
     * should only be called if the next tokens start a while statement, aka
     * {@code WHILE}.
     */
    public Ast.Statement.While parseWhileStatement() throws ParseException {
        match("WHILE");
        Ast.Expression condition = parseExpression();

        if (!match("DO")) {
            throw new ParseException("Expected 'DO'.", -1);
        }

        List<Ast.Statement> statements = new ArrayList<>();

        while (tokens.has(0) && !peek("END")) {
            statements.add(parseStatement());
        }

        if (!match("END")) {
            throw new ParseException("Expected 'END'.", -1);
        }

        return new Ast.Statement.While(condition, statements);
    }

    /**
     * Parses a return statement from the {@code statement} rule. This method
     * should only be called if the next tokens start a return statement, aka
     * {@code RETURN}.
     */
    public Ast.Statement.Return parseReturnStatement() throws ParseException {
        match("RETURN");
        Ast.Expression value = parseExpression();

        if (!match(";")) {
            throw new ParseException("Expected ';'.", -1);
        }

        return new Ast.Statement.Return(value);
    }

    /**
     * Parses the {@code expression} rule.
     */
    public Ast.Expression parseExpression() throws ParseException {
        return parseLogicalExpression();
    }

    /**
     * Parses the {@code logical-expression} rule.
     */
    public Ast.Expression parseLogicalExpression() throws ParseException {
        Ast.Expression expression = parseEqualityExpression();

        while (match("&&") || match("||") || match("AND") || match("OR")) {
            String operator = tokens.get(-1).getLiteral();
            Ast.Expression right = parseEqualityExpression();
            expression = new Ast.Expression.Binary(operator, expression, right);
        }
        return expression;
    }

    /**
     * Parses the {@code equality-expression} rule.
     */
    public Ast.Expression parseEqualityExpression() throws ParseException {
        Ast.Expression expression = parseAdditiveExpression();

        while (match("<") ||
                        match("<=") ||
                        match(">") ||
                        match (">=") ||
                        match("==") ||
                        match("!=")) {
            String operator = tokens.get(-1).getLiteral();
            Ast.Expression right = parseAdditiveExpression();
            expression = new Ast.Expression.Binary(operator, expression, right);
        }
        return expression;
    }

    /**
     * Parses the {@code additive-expression} rule.
     */
    public Ast.Expression parseAdditiveExpression() throws ParseException {
        Ast.Expression expression = parseMultiplicativeExpression();

        while (match("+") || match("-")) {
            String operator = tokens.get(-1).getLiteral();
            Ast.Expression right = parseMultiplicativeExpression();
            expression = new Ast.Expression.Binary(operator, expression, right);
        }
        return expression;
    }

    /**
     * Parses the {@code multiplicative-expression} rule.
     */
    public Ast.Expression parseMultiplicativeExpression() throws ParseException {
        Ast.Expression expression = parseSecondaryExpression();

        while (match("*") || match("/")) {
            String operator = tokens.get(-1).getLiteral();
            Ast.Expression right = parseSecondaryExpression();
            expression = new Ast.Expression.Binary(operator, expression, right);
        }
        return expression;
    }

    /**
     * Parses the {@code secondary-expression} rule.
     */
    public Ast.Expression parseSecondaryExpression() throws ParseException {
        Ast.Expression expression = parsePrimaryExpression();

        while (match(".")) {
            if (!match(Token.Type.IDENTIFIER)) {
                throw new ParseException("Expected identifier.", -1);
            }

            String name = tokens.get(-1).getLiteral();

            if (match("(")) {
                List<Ast.Expression> arguments = new ArrayList<>();

                if (!peek(")")) {
                    do {
                        arguments.add(parseExpression());
                    }
                    while (match(","));
                }
                if (!match(")")) {
                    throw new ParseException("Expected ')'.", -1);
                }
                expression = new Ast.Expression.Function(Optional.of(expression), name, arguments);
            }
            else {
                expression = new Ast.Expression.Access(Optional.of(expression), name);
            }
        }
        return expression;
    }

    /**
     * Parses the {@code primary-expression} rule. This is the top-level rule
     * for expressions and includes literal values, grouping, variables, and
     * functions. It may be helpful to break these up into other methods but is
     * not strictly necessary.
     */
    public Ast.Expression parsePrimaryExpression() throws ParseException {
        if (match("NIL")) {
            return new Ast.Expression.Literal(null);
        }
        else if (match("TRUE")) {
            return new Ast.Expression.Literal(true);
        }
        else if (match("FALSE")) {
            return new Ast.Expression.Literal(false);
        }
        else if (match(Token.Type.INTEGER)) {
            return new Ast.Expression.Literal(new BigInteger(tokens.get(-1).getLiteral()));
        }
        else if (match(Token.Type.DECIMAL)) {
         return new Ast.Expression.Literal(new BigDecimal(tokens.get(-1).getLiteral()));
        }
        else if (match(Token.Type.CHARACTER)) {
            String literal = tokens.get(-1).getLiteral();

            String value = literal.substring(1, literal.length() - 1)
                    .replace("\\b", "\b")
                    .replace("\\n", "\n")
                    .replace("\\r", "\r")
                    .replace("\\t", "\t")
                    .replace("\\'", "'")
                    .replace("\\\"", "\"")
                    .replace("\\\\", "\\");
            return new Ast.Expression.Literal(value.charAt(0));
        }
        else if (match(Token.Type.STRING)) {
            String literal = tokens.get(-1).getLiteral();

            String value = literal.substring(1, literal.length() -1)
                    .replace("\\b", "\b")
                    .replace("\\n", "\n")
                    .replace("\\r", "\r")
                    .replace("\\t", "\t")
                    .replace("\\'", "'")
                    .replace("\\\"", "\"")
                    .replace("\\\\", "\\");
            return new Ast.Expression.Literal(value);
        }
        else if (match("(")) {
            Ast.Expression expression = parseExpression();

            if (!match(")")) {
                throw new ParseException("Expected ')'.", -1);
            }
            return new Ast.Expression.Group(expression);
        }
        else if (match(Token.Type.IDENTIFIER)) {
            String name = tokens.get(-1).getLiteral();

            if (match("(")) {
                List<Ast.Expression> arguments = new ArrayList<>();

                if (!peek(")")) {
                    do {
                        arguments.add(parseExpression());
                    }
                    while (match(","));
                }
                if (!match(")")) {
                    throw new ParseException("Expected ')'.", -1);
                }

                return new Ast.Expression.Function(Optional.empty(), name, arguments);
            }
            return new Ast.Expression.Access(Optional.empty(), name);
        }
        throw new ParseException("Expected expression.", -1);
    }

    /**
     * As in the lexer, returns {@code true} if the current sequence of tokens
     * matches the given patterns. Unlike the lexer, the pattern is not a regex;
     * instead it is either a {@link Token.Type}, which matches if the token's
     * type is the same, or a {@link String}, which matches if the token's
     * literal is the same.
     *
     * In other words, {@code Token(IDENTIFIER, "literal")} is matched by both
     * {@code peek(Token.Type.IDENTIFIER)} and {@code peek("literal")}.
     */
    private boolean peek(Object... patterns) {
        for (int i = 0; i < patterns.length; i++) {
            if (!tokens.has(i)) {
                return false;
            }

            Token token = tokens.get(i);

            if (patterns[i] instanceof Token.Type) {
                if (token.getType() != patterns[i]) {
                    return false;
                }
            }
            else if (patterns[i] instanceof String) {
                if (!token.getLiteral().equals(patterns[i])) {
                    return false;
                }
            }
            else {
                throw new IllegalArgumentException("Invalid pattern: " + patterns[i]);
            }
        }
        return true;
    }

    /**
     * As in the lexer, returns {@code true} if {@link #peek(Object...)} is true
     * and advances the token stream.
     */
    private boolean match(Object... patterns) {
        if (!peek(patterns)) {
            return false;
        }
        for (int i = 0; i < patterns.length; i++) {
            tokens.advance();
        }
        return true;
    }

    private static final class TokenStream {

        private final List<Token> tokens;
        private int index = 0;

        private TokenStream(List<Token> tokens) {
            this.tokens = tokens;
        }

        /**
         * Returns true if there is a token at index + offset.
         */
        public boolean has(int offset) {
            return index + offset < tokens.size();
        }

        /**
         * Gets the token at index + offset.
         */
        public Token get(int offset) {
            return tokens.get(index + offset);
        }

        /**
         * Advances to the next token, incrementing the index.
         */
        public void advance() {
            index++;
        }

    }

}
