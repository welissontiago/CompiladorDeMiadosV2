package miaulang;

import miaulang.parser.ast.Ast;
import miaulang.parser.ast.Ast.*;

/**
 * Impressor de AST para fins de depuracao.
 *
 * Renderiza a arvore em formato indentado, mostrando o tipo de cada no
 * e seus filhos. Acessivel pela flag --ast do Main.
 */
public final class AstPrinter {

    private AstPrinter() {}

    public static void print(Ast.Program program) {
        System.out.println("Program");
        for (Stmt s : program.statements) printStmt(s, 1);
    }

    private static void printStmt(Stmt s, int depth) {
        if (s instanceof Declaration) {
            Declaration d = (Declaration) s;
            indent(depth);
            System.out.println("Declaration(" + d.type.label() + " " + d.name + ")");
        } else if (s instanceof Assignment) {
            Assignment a = (Assignment) s;
            indent(depth);
            System.out.println("Assignment(" + a.name + " = ...)");
            printExpr(a.value, depth + 1);
        } else if (s instanceof If) {
            If i = (If) s;
            indent(depth);
            System.out.println("If");
            indent(depth + 1); System.out.println("condition:");
            printExpr(i.condition, depth + 2);
            indent(depth + 1); System.out.println("then:");
            for (Stmt st : i.thenBlock.statements) printStmt(st, depth + 2);
            if (i.elseBlock != null) {
                indent(depth + 1); System.out.println("else:");
                for (Stmt st : i.elseBlock.statements) printStmt(st, depth + 2);
            }
        } else if (s instanceof While) {
            While w = (While) s;
            indent(depth);
            System.out.println("While");
            indent(depth + 1); System.out.println("condition:");
            printExpr(w.condition, depth + 2);
            indent(depth + 1); System.out.println("body:");
            for (Stmt st : w.body.statements) printStmt(st, depth + 2);
        } else if (s instanceof Print) {
            Print p = (Print) s;
            indent(depth);
            if (p.expr != null) {
                System.out.println("Print");
                printExpr(p.expr, depth + 1);
            } else {
                System.out.println("Print(\"" + p.literal + "\")");
            }
        } else if (s instanceof Read) {
            Read r = (Read) s;
            indent(depth);
            System.out.println("Read(" + r.name + ")");
        } else if (s instanceof Block) {
            Block b = (Block) s;
            indent(depth);
            System.out.println("Block");
            for (Stmt st : b.statements) printStmt(st, depth + 1);
        }
    }

    private static void printExpr(Expr e, int depth) {
        if (e instanceof NumberLit) {
            indent(depth); System.out.println("Number(" + ((NumberLit) e).value + ")");
        } else if (e instanceof BoolLit) {
            indent(depth); System.out.println("Bool(" + ((BoolLit) e).value + ")");
        } else if (e instanceof Identifier) {
            indent(depth); System.out.println("Ident(" + ((Identifier) e).name + ")");
        } else if (e instanceof BinaryOp) {
            BinaryOp b = (BinaryOp) e;
            indent(depth); System.out.println("BinaryOp(" + b.op + ")");
            printExpr(b.left,  depth + 1);
            printExpr(b.right, depth + 1);
        }
    }

    private static void indent(int depth) {
        for (int i = 0; i < depth; i++) System.out.print("  ");
    }
}
