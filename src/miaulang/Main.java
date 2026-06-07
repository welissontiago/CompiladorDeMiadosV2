package miaulang;

import miaulang.codegen.CodeGenerator;
import miaulang.codegen.Instruction;
import miaulang.codegen.VM;
import miaulang.ir.IRGenerator;
import miaulang.ir.TACInstruction;
import miaulang.lexer.Lexer;
import miaulang.lexer.Token;
import miaulang.optimizer.Optimizer;
import miaulang.parser.Parser;
import miaulang.parser.ast.Ast;
import miaulang.semantic.SemanticAnalyzer;
import miaulang.semantic.SymbolTable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Ponto de entrada do compilador MiauLang.
 *
 * Uso:
 *   java -cp bin miaulang.Main <arquivo.miau> [flags]
 *
 * Flags suportadas:
 *   --tokens     imprime a lista de tokens
 *   --ast       imprime a AST de forma indentada
 *   --ir        imprime o codigo intermediario (TAC) bruto
 *   --ir-opt    imprime o codigo intermediario apos otimizacao
 *   --bytecode  imprime o bytecode final
 *   --no-opt    desabilita o otimizador
 *   --no-run    nao executa; apenas compila e exibe artefatos pedidos
 */
public final class Main {

    public static void main(String[] args) {
        if (args.length == 0) {
            printUsageAndExit(0);
        }

        String filename = args[0];
        Set<String> flags = new HashSet<>(Arrays.asList(args).subList(1, args.length));

        boolean showTokens   = flags.contains("--tokens");
        boolean showAst      = flags.contains("--ast");
        boolean showIr       = flags.contains("--ir");
        boolean showIrOpt    = flags.contains("--ir-opt");
        boolean showBytecode = flags.contains("--bytecode");
        boolean noOpt        = flags.contains("--no-opt");
        boolean noRun        = flags.contains("--no-run");

        String source;
        try {
            source = new String(
                Files.readAllBytes(Paths.get(filename)), StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("Erro ao ler '" + filename + "': " + e.getMessage());
            System.exit(2);
            return;
        }

        try {
            // ----- 1. Analise Lexica -----
            Lexer lexer = new Lexer(source);
            List<Token> tokens = lexer.tokenize();
            if (showTokens) printSection("TOKENS", tokens);

            // ----- 2. Analise Sintatica -----
            Parser parser = new Parser(tokens);
            Ast.Program program = parser.parseProgram();
            if (showAst) {
                System.out.println("===== AST =====");
                AstPrinter.print(program);
                System.out.println();
            }

            // ----- 3. Analise Semantica -----
            SemanticAnalyzer sem = new SemanticAnalyzer();
            SymbolTable symbols = sem.analyze(program);

            // ----- 4. Geracao de IR -----
            IRGenerator irGen = new IRGenerator();
            List<TACInstruction> ir = irGen.generate(program);
            if (showIr) printSection("CODIGO INTERMEDIARIO (TAC)", ir);

            // ----- 5. Otimizacao -----
            List<TACInstruction> finalIr = ir;
            if (!noOpt) {
                Optimizer opt = new Optimizer();
                finalIr = opt.optimize(ir);
                if (showIrOpt) printSection("CODIGO INTERMEDIARIO OTIMIZADO", finalIr);
            } else if (showIrOpt) {
                System.out.println("(otimizacao desabilitada por --no-opt)\n");
            }

            // ----- 6. Geracao de Codigo Final + Execucao -----
            CodeGenerator gen = new CodeGenerator(symbols);
            CodeGenerator.Program bytecode = gen.generate(finalIr);
            if (showBytecode) printBytecode(bytecode);

            if (!noRun) {
                if (showTokens || showAst || showIr || showIrOpt || showBytecode) {
                    System.out.println("===== EXECUCAO =====");
                }
                VM vm = new VM(bytecode);
                vm.run();
            }

        } catch (RuntimeException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        }
    }

    private static void printSection(String title, List<?> items) {
        System.out.println("===== " + title + " =====");
        for (Object o : items) System.out.println(o);
        System.out.println();
    }

    private static void printBytecode(CodeGenerator.Program p) {
        System.out.println("===== BYTECODE =====");
        for (int i = 0; i < p.code.size(); i++) {
            Instruction ins = p.code.get(i);
            System.out.printf("%4d: %s%n", i, ins);
        }
        if (!p.stringPool.isEmpty()) {
            System.out.println("--- string pool ---");
            for (int i = 0; i < p.stringPool.size(); i++) {
                System.out.printf("  [%d] \"%s\"%n", i, p.stringPool.get(i));
            }
        }
        System.out.println("variaveis: " + p.variableCount);
        System.out.println();
    }

    private static void printUsageAndExit(int status) {
        System.out.println("Uso:");
        System.out.println("  java -cp bin miaulang.Main <arquivo.miau> [flags]");
        System.out.println();
        System.out.println("Flags:");
        System.out.println("  --tokens     imprime a lista de tokens");
        System.out.println("  --ast        imprime a AST");
        System.out.println("  --ir         imprime o codigo intermediario (TAC)");
        System.out.println("  --ir-opt     imprime o TAC otimizado");
        System.out.println("  --bytecode   imprime o bytecode final");
        System.out.println("  --no-opt     desabilita o otimizador");
        System.out.println("  --no-run     compila mas nao executa");
        System.exit(status);
    }
}
