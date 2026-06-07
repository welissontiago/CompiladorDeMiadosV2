package miaulang.semantic;

/**
 * Tipos suportados pela MiauLang.
 *
 * A linguagem possui apenas dois tipos basicos:
 *   - INT  : inteiros de 32 bits;
 *   - BOOL : booleanos (prrr / grrr).
 *
 * O tipo ERROR e usado internamente pelo Analisador Semantico para
 * propagacao de erros sem cascatear mensagens enganosas.
 */
public enum Type {
    INT,
    BOOL,
    ERROR;

    /** Representacao amigavel para mensagens de erro em portugues. */
    public String label() {
        switch (this) {
            case INT:  return "inteiro";
            case BOOL: return "booleano";
            default:   return "<erro>";
        }
    }
}
