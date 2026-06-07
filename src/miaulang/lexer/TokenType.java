package miaulang.lexer;

/**
 * Categorias de tokens reconhecidas pelo analisador lexico da MiauLang.
 *
 * Cada categoria corresponde a um estado final do AFD do lexer. As palavras
 * reservadas (miados) sao tratadas como categorias proprias para simplificar
 * o parser descendente recursivo.
 */
public enum TokenType {
    // ---- Miados (palavras reservadas) ----
    MIAU,        // declaracao de inteiro
    MIAUMIAU,    // declaracao de booleano
    PURR,        // if
    HISS,        // else
    NYA,         // while
    MEOW,        // print
    MROW,        // read
    PRRR,        // literal true
    GRRR,        // literal false

    // ---- Literais e identificadores ----
    IDENT,
    NUMBER,
    STRING,

    // ---- Operadores aritmeticos ----
    PLUS,        // +
    MINUS,       // -
    STAR,        // *
    SLASH,       // /

    // ---- Operadores relacionais ----
    EQ,          // ==
    NEQ,         // !=
    LT,          // <
    GT,          // >
    LTE,         // <=
    GTE,         // >=

    // ---- Atribuicao ----
    ASSIGN,      // =

    // ---- Delimitadores ----
    LPAREN,      // (
    RPAREN,      // )
    LBRACE,      // {
    RBRACE,      // }
    SEMI,        // ;

    // ---- Fim de arquivo ----
    EOF
}
