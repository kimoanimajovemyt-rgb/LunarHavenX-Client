package com.lunarhavenx.launcher.desktop;

import java.awt.*;
import javax.swing.*;

/** Tela de carregamento leve, temática por versão e sem imagens externas. */
final class LoadingDialog extends JDialog {
    private final JLabel message = new JLabel("Preparando o jogo…", SwingConstants.CENTER);
    private final JProgressBar progress = new JProgressBar();
    private final String version;

    LoadingDialog(JFrame owner, String version) {
        super(owner, "LunarHavenX — carregando Minecraft " + version, false);
        this.version = version;
        setUndecorated(true);
        setSize(520, 250);
        setLocationRelativeTo(owner);
        JPanel panel = new JPanel(new BorderLayout(12, 18)) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setPaint(new GradientPaint(0, 0, new Color(5, 12, 38), getWidth(), getHeight(), new Color(35, 10, 76)));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(new Color(80, 205, 255, 90));
                g2.drawRoundRect(1, 1, getWidth()-3, getHeight()-3, 22, 22);
                g2.dispose();
            }
        };
        panel.setBorder(BorderFactory.createEmptyBorder(28, 30, 24, 30));
        panel.setOpaque(false);
        JLabel brand = new JLabel("LUNARHAVENX", SwingConstants.CENTER);
        brand.setForeground(Color.WHITE);
        brand.setFont(new Font("Segoe UI", Font.BOLD, 29));
        JLabel selected = new JLabel("MINECRAFT " + version, SwingConstants.CENTER);
        selected.setForeground(accentFor(version));
        selected.setFont(new Font("Segoe UI", Font.BOLD, 15));
        message.setForeground(new Color(215, 230, 255));
        message.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        progress.setIndeterminate(true);
        progress.setForeground(accentFor(version));
        progress.setBackground(new Color(20, 28, 60));
        progress.setBorderPainted(false);
        JPanel center = new JPanel(new GridLayout(3, 1, 4, 4));
        center.setOpaque(false);
        center.add(brand); center.add(selected); center.add(message);
        panel.add(center, BorderLayout.CENTER);
        panel.add(progress, BorderLayout.SOUTH);
        setContentPane(panel);
    }

    void updateStatus(String text, double fraction) {
        SwingUtilities.invokeLater(() -> {
            message.setText(text == null || text.trim().isEmpty() ? "Preparando o jogo…" : text);
            progress.setIndeterminate(fraction < 0);
            if (fraction >= 0) progress.setValue((int)(fraction * 100));
        });
    }

    private static Color accentFor(String version) {
        try {
            String[] p = version.split("\\.");
            int major = Integer.parseInt(p[0]), minor = Integer.parseInt(p[1]);
            if (major == 1 && minor <= 12) return new Color(255, 190, 90);
            if (major == 1 && minor <= 17) return new Color(95, 230, 180);
        } catch (Exception ignored) { }
        return new Color(70, 205, 255);
    }
}