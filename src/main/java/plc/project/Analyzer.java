package plc.project;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * See the specification for information about what the different visit
 * methods should do.
 */
public final class Analyzer implements Ast.Visitor<Void> {
    public Scope scope;
    private Ast.Method method;

    public Analyzer(Scope parent) {
        scope = new Scope(parent);
        scope.defineFunction("print", "System.out.println", Arrays.asList(Environment.Type.ANY), Environment.Type.NIL, args -> Environment.NIL);
    }

    public Scope getScope() {
        return scope;
    }

    @Override
    public Void visit(Ast.Source ast) {
        ast.getFields().forEach(this::visit);
        ast.getMethods().forEach(this::visit);

        Environment.Function main = scope.lookupFunction("main", 0);
        requireAssignable(Environment.Type.INTEGER, main.getReturnType());
        return null;
    }

    @Override
    public Void visit(Ast.Field ast) {
        ast.getValue().ifPresent(this::visit);
        Environment.Type type = Environment.getType(ast.getTypeName());
        if (ast.getConstant() && ast.getValue().isEmpty()) {
            throw new RuntimeException("A constant field requires an initial value.");
        }
        ast.getValue().ifPresent(value -> requireAssignable(type, value.getType()));
        ast.setVariable(scope.defineVariable(ast.getName(), ast.getName(), type,
                ast.getConstant(), Environment.NIL));
        return null;
    }

    @Override
    public Void visit(Ast.Method ast) {
        List<Environment.Type> parameterTypes = ast.getParameterTypeNames().stream()
                .map(Environment::getType)
                .collect(Collectors.toList());
        Environment.Type returnType = ast.getReturnTypeName()
                .map(Environment::getType)
                .orElse(Environment.Type.NIL);
        ast.setFunction(scope.defineFunction(ast.getName(), ast.getName(), parameterTypes,
                returnType, args -> Environment.NIL));

        Scope previousScope = scope;
        Ast.Method previousMethod = method;
        scope = new Scope(previousScope);
        method = ast;
        try {
            for (int i = 0; i < ast.getParameters().size(); i++) {
                scope.defineVariable(ast.getParameters().get(i), ast.getParameters().get(i),
                        parameterTypes.get(i), false, Environment.NIL);
            }
            ast.getStatements().forEach(this::visit);
        } finally {
            scope = previousScope;
            method = previousMethod;
        }
        return null;
    }

    @Override
    public Void visit(Ast.Statement.Expression ast) {
        visit(ast.getExpression());
        if (!(ast.getExpression() instanceof Ast.Expression.Function)) {
            throw new RuntimeException("Only function calls may be expression statements.");
        }
        return null;
    }

    @Override
    public Void visit(Ast.Statement.Declaration ast) {
        ast.getValue().ifPresent(this::visit);
        if (ast.getTypeName().isEmpty() && ast.getValue().isEmpty()) {
            throw new RuntimeException("A declaration requires a type or an initial value.");
        }
        Environment.Type type = ast.getTypeName().map(Environment::getType)
                .orElseGet(() -> ast.getValue().get().getType());
        ast.getValue().ifPresent(value -> requireAssignable(type, value.getType()));
        ast.setVariable(scope.defineVariable(ast.getName(), ast.getName(), type,
                false, Environment.NIL));
        return null;
    }

    @Override
    public Void visit(Ast.Statement.Assignment ast) {
        if (!(ast.getReceiver() instanceof Ast.Expression.Access)) {
            throw new RuntimeException("Assignment receiver must be an access expression.");
        }
        visit(ast.getReceiver());
        visit(ast.getValue());
        Ast.Expression.Access receiver = (Ast.Expression.Access) ast.getReceiver();
        if (receiver.getVariable().getConstant()) {
            throw new RuntimeException("Cannot assign to a constant.");
        }
        requireAssignable(receiver.getType(), ast.getValue().getType());
        return null;
    }

    @Override
    public Void visit(Ast.Statement.If ast) {
        visit(ast.getCondition());
        requireAssignable(Environment.Type.BOOLEAN, ast.getCondition().getType());
        if (ast.getThenStatements().isEmpty()) {
            throw new RuntimeException("An if statement requires at least one then statement.");
        }
        visitStatementsInChildScope(ast.getThenStatements());
        visitStatementsInChildScope(ast.getElseStatements());
        return null;
    }

    @Override
    public Void visit(Ast.Statement.For ast) {
        if (ast.getInitialization() != null) {
            visit(ast.getInitialization());
        }
        visit(ast.getCondition());
        requireAssignable(Environment.Type.BOOLEAN, ast.getCondition().getType());
        if (ast.getIncrement() != null) {
            visit(ast.getIncrement());
        }
        if (ast.getStatements().isEmpty()) {
            throw new RuntimeException("A for statement requires at least one statement.");
        }
        visitStatementsInChildScope(ast.getStatements());
        return null;
    }

    @Override
    public Void visit(Ast.Statement.While ast) {
        visit(ast.getCondition());
        requireAssignable(Environment.Type.BOOLEAN, ast.getCondition().getType());
        visitStatementsInChildScope(ast.getStatements());
        return null;
    }

