package miaulang.semantic;

import miaulang.parser.ast.Ast.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Analisador Semantico da MiauLang.
 *
 * Percorre a AST construida pelo parser e realiza:
 *
 *   1. Construcao da Tabela de Simbolos com escopos aninhados (blocos
 *      delimitados por '{' '}' criam novos escopos).
 *
 *   2. Verificacao de declaracao previa: toda variavel usada em atribuicao,
 *      expressao, print, read ou condicao deve ter sido declarada em algum
 *      escopo enclosante.
 *
 *   3. Verificacao de redeclaracao no mesmo escopo.
 *
 *   4. Verificacao de tipos (type checking):
 *        - operadores '+','-','*','/' exigem operandos INT, produzem INT;
 *        - operadores '<','>','<=','>=' exigem operandos INT, produzem BOOL;
 *        - operadores '==','!=' exigem operandos do mesmo tipo, produzem BOOL;
 *        - 'purr'/'nya' exigem condicao do tipo BOOL;
 *        - atribuicao exige tipos compativeis entre lado direito e esquerdo;
 *        - 'mrow' exige variavel do tipo INT (entrada numerica);
 *        - 'meow' aceita STRING literal ou qualquer expressao INT/BOOL.
 *
 * Os erros encontrados sao acumulados em uma lista (em vez de abortar na
 * primeira ocorrencia), permitindo ao usuario corrigir varios problemas de
 * uma so vez.
 */
public final class SemanticAnalyzer {

    private final SymbolTable symbols = new SymbolTable();
    private final List<String> errors = new ArrayList<>();

    public SymbolTable analyze(Program program) {
        for (Stmt s : program.statements) checkStmt(s);
        if (!errors.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            sb.append("Foram encontrados ").append(errors.size())
              .append(" erro(s) semantico(s):\n");
            for (String e : errors) sb.append("  - ").append(e).append('\n');
            throw new RuntimeException(sb.toString());
        }
        return symbols;
    }

    public SymbolTable getSymbols() { return symbols; }

    // ----------------------- Comandos -----------------------

    private void checkStmt(Stmt s) {
        if (s instanceof Declaration) checkDeclaration((Declaration) s);
        else if (s instanceof Assignment) checkAssignment((Assignment) s);
        else if (s instanceof If) checkIf((If) s);
        else if (s instanceof While) checkWhile((While) s);
        else if (s instanceof Print) checkPrint((Print) s);
        else if (s instanceof Read) checkRead((Read) s);
        else if (s instanceof Block) checkBlock((Block) s);
        else error(s.line, "comando desconhecido na AST: " + s.getClass().getSimpleName());
    }

    private void checkDeclaration(Declaration d) {
        if (!symbols.declare(d.name, d.type)) {
            error(d.line, "variavel '" + d.name +
                    "' ja declarada neste escopo");
        }
    }

    private void checkAssignment(Assignment a) {
        SymbolTable.Symbol sym = symbols.lookup(a.name);
        Type rhs = checkExpr(a.value);
        if (sym == null) {
            error(a.line, "variavel '" + a.name + "' nao declarada");
            return;
        }
        if (rhs != Type.ERROR && rhs != sym.type) {
            error(a.line, "atribuicao incompativel: '" + a.name +
                    "' e do tipo " + sym.type.label() +
                    " mas recebe " + rhs.label());
        }
    }

    private void checkIf(If s) {
        Type c = checkExpr(s.condition);
        if (c != Type.ERROR && c != Type.BOOL) {
            error(s.line, "condicao de 'purr' deve ser booleana, mas e " + c.label());
        }
        checkBlock(s.thenBlock);
        if (s.elseBlock != null) checkBlock(s.elseBlock);
    }

    private void checkWhile(While s) {
        Type c = checkExpr(s.condition);
        if (c != Type.ERROR && c != Type.BOOL) {
            error(s.line, "condicao de 'nya' deve ser booleana, mas e " + c.label());
        }
        checkBlock(s.body);
    }

    private void checkPrint(Print p) {
        if (p.expr != null) {
            Type t = checkExpr(p.expr);
            if (t == Type.ERROR) return;
        }
        // strings literais nao precisam de checagem
    }

    private void checkRead(Read r) {
        SymbolTable.Symbol sym = symbols.lookup(r.name);
        if (sym == null) {
            error(r.line, "variavel '" + r.name + "' nao declarada em mrow");
            return;
        }
        if (sym.type != Type.INT) {
            error(r.line, "mrow so suporta variaveis inteiras, mas '" +
                    r.name + "' e " + sym.type.label());
        }
    }

    private void checkBlock(Block b) {
        symbols.enterScope();
        for (Stmt s : b.statements) checkStmt(s);
        symbols.exitScope();
    }

    // ----------------------- Expressoes -----------------------

    private Type checkExpr(Expr e) {
        if (e instanceof NumberLit) {
            e.type = Type.INT;
            return Type.INT;
        }
        if (e instanceof BoolLit) {
            e.type = Type.BOOL;
            return Type.BOOL;
        }
        if (e instanceof Identifier) {
            Identifier id = (Identifier) e;
            SymbolTable.Symbol sym = symbols.lookup(id.name);
            if (sym == null) {
                error(e.line, "variavel '" + id.name + "' nao declarada");
                e.type = Type.ERROR;
                return Type.ERROR;
            }
            e.type = sym.type;
            return sym.type;
        }
        if (e instanceof BinaryOp) {
            BinaryOp b = (BinaryOp) e;
            Type lt = checkExpr(b.left);
            Type rt = checkExpr(b.right);
            Type result = checkBinaryOp(b, lt, rt);
            e.type = result;
            return result;
        }
        error(e.line, "expressao desconhecida: " + e.getClass().getSimpleName());
        e.type = Type.ERROR;
        return Type.ERROR;
    }

    private Type checkBinaryOp(BinaryOp b, Type lt, Type rt) {
        if (lt == Type.ERROR || rt == Type.ERROR) return Type.ERROR;
        String op = b.op;
        switch (op) {
            case "+": case "-": case "*": case "/":
                if (lt == Type.INT && rt == Type.INT) return Type.INT;
                error(b.line, "operador '" + op +
                        "' requer dois inteiros, mas recebeu " +
                        lt.label() + " e " + rt.label());
                return Type.ERROR;

            case "<": case ">": case "<=": case ">=":
                if (lt == Type.INT && rt == Type.INT) return Type.BOOL;
                error(b.line, "operador '" + op +
                        "' requer dois inteiros, mas recebeu " +
                        lt.label() + " e " + rt.label());
                return Type.ERROR;

            case "==": case "!=":
                if (lt == rt) return Type.BOOL;
                error(b.line, "operador '" + op +
                        "' requer operandos do mesmo tipo, mas recebeu " +
                        lt.label() + " e " + rt.label());
                return Type.ERROR;

            default:
                error(b.line, "operador desconhecido '" + op + "'");
                return Type.ERROR;
        }
    }

    // ----------------------- Erros -----------------------

    private void error(int line, String msg) {
        errors.add("linha " + line + ": " + msg);
    }
}
