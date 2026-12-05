package com.lunarhavenx.launcher.desktop;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

/** Arte original do LunarHavenX: lua, infinito e paisagem cósmica. */
final class BrandArtwork {
    private BrandArtwork() { }

    static BufferedImage createIcon() {
        int n = 256;
        BufferedImage image = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, new Color(4, 10, 38), n, n, new Color(30, 8, 68)));
        g.fillRoundRect(0, 0, n, n, 52, 52);
        g.setColor(new Color(35, 164, 255, 70));
        for (int i = 0; i < 42; i++) {
            int x = (i * 73 + 19) % n, y = (i * 47 + 11) % n;
            g.fillOval(x, y, i % 4 == 0 ? 3 : 2, i % 4 == 0 ? 3 : 2);
        }
        g.setStroke(new BasicStroke(14, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setPaint(new GradientPaint(25, 30, Color.WHITE, 225, 220, new Color(40, 110, 255)));
        g.draw(new Arc2D.Double(30, 24, 196, 196, 55, 290, Arc2D.OPEN));
        g.setColor(new Color(8, 13, 42));
        g.fillOval(98, 25, 110, 120);
        g.setStroke(new BasicStroke(12, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setPaint(new GradientPaint(45, 120, new Color(0, 220, 255), 215, 145, new Color(190, 70, 255)));
        Path2D loop = new Path2D.Double();
        loop.moveTo(42, 135);
        loop.curveTo(73, 80, 104, 80, 128, 128);
        loop.curveTo(153, 178, 185, 178, 214, 125);
        loop.curveTo(184, 73, 153, 76, 128, 128);
        loop.curveTo(103, 180, 72, 181, 42, 135);
        g.draw(loop);
        g.dispose();
        return image;
    }

    static BufferedImage createBanner(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setPaint(new GradientPaint(0, 0, new Color(2, 7, 28), width, height, new Color(25, 7, 65)));
        g.fillRect(0, 0, width, height);
        for (int i = 0; i < 240; i++) {
            int x = (i * 97 + 17) % width, y = (i * 53 + 29) % height;
            g.setColor(new Color(90, 180, 255, 100 + (i % 5) * 25));
            int d = i % 11 == 0 ? 3 : 1;
            g.fillOval(x, y, d, d);
        }
        int moon = Math.min(width, height) / 2;
        g.setPaint(new GradientPaint(width * .12f, height * .15f, Color.WHITE, width * .5f, height * .75f, new Color(32, 116, 255)));
        g.fillOval(width / 16, height / 12, moon, moon);
        g.setColor(new Color(5, 10, 36));
        g.fillOval(width / 5, height / 14, moon, moon);
        g.setPaint(new GradientPaint(0, height * .7f, new Color(0, 200, 255, 0), 0, height, new Color(0, 30, 95, 230)));
        g.fillRect(0, (int)(height * .65), width, height / 3);
        g.setColor(new Color(8, 12, 40));
        Polygon hills = new Polygon();
        hills.addPoint(0, height); hills.addPoint(0, (int)(height*.78));
        hills.addPoint(width/7, (int)(height*.68)); hills.addPoint(width/4, (int)(height*.84));
        hills.addPoint(width/2, (int)(height*.7)); hills.addPoint(width*3/4, (int)(height*.82));
        hills.addPoint(width, (int)(height*.66)); hills.addPoint(width, height);
        g.fillPolygon(hills);
        g.setStroke(new BasicStroke(Math.max(5, height / 55), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setPaint(new GradientPaint(width*.30f, height*.43f, new Color(0, 220, 255), width*.68f, height*.58f, new Color(190, 65, 255)));
        Path2D infinity = new Path2D.Double();
        infinity.moveTo(width*.28, height*.55);
        infinity.curveTo(width*.37, height*.32, width*.44, height*.32, width*.50, height*.53);
        infinity.curveTo(width*.57, height*.75, width*.66, height*.75, width*.74, height*.52);
        infinity.curveTo(width*.66, height*.30, width*.57, height*.31, width*.50, height*.53);
        infinity.curveTo(width*.43, height*.75, width*.36, height*.75, width*.28, height*.55);
        g.draw(infinity);
        g.setFont(new Font("Segoe UI", Font.BOLD, Math.max(30, height/10)));
        g.setColor(Color.WHITE);
        g.drawString("LUNARHAVENX", (int)(width*.08), (int)(height*.91));
        g.setFont(new Font("Segoe UI", Font.PLAIN, Math.max(14, height/25)));
        g.setColor(new Color(95, 205, 255));
        g.drawString("CLIENT  •  MINECRAFT VERSION HUB", (int)(width*.085), (int)(height*.97));
        g.dispose();
        return image;
    }
}