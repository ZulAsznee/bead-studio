package com.dishvets.beadstudio.persistence;

import com.dishvets.beadstudio.color.LabColor;
import com.dishvets.beadstudio.model.BeadArticle;
import com.dishvets.beadstudio.model.BeadPalette;
import com.dishvets.beadstudio.model.BeadProject;
import com.dishvets.beadstudio.model.LegendEntry;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Handles exporting pattern specifications (BOM CSV) and printable pattern sheets (PNG).
 */
public final class ExportService {

    /**
     * Exports the Bill of Materials (BOM) to a UTF-8 CSV file with BOM marker ({@code \uFEFF})
     * for clean Excel compatibility on Windows.
     *
     * @param targetFile destination CSV path
     * @param project pattern project whose active legend counts are exported
     * @param palette active bead palette used for bead weight calculation
     * @throws IOException if writing the CSV file fails
     */
    public void exportBomCsv(Path targetFile, BeadProject project, BeadPalette palette) throws IOException {
        double avgWeight = palette != null ? palette.avgBeadWeightGrams() : 0.011;
        double reservePct = project.getSettings().getReservePercent();

        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF');
        sb.append("Символ;Артикул;Назва;Колір_HEX;Кількість_бісерин;Вага_з_запасом_г\n");

        for (LegendEntry entry : project.getLegend()) {
            if (entry.getCount() <= 0) {
                continue;
            }
            BeadArticle art = entry.getArticle();
            double weight = entry.weightWithReserve(avgWeight, reservePct);
            sb.append(escapeCsv(entry.getSymbol())).append(';')
                    .append(escapeCsv(art.code())).append(';')
                    .append(escapeCsv(art.name())).append(';')
                    .append(escapeCsv(art.hexColor())).append(';')
                    .append(entry.getCount()).append(';')
                    .append(String.format(Locale.US, "%.2f", weight))
                    .append('\n');
        }

        if (targetFile.getParent() != null) {
            Files.createDirectories(targetFile.getParent());
        }
        Files.writeString(targetFile, sb.toString(), StandardCharsets.UTF_8);
    }

    /**
     * Renders and writes a printable PNG pattern sheet containing the coordinate grid, symbols,
     * and the color/article legend key.
     *
     * @param targetFile destination PNG file path
     * @param project pattern project to render
     * @param palette active palette used for metadata and weight calculation
     * @param showGrid whether to draw 1x1 and 10x10 grid lines
     * @param showSymbols whether to draw bead symbols inside cells
     * @throws IOException if writing the PNG file fails
     */
    public void exportPatternPng(Path targetFile, BeadProject project, BeadPalette palette,
                                 boolean showGrid, boolean showSymbols) throws IOException {
        BufferedImage sheet = renderPatternSheet(project, palette, showGrid, showSymbols);
        if (targetFile.getParent() != null) {
            Files.createDirectories(targetFile.getParent());
        }
        ImageIO.write(sheet, "png", targetFile.toFile());
    }

