package miaulang.ide;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * MiauIDE — uma IDE simples, em modo escuro com temas de gato, para a
 * linguagem MiauLang. O editor faz realce de sintaxe dos miados; o botao
 * "Rodar" executa o compilador (miaulang.Main) como subprocesso e exibe a
 * saida num console embutido, que tambem aceita entrada (para o comando mrow).
 */
public final class MiauIDE extends JFrame {

    // --------- palavras da linguagem (para o realce) ---------
    private static final Set<String> KEYWORDS = new HashSet<>(Arrays.asList(
        "miau", "miaumiau", "purr", "hiss", "nya", "meow", "mrow"));
    private static final Set<String> BOOLS = new HashSet<>(Arrays.asList("prrr", "grrr"));

    // tokenizador para o realce: 1=comentario 2=string 3=numero 4=palavra 5=operador
    private static final Pattern TOKEN = Pattern.compile(
        "(~[^\\n]*)|(\"[^\"\\n]*\"?)|(\\b\\d+\\b)|([A-Za-z_][A-Za-z0-9_]*)|(==|!=|<=|>=|[-+*/=<>(){};])");

    // =================== TEMAS ===================
    private static final class Theme {
        final String name;
        final Color bg, panel, fg, sel, caret, kw, bool, str, num, comment, op,
                ident, conBg, conFg, prompt, err, echo, accent, stBg, stFg;
        Theme(String name, String[] h) {
            this.name = name;
            Color[] c = new Color[h.length];
            for (int i = 0; i < h.length; i++) c[i] = Color.decode(h[i]);
            bg = c[0]; panel = c[1]; fg = c[2]; sel = c[3]; caret = c[4];
            kw = c[5]; bool = c[6]; str = c[7]; num = c[8]; comment = c[9];
            op = c[10]; ident = c[11]; conBg = c[12]; conFg = c[13]; prompt = c[14];
            err = c[15]; echo = c[16]; accent = c[17]; stBg = c[18]; stFg = c[19];
        }
    }

    private static final List<Theme> THEMES = Arrays.asList(
        new Theme("Gato Preto", new String[]{
            "#1E1E2E","#181825","#CDD6F4","#45475A","#F5E0DC","#F38BA8","#FAB387",
            "#A6E3A1","#FAB387","#6C7086","#89DCEB","#CDD6F4","#11111B","#BAC2DE",
            "#F9E2AF","#F38BA8","#94E2D5","#CBA6F7","#181825","#A6ADC8"}),
        new Theme("Gato Siames", new String[]{
            "#11161F","#0C1017","#E8E0CC","#2A3A4F","#E8E0CC","#7FB4E6","#E6C07B",
            "#9FD6A0","#E6C07B","#5A6B7A","#6FD0C9","#E8E0CC","#0A0E14","#D8D0BC",
            "#E6C07B","#E68A8A","#7FB4E6","#9FC8F0","#0C1017","#9AAAB8"}),
        new Theme("Gato Laranja", new String[]{
            "#1F1A17","#17120F","#F3E9DF","#4A3528","#FFB570","#FF9E5E","#FFD166",
            "#C7E89A","#FFD166","#7A6A5A","#E8A87C","#F3E9DF","#140F0C","#E8DACB",
            "#FFD166","#FF7B6B","#FFB570","#FFA94D","#17120F","#C9B8A8"}));

    // =================== componentes ===================
    private JTextPane editor;
    private JTextPane console;
    private StyledDocument conDoc;
    private JTextField input;
    private JButton runBtn, stopBtn, sendBtn, clearBtn, openBtn, saveBtn;
    private JComboBox<String> exampleBox;
    private JLabel statusLabel, caretLabel;
    private final Map<String, JCheckBoxMenuItem> flagItems = new LinkedHashMap<>();

    // estado
    private Theme theme = THEMES.get(0);
    private boolean highlighting = false;
    private boolean loadingExample = false;
    private volatile Process proc;
    private volatile OutputStream procOut;
    private File projectRoot, binDir, examplesDir, currentFile;

