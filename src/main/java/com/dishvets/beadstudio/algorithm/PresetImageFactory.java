package com.dishvets.beadstudio.algorithm;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

/**
 * Generates high-resolution sample raster images for the 3 built-in demo presets
 * so users can immediately test pattern generation and side-by-side comparison.
 */
public final class PresetImageFactory {

    public enum PresetType {
        FLORAL("Квіткова розетка (28 × 28)", 28, 28),
        ORNAMENT("Український геометричний орнамент (30 × 24)", 30, 24),
        HEART("Мініатюра «Серце» (24 × 22)", 24, 22);

        private final String label;
        private final int defaultWidth;
        private final int defaultHeight;

        PresetType(String label, int defaultWidth, int defaultHeight) {
            this.label = label;
            this.defaultWidth = defaultWidth;
            this.defaultHeight = defaultHeight;
        }

        /**
         * Returns the localized preset display label.
         *
         * @return display label
         */
        public String getLabel() { return label; }

        /**
         * Returns the default bead grid width recommended for this preset.
         *
         * @return default width in beads
         */
        public int getDefaultWidth() { return defaultWidth; }

        /**
         * Returns the default bead grid height recommended for this preset.
         *
         * @return default height in beads
         */
        public int getDefaultHeight() { return defaultHeight; }

        /**
         * Returns {@link #getLabel()} for display inside UI combo boxes.
         *
         * @return display label
         */
        @Override
        public String toString() { return label; }
    }

    private PresetImageFactory() {
    }

    /**
     * Renders a sample high-resolution raster image for the given built-in preset.
     *
     * @param preset selected preset type
     * @return rendered {@link BufferedImage}
     */
    public static BufferedImage createPresetImage(PresetType preset) {
        return switch (preset) {
            case FLORAL -> renderFloralRosette();
            case ORNAMENT -> renderUkrainianOrnament();
            case HEART -> renderHeartMiniature();
        };
    }

    private static BufferedImage renderFloralRosette() {
        int size = 280;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = prepareGraphics(img);

        g.setColor(new Color(248, 250, 252)); // Pearl white background
        g.fillRect(0, 0, size, size);

        // Warm beige border
        g.setColor(new Color(214, 184, 150));
        g.setStroke(new BasicStroke(20f));
        g.drawRect(10, 10, size - 20, size - 20);

        double cx = size / 2.0;
        double cy = size / 2.0;

        // Emerald leaves on diagonals
        g.setColor(new Color(21, 128, 61));
        for (int i = 0; i < 4; i++) {
            double angle = Math.PI / 4.0 + i * Math.PI / 2.0;
            int lx = (int) Math.round(cx + Math.cos(angle) * 86);
            int ly = (int) Math.round(cy + Math.sin(angle) * 86);
            g.fillOval(lx - 26, ly - 26, 52, 52);
        }

        // 8 ruby/burgundy petals
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4.0;
            int px = (int) Math.round(cx + Math.cos(angle) * 58);
            int py = (int) Math.round(cy + Math.sin(angle) * 58);
            g.setColor(i % 2 == 0 ? new Color(220, 38, 38) : new Color(136, 19, 55));
            g.fillOval(px - 32, py - 32, 64, 64);
        }

        // Sunny yellow center
        g.setColor(new Color(250, 204, 21));
        g.fillOval((int) cx - 32, (int) cy - 32, 64, 64);

        g.dispose();
        return img;
    }

    private static BufferedImage renderUkrainianOrnament() {
        int w = 300;
        int h = 240;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = prepareGraphics(img);

        g.setColor(new Color(248, 250, 252));
        g.fillRect(0, 0, w, h);

        // Top and bottom ornamental bands
        g.setColor(new Color(220, 38, 38));
        g.fillRect(0, 10, w, 12);
        g.fillRect(0, h - 22, w, 12);
        g.setColor(new Color(30, 41, 59));
        g.fillRect(0, 24, w, 8);
        g.fillRect(0, h - 32, w, 8);

        // Three repeating eight-pointed diamond stars
        for (int i = 0; i < 3; i++) {
            int cx = 50 + i * 100;
            int cy = h / 2;
            drawDiamond(g, cx, cy, 46, new Color(136, 19, 55));
            drawDiamond(g, cx, cy, 34, new Color(220, 38, 38));
            drawDiamond(g, cx, cy, 18, new Color(250, 204, 21));
        }

        g.dispose();
        return img;
    }

    private static void drawDiamond(Graphics2D g, int cx, int cy, int r, Color color) {
        Path2D path = new Path2D.Double();
        path.moveTo(cx, cy - r);
        path.lineTo(cx + r, cy);
        path.lineTo(cx, cy + r);
        path.lineTo(cx - r, cy);
        path.closePath();
        g.setColor(color);
        g.fill(path);
    }

    private static BufferedImage renderHeartMiniature() {
        int w = 240;
        int h = 220;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = prepareGraphics(img);

        g.setColor(new Color(248, 250, 252));
        g.fillRect(0, 0, w, h);

        g.setColor(new Color(21, 128, 61));
        g.setStroke(new BasicStroke(16f));
        g.drawRect(8, 8, w - 16, h - 16);

        Path2D heart = new Path2D.Double();
        double cx = w / 2.0;
        double cy = h / 2.0 + 10;
        boolean first = true;
        for (double t = 0; t <= Math.PI * 2 + 0.05; t += 0.05) {
            double x = 16 * Math.pow(Math.sin(t), 3);
            double y = -(13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t));
            double px = cx + x * 4.2;
            double py = cy + y * 4.2;
            if (first) {
                heart.moveTo(px, py);
                first = false;
            } else {
                heart.lineTo(px, py);
            }
        }
        heart.closePath();

        g.setColor(new Color(220, 38, 38));
        g.fill(heart);
        g.setColor(new Color(136, 19, 55));
        g.setStroke(new BasicStroke(10f));
        g.draw(heart);

        g.dispose();
        return img;
    }

    private static Graphics2D prepareGraphics(BufferedImage img) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        return g;
    }
}
