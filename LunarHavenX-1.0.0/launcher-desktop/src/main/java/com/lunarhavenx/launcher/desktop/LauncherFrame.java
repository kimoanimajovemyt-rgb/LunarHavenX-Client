package com.lunarhavenx.launcher.desktop;

import com.lunarhavenx.launcher.core.LaunchService;
import com.lunarhavenx.launcher.core.LauncherConfig;
import com.lunarhavenx.launcher.core.VersionManager;
import com.lunarhavenx.launcher.core.PortableInstancePackage;
import com.lunarhavenx.launcher.core.Platform;
import com.lunarhavenx.launcher.core.auth.Account;
import com.lunarhavenx.launcher.core.auth.AccountStore;
import com.lunarhavenx.launcher.core.auth.ElyByAuth;
import com.lunarhavenx.launcher.core.auth.OfflineAuth;
import com.lunarhavenx.launcher.core.auth.MicrosoftAuth;
import com.lunarhavenx.launcher.core.auth.LunarHavenXAuth;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.FileOutputStream;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;

/** Janela principal do launcher LunarHavenX (tema lunar, baseado na arte do cliente). */
public final class LauncherFrame extends JFrame {
    private static final Color CYAN = new Color(0x2E, 0xC5, 0xFF);
    private static final Color PURPLE = new Color(0x7C, 0x4D, 0xFF);
    private static final Color PANEL = new Color(7, 11, 32, 205);

    private final Path root = Platform.dataDir();
    private final LauncherConfig config = LauncherConfig.load(root);
    private final AccountStore store = new AccountStore(root);
    private Account account = store.load();
    private final BufferedImage bg = BrandArtwork.createBanner(1600, 900);

    private final JLabel accountLabel = label("", 14, false);
    private final GlowButton loginButton = new GlowButton("ENTRAR COM MICROSOFT", false);
    private final JMenuItem skinMenuItem = new JMenuItem("Enviar minha skin PNG…");
    private final JComboBox<String> versionBox = new JComboBox<>(new String[]{"1.8.9"});
    private final JComboBox<String> profileBox = new JComboBox<>(new String[]{"Padrão (equilibrado)", "Baixo consumo (até 2 GB)", "Compatibilidade (Winlator / GameHub)"});
    private final JSlider ramSlider = new JSlider(2, 16, Math.max(2, Math.min(16, config.ramMb / 512)));
    private final JLabel ramLabel = label("", 13, false);
    private final GlowButton playButton = new GlowButton("JOGAR", true);
    private final JProgressBar bar = new JProgressBar(0, 1000);
    private final JLabel status = label("Pronto.", 13, false);
    private final JTextArea log = new JTextArea();
    private volatile LoadingDialog loadingDialog;

    public LauncherFrame() {
        super("LunarHavenX Launcher 1.0.0");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        BufferedImage icon = BrandArtwork.createIcon();
        if (icon != null) setIconImage(icon);
        setContentPane(new Background());
        setJMenuBar(buildMenu());
        getContentPane().setLayout(null);
        setSize(1100, 690);
        setResizable(false);
        setLocationRelativeTo(null);
        build();
        refreshAccountLabel();
        log("Pasta de dados: " + root);
        log("Versões vanilla oficiais: o launcher seleciona automaticamente Java 8, 16, 17 ou 21 conforme a versão do Minecraft.");
        loadReleaseCatalog();
    }

    private JMenuBar buildMenu() {
        JMenuBar bar = new JMenuBar();
        JMenu file = new JMenu("Arquivo");
        JMenuItem export = new JMenuItem("Exportar instalação .lhxpack…");
        export.addActionListener(e -> exportDefaultInstance());
        file.add(export);
        bar.add(file);
        JMenu accountMenu = new JMenu("Conta");
        skinMenuItem.addActionListener(e -> uploadLunarHavenXSkin());
        accountMenu.add(skinMenuItem);
        bar.add(accountMenu);
        return bar;
    }

