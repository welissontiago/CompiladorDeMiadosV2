package miaulang.semantic;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/**
 * Tabela de Simbolos com suporte a escopos aninhados.
 *
 * Implementacao: pilha de mapas (Deque<Map>) onde o topo representa o
 * escopo atual. Toda variavel declarada vai para o escopo do topo; a
 * busca por um simbolo percorre a pilha do topo ate a base.
 *
 * Alem do tipo, cada simbolo recebe um indice unico (slot) que sera
 * usado pelo gerador de codigo para enderecar a variavel na VM.
 */
public final class SymbolTable {

    public static final class Symbol {
        public final String name;
        public final Type   type;
        public final int    slot;   // posicao na area de variaveis da VM

        public Symbol(String name, Type type, int slot) {
            this.name = name;
            this.type = type;
            this.slot = slot;
        }
    }

    private final Deque<Map<String, Symbol>> scopes = new ArrayDeque<>();
    private int nextSlot = 0;

    public SymbolTable() {
        scopes.push(new HashMap<>()); // escopo global
    }

    public void enterScope() {
        scopes.push(new HashMap<>());
    }

    public void exitScope() {
        if (scopes.size() == 1) {
            throw new IllegalStateException("nao e possivel sair do escopo global");
        }
        scopes.pop();
    }

    /** Declara um novo simbolo no escopo atual. Retorna false se ja existe. */
    public boolean declare(String name, Type type) {
        Map<String, Symbol> top = scopes.peek();
        if (top.containsKey(name)) return false;
        top.put(name, new Symbol(name, type, nextSlot++));
        return true;
    }

    /** Busca um simbolo do escopo mais interno para o mais externo. */
    public Symbol lookup(String name) {
        for (Map<String, Symbol> scope : scopes) {
            Symbol s = scope.get(name);
            if (s != null) return s;
        }
        return null;
    }

    /** Numero total de slots alocados (usado pela VM para dimensionar memoria). */
    public int totalSlots() {
        return nextSlot;
    }
}
