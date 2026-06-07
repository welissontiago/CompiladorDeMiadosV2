package miaulang.ir;

/**
 * Instrucao de Codigo de Tres Enderecos (Three-Address Code).
 *
 * Cada instrucao tem o formato generico:   op  dest, arg1, arg2
 * onde dest/arg1/arg2 podem ser nulos dependendo da operacao.
 *
 * Operacoes suportadas (Op):
 *   ADD/SUB/MUL/DIV   dest = arg1 OP arg2
 *   EQ/NE/LT/GT/LE/GE dest = arg1 OP arg2  (resultado 0/1)
 *   ASSIGN            dest = arg1
 *   LABEL             marca um destino de desvio (no nome dest)
 *   GOTO              salto incondicional para o label dest
 *   IFFALSE           se arg1 == 0, salta para o label dest
 *   PRINT             imprime arg1
 *   PRINTS            imprime literal string (em arg1 como texto)
 *   READ              le inteiro e armazena em dest
 *   HALT              encerra execucao
 */
public final class TACInstruction {

    public enum Op {
        ADD, SUB, MUL, DIV,
        EQ, NE, LT, GT, LE, GE,
        ASSIGN,
        LABEL, GOTO, IFFALSE,
        PRINT, PRINTS, READ,
        HALT
    }

    public final Op op;
    public final String dest;
    public final String arg1;
    public final String arg2;

    public TACInstruction(Op op, String dest, String arg1, String arg2) {
        this.op = op;
        this.dest = dest;
        this.arg1 = arg1;
        this.arg2 = arg2;
    }

    /** Indica se 's' representa um literal inteiro (constante). */
    public static boolean isIntLiteral(String s) {
        if (s == null || s.isEmpty()) return false;
        int i = 0;
        if (s.charAt(0) == '-') {
            if (s.length() == 1) return false;
            i = 1;
        }
        for (; i < s.length(); i++) {
            if (!Character.isDigit(s.charAt(i))) return false;
        }
        return true;
    }

    /** Indica se 'name' e um temporario gerado pelo IR (t0, t1, ...). */
    public static boolean isTemp(String name) {
        return name != null && name.length() >= 2
            && name.charAt(0) == 't'
            && Character.isDigit(name.charAt(1));
    }

    @Override
    public String toString() {
        switch (op) {
            case LABEL:   return dest + ":";
            case GOTO:    return "    goto " + dest;
            case IFFALSE: return "    ifFalse " + arg1 + " goto " + dest;
            case ASSIGN:  return "    " + dest + " = " + arg1;
            case PRINT:   return "    print " + arg1;
            case PRINTS:  return "    prints \"" + arg1 + "\"";
            case READ:    return "    read " + dest;
            case HALT:    return "    halt";
            default:
                return "    " + dest + " = " + arg1 + " " + symbol() + " " + arg2;
        }
    }

    private String symbol() {
        switch (op) {
            case ADD: return "+";
            case SUB: return "-";
            case MUL: return "*";
            case DIV: return "/";
            case EQ:  return "==";
            case NE:  return "!=";
            case LT:  return "<";
            case GT:  return ">";
            case LE:  return "<=";
            case GE:  return ">=";
            default:  return "?";
        }
    }
}
