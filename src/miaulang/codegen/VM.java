package miaulang.codegen;

import miaulang.codegen.Instruction.OpCode;

import java.util.Scanner;

/**
 * MiauVM - Maquina Virtual stack-based que interpreta o bytecode gerado
 * pelo CodeGenerator.
 *
 * Arquitetura:
 *   - Pilha de operandos: int[] de tamanho fixo (1024).
 *   - Area de variaveis : int[] de tamanho 'variableCount'.
 *   - PC (program counter): indice no array de instrucoes.
 *
 * Execucao: loop classico fetch-decode-execute. O loop para quando uma
 * instrucao HALT e executada ou quando o PC ultrapassa o final do
 * programa (interpretacao implicita como HALT).
 */
public final class VM {

    private static final int STACK_SIZE = 1024;

    private final int[]   stack = new int[STACK_SIZE];
    private final int[]   vars;
    private final Instruction[] code;
    private final String[]      strings;
    private final Scanner input;

    private int sp = 0;
    private int pc = 0;

    public VM(CodeGenerator.Program program) {
        this.code    = program.code.toArray(new Instruction[0]);
        this.strings = program.stringPool.toArray(new String[0]);
        this.vars    = new int[Math.max(1, program.variableCount)];
        this.input   = new Scanner(System.in);
    }

    public void run() {
        while (pc < code.length) {
            Instruction ins = code[pc++];
            switch (ins.op) {
                case PUSH:  push(ins.operand); break;
                case LOAD:  push(vars[ins.operand]); break;
                case STORE: vars[ins.operand] = pop(); break;

                case ADD: { int b = pop(); int a = pop(); push(a + b); break; }
                case SUB: { int b = pop(); int a = pop(); push(a - b); break; }
                case MUL: { int b = pop(); int a = pop(); push(a * b); break; }
                case DIV: {
                    int b = pop(); int a = pop();
                    if (b == 0) {
                        throw new RuntimeException(
                            "Erro de execucao: divisao por zero (pc=" + (pc-1) + ")");
                    }
                    push(a / b);
                    break;
                }
                case EQ: { int b = pop(); int a = pop(); push(a == b ? 1 : 0); break; }
                case NE: { int b = pop(); int a = pop(); push(a != b ? 1 : 0); break; }
                case LT: { int b = pop(); int a = pop(); push(a <  b ? 1 : 0); break; }
                case GT: { int b = pop(); int a = pop(); push(a >  b ? 1 : 0); break; }
                case LE: { int b = pop(); int a = pop(); push(a <= b ? 1 : 0); break; }
                case GE: { int b = pop(); int a = pop(); push(a >= b ? 1 : 0); break; }

                case JMP: pc = ins.operand; break;
                case JZ:  if (pop() == 0) pc = ins.operand; break;
                case JNZ: if (pop() != 0) pc = ins.operand; break;

                case PRINT:  System.out.println(pop()); break;
                case PRINTS: System.out.println(strings[ins.operand]); break;
                case READ: {
                    System.out.print("?> ");
                    while (!input.hasNextInt()) {
                        if (!input.hasNext()) {
                            throw new RuntimeException(
                                "Erro de execucao: entrada esgotada em READ");
                        }
                        input.next();
                        System.out.print("?> ");
                    }
                    vars[ins.operand] = input.nextInt();
                    break;
                }
                case HALT: return;
            }
        }
    }

    private void push(int v) {
        if (sp >= STACK_SIZE) {
            throw new RuntimeException("Erro de execucao: stack overflow");
        }
        stack[sp++] = v;
    }

    private int pop() {
        if (sp <= 0) {
            throw new RuntimeException("Erro de execucao: stack underflow");
        }
        return stack[--sp];
    }
}
