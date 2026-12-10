package com.dishvets.beadstudio.algorithm;

import com.dishvets.beadstudio.color.ColorMetrics;
import com.dishvets.beadstudio.color.LabColor;
import com.dishvets.beadstudio.model.BeadArticle;
import com.dishvets.beadstudio.model.BeadProject;
import com.dishvets.beadstudio.model.LegendEntry;
import com.dishvets.beadstudio.model.PatternSettings;
import com.dishvets.beadstudio.model.SymbolDef;

import java.awt.image.BufferedImage;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Generates a discrete bead embroidery pattern from a raster image in 3 stages:
 * 1) Content-adaptive downscaling in CIELAB space
 * 2) K-Means++ clustering + CIEDE2000 cluster merging and palette article matching
 * 3) Optional despeckling, symbol assignment, and BOM aggregation
 */
public final class PatternGeneratorService {

    /**
     * Callback notified during multi-stage pattern generation progress.
     */
    @FunctionalInterface
    public interface ProgressCallback {
        /**
         * Reports generation progress.
         *
         * @param fraction completion fraction in {@code [0.0, 1.0]}
         * @param stageMessage localized description of the active stage
         */
        void onProgress(double fraction, String stageMessage);
    }

    private final ContentAdaptiveDownscaler downscaler = new ContentAdaptiveDownscaler();

