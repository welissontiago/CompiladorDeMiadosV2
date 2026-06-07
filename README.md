# MiauLang - Compilador Completo baseado em Miados de Gatos

**Aluno:** Uelisson Tiago Silva Santos e Murilo Moreno
**Disciplina:** Compiladores
**Linguagem de implementação:** Java

---

## 1. Introdução

Este projeto implementa um compilador completo para a linguagem **MiauLang**, uma
linguagem de programação cujas palavras reservadas são **miados de gatos**. O
compilador percorre todas as fases clássicas de tradução: análise léxica, análise
sintática, análise semântica, geração de código intermediário, otimização e
geração de código final (bytecode), além de uma máquina virtual stack-based
responsável por executar o programa compilado.

O projeto segue rigorosamente as especificações pedagógicas descritas no
documento de solicitação, contemplando todos os critérios de avaliação:

| Critério               | Cobertura                                                         |
| ---------------------- | ----------------------------------------------------------------- |
| Corretude léxica       | AFD manual reconhece miados, identificadores, números e operadores |
| Corretude sintática    | Parser descendente recursivo constrói a AST                       |
| Análise semântica      | Tabela de símbolos com escopos, type checking, declaração prévia  |
| Geração de código      | TAC + bytecode + VM executando programas reais                    |
| Otimização (bônus)     | Constant folding e eliminação de código morto                     |
| Documentação           | Este relatório + comentários no código                            |

---

## 2. Especificação da Linguagem MiauLang

### 2.1. Palavras Reservadas (Miados)

Toda palavra reservada da MiauLang é um som que gatos produzem:

| Miado       | Função                          | Equivalente em C / Java |
| ----------- | ------------------------------- | ----------------------- |
| `miau`      | declaração de inteiro           | `int`                   |
| `miaumiau`  | declaração de booleano          | `bool` / `boolean`      |
| `purr`      | bifurcação condicional          | `if`                    |
| `hiss`      | desvio alternativo              | `else`                  |
| `nya`       | laço condicional                | `while`                 |
| `meow`      | comando de saída                | `print`                 |
| `mrow`      | comando de entrada              | `read`                  |
| `prrr`      | valor lógico verdadeiro         | `true`                  |
| `grrr`      | valor lógico falso              | `false`                 |

### 2.2. Operadores e Delimitadores

- **Aritméticos:** `+`, `-`, `*`, `/`
- **Relacionais:** `==`, `!=`, `<`, `>`, `<=`, `>=`
- **Atribuição:** `=`
- **Delimitadores:** `(`, `)`, `{`, `}`, `;`

### 2.3. Comentários

Comentários começam com `~` (referência ao bigode do gato) e vão até o final
da linha:

```
~ isto e um comentario, ronronando ate o fim da linha
miau x;
```

### 2.4. Identificadores e Literais

- **Identificadores:** começam com letra (a-z, A-Z) ou `_`, seguidos por
  letras, dígitos ou `_`. Não podem ser palavras reservadas.
- **Literais inteiros:** sequência de um ou mais dígitos (`[0-9]+`).
- **Literais booleanos:** `prrr` (true) e `grrr` (false).
- **Literais string:** entre aspas duplas (`"..."`), aceitas apenas pelo
  comando `meow` para impressão.

### 2.5. Gramática (EBNF)

```ebnf
program     ::= statement*
statement   ::= declaration | assignment | if_stmt | while_stmt
              | print_stmt | read_stmt | block

declaration ::= ('miau' | 'miaumiau') IDENT ';'
assignment  ::= IDENT '=' expression ';'
if_stmt     ::= 'purr' '(' expression ')' block ( 'hiss' block )?
while_stmt  ::= 'nya' '(' expression ')' block
print_stmt  ::= 'meow' ( STRING | expression ) ';'
read_stmt   ::= 'mrow' IDENT ';'
block       ::= '{' statement* '}'

expression  ::= relational
relational  ::= arith ( ('=='|'!='|'<'|'>'|'<='|'>=') arith )?
arith       ::= term ( ('+'|'-') term )*
term        ::= factor ( ('*'|'/') factor )*
factor      ::= NUMBER | IDENT | 'prrr' | 'grrr' | '(' expression ')'
```

### 2.6. Programa Exemplo (Fatorial)

```
~ Calcula o fatorial de um numero em MiauLang
miau n;
miau fat;
miau i;

meow "Digite um numero: ";
mrow n;

fat = 1;
i = 1;

nya (i <= n) {
    fat = fat * i;
    i = i + 1;
}

meow "Fatorial: ";
meow fat;
```

