package miaulang.codegen;

import miaulang.codegen.Instruction.OpCode;
import miaulang.ir.TACInstruction;
import miaulang.ir.TACInstruction.Op;
import miaulang.semantic.SymbolTable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Gerador de Codigo Final - Bytecode para a MiauVM.
 *
 * Converte instrucoes TAC em uma sequencia de instrucoes da maquina
 * virtual stack-based. A traducao e feita em duas passadas:
 *
 *   Passada 1: emite instrucoes preservando rotulos como 'label'.
 *              Constroi a tabela de strings literais.
 *
 *   Passada 2: resolve enderecos absolutos dos saltos varrendo a lista
 *              emitida.
 *
 * Mapeamento TAC -> Bytecode:
 *
 *   ADD t, a, b   ->  push a ; push b ; ADD  ; STORE t
 *   ASSIGN x, y   ->  push y ; STORE x
 *   IFFALSE L, c  ->  push c ; JZ L
 *   GOTO L        ->  JMP L
 *   LABEL L       ->  marcador de endereco
 *   PRINT v       ->  push v ; PRINT
 *   PRINTS "..."  ->  PRINTS idx
 *   READ v        ->  READ slot(v)
 *   HALT          ->  HALT
 */
public final class CodeGenerator {

    public static final class Program {
        public final List<Instruction> code;
        public final List<String> stringPool;
        public final int variableCount;

        public Program(List<Instruction> code, List<String> stringPool,
                       int variableCount) {
            this.code = code;
            this.stringPool = stringPool;
            this.variableCount = variableCount;
        }
    }

    private final SymbolTable symbols;
    private final Map<String, Integer> tempSlots = new HashMap<>();
    private int nextTempSlot;
    private final List<String> stringPool = new ArrayList<>();

    public CodeGenerator(SymbolTable symbols) {
        this.symbols = symbols;
        this.nextTempSlot = symbols.totalSlots();
    }

    public Program generate(List<TACInstruction> ir) {
        List<Instruction> emitted = new ArrayList<>();

        for (TACInstruction ins : ir) {
            switch (ins.op) {
                case ADD: case SUB: case MUL: case DIV:
                case EQ:  case NE:  case LT:  case GT: case LE: case GE:
                    pushOperand(emitted, ins.arg1);
                    pushOperand(emitted, ins.arg2);
                    emitted.add(new Instruction(arithOp(ins.op), 0));
                    emitted.add(new Instruction(OpCode.STORE, slotOf(ins.dest)));
                    break;

                case ASSIGN:
                    pushOperand(emitted, ins.arg1);
                    emitted.add(new Instruction(OpCode.STORE, slotOf(ins.dest)));
                    break;

                case LABEL:
                    // marcador: gera um JMP "no-op" para reservar posicao do label
                    // melhor: registrar offset diretamente na fase de patch
                    emitted.add(new Instruction(OpCode.JMP, -1, ins.dest + "@LABEL"));
                    break;

                case GOTO:
                    emitted.add(new Instruction(OpCode.JMP, -1, ins.dest));
                    break;

                case IFFALSE:
                    pushOperand(emitted, ins.arg1);
                    emitted.add(new Instruction(OpCode.JZ, -1, ins.dest));
                    break;

                case PRINT:
                    pushOperand(emitted, ins.arg1);
                    emitted.add(new Instruction(OpCode.PRINT, 0));
                    break;

                case PRINTS: {
                    int idx = stringPool.size();
                    stringPool.add(ins.arg1);
                    emitted.add(new Instruction(OpCode.PRINTS, idx));
                    break;
                }

                case READ:
                    emitted.add(new Instruction(OpCode.READ, slotOf(ins.dest)));
                    break;

                case HALT:
                    emitted.add(new Instruction(OpCode.HALT, 0));
                    break;
            }
        }

        // ---- Resolucao de labels e remocao de marcadores ----
        List<Instruction> finalCode = new ArrayList<>(emitted.size());
        Map<String, Integer> labelAddr = new HashMap<>();
        // primeiro mapeia label -> endereco no codigo final (sem marcadores)
        for (Instruction ins : emitted) {
            if (ins.label != null && ins.label.endsWith("@LABEL")) {
                String name = ins.label.substring(0, ins.label.length() - "@LABEL".length());
                labelAddr.put(name, finalCode.size());
                continue;
            }
            finalCode.add(ins);
        }
        // substitui operandos -1 pelos enderecos resolvidos
        for (int i = 0; i < finalCode.size(); i++) {
            Instruction ins = finalCode.get(i);
            if (ins.label != null && !ins.label.endsWith("@LABEL")) {
                Integer addr = labelAddr.get(ins.label);
                if (addr == null) {
                    throw new IllegalStateException("label nao resolvido: " + ins.label);
                }
                finalCode.set(i, new Instruction(ins.op, addr));
            }
        }
        return new Program(finalCode, stringPool, nextTempSlot);
    }

    private void pushOperand(List<Instruction> out, String operand) {
        if (TACInstruction.isIntLiteral(operand)) {
            out.add(new Instruction(OpCode.PUSH, Integer.parseInt(operand)));
        } else {
            out.add(new Instruction(OpCode.LOAD, slotOf(operand)));
        }
    }

    private int slotOf(String name) {
        SymbolTable.Symbol sym = symbols.lookup(name);
        if (sym != null) return sym.slot;
        Integer t = tempSlots.get(name);
        if (t == null) {
            t = nextTempSlot++;
            tempSlots.put(name, t);
        }
        return t;
    }

    private OpCode arithOp(Op op) {
        switch (op) {
            case ADD: return OpCode.ADD;
            case SUB: return OpCode.SUB;
            case MUL: return OpCode.MUL;
            case DIV: return OpCode.DIV;
            case EQ:  return OpCode.EQ;
            case NE:  return OpCode.NE;
            case LT:  return OpCode.LT;
            case GT:  return OpCode.GT;
            case LE:  return OpCode.LE;
            case GE:  return OpCode.GE;
            default:  throw new IllegalStateException("op invalida: " + op);
        }
    }
}
