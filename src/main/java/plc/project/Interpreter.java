package plc.project;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;


public class Interpreter implements Ast.Visitor<Environment.PlcObject> {

    private Scope scope = new Scope(null);

    public Interpreter(Scope parent) {
        scope = new Scope(parent);
        scope.defineFunction("print", 1, args -> {
            System.out.println(args.get(0).getValue());
            return Environment.NIL;
        });
    }

    public Scope getScope() {
        return scope;
    }

    @Override
    public Environment.PlcObject visit(Ast.Source ast) {
        for (Ast.Field field : ast.getFields()) {
            visit(field);
        }
        for (Ast.Method method : ast.getMethods()) {
            visit(method);
        }
        return scope.lookupFunction("main", 0).invoke(List.of());
    }

    @Override
    public Environment.PlcObject visit(Ast.Field ast) {
        Environment.PlcObject value = ast.getValue().map(this::visit).orElse(Environment.NIL);
        scope.defineVariable(ast.getName(), ast.getConstant(), value);
        return Environment.NIL;
    }

    @Override
    public Environment.PlcObject visit(Ast.Method ast) {
        Scope parent = scope;
        scope.defineFunction(ast.getName(), ast.getParameters().size(), arguments -> {
            Scope previous = scope;
            scope = new Scope(parent);
            try {
                for (int i = 0; i < ast.getParameters().size(); i++) {
                    scope.defineVariable(ast.getParameters().get(i), false, arguments.get(i));
                }
                for (Ast.Statement statement : ast.getStatements()) {
                    visit(statement);
                }
                return Environment.NIL;
            } catch (Return returnValue) {
                return returnValue.value;
            } finally {
                scope = previous;
            }
        });
        return Environment.NIL;
    }

    @Override
    public Environment.PlcObject visit(Ast.Statement.Expression ast) {
        visit(ast.getExpression());
        return Environment.NIL;
    }

    @Override
    public Environment.PlcObject visit(Ast.Statement.Declaration ast) {
        Environment.PlcObject value = ast.getValue().map(this::visit).orElse(Environment.NIL);
        scope.defineVariable(ast.getName(), false, value);
        return Environment.NIL;
    }

    @Override
    public Environment.PlcObject visit(Ast.Statement.Assignment ast) {
        if (!(ast.getReceiver() instanceof Ast.Expression.Access)) {
            throw new RuntimeException("Assignment receiver must be an access expression.");
        }
        Ast.Expression.Access receiver = (Ast.Expression.Access) ast.getReceiver();
        Environment.PlcObject value = visit(ast.getValue());
        if (receiver.getReceiver().isPresent()) {
            Environment.PlcObject object = visit(receiver.getReceiver().get());
            object.setField(receiver.getName(), value);
        } else {
            scope.lookupVariable(receiver.getName()).setValue(value);
        }
        return Environment.NIL;
    }

    @Override
    public Environment.PlcObject visit(Ast.Statement.If ast) {
        boolean condition = requireType(Boolean.class, visit(ast.getCondition()));
        Scope previous = scope;
        scope = new Scope(previous);
        try {
            List<Ast.Statement> statements = condition ? ast.getThenStatements() : ast.getElseStatements();
            for (Ast.Statement statement : statements) {
                visit(statement);
            }
        } finally {
            scope = previous;
        }
        return Environment.NIL;
    }

    @Override
    public Environment.PlcObject visit(Ast.Statement.For ast) {
        Scope previous = scope;
        scope = new Scope(previous);
        try {
            if (ast.getInitialization() != null) {
                visit(ast.getInitialization());
            }
            while (requireType(Boolean.class, visit(ast.getCondition()))) {
                for (Ast.Statement statement : ast.getStatements()) {
                    visit(statement);
                }
                if (ast.getIncrement() != null) {
                    visit(ast.getIncrement());
                }
            }
        } finally {
            scope = previous;
        }
        return Environment.NIL;
    }

    @Override
    public Environment.PlcObject visit(Ast.Statement.While ast) {
        while (requireType(Boolean.class, visit(ast.getCondition()))) {
            Scope previous = scope;
            scope = new Scope(previous);
            try {
                for (Ast.Statement statement : ast.getStatements()) {
                    visit(statement);
                }
            } finally {
                scope = previous;
            }
        }
        return Environment.NIL;
    }

    @Override
    public Environment.PlcObject visit(Ast.Statement.Return ast) {
        throw new Return(visit(ast.getValue()));
    }

    @Override
    public Environment.PlcObject visit(Ast.Expression.Literal ast) {
        return ast.getLiteral() == null ? Environment.NIL : Environment.create(ast.getLiteral());
    }

    @Override
    public Environment.PlcObject visit(Ast.Expression.Group ast) {
        return visit(ast.getExpression());
    }

