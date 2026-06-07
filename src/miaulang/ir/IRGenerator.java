package miaulang.ir;

import miaulang.ir.TACInstruction.Op;
import miaulang.parser.ast.Ast.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Gerador de Codigo Intermediario (TAC) para a MiauLang.
 *
 * Percorre a AST anotada pela Analise Semantica e emite uma sequencia de
 * instrucoes Three-Address Code. Estrategias usadas:
 *
 *   - Expressoes complexas sao decompostas em temporarios t0, t1, ...
 *     produzidos por newTemp().
 *
 *   - 'purr' (if) e 'nya' (while) sao traduzidos com saltos condicionais
 *     IFFALSE e labels L0, L1, ... produzidos por newLabel().
 *
 *   - Booleanos sao representados como inteiros (0 = false, 1 = true).
 *
 *   - O nome usado para uma variavel da MiauLang e o proprio identificador
 *     do programa-fonte; o code generator final fara a traducao para
 *     slots da VM.
 */
public final class IRGenerator {

    private final List<TACInstruction> code = new ArrayList<>();
    private int tempCounter = 0;
    private int labelCounter = 0;

    /** Mapa para detectar conflitos com nomes de variaveis do usuario. */
    private final Map<String, Boolean> reservedTemps = new HashMap<>();

    public List<TACInstruction> generate(Program program) {
        for (Stmt s : program.statements) genStmt(s);
        emit(Op.HALT, null, null, null);
        return code;
    }

    private String newTemp() {
        String t;
        do {
            t = "t" + (tempCounter++);
        } while (reservedTemps.containsKey(t));
        return t;
    }

    private String newLabel() {
        return "L" + (labelCounter++);
    }

    private void emit(Op op, String dest, String a1, String a2) {
        code.add(new TACInstruction(op, dest, a1, a2));
    }

    // ----------------------- Comandos -----------------------

    private void genStmt(Stmt s) {
        if (s instanceof Declaration) {
            // Declaracao nao gera codigo (apenas reserva slot na tabela de simbolos).
            // Marca o nome para evitar colisao com temporarios.
            Declaration d = (Declaration) s;
            reservedTemps.put(d.name, Boolean.TRUE);
        } else if (s instanceof Assignment) {
            genAssignment((Assignment) s);
        } else if (s instanceof If) {
            genIf((If) s);
        } else if (s instanceof While) {
            genWhile((While) s);
        } else if (s instanceof Print) {
            genPrint((Print) s);
        } else if (s instanceof Read) {
            genRead((Read) s);
        } else if (s instanceof Block) {
            for (Stmt st : ((Block) s).statements) genStmt(st);
        } else {
            throw new IllegalStateException("comando desconhecido no IR");
        }
    }

    private void genAssignment(Assignment a) {
        String rhs = genExpr(a.value);
        emit(Op.ASSIGN, a.name, rhs, null);
    }

    private void genIf(If s) {
        String labelElse = newLabel();
        String labelEnd  = newLabel();

        String cond = genExpr(s.condition);
        emit(Op.IFFALSE, labelElse, cond, null);

        for (Stmt st : s.thenBlock.statements) genStmt(st);
        emit(Op.GOTO, labelEnd, null, null);

        emit(Op.LABEL, labelElse, null, null);
        if (s.elseBlock != null) {
            for (Stmt st : s.elseBlock.statements) genStmt(st);
        }

        emit(Op.LABEL, labelEnd, null, null);
    }

    private void genWhile(While s) {
        String labelStart = newLabel();
        String labelEnd   = newLabel();

        emit(Op.LABEL, labelStart, null, null);
        String cond = genExpr(s.condition);
        emit(Op.IFFALSE, labelEnd, cond, null);

        for (Stmt st : s.body.statements) genStmt(st);
        emit(Op.GOTO, labelStart, null, null);

        emit(Op.LABEL, labelEnd, null, null);
    }

    private void genPrint(Print p) {
        if (p.expr != null) {
            String v = genExpr(p.expr);
            emit(Op.PRINT, null, v, null);
        } else {
            emit(Op.PRINTS, null, p.literal, null);
        }
    }

    private void genRead(Read r) {
        emit(Op.READ, r.name, null, null);
    }

    // ----------------------- Expressoes -----------------------

    private String genExpr(Expr e) {
        if (e instanceof NumberLit) {
            return Integer.toString(((NumberLit) e).value);
        }
        if (e instanceof BoolLit) {
            return ((BoolLit) e).value ? "1" : "0";
        }
        if (e instanceof Identifier) {
            return ((Identifier) e).name;
        }
        if (e instanceof BinaryOp) {
            BinaryOp b = (BinaryOp) e;
            String l = genExpr(b.left);
            String r = genExpr(b.right);
            String t = newTemp();
            emit(opFor(b.op), t, l, r);
            return t;
        }
        throw new IllegalStateException("expressao desconhecida no IR");
    }

    private Op opFor(String op) {
        switch (op) {
            case "+":  return Op.ADD;
            case "-":  return Op.SUB;
            case "*":  return Op.MUL;
            case "/":  return Op.DIV;
            case "==": return Op.EQ;
            case "!=": return Op.NE;
            case "<":  return Op.LT;
            case ">":  return Op.GT;
            case "<=": return Op.LE;
            case ">=": return Op.GE;
            default:
                throw new IllegalStateException("operador desconhecido: " + op);
        }
    }
}
