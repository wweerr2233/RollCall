import java.awt.*;
import java.awt.event.ActionEvent;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/**
 * RollCall 随机点名
 * 启动后在程序同目录自动生成 name.txt，每行一个姓名；
 * 点击「点名」（或按空格）随机抽取一个姓名，并调用系统语音播报。
 */
public class RollCall extends JFrame {

    static final String FONT_FAMILY = pickFontFamily();

    private final Random rnd = new Random();
    private final Set<String> drawn = new LinkedHashSet<>();   // 本轮已经点过的人
    private List<String> names = new ArrayList<>();

    private Path appDir;
    private Path nameFile;

    private JLabel nameLabel;
    private JLabel countLabel;
    private JLabel statusLabel;
    private JLabel fileLabel;
    private JButton drawBtn;
    private JButton editBtn;
    private JButton reloadBtn;
    private JCheckBox noRepeatBox;
    private JCheckBox voiceBox;

    private Speaker speaker;

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        // 弹窗等系统默认组件也统一使用微软雅黑
        Font base = uiFont(Font.PLAIN, 13);
        UIManager.put("Label.font", base);
        UIManager.put("Button.font", base);
        UIManager.put("CheckBox.font", base);
        UIManager.put("OptionPane.messageFont", base);
        UIManager.put("OptionPane.buttonFont", base);
        SwingUtilities.invokeLater(() -> new RollCall().setVisible(true));
    }

    public RollCall() {
        super("RollCall");
        appDir = resolveAppDir();
        nameFile = appDir.resolve("name.txt");
        ensureNameFile();

        initUI();
        loadNames();
        refreshCounts();
        statusLabel.setText("点击“点名”或按空格键抽取");

        speaker = new Speaker();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            if (speaker != null) speaker.close();
        }));

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(520, 430);
        setMinimumSize(new Dimension(420, 380));
        setLocationRelativeTo(null);
    }

    // ---------------- 文件相关 ----------------
    /** 程序所在目录：jar 运行时为 jar 所在目录，IDE 里运行时为当前工作目录 */
    static Path resolveAppDir() {
        try {
            URL url = RollCall.class.getProtectionDomain().getCodeSource().getLocation();
            if (url != null) {
                Path p = Paths.get(url.toURI());
                if (Files.isRegularFile(p) && p.getFileName().toString().toLowerCase().endsWith(".jar")) {
                    return p.toAbsolutePath().getParent();
                }
            }
        } catch (Exception ignored) {
        }
        return Paths.get(System.getProperty("user.dir")).toAbsolutePath();
    }

    void ensureNameFile() {
        if (Files.exists(nameFile)) return;
        List<String> demo = Arrays.asList(
                "张三", "李四", "王五", "赵六");
        StringBuilder sb = new StringBuilder();
        sb.append("# 每行写一个姓名，开头的行会被忽略；修改保存后点击“重新加载”或直接点名\r\n");
        for (String s : demo) sb.append(s).append("\r\n");
        try {
            Files.writeString(nameFile, sb.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            if (statusLabel != null) statusLabel.setText("创建名单 name.txt 失败：" + e.getMessage());
        }
    }

    void loadNames() {
        List<String> list = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        try {
            if (!Files.exists(nameFile)) ensureNameFile();
            for (String raw : Files.readAllLines(nameFile, StandardCharsets.UTF_8)) {
                String s = raw.replace("\uFEFF", "").trim();
                if (s.isEmpty() || s.startsWith("#")) continue;
                if (seen.add(s)) list.add(s);
            }
        } catch (IOException e) {
            if (statusLabel != null) statusLabel.setText("读取名单 name.txt 失败：" + e.getMessage());
        }
        names = list;
        drawn.retainAll(names);
    }

    void refreshCounts() {
        int total = names.size();
        int remain = Math.max(0, total - drawn.size());
        if (noRepeatBox.isSelected()) {
            countLabel.setText("名单 " + total + " 人  ·  本轮剩余 " + remain + " 人");
        } else {
            countLabel.setText("名单 " + total + " 人");
        }
        fileLabel.setText("名单文件：" + nameFile);
    }

    void openEditor() {
        try {
            ensureNameFile();
            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("win")) {
                new ProcessBuilder("notepad.exe", nameFile.toString()).start();
            } else if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(nameFile.toFile());
            }
            statusLabel.setText("已打开 name.txt，修改并保存后点击「重新加载」或直接点名");
        } catch (Exception e) {
            statusLabel.setText("无法打开编辑器：" + e.getMessage());
        }
    }

    void reload() {
        ensureNameFile();
        loadNames();
        refreshCounts();
        if (names.isEmpty()) {
            statusLabel.setText("名单为空，请点击「编辑名单」填写姓名");
        } else {
            statusLabel.setText("已重新加载，共 " + names.size() + " 人");
        }
        nameLabel.setText("准备就绪");
    }

    // ---------------- 界面 ----------------
    void initUI() {
        JPanel root = new JPanel(new BorderLayout(8, 8));
        root.setBorder(new EmptyBorder(12, 12, 12, 12));
        setContentPane(root);

        // 顶部：名单人数
        countLabel = new JLabel("名单 0 人");
        countLabel.setFont(uiFont(Font.PLAIN, 13));
        root.add(countLabel, BorderLayout.NORTH);

        // 中央：显示的姓名
        nameLabel = new JLabel("准备就绪", SwingConstants.CENTER);
        nameLabel.setFont(uiFont(Font.BOLD, 48));
        root.add(nameLabel, BorderLayout.CENTER);

        // 底部控制区
        JPanel south = new JPanel();
        south.setLayout(new BoxLayout(south, BoxLayout.Y_AXIS));

        JPanel optRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        noRepeatBox = new JCheckBox("本轮不重复抽取", true);
        voiceBox = new JCheckBox("语音播报", true);
        noRepeatBox.setFont(uiFont(Font.PLAIN, 13));
        voiceBox.setFont(uiFont(Font.PLAIN, 13));
        noRepeatBox.setFocusable(false);
        voiceBox.setFocusable(false);
        noRepeatBox.addActionListener(e -> refreshCounts());
        optRow.add(noRepeatBox);
        optRow.add(voiceBox);
        optRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        south.add(optRow);
        south.add(Box.createVerticalStrut(6));

        drawBtn = new JButton("点名");
        drawBtn.setFont(uiFont(Font.BOLD, 20));
        drawBtn.setPreferredSize(new Dimension(100, 46));
        drawBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        drawBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        drawBtn.addActionListener(e -> draw());
        south.add(drawBtn);
        south.add(Box.createVerticalStrut(6));

        editBtn = new JButton("编辑名单");
        editBtn.setFont(uiFont(Font.PLAIN, 13));
        editBtn.setPreferredSize(new Dimension(100, 32));
        editBtn.addActionListener(e -> openEditor());

        reloadBtn = new JButton("重新加载");
        reloadBtn.setFont(uiFont(Font.PLAIN, 13));
        reloadBtn.setPreferredSize(new Dimension(100, 32));
        reloadBtn.addActionListener(e -> reload());

        JPanel subRow = new JPanel(new GridLayout(1, 2, 8, 0));
        subRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        subRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        subRow.add(editBtn);
        subRow.add(reloadBtn);
        south.add(subRow);
        south.add(Box.createVerticalStrut(8));

        statusLabel = new JLabel(" ");
        statusLabel.setFont(uiFont(Font.PLAIN, 13));
        statusLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        south.add(statusLabel);
        south.add(Box.createVerticalStrut(2));

        fileLabel = new JLabel("名单文件：" + nameFile);
        fileLabel.setFont(uiFont(Font.PLAIN, 12));
        fileLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        south.add(fileLabel);

        root.add(south, BorderLayout.SOUTH);

        // 空格键快捷点名
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke("SPACE"), "draw");
        getRootPane().getActionMap().put("draw", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                draw();
            }
        });
    }

    // ---------------- 抽取逻辑 ----------------
    void draw() {
        loadNames();          // 每次点名都重新读取最新名单，改完文件不用点刷新
        refreshCounts();

        if (names.isEmpty()) {
            statusLabel.setText("名单为空：请点击 编辑名单 填写姓名并保存");
            int r = JOptionPane.showConfirmDialog(this,
                    "name.txt 里还没有姓名，是否现在打开编辑？", "名单为空",
                    JOptionPane.YES_NO_OPTION, JOptionPane.INFORMATION_MESSAGE);
            if (r == JOptionPane.YES_OPTION) openEditor();
            return;
        }

        String pick;
        if (noRepeatBox.isSelected()) {
            List<String> pool = new ArrayList<>();
            for (String n : names) {
                if (!drawn.contains(n)) pool.add(n);
            }
            if (pool.isEmpty()) {
                drawn.clear();
                pool.addAll(names);
            }
            pick = pool.get(rnd.nextInt(pool.size()));
            drawn.add(pick);
        } else {
            pick = names.get(rnd.nextInt(names.size()));
        }

        nameLabel.setText(pick);
        refreshCounts();

        if (noRepeatBox.isSelected()) {
            int remain = Math.max(0, names.size() - drawn.size());
            statusLabel.setText(remain == 0
                    ? "已点名 " + pick + "，本轮全部点完，下次点名将开始新一轮"
                    : "已点名 " + pick + "，本轮还剩 " + remain + " 人");
        } else {
            statusLabel.setText("已点名：" + pick);
        }

        if (voiceBox.isSelected() && speaker != null) {
            speaker.speak(pick);
        }
    }

    // ---------------- 字体 ----------------
    static String pickFontFamily() {
        Set<String> avail = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String c : new String[]{"Microsoft YaHei", "微软雅黑", "Microsoft YaHei UI"}) {
            if (avail.contains(c)) return c;
        }
        return Font.SANS_SERIF;
    }

    static Font uiFont(int style, int size) {
        return new Font(FONT_FAMILY, style, size);
    }

    
    static class Speaker {
        private static final String PS_SCRIPT =
                "$ErrorActionPreference = 'SilentlyContinue'\n" +
                "Add-Type -AssemblyName System.Speech\n" +
                "[Console]::InputEncoding = New-Object System.Text.UTF8Encoding($false)\n" +
                "$s = New-Object System.Speech.Synthesis.SpeechSynthesizer\n" +
                "$s.Volume = 100\n" +
                "$s.Rate = 0\n" +
                "try {\n" +
                "  $ci = [System.Globalization.CultureInfo]::GetCultureInfo('zh-CN')\n" +
                "  $s.SelectVoiceByHints([System.Speech.Synthesis.VoiceGender]::Female, [System.Speech.Synthesis.VoiceAge]::Adult, 0, $ci)\n" +
                "} catch { }\n" +
                "while ($true) {\n" +
                "  $line = [Console]::In.ReadLine()\n" +
                "  if ($null -eq $line) { break }\n" +
                "  $line = $line.Trim()\n" +
                "  if ($line.Length -gt 0) { $s.Speak($line) }\n" +
                "}\n" +
                "$s.Dispose()\n";

        private Process proc;
        private BufferedWriter out;
        private Path script;
        private volatile boolean available = false;

        Speaker() {
            if (isWindows()) startPowerShell();
        }

        static boolean isWindows() {
            return System.getProperty("os.name", "").toLowerCase().contains("win");
        }

        private void startPowerShell() {
            closeQuietly();
            try {
                script = Files.createTempFile("rollcall-speak", ".ps1");
                Files.writeString(script, PS_SCRIPT, StandardCharsets.US_ASCII);
                ProcessBuilder pb = new ProcessBuilder(
                        "powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass",
                        "-WindowStyle", "Hidden", "-File", script.toString());
                pb.redirectErrorStream(true);
                final Process p = pb.start();
                proc = p;
                out = new BufferedWriter(new OutputStreamWriter(p.getOutputStream(), StandardCharsets.UTF_8));
                Thread drain = new Thread(() -> {
                    try (InputStream in = p.getInputStream()) {
                        byte[] buf = new byte[512];
                        while (in.read(buf) != -1) {
                            // 丢弃输出                                                                                                                                                                                                             
                        }
                    } catch (IOException ignored) {
                    }
                }, "rollcall-speaker-drain");
                drain.setDaemon(true);
                drain.start();
                available = true;
            } catch (Exception e) {
                available = false;
                proc = null;
                out = null;
            }
        }

        synchronized void speak(String text) {
            if (text == null) return;
            text = text.trim();
            if (text.isEmpty()) return;

            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("win")) {
                for (int attempt = 0; attempt < 2; attempt++) {
                    if (proc == null || !proc.isAlive()) startPowerShell();
                    if (!available || out == null) return;
                    try {
                        out.write(text);
                        out.newLine();
                        out.flush();
                        return;
                    } catch (IOException e) {
                        available = false;
                    }
                }
            } else if (os.contains("mac")) {
                try {
                    new ProcessBuilder("say", text).start();
                } catch (Exception ignored) {
                }
            } else {
                try {
                    new ProcessBuilder("espeak-ng", text).start();
                } catch (Exception e) {
                    try {
                        new ProcessBuilder("espeak", text).start();
                    } catch (Exception ignored) {
                    }
                }
            }
        }

        private void closeQuietly() {
            try {
                if (out != null) out.close();
            } catch (IOException ignored) {
            }
            if (proc != null) proc.destroy();
            try {
                if (script != null) Files.deleteIfExists(script);
            } catch (IOException ignored) {
            }
            proc = null;
            out = null;
            script = null;
            available = false;
        }

        void close() {
            try {
                if (out != null) out.close();
            } catch (IOException ignored) {
            }
            if (proc != null) {
                proc.destroy();
                try {
                    proc.waitFor(1, TimeUnit.SECONDS);
                } catch (InterruptedException ignored) {
                }
            }
            try {
                if (script != null) Files.deleteIfExists(script);
            } catch (IOException ignored) {
            }
            proc = null;
            out = null;
            script = null;
            available = false;
        }
    }
}