    @Override
    public Environment.PlcObject visit(Ast.Expression.Binary ast) {
        Environment.PlcObject left = visit(ast.getLeft());

        switch (ast.getOperator()) {
            case "&&":
            case "AND": {
                boolean leftValue = requireType(Boolean.class, left);
                return Environment.create(
                        leftValue && requireType(Boolean.class, visit(ast.getRight())));
            }
            case "||":
            case "OR": {
                boolean leftValue = requireType(Boolean.class, left);
                return Environment.create(
                        leftValue || requireType(Boolean.class, visit(ast.getRight())));
            }
            case "==":
                return Environment.create(
                        Objects.equals(left.getValue(), visit(ast.getRight()).getValue()));
            case "!=":
                return Environment.create(
                        !Objects.equals(left.getValue(), visit(ast.getRight()).getValue()));
        }

        Environment.PlcObject right = visit(ast.getRight());

        switch (ast.getOperator()) {
            case "<":
            case "<=":
            case ">":
            case ">=": {
                Comparable<Object> leftValue = requireType(Comparable.class, left);
                if (!left.getValue().getClass().equals(right.getValue().getClass())) {
                    throw new RuntimeException("Comparable values must have the same type.");
                }
                int comparison = leftValue.compareTo(right.getValue());
                return Environment.create(ast.getOperator().equals("<") ? comparison < 0
                        : ast.getOperator().equals("<=") ? comparison <= 0
                        : ast.getOperator().equals(">") ? comparison > 0 : comparison >= 0);
            }
            case "+":
                if (left.getValue() instanceof String || right.getValue() instanceof String) {
                    return Environment.create(String.valueOf(left.getValue()) + String.valueOf(right.getValue()));
                }
                return Environment.create(number(left, right, "+"));
            case "-":
            case "*":
            case "/":
                return Environment.create(number(left, right, ast.getOperator()));
            default:
                throw new RuntimeException("Unsupported binary operator: " + ast.getOperator());
        }
    }

    @Override
    public Environment.PlcObject visit(Ast.Expression.Access ast) {
        if (ast.getReceiver().isPresent()) {
            Environment.PlcObject object = visit(ast.getReceiver().get());
            return object.getField(ast.getName()).getValue();
        }
        return scope.lookupVariable(ast.getName()).getValue();
    }

    @Override
    public Environment.PlcObject visit(Ast.Expression.Function ast) {
        List<Environment.PlcObject> arguments = new ArrayList<>();
        for (Ast.Expression argument : ast.getArguments()) {
            arguments.add(visit(argument));
        }
        if (ast.getReceiver().isPresent()) {
            Environment.PlcObject receiver = visit(ast.getReceiver().get());
            return receiver.callMethod(ast.getName(), arguments);
        }
        return scope.lookupFunction(ast.getName(), arguments.size()).invoke(arguments);
    }

    private static Object number(Environment.PlcObject left, Environment.PlcObject right, String operator) {
        if (left.getValue() instanceof BigInteger) {
            BigInteger leftValue = requireType(BigInteger.class, left);
            BigInteger rightValue = requireType(BigInteger.class, right);
            switch (operator) {
                case "+": return leftValue.add(rightValue);
                case "-": return leftValue.subtract(rightValue);
                case "*": return leftValue.multiply(rightValue);
                case "/":
                    if (rightValue.equals(BigInteger.ZERO)) throw new RuntimeException("Cannot divide by zero.");
                    return leftValue.divide(rightValue);
            }
        } else if (left.getValue() instanceof BigDecimal) {
            BigDecimal leftValue = requireType(BigDecimal.class, left);
            BigDecimal rightValue = requireType(BigDecimal.class, right);
            switch (operator) {
                case "+": return leftValue.add(rightValue);
                case "-": return leftValue.subtract(rightValue);
                case "*": return leftValue.multiply(rightValue);
                case "/":
                    if (rightValue.compareTo(BigDecimal.ZERO) == 0) throw new RuntimeException("Cannot divide by zero.");
                    return leftValue.divide(rightValue, RoundingMode.HALF_EVEN);
            }
        }
        throw new RuntimeException("Expected matching numeric types.");
    }

    /**
     * Helper function to ensure an object is of the appropriate type.
     */
    private static <T> T requireType(Class<T> type, Environment.PlcObject object) {
        if (type.isInstance(object.getValue())) {
            return type.cast(object.getValue());
        } else {
            throw new RuntimeException("Expected type " + type.getName() + ", received " + object.getValue().getClass().getName() + ".");
        }
    }

    /**
     * Exception class for returning values.
     */
    public static class Return extends RuntimeException {

        private final Environment.PlcObject value;

        private Return(Environment.PlcObject value) {
            this.value = value;
        }

    }

}