    // estilos de realce (reconstruidos a cada troca de tema)
    private SimpleAttributeSet asDef, asKw, asBool, asStr, asNum, asCom, asOp;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new MiauIDE().setVisible(true));
    }

    private MiauIDE() {
        super("MiauIDE  =^..^=");
        resolvePaths();
        buildUI();
        applyTheme();
        showBanner();
        loadDefaultSample();
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { stop(); }
        });
        setSize(1040, 720);
        setLocationRelativeTo(null);
    }

    // descobre a pasta do projeto a partir da localizacao das classes (bin/)
    private void resolvePaths() {
        try {
            File loc = new File(MiauIDE.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            if (loc.isFile()) loc = loc.getParentFile(); // jar -> pasta
            binDir = loc;
            projectRoot = loc.getParentFile();
        } catch (Exception e) {
            binDir = new File("bin");
            projectRoot = new File(".");
        }
        examplesDir = new File(projectRoot, "examples");
    }

    // =================== construcao da UI ===================
    private void buildUI() {
        Font mono = monoFont(15);

        editor = new JTextPane() {
            @Override public boolean getScrollableTracksViewportWidth() {
                Component p = getParent();
                return p == null || getUI().getPreferredSize(this).width < p.getSize().width;
            }
        };
        editor.setFont(mono);
        editor.setMargin(new Insets(8, 10, 8, 10));
        editor.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { scheduleHighlight(); }
            public void removeUpdate(DocumentEvent e) { scheduleHighlight(); }
            public void changedUpdate(DocumentEvent e) { }
        });
        editor.addCaretListener(e -> updateCaret());
        JScrollPane edScroll = new JScrollPane(editor);
        edScroll.setBorder(BorderFactory.createEmptyBorder());

        console = new JTextPane();
        console.setEditable(false);
        console.setFont(mono);
        console.setMargin(new Insets(8, 10, 8, 10));
        conDoc = console.getStyledDocument();
        ((DefaultCaret) console.getCaret()).setUpdatePolicy(DefaultCaret.ALWAYS_UPDATE);
        JScrollPane conScroll = new JScrollPane(console);
        conScroll.setBorder(BorderFactory.createEmptyBorder());

        // linha de entrada (stdin para o mrow)
        input = new JTextField();
        input.setFont(mono);
        input.setEnabled(false);
        input.addActionListener(e -> sendInput());
        sendBtn = new JButton("Enviar");
        sendBtn.setEnabled(false);
        sendBtn.addActionListener(e -> sendInput());
        JLabel paw = new JLabel("  =^.^=  ");
        paw.setFont(mono);
        JPanel inputRow = new JPanel(new BorderLayout(6, 0));
        inputRow.add(paw, BorderLayout.WEST);
        inputRow.add(input, BorderLayout.CENTER);
        inputRow.add(sendBtn, BorderLayout.EAST);
        inputRow.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));

        JPanel consolePanel = new JPanel(new BorderLayout());
        JLabel conTitle = new JLabel("  Console  =^..^=");
        conTitle.setFont(monoFont(13));
        conTitle.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        consolePanel.add(conTitle, BorderLayout.NORTH);
        consolePanel.add(conScroll, BorderLayout.CENTER);
        consolePanel.add(inputRow, BorderLayout.SOUTH);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, edScroll, consolePanel);
        split.setResizeWeight(0.62);
        split.setBorder(BorderFactory.createEmptyBorder());
        split.setDividerSize(6);

        add(buildToolbar(), BorderLayout.NORTH);
        add(split, BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);
        setJMenuBar(buildMenuBar());

        // atalhos de teclado
        bindKey("F5", this::run);
        bindKey("control S", this::save);
        bindKey("control O", this::open);
        bindKey("control L", this::clearConsole);
    }

    private JToolBar buildToolbar() {
        JToolBar tb = new JToolBar();
        tb.setFloatable(false);
        tb.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        runBtn = mkButton("▶ Rodar (F5)", this::run);
        stopBtn = mkButton("■ Parar", this::stop);
        stopBtn.setEnabled(false);
        openBtn = mkButton("Abrir", this::open);
        saveBtn = mkButton("Salvar", this::save);
        clearBtn = mkButton("Limpar console", this::clearConsole);
        tb.add(runBtn); tb.add(stopBtn);
        tb.addSeparator(); tb.add(openBtn); tb.add(saveBtn); tb.add(clearBtn);
        tb.addSeparator();
        JLabel exLbl = new JLabel("  Exemplos: ");
        tb.add(exLbl);
        exampleBox = new JComboBox<>();
        exampleBox.setMaximumSize(new Dimension(230, 28));
        loadExamples();
        exampleBox.addActionListener(e -> {
            if (!loadingExample && exampleBox.getSelectedIndex() > 0) {
                openExample((String) exampleBox.getSelectedItem());
            }
        });
        tb.add(exampleBox);
        return tb;
    }

    private JMenuBar buildMenuBar() {
        JMenuBar mb = new JMenuBar();

        JMenu arquivo = new JMenu("Arquivo");
        arquivo.add(item("Novo", this::newFile));
        arquivo.add(item("Abrir...", this::open));
        arquivo.add(item("Salvar", this::save));
        arquivo.add(item("Salvar como...", this::saveAs));
        arquivo.addSeparator();
        arquivo.add(item("Sair", () -> { stop(); dispose(); System.exit(0); }));
        mb.add(arquivo);

        JMenu executar = new JMenu("Executar");
        executar.add(item("Rodar (F5)", this::run));
        executar.add(item("Parar", this::stop));
        executar.add(item("Compilar o projeto", () -> compileProject(null)));
        mb.add(executar);

        JMenu flags = new JMenu("Flags de debug");
        for (String f : new String[]{"--tokens", "--ast", "--ir", "--ir-opt", "--bytecode", "--no-opt"}) {
            JCheckBoxMenuItem it = new JCheckBoxMenuItem(f);
            flagItems.put(f, it);
            flags.add(it);
        }
        mb.add(flags);

        JMenu temas = new JMenu("Tema");
        ButtonGroup grp = new ButtonGroup();
        for (Theme t : THEMES) {
            JRadioButtonMenuItem it = new JRadioButtonMenuItem("🐱 " + t.name);
            it.setSelected(t == theme);
            it.addActionListener(e -> setTheme(t));
            grp.add(it);
            temas.add(it);
        }
        mb.add(temas);

        JMenu ajuda = new JMenu("Ajuda");
        ajuda.add(item("Referencia dos miados", this::showReference));
        ajuda.add(item("Sobre", this::showAbout));
        mb.add(ajuda);
        return mb;
    }

    private JPanel buildStatusBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        statusLabel = new JLabel("😺 pronto");
        caretLabel = new JLabel("Ln 1, Col 1");
        bar.add(statusLabel, BorderLayout.WEST);
        bar.add(caretLabel, BorderLayout.EAST);
        return bar;
    }

    // =================== realce de sintaxe ===================
    private void scheduleHighlight() { SwingUtilities.invokeLater(this::highlight); }

    private void highlight() {
        if (highlighting) return;
        highlighting = true;
        try {
            String text = conDocText(editor.getStyledDocument());
            StyledDocument d = editor.getStyledDocument();
            d.setCharacterAttributes(0, text.length(), asDef, true);
            Matcher m = TOKEN.matcher(text);
            while (m.find()) {
                SimpleAttributeSet st = null;
                int s, len;
                if (m.group(1) != null) { st = asCom; }
                else if (m.group(2) != null) { st = asStr; }
                else if (m.group(3) != null) { st = asNum; }
                else if (m.group(4) != null) {
                    String w = m.group(4);
                    if (KEYWORDS.contains(w)) st = asKw;
                    else if (BOOLS.contains(w)) st = asBool;
                    else st = asDef;
                } else if (m.group(5) != null) { st = asOp; }
                if (st != null) {
                    s = m.start();
                    len = m.end() - m.start();
                    d.setCharacterAttributes(s, len, st, true);
                }
            }
        } finally {
            highlighting = false;
        }
    }

    private String conDocText(StyledDocument d) {
        try { return d.getText(0, d.getLength()); } catch (BadLocationException e) { return ""; }
    }

    private void rebuildStyles() {
        asDef = style(theme.ident, false, false);
        asKw = style(theme.kw, true, false);
        asBool = style(theme.bool, true, false);
        asStr = style(theme.str, false, false);
        asNum = style(theme.num, false, false);
        asCom = style(theme.comment, false, true);
        asOp = style(theme.op, false, false);
    }

    private SimpleAttributeSet style(Color c, boolean bold, boolean italic) {
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setForeground(a, c);
        StyleConstants.setBold(a, bold);
        StyleConstants.setItalic(a, italic);
        return a;
    }

    // =================== tema ===================
    private void setTheme(Theme t) {
        theme = t;
        applyTheme();
        clearConsole();
        showBanner();
    }

    private void applyTheme() {
        rebuildStyles();
        getContentPane().setBackground(theme.bg);
        editor.setBackground(theme.bg);
        editor.setCaretColor(theme.caret);
        editor.setForeground(theme.fg);
        editor.setSelectionColor(theme.sel);
        console.setBackground(theme.conBg);
        console.setForeground(theme.conFg);
        console.setCaretColor(theme.caret);
        console.setSelectionColor(theme.sel);
        input.setBackground(theme.conBg);
        input.setForeground(theme.conFg);
        input.setCaretColor(theme.caret);
        themeContainer(getContentPane());
        if (getJMenuBar() != null) getJMenuBar().setBackground(theme.panel);
        highlight();
        repaint();
    }

    // colore recursivamente paineis, toolbars, labels e botoes
    private void themeContainer(Container c) {
        for (Component comp : c.getComponents()) {
            if (comp instanceof JPanel || comp instanceof JToolBar) {
                comp.setBackground(theme.panel);
                if (comp instanceof Container) themeContainer((Container) comp);
            } else if (comp instanceof JLabel) {
                comp.setForeground(theme.stFg);
            } else if (comp instanceof JButton) {
                JButton b = (JButton) comp;
                b.setBackground(theme.panel);
                b.setForeground(theme.accent);
                b.setFocusPainted(false);
                b.setOpaque(true);
                b.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(theme.sel),
                        BorderFactory.createEmptyBorder(4, 10, 4, 10)));
            } else if (comp instanceof JComboBox) {
                comp.setBackground(theme.conBg);
                comp.setForeground(theme.fg);
            } else if (comp instanceof JScrollPane) {
                ((JScrollPane) comp).getViewport().setBackground(theme.bg);
            } else if (comp instanceof Container) {
                themeContainer((Container) comp);
            }
        }
    }

    // =================== console ===================
    private void appendConsole(String text, Color color) {
        Runnable r = () -> {
            SimpleAttributeSet a = new SimpleAttributeSet();
            StyleConstants.setForeground(a, color);
            try { conDoc.insertString(conDoc.getLength(), text, a); }
            catch (BadLocationException ignored) { }
            console.setCaretPosition(conDoc.getLength());
        };
        if (SwingUtilities.isEventDispatchThread()) r.run();
        else SwingUtilities.invokeLater(r);
    }

    private void clearConsole() {
        try { conDoc.remove(0, conDoc.getLength()); } catch (BadLocationException ignored) { }
    }

    private void showBanner() {
        appendConsole(
            "   /\\_/\\\n" +
            "  ( o.o )   MiauIDE  -  tema: " + theme.name + "\n" +
            "   > ^ <    programe em miados!  (F5 para rodar)\n\n", theme.accent);
    }

    // =================== executar / compilar ===================
    private void run() {
        if (proc != null) {
            appendConsole("[ja existe um processo rodando; clique Parar antes]\n", theme.prompt);
            return;
        }
        File main = new File(binDir, "miaulang" + File.separator + "Main.class");
        if (!main.exists()) {
            int r = JOptionPane.showConfirmDialog(this,
                "O compilador ainda nao foi compilado.\nCompilar o projeto agora?",
                "MiauIDE", JOptionPane.YES_NO_OPTION);
            if (r == JOptionPane.YES_OPTION) compileProject(this::run);
            return;
        }
        File tmp;
        try {
            tmp = File.createTempFile("miauide", ".miau");
            tmp.deleteOnExit();
            Files.write(tmp.toPath(), editor.getText().getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            appendConsole("[erro ao salvar arquivo temporario: " + e.getMessage() + "]\n", theme.err);
            return;
        }
        List<String> cmd = new ArrayList<>();
        cmd.add(javaExe("java"));
        cmd.add("-Dfile.encoding=UTF-8");
        cmd.add("-Dstdout.encoding=UTF-8");
        cmd.add("-Dstderr.encoding=UTF-8");
        cmd.add("-cp"); cmd.add(binDir.getPath());
        cmd.add("miaulang.Main");
        cmd.add(tmp.getPath());
        for (Map.Entry<String, JCheckBoxMenuItem> e : flagItems.entrySet())
            if (e.getValue().isSelected()) cmd.add(e.getKey());

        appendConsole("\n=^..^=  rodando...\n", theme.accent);
        setStatus("🙉 rodando...");
        launch(cmd, true, code -> {
            if (code == 0) {
                appendConsole("\n=^..^=  fim (ok)\n", theme.echo);
                setStatus("😺 pronto");
            } else {
                appendConsole("\n=x..x=  fim (codigo " + code + ")\n", theme.err);
                setStatus("😾 erro (codigo " + code + ")");
            }
            editor.requestFocusInWindow();
        });
    }

    private void compileProject(Runnable onSuccess) {
        if (proc != null) {
            appendConsole("[processo em andamento; aguarde]\n", theme.prompt);
            return;
        }
        File src = new File(projectRoot, "src");
        if (!src.isDirectory()) {
            appendConsole("[pasta src nao encontrada em " + projectRoot.getPath() + "]\n", theme.err);
            return;
        }
        List<String> files;
        try (Stream<java.nio.file.Path> w = Files.walk(src.toPath())) {
            files = w.filter(p -> p.toString().endsWith(".java"))
                     .map(java.nio.file.Path::toString)
                     .collect(Collectors.toList());
        } catch (IOException e) {
            appendConsole("[erro ao listar fontes: " + e.getMessage() + "]\n", theme.err);
            return;
        }
        List<String> cmd = new ArrayList<>();
        cmd.add(javaExe("javac"));
        cmd.add("-d"); cmd.add(binDir.getPath());
        cmd.add("-encoding"); cmd.add("UTF-8");
        cmd.addAll(files);
        appendConsole("\ncompilando o projeto...\n", theme.accent);
        setStatus("🙉 compilando...");
        launch(cmd, false, code -> {
            if (code == 0) {
                appendConsole("compilado com sucesso!\n", theme.echo);
                setStatus("😺 pronto");
                if (onSuccess != null) onSuccess.run();
            } else {
                appendConsole("falha na compilacao (codigo " + code + ")\n", theme.err);
                setStatus("😾 erro de compilacao");
            }
        });
    }

    // inicia um subprocesso, transmite saida para o console e chama onExit ao fim
    private void launch(List<String> cmd, boolean interactive, IntConsumer onExit) {
        try {
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.directory(projectRoot);
            proc = pb.start();
            procOut = proc.getOutputStream();
            runBtn.setEnabled(false);
            stopBtn.setEnabled(true);
            input.setEnabled(interactive);
            sendBtn.setEnabled(interactive);
            if (interactive) input.requestFocusInWindow();

            final Color outCol = theme.conFg, errCol = theme.err;
            startDaemon(() -> pump(proc.getInputStream(), outCol));
            startDaemon(() -> pump(proc.getErrorStream(), errCol));
            startDaemon(() -> {
                int code = -1;
                try { code = proc.waitFor(); } catch (InterruptedException ignored) { }
                final int c = code;
                SwingUtilities.invokeLater(() -> {
                    proc = null; procOut = null;
                    runBtn.setEnabled(true);
                    stopBtn.setEnabled(false);
                    input.setEnabled(false);
                    sendBtn.setEnabled(false);
                    onExit.accept(c);
                });
            });
        } catch (IOException ex) {
            appendConsole("[erro ao iniciar: " + ex.getMessage() + "]\n", theme.err);
            proc = null; procOut = null;
            runBtn.setEnabled(true);
            stopBtn.setEnabled(false);
        }
    }

    private void pump(InputStream is, Color color) {
        try (Reader r = new InputStreamReader(is, StandardCharsets.UTF_8)) {
            char[] buf = new char[2048];
            int n;
            while ((n = r.read(buf)) != -1) appendConsole(new String(buf, 0, n), color);
        } catch (IOException ignored) { }
    }

    private void startDaemon(Runnable r) {
        Thread t = new Thread(r);
        t.setDaemon(true);
        t.start();
    }

    private void sendInput() {
        OutputStream os = procOut;
        if (os == null) return;
        String t = input.getText();
        try {
            os.write((t + "\n").getBytes(StandardCharsets.UTF_8));
            os.flush();
            appendConsole(t + "\n", theme.echo);
            input.setText("");
        } catch (IOException e) {
            appendConsole("[erro ao enviar entrada: " + e.getMessage() + "]\n", theme.err);
        }
    }

    private void stop() {
        Process p = proc;
        if (p != null) {
            p.destroy();
            appendConsole("\n[processo interrompido]\n", theme.prompt);
        }
    }

    // =================== arquivos / exemplos ===================
    private void loadExamples() {
        loadingExample = true;
        exampleBox.removeAllItems();
        exampleBox.addItem("— escolher —");
        if (examplesDir.isDirectory()) {
            File[] fs = examplesDir.listFiles((d, n) -> n.endsWith(".miau"));
            if (fs != null) {
                Arrays.sort(fs);
                for (File f : fs) exampleBox.addItem(f.getName());
            }
        }
        loadingExample = false;
    }

    private void openExample(String name) {
        File f = new File(examplesDir, name);
        readInto(f);
    }

    private void open() {
        JFileChooser fc = new JFileChooser(examplesDir.isDirectory() ? examplesDir : projectRoot);
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("MiauLang (*.miau)", "miau"));
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) readInto(fc.getSelectedFile());
    }

    private void readInto(File f) {
        try {
            String content = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            editor.setText(content);
            editor.setCaretPosition(0);
            currentFile = f;
            setTitle("MiauIDE  =^..^=  -  " + f.getName());
            setStatus("😺 aberto: " + f.getName());
        } catch (IOException e) {
            appendConsole("[erro ao abrir: " + e.getMessage() + "]\n", theme.err);
        }
    }

    private void save() {
        if (currentFile == null) { saveAs(); return; }
        try {
            Files.write(currentFile.toPath(), editor.getText().getBytes(StandardCharsets.UTF_8));
            setStatus("😺 salvo: " + currentFile.getName());
        } catch (IOException e) {
            appendConsole("[erro ao salvar: " + e.getMessage() + "]\n", theme.err);
        }
    }

    private void saveAs() {
        JFileChooser fc = new JFileChooser(examplesDir.isDirectory() ? examplesDir : projectRoot);
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("MiauLang (*.miau)", "miau"));
        if (fc.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            File f = fc.getSelectedFile();
            if (!f.getName().contains(".")) f = new File(f.getParentFile(), f.getName() + ".miau");
            currentFile = f;
            setTitle("MiauIDE  =^..^=  -  " + f.getName());
            save();
        }
    }

    private void newFile() {
        editor.setText("");
        currentFile = null;
        setTitle("MiauIDE  =^..^=");
        setStatus("😺 novo arquivo");
    }

    private void loadDefaultSample() {
        editor.setText(
            "~ Bem-vindo a MiauIDE! Aperte F5 (ou o botao Rodar) para executar.\n" +
            "~ Comentarios comecam com ~ (o bigode do gato).\n\n" +
            "miau x;\n\n" +
            "meow \"Miau! Ola, mundo gato!\";\n\n" +
            "x = 7;\n" +
            "meow \"x vezes 6 vale:\";\n" +
            "x = x * 6;\n" +
            "meow x;\n");
        editor.setCaretPosition(0);
        currentFile = null;
    }

    // =================== ajuda ===================
    private void showReference() {
        String txt =
            "MiauLang - referencia rapida dos miados\n" +
            "=======================================\n\n" +
            "  miau       declara inteiro          (int)\n" +
            "  miaumiau   declara booleano         (boolean)\n" +
            "  purr       condicional              (if)\n" +
            "  hiss       alternativa              (else)\n" +
            "  nya        laco                     (while)\n" +
            "  meow       imprime                  (print)\n" +
            "  mrow       le do teclado            (read)\n" +
            "  prrr       verdadeiro               (true)\n" +
            "  grrr       falso                    (false)\n\n" +
            "  operadores : + - * /   ==  !=  <  >  <=  >=   =\n" +
            "  comentario : ~ ate o fim da linha\n\n" +
            "Exemplo:\n" +
            "  miau n;\n" +
            "  meow \"Digite um numero:\";\n" +
            "  mrow n;\n" +
            "  nya (n > 0) {\n" +
            "      meow n;\n" +
            "      n = n - 1;\n" +
            "  }\n";
        JTextArea ta = new JTextArea(txt, 24, 52);
        ta.setEditable(false);
        ta.setFont(monoFont(13));
        JOptionPane.showMessageDialog(this, new JScrollPane(ta),
            "Referencia dos miados", JOptionPane.INFORMATION_MESSAGE);
    }

    private void showAbout() {
        JOptionPane.showMessageDialog(this,
            "MiauIDE  =^..^=\n\n" +
            "Uma IDE simples para a linguagem MiauLang.\n" +
            "Editor com realce de sintaxe + console interativo.\n" +
            "Roda o compilador miaulang.Main como subprocesso.\n\n" +
            "Temas de gato em modo escuro. Bons miados!",
            "Sobre a MiauIDE", JOptionPane.INFORMATION_MESSAGE);
    }

    // =================== utilitarios ===================
    private void setStatus(String s) {
        if (statusLabel != null) statusLabel.setText(s);
    }

    private void updateCaret() {
        try {
            int pos = editor.getCaretPosition();
            Element root = editor.getDocument().getDefaultRootElement();
            int ln = root.getElementIndex(pos);
            int col = pos - root.getElement(ln).getStartOffset();
            caretLabel.setText("Ln " + (ln + 1) + ", Col " + (col + 1));
        } catch (Exception ignored) { }
    }

    private JButton mkButton(String text, Runnable action) {
        JButton b = new JButton(text);
        b.addActionListener(e -> action.run());
        return b;
    }

    private JMenuItem item(String text, Runnable action) {
        JMenuItem it = new JMenuItem(text);
        it.addActionListener(e -> action.run());
        return it;
    }

    private void bindKey(String ks, Runnable action) {
        JRootPane rp = getRootPane();
        String name = "act_" + ks.replace(' ', '_');
        rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(ks), name);
        rp.getActionMap().put(name, new AbstractAction() {
            public void actionPerformed(ActionEvent e) { action.run(); }
        });
    }

    private Font monoFont(int size) {
        Font f = new Font("Consolas", Font.PLAIN, size);
        if (!"Consolas".equalsIgnoreCase(f.getFamily()))
            f = new Font(Font.MONOSPACED, Font.PLAIN, size);
        return f;
    }

    private String javaExe(String tool) {
        String home = System.getProperty("java.home");
        String exe = home + File.separator + "bin" + File.separator + tool;
        if (System.getProperty("os.name", "").toLowerCase().contains("win")) exe += ".exe";
        File f = new File(exe);
        return f.exists() ? exe : tool; // fallback: confia no PATH
    }
}
