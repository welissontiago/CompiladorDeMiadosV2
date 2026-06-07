package miaulang.codegen;

/**
 * Instrucao da Maquina Virtual MiauVM (bytecode stack-based).
 *
 * Conjunto de opcodes:
 *
 *   PUSH n       empilha a constante inteira n
 *   LOAD slot    empilha o valor da variavel armazenada em 'slot'
 *   STORE slot   desempilha topo e armazena na variavel 'slot'
 *   ADD/SUB/MUL/DIV   desempilha b, depois a; empilha (a OP b)
 *   EQ/NE/LT/GT/LE/GE idem, empilhando 0/1
 *   JMP addr     PC = addr
 *   JZ  addr     desempilha; se 0  -> PC = addr
 *   JNZ addr     desempilha; se !=0 -> PC = addr
 *   PRINT        desempilha e imprime na saida padrao (com \n)
 *   PRINTS sIdx  imprime a string da tabela de literais no indice sIdx
 *   READ slot    le inteiro da entrada padrao e grava em 'slot'
 *   HALT         encerra execucao
 *
 * Para fins didaticos a instrucao guarda o opcode e um unico operando
 * inteiro. O 'label' (somente em montagem) e usado para resolucao de
 * enderecos antes da execucao.
 */
public final class Instruction {

    public enum OpCode {
        PUSH, LOAD, STORE,
        ADD, SUB, MUL, DIV,
        EQ, NE, LT, GT, LE, GE,
        JMP, JZ, JNZ,
        PRINT, PRINTS, READ,
        HALT
    }

    public final OpCode op;
    public final int    operand;
    /** Apenas usado durante a fase de montagem; em runtime e null. */
    public final String label;

    public Instruction(OpCode op, int operand) {
        this(op, operand, null);
    }

    public Instruction(OpCode op, int operand, String label) {
        this.op = op;
        this.operand = operand;
        this.label = label;
    }

    public boolean hasOperand() {
        switch (op) {
            case PUSH: case LOAD: case STORE:
            case JMP:  case JZ:   case JNZ:
            case PRINTS: case READ:
                return true;
            default:
                return false;
        }
    }

    @Override
    public String toString() {
        if (hasOperand()) return String.format("%-7s %d", op, operand);
        return op.toString();
    }
}