    /**
     * Renders a full printable pattern sheet image containing header summary, coordinate grid,
     * symbols, and Bill of Materials legend.
     *
     * @param project pattern project to render
     * @param palette active palette used for metadata and weight calculation
     * @param showGrid whether to draw grid lines
     * @param showSymbols whether to draw symbols inside each bead cell
     * @return rendered pattern sheet image
     */
    public BufferedImage renderPatternSheet(BeadProject project, BeadPalette palette,
                                            boolean showGrid, boolean showSymbols) {
        int gridW = project.getGridWidth();
        int gridH = project.getGridHeight();
        int cellSize = Math.max(16, Math.min(28, 900 / Math.max(1, Math.max(gridW, gridH))));
        int margin = 36;
        int ruler = 28;
        int headerH = 52;

        List<LegendEntry> usedLegend = project.getLegend().stream()
                .filter(e -> e.getCount() > 0)
                .toList();

        int chartW = ruler + gridW * cellSize;
        int chartH = ruler + gridH * cellSize;
        int legendRowH = 24;
        int legendH = 44 + usedLegend.size() * legendRowH + 24;

        int imgW = Math.max(640, chartW + margin * 2);
        int imgH = margin + headerH + chartH + 24 + legendH + margin;

        BufferedImage img = new BufferedImage(imgW, imgH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        g.setColor(Color.WHITE);
        g.fillRect(0, 0, imgW, imgH);

        // Header
        g.setColor(new Color(15, 23, 42));
        g.setFont(new Font("SansSerif", Font.BOLD, 18));
        g.drawString("BeadScheme Studio — " + project.getName(), margin, margin + 20);

        g.setColor(new Color(71, 85, 105));
        g.setFont(new Font("SansSerif", Font.PLAIN, 12));
        String paletteName = palette != null ? palette.displayName() : "Палітра";
        int totalBeads = usedLegend.stream().mapToInt(LegendEntry::getCount).sum();
        g.drawString(String.format("Розмір: %d × %d | Бісеру: %d шт. | Палітра: %s | ΔE00 сер.: %.2f",
                gridW, gridH, totalBeads, paletteName, project.getAvgDeltaE()), margin, margin + 40);

        int chartX = margin;
        int chartY = margin + headerH;
        Map<Integer, LegendEntry> legendMap = project.legendMap();
        int[][] matrix = project.getGridMatrix();

        // Rulers
        g.setFont(new Font("SansSerif", Font.PLAIN, 10));
        g.setColor(new Color(100, 116, 139));
        for (int c = 0; c < gridW; c++) {
            if ((c + 1) % 5 == 0 || c == 0) {
                String lbl = String.valueOf(c + 1);
                FontMetrics fm = g.getFontMetrics();
                int tx = chartX + ruler + c * cellSize + (cellSize - fm.stringWidth(lbl)) / 2;
                g.drawString(lbl, tx, chartY + ruler - 8);
            }
        }
        for (int r = 0; r < gridH; r++) {
            if ((r + 1) % 5 == 0 || r == 0) {
                String lbl = String.valueOf(r + 1);
                FontMetrics fm = g.getFontMetrics();
                int ty = chartY + ruler + r * cellSize + (cellSize + fm.getAscent()) / 2 - 2;
                g.drawString(lbl, chartX + ruler - fm.stringWidth(lbl) - 6, ty);
            }
        }

        // Cells & symbols
        Font symbolFont = new Font("SansSerif", Font.BOLD, Math.max(9, (int) (cellSize * 0.56)));
        for (int r = 0; r < gridH; r++) {
            for (int c = 0; c < gridW; c++) {
                LegendEntry entry = legendMap.get(matrix[r][c]);
                if (entry == null) {
                    continue;
                }
                int rgb = LabColor.parseHexRgb(entry.getArticle().hexColor());
                int x = chartX + ruler + c * cellSize;
                int y = chartY + ruler + r * cellSize;

                g.setColor(new Color(rgb));
                g.fillRect(x, y, cellSize, cellSize);

                if (showSymbols) {
                    g.setColor(entry.getArticle().textDark() ? new Color(15, 23, 42) : Color.WHITE);
                    g.setFont(symbolFont);
                    FontMetrics fm = g.getFontMetrics();
                    String sym = entry.getSymbol();
                    int sx = x + (cellSize - fm.stringWidth(sym)) / 2;
                    int sy = y + (cellSize + fm.getAscent() - fm.getDescent()) / 2;
                    g.drawString(sym, sx, sy);
                }
            }
        }

        // Grid 10x10
        if (showGrid) {
            for (int c = 0; c <= gridW; c++) {
                int x = chartX + ruler + c * cellSize;
                g.setColor(c % 10 == 0 ? new Color(30, 41, 59) : new Color(203, 213, 225));
                g.setStroke(new BasicStroke(c % 10 == 0 ? 1.5f : 0.75f));
                g.drawLine(x, chartY + ruler, x, chartY + ruler + gridH * cellSize);
            }
            for (int r = 0; r <= gridH; r++) {
                int y = chartY + ruler + r * cellSize;
                g.setColor(r % 10 == 0 ? new Color(30, 41, 59) : new Color(203, 213, 225));
                g.setStroke(new BasicStroke(r % 10 == 0 ? 1.5f : 0.75f));
                g.drawLine(chartX + ruler, y, chartX + ruler + gridW * cellSize, y);
            }
        }

        // Legend table at bottom
        int ly = chartY + chartH + 28;
        g.setColor(new Color(15, 23, 42));
        g.setFont(new Font("SansSerif", Font.BOLD, 14));
        g.drawString("Ключ символів та специфікація матеріалів (BOM)", margin, ly);
        ly += 18;

        double avgWeight = palette != null ? palette.avgBeadWeightGrams() : 0.011;
        double reservePct = project.getSettings().getReservePercent();

        g.setFont(new Font("SansSerif", Font.PLAIN, 12));
        for (LegendEntry entry : usedLegend) {
            BeadArticle art = entry.getArticle();
            int rgb = LabColor.parseHexRgb(art.hexColor());

            g.setColor(new Color(rgb));
            g.fillRect(margin, ly, 16, 16);
            g.setColor(new Color(100, 116, 139));
            g.setStroke(new BasicStroke(1f));
            g.drawRect(margin, ly, 16, 16);

            g.setColor(new Color(15, 23, 42));
            double weight = entry.weightWithReserve(avgWeight, reservePct);
            String line = String.format(Locale.US, "%s   |   %s — %s   |   %d шт. (%.1f г)",
                    entry.getSymbol(), art.code(), art.name(), entry.getCount(), weight);
            g.drawString(line, margin + 26, ly + 13);
            ly += legendRowH;
        }

        g.dispose();
        return img;
    }

    private static String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(";") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
