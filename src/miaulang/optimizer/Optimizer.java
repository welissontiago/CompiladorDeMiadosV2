package miaulang.optimizer;

import miaulang.ir.TACInstruction;
import miaulang.ir.TACInstruction.Op;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Otimizador de Codigo Intermediario (bonus).
 *
 * Implementa duas otimizacoes classicas:
 *
 *   1. CONSTANT FOLDING + CONSTANT PROPAGATION
 *      - Expressoes onde os dois operandos sao constantes inteiras sao
 *        pre-computadas em tempo de compilacao. Ex.:
 *              t0 = 3 + 5      ==>  t0 = 8
 *              t1 = t0 * 2     ==>  t1 = 16   (se t0 ficou constante)
 *
 *      - Propagamos constantes apenas dentro de temporarios gerados pelo
 *        IR (t0, t1, ...), pois sabemos que sao definidos uma unica vez
 *        (Single Static Assignment "natural" dos temporarios do IR).
 *
 *   2. DEAD CODE ELIMINATION
 *      - Apos um GOTO ou HALT, qualquer instrucao ate o proximo LABEL
 *        e inalcancavel e e descartada.
 *      - Labels nao referenciados por nenhum GOTO/IFFALSE sao removidos.
 *
 * As otimizacoes sao aplicadas em multiplas passadas ate convergir.
 */
public final class Optimizer {

    public List<TACInstruction> optimize(List<TACInstruction> code) {
        List<TACInstruction> current = code;
        int prevSize;
        int safety = 0;
        do {
            prevSize = current.size();
            current = constantFolding(current);
            current = deadCodeElimination(current);
            safety++;
        } while (current.size() != prevSize && safety < 20);
        return current;
    }

    // ----------------------- Constant Folding -----------------------

    private List<TACInstruction> constantFolding(List<TACInstruction> code) {
        Map<String, String> constMap = new HashMap<>();
        List<TACInstruction> out = new ArrayList<>(code.size());

        for (TACInstruction ins : code) {
            String a1 = resolve(ins.arg1, constMap);
            String a2 = resolve(ins.arg2, constMap);

            switch (ins.op) {
                case ADD: case SUB: case MUL: case DIV:
                case EQ:  case NE:  case LT:  case GT: case LE: case GE: {
                    if (TACInstruction.isIntLiteral(a1)
                            && TACInstruction.isIntLiteral(a2)) {
                        int l = Integer.parseInt(a1);
                        int r = Integer.parseInt(a2);
                        Integer folded = fold(ins.op, l, r);
                        if (folded != null) {
                            out.add(new TACInstruction(
                                Op.ASSIGN, ins.dest, folded.toString(), null));
                            if (TACInstruction.isTemp(ins.dest)) {
                                constMap.put(ins.dest, folded.toString());
                            }
                            break;
                        }
                    }
                    out.add(new TACInstruction(ins.op, ins.dest, a1, a2));
                    // se o destino e um temp, mas a expressao nao foi
                    // dobrada, deixou de ser constante
                    if (TACInstruction.isTemp(ins.dest)) constMap.remove(ins.dest);
                    break;
                }

                case ASSIGN: {
                    out.add(new TACInstruction(Op.ASSIGN, ins.dest, a1, null));
                    if (TACInstruction.isTemp(ins.dest)
                            && TACInstruction.isIntLiteral(a1)) {
                        constMap.put(ins.dest, a1);
                    } else if (TACInstruction.isTemp(ins.dest)) {
                        constMap.remove(ins.dest);
                    }
                    break;
                }

                case IFFALSE: {
                    // se a condicao virou constante, vira GOTO ou no-op
                    if (TACInstruction.isIntLiteral(a1)) {
                        int v = Integer.parseInt(a1);
                        if (v == 0) {
                            out.add(new TACInstruction(Op.GOTO, ins.dest, null, null));
                        }
                        // se for != 0, instrucao e morta (nao gera saida)
                    } else {
                        out.add(new TACInstruction(Op.IFFALSE, ins.dest, a1, null));
                    }
                    break;
                }

                case PRINT:
                    out.add(new TACInstruction(Op.PRINT, null, a1, null));
                    break;

                case READ:
                    // ler em uma variavel a invalida como constante
                    constMap.remove(ins.dest);
                    out.add(ins);
                    break;

                case LABEL:
                    // qualquer label "interrompe" a propagacao de temps
                    // pois pode ser destino de salto vindo de outro ponto
                    constMap.clear();
                    out.add(ins);
                    break;

                default:
                    out.add(ins);
            }
        }
        return out;
    }

    private String resolve(String s, Map<String, String> constMap) {
        if (s == null) return null;
        String v = constMap.get(s);
        return v != null ? v : s;
    }

    private Integer fold(Op op, int l, int r) {
        switch (op) {
            case ADD: return l + r;
            case SUB: return l - r;
            case MUL: return l * r;
            case DIV:
                if (r == 0) return null; // nao constant-folda divisao por zero
                return l / r;
            case EQ:  return l == r ? 1 : 0;
            case NE:  return l != r ? 1 : 0;
            case LT:  return l <  r ? 1 : 0;
            case GT:  return l >  r ? 1 : 0;
            case LE:  return l <= r ? 1 : 0;
            case GE:  return l >= r ? 1 : 0;
            default:  return null;
        }
    }

    // ----------------------- Dead Code Elimination -----------------------

    private List<TACInstruction> deadCodeElimination(List<TACInstruction> code) {
        // (a) remover instrucoes apos GOTO/HALT ate o proximo LABEL
        List<TACInstruction> phase1 = new ArrayList<>(code.size());
        boolean unreachable = false;
        for (TACInstruction ins : code) {
            if (ins.op == Op.LABEL) {
                unreachable = false;
                phase1.add(ins);
                continue;
            }
            if (unreachable) continue;
            phase1.add(ins);
            if (ins.op == Op.GOTO || ins.op == Op.HALT) {
                unreachable = true;
            }
        }

        // (b) remover labels nao referenciados
        Set<String> referenced = new HashSet<>();
        for (TACInstruction ins : phase1) {
            if (ins.op == Op.GOTO || ins.op == Op.IFFALSE) {
                referenced.add(ins.dest);
            }
        }
        List<TACInstruction> phase2 = new ArrayList<>(phase1.size());
        for (TACInstruction ins : phase1) {
            if (ins.op == Op.LABEL && !referenced.contains(ins.dest)) continue;
            phase2.add(ins);
        }
        return phase2;
    }
}