    /**
     * Converts a raster image into a quantized {@link BeadProject} mapped to catalog bead articles.
     *
     * @param sourceImage input raster image
     * @param settings pattern dimensions, quantization limits, and algorithm flags
     * @param palette candidate bead articles from the selected palette
     * @param symbols ordered chart symbol definitions
     * @param projectName display name assigned to the generated project
     * @param progress optional callback receiving stage progress updates
     * @return generated {@link BeadProject} with legend counts and grid matrix populated
     */
    public BeadProject generate(BufferedImage sourceImage,
                                PatternSettings settings,
                                List<BeadArticle> palette,
                                List<SymbolDef> symbols,
                                String projectName,
                                ProgressCallback progress) {
        if (sourceImage == null) {
            throw new IllegalArgumentException("Source image is required");
        }
        if (palette == null || palette.isEmpty()) {
            throw new IllegalArgumentException("Palette must contain at least one bead article");
        }

        int width = settings.getWidth();
        int height = settings.getHeight();
        int totalCells = width * height;

        report(progress, 0.10, "Етап 1/3: Масштабування у просторі CIELAB...");
        LabColor[][] labGrid = downscaler.downscale(sourceImage, width, height, settings.isAdaptiveDownscaling());

        report(progress, 0.35, "Етап 2/3: Кластеризація кольорів (K-Means++) та CIEDE2000...");
        LabColor[] flatCells = new LabColor[totalCells];
        for (int r = 0; r < height; r++) {
            System.arraycopy(labGrid[r], 0, flatCells, r * width, width);
        }

        int k = Math.max(1, Math.min(settings.getMaxColors(), Math.min(palette.size(), totalCells)));
        List<LabColor> centroids = kMeansPlusPlus(flatCells, k, 15, 42L);
        centroids = mergeCloseCentroids(centroids, settings.getDeltaEMergeThreshold());

        // Match each centroid to the closest bead article in the active palette using CIEDE2000,
        // deduplicating identical articles.
        Map<Integer, BeadArticle> uniqueMatched = new LinkedHashMap<>();
        for (LabColor centroid : centroids) {
            BeadArticle best = findNearestArticle(centroid, palette);
            uniqueMatched.putIfAbsent(best.id(), best);
        }
        List<BeadArticle> activeArticles = new ArrayList<>(uniqueMatched.values());

        report(progress, 0.70, "Етап 2/3: Зіставлення пікселів із артикулами бісеру...");
        int[][] rawArticleIdx = new int[height][width];
        double[][] cellDeltaE = new double[height][width];
        for (int r = 0; r < height; r++) {
            for (int c = 0; c < width; c++) {
                LabColor cellLab = labGrid[r][c];
                int bestIdx = 0;
                double bestDe = Double.MAX_VALUE;
                for (int i = 0; i < activeArticles.size(); i++) {
                    double de = ColorMetrics.ciede2000(cellLab, activeArticles.get(i).labColor());
                    if (de < bestDe) {
                        bestDe = de;
                        bestIdx = i;
                    }
                }
                rawArticleIdx[r][c] = bestIdx;
                cellDeltaE[r][c] = bestDe;
            }
        }

        if (settings.isDespeckle()) {
            report(progress, 0.82, "Етап 3/3: Фільтрація поодинокого шуму...");
            despeckleIsolatedCells(rawArticleIdx, height, width);
            for (int r = 0; r < height; r++) {
                for (int c = 0; c < width; c++) {
                    BeadArticle art = activeArticles.get(rawArticleIdx[r][c]);
                    cellDeltaE[r][c] = ColorMetrics.ciede2000(labGrid[r][c], art.labColor());
                }
            }
        }

        report(progress, 0.90, "Етап 3/3: Формування легенди та специфікації матеріалів (BOM)...");
        int[] counts = new int[activeArticles.size()];
        double[] deltaSums = new double[activeArticles.size()];
        double totalDeltaSum = 0.0;
        for (int r = 0; r < height; r++) {
            for (int c = 0; c < width; c++) {
                int idx = rawArticleIdx[r][c];
                counts[idx]++;
                deltaSums[idx] += cellDeltaE[r][c];
                totalDeltaSum += cellDeltaE[r][c];
            }
        }

        // Order used articles by descending count so primary colors get clean top symbols
        List<Integer> usedIndices = new ArrayList<>();
        for (int i = 0; i < activeArticles.size(); i++) {
            if (counts[i] > 0) {
                usedIndices.add(i);
            }
        }
        usedIndices.sort(Comparator.comparingInt((Integer i) -> counts[i]).reversed());

        List<LegendEntry> legend = new ArrayList<>();
        Map<Integer, Integer> oldToLegendId = new HashMap<>();
        for (int legId = 0; legId < usedIndices.size(); legId++) {
            int oldIdx = usedIndices.get(legId);
            oldToLegendId.put(oldIdx, legId);
            String sym = resolveSymbol(symbols, legId);
            double meanDe = deltaSums[oldIdx] / counts[oldIdx];
            legend.add(new LegendEntry(legId, sym, activeArticles.get(oldIdx), counts[oldIdx], meanDe));
        }

        int[][] finalMatrix = new int[height][width];
        for (int r = 0; r < height; r++) {
            for (int c = 0; c < width; c++) {
                finalMatrix[r][c] = oldToLegendId.get(rawArticleIdx[r][c]);
            }
        }

        BeadProject project = new BeadProject();
        project.setName(projectName != null && !projectName.isBlank() ? projectName : "Схема вишивки");
        project.setSettings(settings.copy());
        project.setLegend(legend);
        project.setGridMatrix(finalMatrix);
        project.setAvgDeltaE(totalCells > 0 ? totalDeltaSum / totalCells : 0.0);
        project.setUpdatedAt(Instant.now());

        report(progress, 1.0, "Схему успішно згенеровано");
        return project;
    }

    private static BeadArticle findNearestArticle(LabColor target, List<BeadArticle> palette) {
        BeadArticle best = palette.get(0);
        double bestDe = Double.MAX_VALUE;
        for (BeadArticle candidate : palette) {
            double de = ColorMetrics.ciede2000(target, candidate.labColor());
            if (de < bestDe) {
                bestDe = de;
                best = candidate;
            }
        }
        return best;
    }