    private void exportDefaultInstance() {
        Path instance = new LaunchService(root, config).instanceDir();
        if (!java.nio.file.Files.isDirectory(instance)) {
            JOptionPane.showMessageDialog(this, "Ainda não existe uma instalação para exportar. Inicie o Minecraft primeiro.",
                    "Exportar .lhxpack", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Exportar instalação LunarHavenX");
        chooser.setSelectedFile(new java.io.File("LunarHavenX-" + config.minecraftVersion + ".lhxpack"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        java.io.File target = chooser.getSelectedFile();
        if (!target.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".lhxpack"))
            target = new java.io.File(target.getParentFile(), target.getName() + ".lhxpack");
        final java.io.File output = target;
        new Thread(() -> {
            Path snapshot = null;
            try {
                snapshot = java.nio.file.Files.createTempDirectory("lhxpack-export-");
                final Path exportSnapshot = snapshot;
                java.nio.file.Files.walkFileTree(instance, new java.nio.file.SimpleFileVisitor<Path>() {
                    @Override
                    public java.nio.file.FileVisitResult preVisitDirectory(
                            Path directory, java.nio.file.attribute.BasicFileAttributes attrs) throws IOException {
                        if (attrs.isSymbolicLink()) return java.nio.file.FileVisitResult.SKIP_SUBTREE;
                        java.nio.file.Files.createDirectories(exportSnapshot.resolve(instance.relativize(directory)));
                        return java.nio.file.FileVisitResult.CONTINUE;
                    }

                    @Override
                    public java.nio.file.FileVisitResult visitFile(
                            Path file, java.nio.file.attribute.BasicFileAttributes attrs) throws IOException {
                        if (attrs.isRegularFile() && !attrs.isSymbolicLink()) {
                            Path destination = exportSnapshot.resolve(instance.relativize(file));
                            java.nio.file.Files.createDirectories(destination.getParent());
                            java.nio.file.Files.copy(file, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        }
                        return java.nio.file.FileVisitResult.CONTINUE;
                    }
                });

                // A game-data folder alone is not a runnable installation. Include the
                // selected vanilla version metadata and client JAR so Android can list it.
                Path versionSource = root.resolve("versions").resolve(config.minecraftVersion);
                Path versionJson = versionSource.resolve(config.minecraftVersion + ".json");
                Path versionJar = versionSource.resolve(config.minecraftVersion + ".jar");
                if (!java.nio.file.Files.isRegularFile(versionJson) || !java.nio.file.Files.isRegularFile(versionJar)) {
                    throw new IOException("Os arquivos da versão " + config.minecraftVersion
                            + " não estão completos. Inicie o jogo uma vez e tente exportar novamente.");
                }
                Path versionTarget = snapshot.resolve("versions").resolve(config.minecraftVersion);
                java.nio.file.Files.createDirectories(versionTarget);
                java.nio.file.Files.copy(versionJson, versionTarget.resolve(versionJson.getFileName()),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                java.nio.file.Files.copy(versionJar, versionTarget.resolve(versionJar.getFileName()),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);

                PortableInstancePackage.InstanceInfo info = new PortableInstancePackage.InstanceInfo(
                        "default-" + config.minecraftVersion.replace('.', '-'),
                        "Minecraft " + config.minecraftVersion, config.minecraftVersion,
                        "vanilla", null, "lunarhavenx-pc");
                try (FileOutputStream stream = new FileOutputStream(output)) {
                    PortableInstancePackage.exportPackage(snapshot, info, stream);
                }
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this,
                        "Pacote criado com sucesso:\\n" + output.getAbsolutePath(),
                        "Exportação concluída", JOptionPane.INFORMATION_MESSAGE));
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this,
                        "Não foi possível exportar: " + ex.getMessage(),
                        "Falha na exportação", JOptionPane.ERROR_MESSAGE));
            } finally {
                if (snapshot != null) {
                    try (java.util.stream.Stream<Path> paths = java.nio.file.Files.walk(snapshot)) {
                        paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                            try { java.nio.file.Files.deleteIfExists(path); } catch (IOException ignored) {}
                        });
                    } catch (IOException ignored) {}
                }
            }
        }, "lhxpack-export").start();
    }

    private void build() {
        JLabel title = label("LUNARHAVENX", 34, true);
        title.setForeground(Color.WHITE);
        title.setBounds(52, 22, 400, 44);
        add(title);
        JLabel sub = label("C L I E N T   ·   Launcher 1.0.0", 13, false);
        sub.setForeground(CYAN);
        sub.setBounds(54, 64, 400, 20);
        add(sub);

        add(sectionTitle("CONTA", 118));
        accountLabel.setBounds(52, 142, 300, 22);
        add(accountLabel);
        loginButton.setBounds(52, 170, 300, 38);
        loginButton.addActionListener(e -> onLoginButton());
        add(loginButton);

        add(sectionTitle("VERSÃO DO MINECRAFT", 232));
        versionBox.setBounds(52, 256, 300, 30);
        versionBox.setSelectedItem(config.minecraftVersion);
        versionBox.addActionListener(e -> {
            Object selected = versionBox.getSelectedItem();
            if (selected != null) {
                config.minecraftVersion = selected.toString();
                try { config.save(); } catch (IOException ex) { log("Não foi possível salvar a versão selecionada: " + ex.getMessage()); }
            }
        });
        add(versionBox);

        add(sectionTitle("PERFIL DE DESEMPENHO", 298));
        profileBox.setBounds(52, 320, 300, 30);
        profileBox.setSelectedIndex("LOW_MEMORY".equals(config.performanceProfile) ? 1 : ("COMPATIBILITY".equals(config.performanceProfile) ? 2 : 0));
        profileBox.addActionListener(e -> {
            config.performanceProfile = profileBox.getSelectedIndex() == 1 ? "LOW_MEMORY" : (profileBox.getSelectedIndex() == 2 ? "COMPATIBILITY" : "BALANCED");
            if ("LOW_MEMORY".equals(config.performanceProfile)) ramSlider.setValue(Math.min(ramSlider.getValue(), 4));
            if ("COMPATIBILITY".equals(config.performanceProfile)) ramSlider.setValue(Math.min(ramSlider.getValue(), 6));
            updateRamLabel();
        });
        add(profileBox);

        add(sectionTitle("MEMÓRIA (RAM)", 360));
        ramSlider.setBounds(48, 384, 308, 34);
        ramSlider.setOpaque(false);
        ramSlider.addChangeListener(e -> updateRamLabel());
        add(ramSlider);
        ramLabel.setBounds(52, 416, 300, 20);
        add(ramLabel);
        updateRamLabel();

        playButton.setBounds(52, 452, 300, 60);
        playButton.addActionListener(e -> onPlay());
        add(playButton);

        bar.setBounds(52, 526, 300, 14);
        bar.setForeground(CYAN);
        bar.setBackground(new Color(20, 28, 60));
        bar.setBorderPainted(false);
        add(bar);
        status.setBounds(52, 546, 300, 20);
        add(status);

        log.setEditable(false);
        log.setLineWrap(true);
        log.setForeground(new Color(190, 215, 255));
        log.setBackground(new Color(5, 8, 24, 215));
        log.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JScrollPane sp = new JScrollPane(log);
        sp.setBounds(400, 470, 650, 170);
        sp.setBorder(BorderFactory.createLineBorder(new Color(46, 197, 255, 120)));
        add(sp);
    }

    private void loadReleaseCatalog() {
        versionBox.setEnabled(false);
        new Thread(() -> {
            try {
                java.util.List<String> releases = VersionManager.supportedVersions();
                SwingUtilities.invokeLater(() -> {
                    DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>();
                    for (String release : releases) model.addElement(release);
                    versionBox.setModel(model);
                    versionBox.setSelectedItem(config.minecraftVersion);
                    if (versionBox.getSelectedIndex() < 0) versionBox.setSelectedItem("1.8.9");
                    versionBox.setEnabled(true);
                    log("Catálogo oficial carregado: " + releases.size() + " releases e snapshots.");
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> {
                    versionBox.setEnabled(true);
                    log("Não foi possível atualizar o catálogo online; mantendo a versão selecionada. " + e.getMessage());
                });
            }
        }, "minecraft-release-catalog").start();
    }

    // ---------------------------------------------------------------- conta
    private MicrosoftAuth auth() { return new MicrosoftAuth(config.msClientId); }

    private void refreshAccountLabel() {
        if (account == null) {
            skinMenuItem.setEnabled(false);
            accountLabel.setText("Não conectado");
            loginButton.setText("ADICIONAR CONTA");
        } else {
            skinMenuItem.setEnabled(account.isLunarHavenX());
            String provider;
            if (account.isOffline()) {
                provider = "Offline";
            } else {
                String providerName = account.isElyBy() ? "Ely.by"
                        : (account.isLunarHavenX() ? "LunarHavenX" : "Microsoft");
                provider = store.supportsOnlinePersistence() ? providerName : providerName + " · sessão temporária";
            }
            accountLabel.setText("Jogador: " + account.name + " (" + provider + ")");
            loginButton.setText("TROCAR / SAIR DA CONTA");
        }
    }

    private void onLoginButton() {
        if (account != null) {
            try { store.delete(); } catch (IOException ignored) { }
            account = null;
            refreshAccountLabel();
            return;
        }
        String[] providers = {"Microsoft", "Offline (nome local)", "Ely.by", "Conta própria LunarHavenX"};
        String provider = (String) JOptionPane.showInputDialog(this,
                "Escolha como deseja entrar no LunarHavenX:",
                "Adicionar conta", JOptionPane.QUESTION_MESSAGE, null, providers, providers[0]);
        if (provider == null) return;
        if (provider.startsWith("Offline")) {
            String username = JOptionPane.showInputDialog(this, "Nome de jogador (3 a 16 caracteres):", "Conta offline", JOptionPane.QUESTION_MESSAGE);
            if (username == null) return;
            try {
                account = OfflineAuth.login(username);
                store.save(account);
                log("Sessão offline criada para " + account.name + ". Servidores online-mode não aceitam esse tipo de conta.");
                refreshAccountLabel();
            } catch (Exception e) {
                JOptionPane.showMessageDialog(this, e.getMessage(), "Conta offline", JOptionPane.WARNING_MESSAGE);
            }
            return;
        }
        if (provider.equals("Ely.by")) {
            startElyLogin();
            return;
        }
        if (provider.startsWith("Conta própria")) {
            startLunarHavenXLogin();
            return;
        }
        startMicrosoftLogin();
    }

    private void startLunarHavenXLogin() {
        Object[] actions = {"Entrar", "Criar conta", "Cancelar"};
        int action = JOptionPane.showOptionDialog(this, "O que deseja fazer com sua conta LunarHavenX?", "Conta LunarHavenX",
                JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, actions, actions[0]);
        if (action < 0 || action == 2) return;
        final boolean createAccount = action == 1;
        JTextField api = new JTextField(System.getenv().getOrDefault("LHX_API_ROOT", "http://localhost:8787/api/yggdrasil/"), 30);
        JTextField user = new JTextField(22);
        JTextField email = new JTextField(22);
        JPasswordField pass = new JPasswordField(22);
        java.util.List<Object> fieldList = new java.util.ArrayList<>();
        fieldList.add("Endereço da API de contas (HTTPS em produção):"); fieldList.add(api);
        fieldList.add("Nome de usuário:"); fieldList.add(user);
        if (createAccount) { fieldList.add("E-mail:"); fieldList.add(email); }
        fieldList.add("Senha (mínimo 12 caracteres):"); fieldList.add(pass);
        Object[] fields = fieldList.toArray();
        int result = JOptionPane.showConfirmDialog(this, fields, "Entrar com conta LunarHavenX", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) return;
        final char[] password = pass.getPassword();
        if (password.length == 0) {
            JOptionPane.showMessageDialog(this, "Informe sua senha.", "Conta LunarHavenX", JOptionPane.WARNING_MESSAGE);
            return;
        }
        loginButton.setEnabled(false);
        new Thread(() -> {
            try {
                LunarHavenXAuth service = new LunarHavenXAuth();
                if (createAccount) {
                    service.register(api.getText(), user.getText(), email.getText(), password);
                    log("Cadastro LunarHavenX concluído. Entrando na conta…");
                }
                Account acc = service.login(api.getText(), user.getText(), password);
                store.save(acc);
                account = acc;
                log("Login LunarHavenX concluído como " + acc.name + ". Provedor: " + acc.authServer);
            } catch (Exception e) {
                log("Login LunarHavenX falhou: " + e.getMessage());
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, e.getMessage(), "Conta LunarHavenX", JOptionPane.WARNING_MESSAGE));
            } finally {
                java.util.Arrays.fill(password, (char) 0);
                SwingUtilities.invokeLater(() -> {
                    loginButton.setEnabled(true);
                    refreshAccountLabel();
                });
            }
        }, "lunarhavenx-login").start();
    }


    private void uploadLunarHavenXSkin() {
        if (account == null || !account.isLunarHavenX()) {
            JOptionPane.showMessageDialog(this, "Entre em uma conta LunarHavenX para enviar sua skin.", "LunarHavenX Skin Manager", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Escolher skin do Minecraft");
        chooser.setFileFilter(new FileNameExtensionFilter("Skin Minecraft (PNG)", "png"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;

        java.io.File selected = chooser.getSelectedFile();
        try {
            long size = java.nio.file.Files.size(selected.toPath());
            if (size <= 0 || size > 1_000_000L || !selected.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".png")) {
                throw new IOException("Escolha um arquivo PNG de até 1 MB.");
            }
            byte[] png = java.nio.file.Files.readAllBytes(selected.toPath());
            if (png.length < 8 || (png[0] & 255) != 137 || png[1] != 80 || png[2] != 78 || png[3] != 71) {
                throw new IOException("O arquivo selecionado não é um PNG válido.");
            }
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
            if (image == null || !((image.getWidth() == 64 && image.getHeight() == 64)
                    || (image.getWidth() == 64 && image.getHeight() == 32))) {
                throw new IOException("A skin deve ter 64x64 ou 64x32 pixels.");
            }
            Image scaled = image.getScaledInstance(128, 128, Image.SCALE_REPLICATE);
            JLabel preview = new JLabel(new ImageIcon(scaled));
            preview.setText("Prévia da textura PNG");
            preview.setHorizontalTextPosition(SwingConstants.CENTER);
            preview.setVerticalTextPosition(SwingConstants.BOTTOM);
            int confirm = JOptionPane.showConfirmDialog(this, preview,
                    "Enviar skin para a conta " + account.name + "?", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (confirm != JOptionPane.OK_OPTION) return;

            skinMenuItem.setEnabled(false);
            loginButton.setEnabled(false);
            new Thread(() -> {
                try {
                    LunarHavenXAuth service = new LunarHavenXAuth();
                    if (!account.accessValid()) {
                        account = service.refresh(account);
                        store.save(account);
                    }
                    service.uploadSkin(account, png);
                    log("Skin PNG enviada para a conta LunarHavenX " + account.name + ".");
                    SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this,
                            "Skin enviada e vinculada à sua conta. Ela poderá ser aplicada em servidores com o plugin LunarHavenX e clients compatíveis.",
                            "LunarHavenX Skin Manager", JOptionPane.INFORMATION_MESSAGE));
                } catch (Exception e) {
                    log("Falha ao enviar skin LunarHavenX: " + e.getMessage());
                    SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, e.getMessage(),
                            "LunarHavenX Skin Manager", JOptionPane.WARNING_MESSAGE));
                } finally {
                    SwingUtilities.invokeLater(() -> {
                        loginButton.setEnabled(true);
                        refreshAccountLabel();
                    });
                }
            }, "lhx-skin-upload").start();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "LunarHavenX Skin Manager", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void startMicrosoftLogin() {
        if (!auth().isConfigured()) {
            String id = JOptionPane.showInputDialog(this,
                    "Informe o Application (client) ID do seu app Azure aprovado pela Mojang.\\n"
                            + "Veja docs/AUTENTICACAO.md. (Também pode usar a variável LHX_MS_CLIENT_ID.)",
                    "Application ID da Microsoft", JOptionPane.QUESTION_MESSAGE);
            if (id == null || id.trim().isEmpty()) return;
            config.msClientId = id.trim();
            try { config.save(); } catch (IOException e) { log("Não foi possível salvar a configuração: " + e.getMessage()); }
        }
        loginButton.setEnabled(false);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        new Thread(() -> {
            JDialog[] dlg = new JDialog[1];
            try {
                MicrosoftAuth a = auth();
                MicrosoftAuth.DeviceCode dc = a.requestDeviceCode();
                SwingUtilities.invokeLater(() -> dlg[0] = showCodeDialog(dc, cancelled));
                try { Desktop.getDesktop().browse(new URI(dc.verificationUri)); } catch (Exception ignored) { }
                Account acc = a.completeLogin(dc, cancelled::get);
                store.save(acc);
                account = acc;
                log("Login Microsoft concluído como " + acc.name);
            } catch (Exception e) {
                log("Login Microsoft falhou: " + e.getMessage());
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, e.getMessage(), "Login Microsoft", JOptionPane.WARNING_MESSAGE));
            } finally {
                SwingUtilities.invokeLater(() -> {
                    if (dlg[0] != null) dlg[0].dispose();
                    loginButton.setEnabled(true);
                    refreshAccountLabel();
                });
            }
        }, "ms-login").start();
    }

    private void startElyLogin() {
        JTextField user = new JTextField(22);
        JPasswordField pass = new JPasswordField(22);
        JTextField otp = new JTextField(8);
        Object[] fields = {
                "Usuário ou e-mail Ely.by:", user,
                "Senha (não será salva):", pass,
                "Código de autenticação em duas etapas (opcional):", otp
        };
        int result = JOptionPane.showConfirmDialog(this, fields, "Entrar com Ely.by", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) return;
        final char[] password = pass.getPassword();
        if (password.length == 0) {
            JOptionPane.showMessageDialog(this, "Informe sua senha Ely.by.", "Login Ely.by", JOptionPane.WARNING_MESSAGE);
            return;
        }
        loginButton.setEnabled(false);
        new Thread(() -> {
            try {
                Account acc = new ElyByAuth().login(user.getText(), password, otp.getText());
                store.save(acc);
                account = acc;
                log("Login Ely.by concluído como " + acc.name + ". A senha não foi armazenada.");
            } catch (Exception e) {
                log("Login Ely.by falhou: " + e.getMessage());
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, e.getMessage(), "Login Ely.by", JOptionPane.WARNING_MESSAGE));
            } finally {
                java.util.Arrays.fill(password, (char) 0);
                SwingUtilities.invokeLater(() -> {
                    loginButton.setEnabled(true);
                    refreshAccountLabel();
                });
            }
        }, "elyby-login").start();
    }

    private JDialog showCodeDialog(MicrosoftAuth.DeviceCode dc, AtomicBoolean cancelled) {
        JDialog d = new JDialog(this, "Entrar com Microsoft", false);
        JPanel p = new JPanel(new BorderLayout(10, 10));
        p.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
        JLabel code = new JLabel(dc.userCode, SwingConstants.CENTER);
        code.setFont(new Font(Font.MONOSPACED, Font.BOLD, 34));
        p.add(new JLabel("<html>Abra <b>" + dc.verificationUri + "</b> e digite este código:</html>"), BorderLayout.NORTH);
        p.add(code, BorderLayout.CENTER);
        JPanel b = new JPanel();
        JButton copy = new JButton("Copiar código");
        copy.addActionListener(e -> Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(dc.userCode), null));
        JButton cancel = new JButton("Cancelar");
        cancel.addActionListener(e -> { cancelled.set(true); d.dispose(); });
        b.add(copy);
        b.add(cancel);
        p.add(b, BorderLayout.SOUTH);
        d.setContentPane(p);
        d.pack();
        d.setLocationRelativeTo(this);
        d.setVisible(true);
        return d;
    }

    // ---------------------------------------------------------------- jogar
    private void onPlay() {
        if (account == null) {
            JOptionPane.showMessageDialog(this, "Adicione uma conta Microsoft, Ely.by, LunarHavenX ou Offline antes de jogar.", "Conta necessária", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        config.minecraftVersion = String.valueOf(versionBox.getSelectedItem());
        config.ramMb = ramSlider.getValue() * 512;
        config.performanceProfile = profileBox.getSelectedIndex() == 1 ? "LOW_MEMORY" : (profileBox.getSelectedIndex() == 2 ? "COMPATIBILITY" : "BALANCED");
        try { config.save(); } catch (IOException ignored) { }
        playButton.setEnabled(false);
        loadingDialog = new LoadingDialog(this, config.minecraftVersion);
        SwingUtilities.invokeLater(() -> loadingDialog.setVisible(true));
        new Thread(() -> {
            try {
                if (!account.accessValid()) {
                    setStatus("Renovando sessão…", -1);
                    account = account.isLunarHavenX() ? new LunarHavenXAuth().refresh(account) : auth().refresh(account);
                    store.save(account);
                }
                Process p = new LaunchService(root, config).prepareAndLaunch(account, this::setStatus, this::log);
                setStatus("Minecraft em execução.", 1.0);
                int code = p.waitFor();
                log("Minecraft encerrou com código " + code);
                setStatus(code == 0 ? "Pronto." : "O jogo terminou com erro (veja o log).", 0);
            } catch (Exception e) {
                log("ERRO: " + e.getMessage());
                setStatus("Falhou: " + e.getMessage(), 0);
            } finally {
                SwingUtilities.invokeLater(() -> {
                    playButton.setEnabled(true);
                    if (loadingDialog != null) { loadingDialog.dispose(); loadingDialog = null; }
                });
            }
        }, "launch").start();
    }

    // ---------------------------------------------------------------- util UI
    private void setStatus(String text, double fraction) {
        LoadingDialog current = loadingDialog;
        if (current != null) current.updateStatus(text, fraction);
        SwingUtilities.invokeLater(() -> {
            status.setText(text.length() > 46 ? text.substring(0, 45) + "…" : text);
            status.setToolTipText(text);
            bar.setIndeterminate(fraction < 0);
            if (fraction >= 0) bar.setValue((int) (fraction * 1000));
        });
    }

    private void log(String line) {
        SwingUtilities.invokeLater(() -> {
            log.append(line + "\n");
            if (log.getDocument().getLength() > 200_000) {
                try { log.getDocument().remove(0, 50_000); } catch (Exception ignored) { }
            }
            log.setCaretPosition(log.getDocument().getLength());
        });
    }

    private void updateRamLabel() {
        int mb = ramSlider.getValue() * 512;
        ramLabel.setText(String.format("%.1f GB alocados ao jogo", mb / 1024.0));
    }

    private static JLabel label(String t, int size, boolean bold) {
        JLabel l = new JLabel(t);
        l.setFont(new Font("Segoe UI", bold ? Font.BOLD : Font.PLAIN, size));
        l.setForeground(new Color(220, 232, 255));
        return l;
    }

    private static JLabel sectionTitle(String t, int y) {
        JLabel l = label(t, 11, true);
        l.setForeground(CYAN);
        l.setBounds(52, y, 300, 18);
        return l;
    }

    private static BufferedImage loadImage(String res) {
        try { return ImageIO.read(LauncherFrame.class.getResource(res)); } catch (Exception e) { return null; }
    }

    private final class Background extends JPanel {
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            int w = getWidth(), h = getHeight();
            g.setColor(new Color(5, 8, 24));
            g.fillRect(0, 0, w, h);
            if (bg != null) {
                double s = Math.max(w / (double) bg.getWidth(), h / (double) bg.getHeight());
                int iw = (int) (bg.getWidth() * s), ih = (int) (bg.getHeight() * s);
                g.drawImage(bg, (w - iw) / 2, (h - ih) / 2, iw, ih, null);
            }
            g.setPaint(new GradientPaint(0, 0, new Color(4, 6, 20, 170), 0, h, new Color(4, 6, 20, 90)));
            g.fillRect(0, 0, w, h);
            g.setColor(PANEL);
            g.fillRoundRect(28, 100, 344, 450, 24, 24);
            g.setColor(new Color(46, 197, 255, 110));
            g.drawRoundRect(28, 100, 344, 450, 24, 24);
            g.dispose();
        }
    }

    private static final class GlowButton extends JButton {
        private final boolean primary;
        GlowButton(String t, boolean primary) {
            super(t);
            this.primary = primary;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setForeground(Color.WHITE);
            setFont(new Font("Segoe UI", Font.BOLD, primary ? 24 : 13));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color a = isEnabled() ? (primary ? CYAN : new Color(30, 50, 110)) : new Color(60, 66, 90);
            Color b = isEnabled() ? (primary ? PURPLE : new Color(60, 40, 130)) : new Color(45, 50, 72);
            if (getModel().isRollover() && isEnabled()) { a = a.brighter(); b = b.brighter(); }
            g.setPaint(new GradientPaint(0, 0, a, getWidth(), getHeight(), b));
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
            g.dispose();
            super.paintComponent(g0);
        }
    }
}
