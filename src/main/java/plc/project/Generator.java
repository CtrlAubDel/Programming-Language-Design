package plc.project;

import java.io.PrintWriter;
import java.util.List;

public final class Generator implements Ast.Visitor<Void> {

    private final PrintWriter writer;
    private int indent = 0;

    public Generator(PrintWriter writer) {
        this.writer = writer;
    }

    private void print(Object... objects) {
        for (Object object : objects) {
            if (object instanceof Ast) {
                visit((Ast) object);
            } else {
                writer.write(object.toString());
            }
        }
    }

    private void newline(int indent) {
        writer.println();
        for (int i = 0; i < indent; i++) {
            writer.write("    ");
        }
    }

    @Override
    public Void visit(Ast.Source ast) {
        print("public class Main {");
        indent++;

        for (Ast.Field field : ast.getFields()) {
            newline(indent);
            visit(field);
        }

        newline(0);
        newline(indent);
        print("public static void main(String[] args) {");
        newline(indent + 1);
        print("System.exit(new Main().main());");
        newline(indent);
        print("}");

        for (Ast.Method method : ast.getMethods()) {
            newline(0);
            newline(indent);
            visit(method);
        }

        newline(0);
        newline(0);
        indent--;
        print("}");
        return null;
    }

    @Override
    public Void visit(Ast.Field ast) {
        if (ast.getConstant()) {
            print("final ");
        }
        print(ast.getVariable().getType().getJvmName(), " ", ast.getVariable().getJvmName());
        if (ast.getValue().isPresent()) {
            print(" = ", ast.getValue().get());
        }
        print(";");
        return null;
    }

    @Override
    public Void visit(Ast.Method ast) {
        print(ast.getFunction().getReturnType().getJvmName(), " ", ast.getFunction().getJvmName(), "(");
        for (int i = 0; i < ast.getParameters().size(); i++) {
            if (i > 0) {
                print(", ");
            }
            print(ast.getFunction().getParameterTypes().get(i).getJvmName(), " ", ast.getParameters().get(i));
        }
        print(") {");
        printBlock(ast.getStatements());
        return null;
    }

    @Override
    public Void visit(Ast.Statement.Expression ast) {
        print(ast.getExpression(), ";");
        return null;
    }

    @Override
    public Void visit(Ast.Statement.Declaration ast) {
        print(ast.getVariable().getType().getJvmName(), " ", ast.getVariable().getJvmName());
        if (ast.getValue().isPresent()) {
            print(" = ", ast.getValue().get());
        }
        print(";");
        return null;
    }

    @Override
    public Void visit(Ast.Statement.Assignment ast) {
        print(ast.getReceiver(), " = ", ast.getValue(), ";");
        return null;
    }

    @Override
    public Void visit(Ast.Statement.If ast) {
        print("if (", ast.getCondition(), ") {");
        printBlock(ast.getThenStatements());
        if (!ast.getElseStatements().isEmpty()) {
            print(" else {");
            printBlock(ast.getElseStatements());
        }
        return null;
    }

    @Override
    public Void visit(Ast.Statement.For ast) {
        print("for ( ");
        if (ast.getInitialization() != null) {
            print(ast.getInitialization());
            print(" ");
        } else {
            print("; ");
        }
        print(ast.getCondition(), ";");
        if (ast.getIncrement() != null) {
            print(" ");
            printForIncrement(ast.getIncrement());
            print(" ");
        } else {
            print(" ");
        }
        print(") {");
        printBlock(ast.getStatements());
        return null;
    }

    @Override
    public Void visit(Ast.Statement.While ast) {
        print("while (", ast.getCondition(), ") {");
        printBlock(ast.getStatements());
        return null;
    }

    @Override
    public Void visit(Ast.Statement.Return ast) {
        print("return ", ast.getValue(), ";");
        return null;
    }

    @Override
    public Void visit(Ast.Expression.Literal ast) {
        Object literal = ast.getLiteral();
        if (literal == null) {
            print("null");
        } else if (literal instanceof Character) {
            print("'", literal, "'");
        } else if (literal instanceof String) {
            print("\"", literal, "\"");
        } else {
            print(literal);
        }
        return null;
    }

    @Override
    public Void visit(Ast.Expression.Group ast) {
        print("(", ast.getExpression(), ")");
        return null;
    }

    @Override
    public Void visit(Ast.Expression.Binary ast) {
        String operator = ast.getOperator();
        if (operator.equals("AND")) {
            operator = "&&";
        } else if (operator.equals("OR")) {
            operator = "||";
        }
        print(ast.getLeft(), " ", operator, " ", ast.getRight());
        return null;
    }

    @Override
    public Void visit(Ast.Expression.Access ast) {
        if (ast.getReceiver().isPresent()) {
            print(ast.getReceiver().get(), ".");
        }
        print(ast.getVariable().getJvmName());
        return null;
    }

    @Override
    public Void visit(Ast.Expression.Function ast) {
        if (ast.getReceiver().isPresent()) {
            print(ast.getReceiver().get(), ".");
        }
        print(ast.getFunction().getJvmName(), "(");
        for (int i = 0; i < ast.getArguments().size(); i++) {
            if (i > 0) {
                print(", ");
            }
            print(ast.getArguments().get(i));
        }
        print(")");
        return null;
    }

    private void printBlock(List<Ast.Statement> statements) {
        if (statements.isEmpty()) {
            print("}");
            return;
        }

        indent++;
        for (Ast.Statement statement : statements) {
            newline(indent);
            visit(statement);
        }
        indent--;
        newline(indent);
        print("}");
    }

    private void printForIncrement(Ast.Statement statement) {
        if (statement instanceof Ast.Statement.Assignment) {
            Ast.Statement.Assignment assignment = (Ast.Statement.Assignment) statement;
            print(assignment.getReceiver(), " = ", assignment.getValue());
        } else if (statement instanceof Ast.Statement.Expression) {
            print(((Ast.Statement.Expression) statement).getExpression());
        } else {
            throw new IllegalArgumentException("Unsupported for-loop increment.");
        }
    }
}