    private static List<LabColor> kMeansPlusPlus(LabColor[] points, int k, int maxIterations, long seed) {
        Random rnd = new Random(seed);
        int n = points.length;
        List<LabColor> centroids = new ArrayList<>(k);

        // First centroid: pixel closest to median lightness or deterministic pick
        centroids.add(points[n / 2]);

        double[] minDistSq = new double[n];
        for (int i = 0; i < n; i++) {
            minDistSq[i] = ColorMetrics.deltaE76Squared(points[i], centroids.get(0));
        }

        while (centroids.size() < k) {
            double totalDist = 0.0;
            for (double d : minDistSq) {
                totalDist += d;
            }
            if (totalDist <= 1e-9) {
                break;
            }
            double threshold = rnd.nextDouble() * totalDist;
            double cumulative = 0.0;
            int chosen = n - 1;
            for (int i = 0; i < n; i++) {
                cumulative += minDistSq[i];
                if (cumulative >= threshold) {
                    chosen = i;
                    break;
                }
            }
            LabColor next = points[chosen];
            centroids.add(next);
            for (int i = 0; i < n; i++) {
                double d = ColorMetrics.deltaE76Squared(points[i], next);
                if (d < minDistSq[i]) {
                    minDistSq[i] = d;
                }
            }
        }

        int actualK = centroids.size();
        int[] assignments = new int[n];
        for (int iter = 0; iter < maxIterations; iter++) {
            boolean changed = false;
            double[] sumL = new double[actualK];
            double[] sumA = new double[actualK];
            double[] sumB = new double[actualK];
            int[] counts = new int[actualK];

            for (int i = 0; i < n; i++) {
                LabColor p = points[i];
                int bestCluster = 0;
                double bestD = Double.MAX_VALUE;
                for (int c = 0; c < actualK; c++) {
                    double d = ColorMetrics.deltaE76Squared(p, centroids.get(c));
                    if (d < bestD) {
                        bestD = d;
                        bestCluster = c;
                    }
                }
                if (assignments[i] != bestCluster) {
                    assignments[i] = bestCluster;
                    changed = true;
                }
                sumL[bestCluster] += p.l();
                sumA[bestCluster] += p.a();
                sumB[bestCluster] += p.b();
                counts[bestCluster]++;
            }

            for (int c = 0; c < actualK; c++) {
                if (counts[c] > 0) {
                    centroids.set(c, new LabColor(sumL[c] / counts[c], sumA[c] / counts[c], sumB[c] / counts[c]));
                }
            }
            if (!changed) {
                break;
            }
        }
        return centroids;
    }

    private static List<LabColor> mergeCloseCentroids(List<LabColor> centroids, double threshold) {
        if (threshold <= 0.0 || centroids.size() <= 1) {
            return centroids;
        }
        List<LabColor> merged = new ArrayList<>();
        for (LabColor candidate : centroids) {
            boolean close = false;
            for (LabColor existing : merged) {
                if (ColorMetrics.ciede2000(candidate, existing) < threshold) {
                    close = true;
                    break;
                }
            }
            if (!close) {
                merged.add(candidate);
            }
        }
        return merged;
    }

    private static void despeckleIsolatedCells(int[][] matrix, int h, int w) {
        int[][] copy = new int[h][w];
        for (int r = 0; r < h; r++) {
            System.arraycopy(matrix[r], 0, copy[r], 0, w);
        }
        int[] dr = {-1, 1, 0, 0};
        int[] dc = {0, 0, -1, 1};
        for (int r = 1; r < h - 1; r++) {
            for (int c = 1; c < w - 1; c++) {
                int self = copy[r][c];
                boolean anyMatch = false;
                Map<Integer, Integer> freq = new HashMap<>();
                for (int k = 0; k < 4; k++) {
                    int nb = copy[r + dr[k]][c + dc[k]];
                    if (nb == self) {
                        anyMatch = true;
                        break;
                    }
                    freq.merge(nb, 1, Integer::sum);
                }
                if (!anyMatch) {
                    int majority = freq.entrySet().stream()
                            .max(Map.Entry.comparingByValue())
                            .map(Map.Entry::getKey)
                            .orElse(self);
                    matrix[r][c] = majority;
                }
            }
        }
    }

    private static String resolveSymbol(List<SymbolDef> symbols, int index) {
        if (symbols != null && index < symbols.size()) {
            return symbols.get(index).character();
        }
        int alphaOffset = index - (symbols == null ? 0 : symbols.size());
        if (alphaOffset >= 0 && alphaOffset < 26) {
            return String.valueOf((char) ('A' + alphaOffset));
        }
        return "#" + (index + 1);
    }

    private static void report(ProgressCallback callback, double fraction, String message) {
        if (callback != null) {
            callback.onProgress(fraction, message);
        }
    }
}