---

## 3. Arquitetura do Compilador

O compilador foi dividido em seis fases sequenciais. Cada fase recebe a saída
da fase anterior e produz uma nova representação do programa:

```
codigo .miau
    │
    ▼
┌─────────────────────┐
│  1. Lexer (AFD)     │ → produz Sequência de Tokens
└─────────────────────┘
    │
    ▼
┌─────────────────────┐
│  2. Parser          │ → produz AST (Árvore de Sintaxe Abstrata)
└─────────────────────┘
    │
    ▼
┌─────────────────────┐
│  3. Análise Sem.    │ → valida tipos e escopo na AST
└─────────────────────┘
    │
    ▼
┌─────────────────────┐
│  4. Gerador de IR   │ → produz Three-Address Code (TAC)
└─────────────────────┘
    │
    ▼
┌─────────────────────┐
│  5. Otimizador      │ → TAC otimizado
└─────────────────────┘
    │
    ▼
┌─────────────────────┐
│  6. Code Gen + VM   │ → bytecode + execução stack-based
└─────────────────────┘
    │
    ▼
saída do programa
```

### 3.1. Análise Léxica (Scanner)

Implementada por **AFD manual** em `lexer/Lexer.java`. O lexer consome o fluxo
de caracteres caractere a caractere e classifica em tokens, descartando
espaços em branco, quebras de linha e comentários.

Aplica os conceitos de **Expressões Regulares** e **AFD**:

- `[a-zA-Z_][a-zA-Z0-9_]*` → identificador ou palavra reservada (verificada
  contra a tabela de miados).
- `[0-9]+` → literal numérico.
- `"[^"]*"` → literal string.
- `~[^\n]*` → comentário (descartado).
- Operadores compostos (`==`, `!=`, `<=`, `>=`) tratados por lookahead de 1
  caractere.

### 3.2. Análise Sintática (Parser)

Implementada como **Parser Descendente Recursivo** em `parser/Parser.java`,
com uma função para cada não-terminal da gramática. Constrói uma **AST**
fortemente tipada (classes em `parser/ast/`).

### 3.3. Análise Semântica

`semantic/SemanticAnalyzer.java` percorre a AST verificando:

1. **Tabela de Símbolos** com pilha de escopos (`semantic/SymbolTable.java`).
2. **Type Checking:** operadores aritméticos exigem operandos `INT`;
   relacionais retornam `BOOL`; comparações de igualdade exigem operandos do
   mesmo tipo; comandos `if`/`while` exigem condição `BOOL`.
3. **Declaração prévia:** todo identificador usado deve ter sido declarado
   no escopo atual ou em algum escopo enclosante.
4. **Redeclaração:** proibido declarar duas vezes no mesmo escopo.

### 3.4. Geração de Código Intermediário

`ir/IRGenerator.java` traduz a AST anotada em **Three-Address Code**
(`ir/TACInstruction.java`). As operações TAC incluem:

```
ADD t1, a, b        ~ t1 = a + b
SUB t1, a, b
MUL t1, a, b
DIV t1, a, b
LT  t1, a, b
GT  t1, a, b
LE  t1, a, b
GE  t1, a, b
EQ  t1, a, b
NE  t1, a, b
ASSIGN x, y         ~ x = y
LABEL Lk
GOTO Lk
IFFALSE t GOTO Lk
PRINT x
PRINTS "literal"
READ x
HALT
```

### 3.5. Otimização (Bônus)

`optimizer/Optimizer.java` aplica duas otimizações clássicas:

- **Constant folding:** expressões constantes (`3+5`, `10*2`) são
  pré-computadas em tempo de compilação.
- **Dead code elimination:** instruções inalcançáveis após `GOTO`/`HALT`
  (antes do próximo `LABEL`) são removidas.

### 3.6. Geração de Código Final e VM

`codegen/CodeGenerator.java` traduz o TAC otimizado em **bytecode stack-based**
(`codegen/Instruction.java`). A **VM** (`codegen/VM.java`) é uma máquina
virtual de pilha que interpreta o bytecode:

