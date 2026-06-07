package miaulang.parser;

import miaulang.lexer.Token;
import miaulang.lexer.TokenType;
import miaulang.parser.ast.Ast;
import miaulang.parser.ast.Ast.*;
import miaulang.semantic.Type;

import java.util.ArrayList;
import java.util.List;

/**
 * Parser Descendente Recursivo da MiauLang.
 *
 * Implementa diretamente a gramatica EBNF descrita no README:
 *
 *   program     ::= statement*
 *   statement   ::= declaration | assignment | if_stmt | while_stmt
 *                 | print_stmt  | read_stmt   | block
 *
 *   declaration ::= ('miau' | 'miaumiau') IDENT ';'
 *   assignment  ::= IDENT '=' expression ';'
 *   if_stmt     ::= 'purr' '(' expression ')' block ( 'hiss' block )?
 *   while_stmt  ::= 'nya' '(' expression ')' block
 *   print_stmt  ::= 'meow' ( STRING | expression ) ';'
 *   read_stmt   ::= 'mrow' IDENT ';'
 *   block       ::= '{' statement* '}'
 *
 *   expression  ::= relational
 *   relational  ::= arith ( ('=='|'!='|'<'|'>'|'<='|'>=') arith )?
 *   arith       ::= term ( ('+'|'-') term )*
 *   term        ::= factor ( ('*'|'/') factor )*
 *   factor      ::= NUMBER | IDENT | 'prrr' | 'grrr' | '(' expression ')'
 *
 * Cada nao-terminal corresponde a uma funcao parseXxx() neste arquivo.
 */
public final class Parser {

    private final List<Token> tokens;
    private int pos = 0;

    public Parser(List<Token> tokens) {
        this.tokens = tokens;
    }

    /** Ponto de entrada do parser; consome todos os tokens e produz a AST. */
    public Program parseProgram() {
        List<Stmt> stmts = new ArrayList<>();
        while (!check(TokenType.EOF)) {
            stmts.add(parseStatement());
        }
        return new Program(stmts);
    }

    // ----------------------- Comandos -----------------------

    private Stmt parseStatement() {
        Token t = peek();
        switch (t.type) {
            case MIAU:
            case MIAUMIAU: return parseDeclaration();
            case PURR:     return parseIf();
            case NYA:      return parseWhile();
            case MEOW:     return parsePrint();
            case MROW:     return parseRead();
            case LBRACE:   return parseBlock();
            case IDENT:    return parseAssignment();
            default:
                throw syntaxError(
                    "comando inesperado iniciando com '" + t.lexeme + "'", t);
        }
    }

    private Declaration parseDeclaration() {
        Token typeTok = advance(); // miau ou miaumiau
        Type type = typeTok.type == TokenType.MIAU ? Type.INT : Type.BOOL;
        Token name = expect(TokenType.IDENT, "esperado nome de variavel");
        expect(TokenType.SEMI, "esperado ';' apos declaracao");
        return new Declaration(typeTok.line, type, name.lexeme);
    }

    private Assignment parseAssignment() {
        Token name = expect(TokenType.IDENT, "esperado identificador");
        expect(TokenType.ASSIGN, "esperado '=' na atribuicao");
        Expr value = parseExpression();
        expect(TokenType.SEMI, "esperado ';' apos atribuicao");
        return new Assignment(name.line, name.lexeme, value);
    }

    private If parseIf() {
        Token tok = expect(TokenType.PURR, "esperado 'purr'");
        expect(TokenType.LPAREN, "esperado '(' apos 'purr'");
        Expr cond = parseExpression();
        expect(TokenType.RPAREN, "esperado ')' apos condicao do purr");
        Block thenBlock = parseBlock();
        Block elseBlock = null;
        if (check(TokenType.HISS)) {
            advance();
            elseBlock = parseBlock();
        }
        return new If(tok.line, cond, thenBlock, elseBlock);
    }

