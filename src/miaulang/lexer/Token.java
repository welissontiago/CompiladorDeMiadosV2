package miaulang.lexer;

/**
 * Token produzido pelo analisador lexico.
 *
 * Cada token carrega:
 *  - sua categoria (TokenType);
 *  - o lexema original (texto extraido do codigo-fonte);
 *  - a linha e coluna onde foi reconhecido (para mensagens de erro).
 */
public final class Token {
    public final TokenType type;
    public final String lexeme;
    public final int line;
    public final int column;

    public Token(TokenType type, String lexeme, int line, int column) {
        this.type = type;
        this.lexeme = lexeme;
        this.line = line;
        this.column = column;
    }

    @Override
    public String toString() {
        return String.format("Token(%-9s, '%s', linha=%d, col=%d)",
                type, lexeme, line, column);
    }
}
