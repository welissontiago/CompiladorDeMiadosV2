package miaulang.parser.ast;

import miaulang.semantic.Type;

import java.util.List;

/**
 * Classes que representam a Arvore de Sintaxe Abstrata (AST) da MiauLang.
 *
 * Todas as classes de no sao agrupadas neste arquivo como classes estaticas
 * aninhadas para facilitar a navegacao do projeto. Cada no possui:
 *   - os filhos relevantes para a fase semantica/geracao de codigo;
 *   - a posicao (linha) do token mais representativo para mensagens de erro;
 *   - opcionalmente, um campo 'type' preenchido pela Analise Semantica.
 */
public final class Ast {

    private Ast() {}

    /** Classe base para todos os nos da AST. */
    public static abstract class Node {
        public final int line;
        protected Node(int line) { this.line = line; }
    }

    /** Programa = sequencia de comandos no escopo global. */
    public static final class Program extends Node {
        public final List<Stmt> statements;
        public Program(List<Stmt> statements) {
            super(1);
            this.statements = statements;
        }
    }

    // ============================= Comandos =============================

    public static abstract class Stmt extends Node {
        protected Stmt(int line) { super(line); }
    }

    public static final class Declaration extends Stmt {
        public final Type type;        // INT ou BOOL
        public final String name;
        public Declaration(int line, Type type, String name) {
            super(line);
            this.type = type;
            this.name = name;
        }
    }

    public static final class Assignment extends Stmt {
        public final String name;
        public final Expr value;
        public Assignment(int line, String name, Expr value) {
            super(line);
            this.name = name;
            this.value = value;
        }
    }

    public static final class If extends Stmt {
        public final Expr condition;
        public final Block thenBlock;
        public final Block elseBlock; // pode ser null

        public If(int line, Expr condition, Block thenBlock, Block elseBlock) {
            super(line);
            this.condition = condition;
            this.thenBlock = thenBlock;
            this.elseBlock = elseBlock;
        }
    }

    public static final class While extends Stmt {
        public final Expr condition;
        public final Block body;
        public While(int line, Expr condition, Block body) {
            super(line);
            this.condition = condition;
            this.body = body;
        }
    }

    public static final class Print extends Stmt {
        public final Expr expr;        // null se for string literal
        public final String literal;   // null se for expressao

        public Print(int line, Expr expr) {
            super(line);
            this.expr = expr;
            this.literal = null;
        }
        public Print(int line, String literal) {
            super(line);
            this.expr = null;
            this.literal = literal;
        }
    }

    public static final class Read extends Stmt {
        public final String name;
        public Read(int line, String name) {
            super(line);
            this.name = name;
        }
    }

    public static final class Block extends Stmt {
        public final List<Stmt> statements;
        public Block(int line, List<Stmt> statements) {
            super(line);
            this.statements = statements;
        }
    }

    // ============================= Expressoes =============================

    public static abstract class Expr extends Node {
        /** Tipo da expressao, preenchido pela Analise Semantica. */
        public Type type;
        protected Expr(int line) { super(line); }
    }

    public static final class BinaryOp extends Expr {
        public final String op;        // "+","-","*","/","==","!=","<",">","<=",">="
        public final Expr left;
        public final Expr right;

        public BinaryOp(int line, String op, Expr left, Expr right) {
            super(line);
            this.op = op;
            this.left = left;
            this.right = right;
        }
    }

    public static final class NumberLit extends Expr {
        public final int value;
        public NumberLit(int line, int value) {
            super(line);
            this.value = value;
            this.type = Type.INT;
        }
    }

    public static final class BoolLit extends Expr {
        public final boolean value;
        public BoolLit(int line, boolean value) {
            super(line);
            this.value = value;
            this.type = Type.BOOL;
        }
    }

    public static final class Identifier extends Expr {
        public final String name;
        public Identifier(int line, String name) {
            super(line);
            this.name = name;
        }
    }
}