    private While parseWhile() {
        Token tok = expect(TokenType.NYA, "esperado 'nya'");
        expect(TokenType.LPAREN, "esperado '(' apos 'nya'");
        Expr cond = parseExpression();
        expect(TokenType.RPAREN, "esperado ')' apos condicao do nya");
        Block body = parseBlock();
        return new While(tok.line, cond, body);
    }

    private Print parsePrint() {
        Token tok = expect(TokenType.MEOW, "esperado 'meow'");
        Print result;
        if (check(TokenType.STRING)) {
            Token s = advance();
            result = new Print(tok.line, s.lexeme);
        } else {
            Expr e = parseExpression();
            result = new Print(tok.line, e);
        }
        expect(TokenType.SEMI, "esperado ';' apos meow");
        return result;
    }

    private Read parseRead() {
        Token tok = expect(TokenType.MROW, "esperado 'mrow'");
        Token name = expect(TokenType.IDENT, "esperado identificador apos mrow");
        expect(TokenType.SEMI, "esperado ';' apos mrow");
        return new Read(tok.line, name.lexeme);
    }

    private Block parseBlock() {
        Token tok = expect(TokenType.LBRACE, "esperado '{' iniciando bloco");
        List<Stmt> stmts = new ArrayList<>();
        while (!check(TokenType.RBRACE) && !check(TokenType.EOF)) {
            stmts.add(parseStatement());
        }
        expect(TokenType.RBRACE, "esperado '}' fechando bloco");
        return new Block(tok.line, stmts);
    }

    // ----------------------- Expressoes -----------------------

    private Expr parseExpression() {
        return parseRelational();
    }

    private Expr parseRelational() {
        Expr left = parseArith();
        if (isRelationalOp(peek().type)) {
            Token op = advance();
            Expr right = parseArith();
            return new BinaryOp(op.line, op.lexeme, left, right);
        }
        return left;
    }

    private Expr parseArith() {
        Expr left = parseTerm();
        while (check(TokenType.PLUS) || check(TokenType.MINUS)) {
            Token op = advance();
            Expr right = parseTerm();
            left = new BinaryOp(op.line, op.lexeme, left, right);
        }
        return left;
    }

    private Expr parseTerm() {
        Expr left = parseFactor();
        while (check(TokenType.STAR) || check(TokenType.SLASH)) {
            Token op = advance();
            Expr right = parseFactor();
            left = new BinaryOp(op.line, op.lexeme, left, right);
        }
        return left;
    }

    private Expr parseFactor() {
        Token t = peek();
        switch (t.type) {
            case NUMBER:
                advance();
                return new NumberLit(t.line, Integer.parseInt(t.lexeme));
            case PRRR:
                advance();
                return new BoolLit(t.line, true);
            case GRRR:
                advance();
                return new BoolLit(t.line, false);
            case IDENT:
                advance();
                return new Identifier(t.line, t.lexeme);
            case LPAREN:
                advance();
                Expr e = parseExpression();
                expect(TokenType.RPAREN, "esperado ')' fechando expressao");
                return e;
            default:
                throw syntaxError(
                    "token inesperado em expressao: '" + t.lexeme + "'", t);
        }
    }

    private boolean isRelationalOp(TokenType t) {
        return t == TokenType.EQ  || t == TokenType.NEQ
            || t == TokenType.LT  || t == TokenType.GT
            || t == TokenType.LTE || t == TokenType.GTE;
    }

    // ----------------------- Utilitarios -----------------------

    private Token peek()           { return tokens.get(pos); }
    private Token advance()        { return tokens.get(pos++); }
    private boolean check(TokenType t) { return peek().type == t; }

    private Token expect(TokenType t, String msg) {
        if (check(t)) return advance();
        throw syntaxError(msg + " (encontrado '" + peek().lexeme + "')", peek());
    }

    private RuntimeException syntaxError(String msg, Token t) {
        return new RuntimeException(
            "Erro sintatico (linha " + t.line + ", coluna " + t.column + "): " + msg);
    }
}