    @Override
    public Void visit(Ast.Statement.Return ast) {
        if (method == null) {
            throw new RuntimeException("Return statement is outside a method.");
        }
        visit(ast.getValue());
        requireAssignable(method.getFunction().getReturnType(), ast.getValue().getType());
        return null;
    }

    @Override
    public Void visit(Ast.Expression.Literal ast) {
        Object literal = ast.getLiteral();
        Environment.Type type;
        if (literal == null) {
            type = Environment.Type.NIL;
        } else if (literal instanceof Boolean) {
            type = Environment.Type.BOOLEAN;
        } else if (literal instanceof Character) {
            type = Environment.Type.CHARACTER;
        } else if (literal instanceof String) {
            type = Environment.Type.STRING;
        } else if (literal instanceof BigInteger) {
            if (((BigInteger) literal).compareTo(BigInteger.valueOf(Integer.MIN_VALUE)) < 0
                    || ((BigInteger) literal).compareTo(BigInteger.valueOf(Integer.MAX_VALUE)) > 0) {
                throw new RuntimeException("Integer literal is out of range.");
            }
            type = Environment.Type.INTEGER;
        } else if (literal instanceof BigDecimal) {
            if (Double.isInfinite(((BigDecimal) literal).doubleValue())) {
                throw new RuntimeException("Decimal literal is out of range.");
            }
            type = Environment.Type.DECIMAL;
        } else {
            throw new RuntimeException("Unknown literal type.");
        }
        ast.setType(type);
        return null;
    }

    @Override
    public Void visit(Ast.Expression.Group ast) {
        visit(ast.getExpression());
        if (!(ast.getExpression() instanceof Ast.Expression.Binary)) {
            throw new RuntimeException("Only binary expressions may be grouped.");
        }
        ast.setType(ast.getExpression().getType());
        return null;
    }

    @Override
    public Void visit(Ast.Expression.Binary ast) {
        visit(ast.getLeft());
        visit(ast.getRight());
        Environment.Type left = ast.getLeft().getType();
        Environment.Type right = ast.getRight().getType();
        switch (ast.getOperator()) {
            case "&&":
            case "||":
            case "AND":
            case "OR":
                requireAssignable(Environment.Type.BOOLEAN, left);
                requireAssignable(Environment.Type.BOOLEAN, right);
                ast.setType(Environment.Type.BOOLEAN);
                break;
            case "<":
            case "<=":
            case ">":
            case ">=":
            case "==":
            case "!=":
                requireAssignable(Environment.Type.COMPARABLE, left);
                requireAssignable(Environment.Type.COMPARABLE, right);
                requireAssignable(left, right);
                requireAssignable(right, left);
                ast.setType(Environment.Type.BOOLEAN);
                break;
            case "+":
                if (left.equals(Environment.Type.STRING) || right.equals(Environment.Type.STRING)) {
                    ast.setType(Environment.Type.STRING);
                } else {
                    requireNumeric(left, right);
                    ast.setType(left);
                }
                break;
            case "-":
            case "*":
            case "/":
                requireNumeric(left, right);
                ast.setType(left);
                break;
            default:
                throw new RuntimeException("Unknown binary operator " + ast.getOperator() + ".");
        }
        return null;
    }

    @Override
    public Void visit(Ast.Expression.Access ast) {
        if (ast.getReceiver().isPresent()) {
            visit(ast.getReceiver().get());
            ast.setVariable(ast.getReceiver().get().getType().getField(ast.getName()));
        } else {
            ast.setVariable(scope.lookupVariable(ast.getName()));
        }
        return null;
    }

    @Override
    public Void visit(Ast.Expression.Function ast) {
        ast.getReceiver().ifPresent(this::visit);
        ast.getArguments().forEach(this::visit);
        Environment.Function function = ast.getReceiver()
                .map(receiver -> receiver.getType().getFunction(ast.getName(), ast.getArguments().size()))
                .orElseGet(() -> scope.lookupFunction(ast.getName(), ast.getArguments().size()));
        ast.setFunction(function);
        int parameterOffset = ast.getReceiver().isPresent() ? 1 : 0;
        for (int i = 0; i < ast.getArguments().size(); i++) {
            requireAssignable(function.getParameterTypes().get(i + parameterOffset),
                    ast.getArguments().get(i).getType());
        }
        return null;
    }

    public static void requireAssignable(Environment.Type target, Environment.Type type) {
        if (target.equals(Environment.Type.ANY) || target.equals(type)) {
            return;
        }
        if (target.equals(Environment.Type.COMPARABLE)
                && (type.equals(Environment.Type.INTEGER)
                || type.equals(Environment.Type.DECIMAL)
                || type.equals(Environment.Type.CHARACTER)
                || type.equals(Environment.Type.STRING))) {
            return;
        }
        throw new RuntimeException("Type " + type.getName() + " is not assignable to " + target.getName() + ".");
    }

    private void visitStatementsInChildScope(List<Ast.Statement> statements) {
        Scope previous = scope;
        scope = new Scope(previous);
        try {
            statements.forEach(this::visit);
        } finally {
            scope = previous;
        }
    }

    private static void requireNumeric(Environment.Type left, Environment.Type right) {
        if (!(left.equals(Environment.Type.INTEGER) || left.equals(Environment.Type.DECIMAL))) {
            throw new RuntimeException("Expected an Integer or Decimal.");
        }
        requireAssignable(left, right);
    }

}
