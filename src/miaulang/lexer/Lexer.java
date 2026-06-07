package miaulang.lexer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Analisador lexico (scanner) da MiauLang.
 *
 * Implementa um Automato Finito Deterministico (AFD) manual que reconhece:
 *   - miados (palavras reservadas);
 *   - identificadores;
 *   - literais numericos inteiros;
 *   - literais string (entre aspas duplas);
 *   - operadores aritmeticos, relacionais e de atribuicao;
 *   - delimitadores ();{};.
 *
 * Espacos em branco, quebras de linha e comentarios iniciados por '~' sao
 * descartados.
 *
 * O AFD pode ser descrito (em alto nivel) pelos seguintes estados/transicoes:
 *
 *     q0 --letra/_-->  q_ident  (acumula ate non-alfanum) -> classifica
 *     q0 --digito-->   q_num    (acumula digitos)         -> NUMBER
 *     q0 --'"'-->      q_str    (acumula ate '"')         -> STRING
 *     q0 --'~'-->      q_com    (consome ate '\n')        -> descarta
 *     q0 --'='-->      q_eq     ('=' -> EQ, senao ASSIGN)
 *     q0 --'!'-->      q_bang   ('=' -> NEQ, senao erro)
 *     q0 --'<'/'>'-->  q_rel    ('=' opcional -> LTE/GTE)
 *     q0 --simbolo-->  estado final correspondente
 */
public final class Lexer {

    /** Tabela de miados (palavras reservadas). */
    private static final Map<String, TokenType> KEYWORDS = new HashMap<>();
    static {
        KEYWORDS.put("miau",     TokenType.MIAU);
        KEYWORDS.put("miaumiau", TokenType.MIAUMIAU);
        KEYWORDS.put("purr",     TokenType.PURR);
        KEYWORDS.put("hiss",     TokenType.HISS);
        KEYWORDS.put("nya",      TokenType.NYA);
        KEYWORDS.put("meow",     TokenType.MEOW);
        KEYWORDS.put("mrow",     TokenType.MROW);
        KEYWORDS.put("prrr",     TokenType.PRRR);
        KEYWORDS.put("grrr",     TokenType.GRRR);
    }

    private final String source;
    private int pos = 0;
    private int line = 1;
    private int column = 1;

    public Lexer(String source) {
        this.source = source;
    }

    /** Realiza a tokenizacao completa do fluxo de caracteres. */
    public List<Token> tokenize() {
        List<Token> tokens = new ArrayList<>();
        while (!isAtEnd()) {
            skipWhitespaceAndComments();
            if (isAtEnd()) break;

            int startLine = line;
            int startCol  = column;
            char c = peek();

            // Identificador ou palavra reservada
            if (isAlpha(c)) {
                tokens.add(readIdentifier(startLine, startCol));
                continue;
            }

            // Literal numerico inteiro
            if (isDigit(c)) {
                tokens.add(readNumber(startLine, startCol));
                continue;
            }

            // Literal string
            if (c == '"') {
                tokens.add(readString(startLine, startCol));
                continue;
            }

            // Operadores e delimitadores
            tokens.add(readOperator(startLine, startCol));
        }
        tokens.add(new Token(TokenType.EOF, "<eof>", line, column));
        return tokens;
    }

    // ----------------------- Reconhecedores de lexemas -----------------------

    private Token readIdentifier(int startLine, int startCol) {
        StringBuilder sb = new StringBuilder();
        while (!isAtEnd() && (isAlpha(peek()) || isDigit(peek()))) {
            sb.append(advance());
        }
        String lexeme = sb.toString();
        TokenType type = KEYWORDS.getOrDefault(lexeme, TokenType.IDENT);
        return new Token(type, lexeme, startLine, startCol);
    }

    private Token readNumber(int startLine, int startCol) {
        StringBuilder sb = new StringBuilder();
        while (!isAtEnd() && isDigit(peek())) {
            sb.append(advance());
        }
        // Numero seguido imediatamente por letra e erro lexico
        if (!isAtEnd() && isAlpha(peek())) {
            throw lexError("numero mal formado: '" + sb + peek() + "'",
                    startLine, startCol);
        }
        return new Token(TokenType.NUMBER, sb.toString(), startLine, startCol);
    }

    private Token readString(int startLine, int startCol) {
        advance(); // consome o '"' inicial
        StringBuilder sb = new StringBuilder();
        while (!isAtEnd() && peek() != '"') {
            char c = advance();
            if (c == '\n') {
                throw lexError("string nao fechada antes do fim da linha",
                        startLine, startCol);
            }
            sb.append(c);
        }
        if (isAtEnd()) {
            throw lexError("string nao fechada antes do fim do arquivo",
                    startLine, startCol);
        }
        advance(); // consome o '"' final
        return new Token(TokenType.STRING, sb.toString(), startLine, startCol);
    }

    private Token readOperator(int startLine, int startCol) {
        char c = advance();
        switch (c) {
            case '+': return new Token(TokenType.PLUS,   "+", startLine, startCol);
            case '-': return new Token(TokenType.MINUS,  "-", startLine, startCol);
            case '*': return new Token(TokenType.STAR,   "*", startLine, startCol);
            case '/': return new Token(TokenType.SLASH,  "/", startLine, startCol);
            case '(': return new Token(TokenType.LPAREN, "(", startLine, startCol);
            case ')': return new Token(TokenType.RPAREN, ")", startLine, startCol);
            case '{': return new Token(TokenType.LBRACE, "{", startLine, startCol);
            case '}': return new Token(TokenType.RBRACE, "}", startLine, startCol);
            case ';': return new Token(TokenType.SEMI,   ";", startLine, startCol);

            case '=':
                if (match('=')) return new Token(TokenType.EQ,     "==", startLine, startCol);
                return                new Token(TokenType.ASSIGN, "=",  startLine, startCol);

            case '!':
                if (match('=')) return new Token(TokenType.NEQ, "!=", startLine, startCol);
                throw lexError("operador inesperado '!'", startLine, startCol);

            case '<':
                if (match('=')) return new Token(TokenType.LTE, "<=", startLine, startCol);
                return                new Token(TokenType.LT,  "<",  startLine, startCol);

            case '>':
                if (match('=')) return new Token(TokenType.GTE, ">=", startLine, startCol);
                return                new Token(TokenType.GT,  ">",  startLine, startCol);

            default:
                throw lexError("caractere inesperado '" + c + "'",
                        startLine, startCol);
        }
    }

    // ----------------------- Utilitarios do AFD -----------------------

    private void skipWhitespaceAndComments() {
        while (!isAtEnd()) {
            char c = peek();
            if (c == ' ' || c == '\t' || c == '\r') {
                advance();
            } else if (c == '\n') {
                advance();
            } else if (c == '~') {
                while (!isAtEnd() && peek() != '\n') advance();
            } else {
                break;
            }
        }
    }

    private boolean match(char expected) {
        if (isAtEnd() || source.charAt(pos) != expected) return false;
        advance();
        return true;
    }

    private char peek() {
        return source.charAt(pos);
    }

    private char advance() {
        char c = source.charAt(pos++);
        if (c == '\n') { line++; column = 1; }
        else           { column++; }
        return c;
    }

    private boolean isAtEnd() { return pos >= source.length(); }

    private boolean isAlpha(char c) {
        return (c >= 'a' && c <= 'z')
            || (c >= 'A' && c <= 'Z')
            || c == '_';
    }

    private boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private RuntimeException lexError(String msg, int l, int c) {
        return new RuntimeException(
                "Erro lexico (linha " + l + ", coluna " + c + "): " + msg);
    }
}