| OpCode      | Efeito                                                |
| ----------- | ----------------------------------------------------- |
| `PUSH n`    | empilha constante inteira                             |
| `LOAD i`    | empilha o valor da variável de índice `i`             |
| `STORE i`   | desempilha topo e grava na variável `i`               |
| `ADD/SUB/MUL/DIV` | aritmética sobre os dois topos da pilha         |
| `EQ/NE/LT/GT/LE/GE` | relacionais sobre os dois topos                |
| `JMP l`     | desvio incondicional                                  |
| `JZ l`      | desvia se topo = 0 (false)                            |
| `JNZ l`     | desvia se topo ≠ 0 (true)                             |
| `PRINT`     | imprime topo da pilha                                 |
| `PRINTS s`  | imprime literal string                                |
| `READ i`    | lê inteiro da entrada e grava em `i`                  |
| `HALT`      | encerra execução                                      |

---

## 4. Estrutura do Projeto

```
compiladores/
├── README.md                  Este relatório
├── compile.bat                Compila o projeto Java
├── run.bat                    Executa o compilador
├── examples/                  Programas de teste em MiauLang
│   ├── hello.miau
│   ├── fatorial.miau
│   ├── fibonacci.miau
│   ├── par_impar.miau
│   ├── otimizacao.miau
│   └── erro_tipo.miau
├── src/
│   └── miaulang/
│       ├── Main.java          Ponto de entrada e orquestração das fases
│       ├── lexer/
│       │   ├── Lexer.java
│       │   ├── Token.java
│       │   └── TokenType.java
│       ├── parser/
│       │   ├── Parser.java
│       │   └── ast/Ast.java   (todas as classes de nó)
│       ├── semantic/
│       │   ├── SemanticAnalyzer.java
│       │   ├── SymbolTable.java
│       │   └── Type.java
│       ├── ir/
│       │   ├── IRGenerator.java
│       │   └── TACInstruction.java
│       ├── optimizer/
│       │   └── Optimizer.java
│       └── codegen/
│           ├── CodeGenerator.java
│           ├── Instruction.java
│           └── VM.java
└── bin/                       Arquivos .class compilados
```

---

## 5. Como Compilar e Executar

### 5.1. Compilando o compilador

**No `cmd.exe` (prompt classico):**

```cmd
compile.bat
```

**No PowerShell** (precisa do prefixo `.\` por seguranca):

```powershell
.\compile.bat
```

Ou, sem usar o script, direto via `javac`:

```powershell
javac -d bin -encoding UTF-8 (Get-ChildItem -Recurse src -Filter *.java).FullName
```

### 5.2. Executando programas MiauLang

**No `cmd.exe`:**

```cmd
run.bat examples\fatorial.miau
```

**No PowerShell:**

```powershell
.\run.bat examples\fatorial.miau
```

Ou diretamente, sem usar o script:

```powershell
java -cp bin miaulang.Main examples\fatorial.miau
```

### 5.3. Flags de depuração

O `Main` aceita flags opcionais para inspecionar cada fase:

- `--tokens` imprime a lista de tokens produzidos pelo Lexer.
- `--ast` imprime a AST após o parser.
- `--ir` imprime o TAC gerado.
- `--ir-opt` imprime o TAC após otimização.
- `--bytecode` imprime o bytecode final.
- `--no-opt` desabilita otimizações.

Exemplo:

```cmd
java -cp bin miaulang.Main examples\fatorial.miau --tokens --ast --ir --bytecode
```

---

## 6. Validação por Programa Exemplo

| Programa             | Demonstra                                                  |
| -------------------- | ---------------------------------------------------------- |
| `hello.miau`         | E/S básica, print de string e número                       |
| `fatorial.miau`      | Laço `while`, aritmética, leitura                          |
| `fibonacci.miau`     | Múltiplas variáveis, laços, atribuição encadeada           |
| `par_impar.miau`     | Estrutura `if/else`, operador `%` substituído por divisão  |
| `otimizacao.miau`    | Constant folding (`3+5*2`)                                 |
| `erro_tipo.miau`     | Detecção de erro semântico (somar `int` com `bool`)        |

---

## 7. Conclusão

O compilador MiauLang demonstra de forma prática todos os conceitos teóricos
estudados em Linguagens Formais e Autômatos:

- **Linguagens Regulares e AFD** materializados no Lexer.
- **Gramáticas Livres de Contexto** materializadas no Parser.
- **Atributos e gramáticas atribuídas** na Análise Semântica.
- **Representações intermediárias** com TAC.
- **Otimização de código** com constant folding e dead code elimination.
- **Máquinas abstratas** com a VM stack-based.

Todas as fases trabalham em conjunto para transformar um programa escrito em
miados de gatos em um programa executável real, com detecção precoce de erros
e produção de saída correta.
