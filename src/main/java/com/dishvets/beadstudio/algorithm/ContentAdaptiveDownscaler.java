package com.dishvets.beadstudio.algorithm;

import com.dishvets.beadstudio.color.LabColor;

import java.awt.image.BufferedImage;

/**
 * Downscales a raster image to the target bead grid dimensions in CIELAB space.
 * When adaptive mode is enabled, local gradient saliency preserves sharp contours
 * and fine details rather than washing them out via uniform box averaging.
 */
public final class ContentAdaptiveDownscaler {

    /**
     * Downscales the given raster image to a CIELAB matrix of size {@code targetHeight x targetWidth}.
     *
     * @param image source raster image
     * @param targetWidth target grid width in beads
     * @param targetHeight target grid height in beads
     * @param adaptive {@code true} to apply Sobel saliency weighting for edge preservation;
     *                 {@code false} for uniform area averaging
     * @return 2D array {@code [row][col]} of downscaled CIELAB colors
     */
    public LabColor[][] downscale(BufferedImage image, int targetWidth, int targetHeight, boolean adaptive) {
        if (image == null) {
            throw new IllegalArgumentException("Source image must not be null");
        }
        if (targetWidth <= 0 || targetHeight <= 0) {
            throw new IllegalArgumentException("Target grid dimensions must be positive");
        }

        int srcW = image.getWidth();
        int srcH = image.getHeight();

        // Precompute source CIELAB + luminance grid once
        LabColor[][] srcLab = new LabColor[srcH][srcW];
        double[][] lum = new double[srcH][srcW];
        for (int y = 0; y < srcH; y++) {
            for (int x = 0; x < srcW; x++) {
                int argb = image.getRGB(x, y);
                int alpha = (argb >>> 24) & 0xFF;
                int rgb = compositeOverWhite(argb, alpha);
                LabColor lab = LabColor.fromRgb(rgb);
                srcLab[y][x] = lab;
                lum[y][x] = lab.l();
            }
        }

        double[][] saliency = adaptive ? computeSobelSaliency(lum, srcW, srcH) : null;
        LabColor[][] result = new LabColor[targetHeight][targetWidth];

        double scaleX = (double) srcW / targetWidth;
        double scaleY = (double) srcH / targetHeight;

        for (int ty = 0; ty < targetHeight; ty++) {
            int yStart = Math.max(0, (int) Math.floor(ty * scaleY));
            int yEnd = Math.min(srcH, Math.max(yStart + 1, (int) Math.ceil((ty + 1) * scaleY)));

            for (int tx = 0; tx < targetWidth; tx++) {
                int xStart = Math.max(0, (int) Math.floor(tx * scaleX));
                int xEnd = Math.min(srcW, Math.max(xStart + 1, (int) Math.ceil((tx + 1) * scaleX)));

                if (!adaptive) {
                    result[ty][tx] = uniformAverage(srcLab, xStart, xEnd, yStart, yEnd);
                } else {
                    result[ty][tx] = adaptiveWeightedAverage(srcLab, saliency, xStart, xEnd, yStart, yEnd);
                }
            }
        }
        return result;
    }

    private static LabColor uniformAverage(LabColor[][] srcLab, int x0, int x1, int y0, int y1) {
        double sumL = 0, sumA = 0, sumB = 0;
        int count = 0;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                LabColor c = srcLab[y][x];
                sumL += c.l();
                sumA += c.a();
                sumB += c.b();
                count++;
            }
        }
        return new LabColor(sumL / count, sumA / count, sumB / count);
    }

    private static LabColor adaptiveWeightedAverage(LabColor[][] srcLab, double[][] saliency,
                                                    int x0, int x1, int y0, int y1) {
        double sumL = 0, sumA = 0, sumB = 0, sumW = 0;
        double maxSal = 0;
        int peakX = x0, peakY = y0;

        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                double sal = saliency[y][x];
                if (sal > maxSal) {
                    maxSal = sal;
                    peakX = x;
                    peakY = y;
                }
                double w = 1.0 + 4.0 * sal;
                LabColor c = srcLab[y][x];
                sumL += c.l() * w;
                sumA += c.a() * w;
                sumB += c.b() * w;
                sumW += w;
            }
        }

        // If the cell straddles a very strong crisp edge, bias toward the salient edge pixel
        // so thin linework remains distinct.
        LabColor weighted = new LabColor(sumL / sumW, sumA / sumW, sumB / sumW);
        if (maxSal > 0.55) {
            LabColor peak = srcLab[peakY][peakX];
            double blend = 0.35;
            return new LabColor(
                    weighted.l() * (1 - blend) + peak.l() * blend,
                    weighted.a() * (1 - blend) + peak.a() * blend,
                    weighted.b() * (1 - blend) + peak.b() * blend
            );
        }
        return weighted;
    }

    private static double[][] computeSobelSaliency(double[][] lum, int w, int h) {
        double[][] grad = new double[h][w];
        double maxGrad = 1e-6;
        for (int y = 0; y < h; y++) {
            int ym = Math.max(0, y - 1);
            int yp = Math.min(h - 1, y + 1);
            for (int x = 0; x < w; x++) {
                int xm = Math.max(0, x - 1);
                int xp = Math.min(w - 1, x + 1);

                double gx = -lum[ym][xm] + lum[ym][xp]
                        - 2.0 * lum[y][xm] + 2.0 * lum[y][xp]
                        - lum[yp][xm] + lum[yp][xp];
                double gy = -lum[ym][xm] - 2.0 * lum[ym][x] - lum[ym][xp]
                        + lum[yp][xm] + 2.0 * lum[yp][x] + lum[yp][xp];
                double mag = Math.hypot(gx, gy);
                grad[y][x] = mag;
                if (mag > maxGrad) {
                    maxGrad = mag;
                }
            }
        }
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                grad[y][x] /= maxGrad;
            }
        }
        return grad;
    }

    private static int compositeOverWhite(int argb, int alpha) {
        if (alpha >= 255) {
            return argb & 0xFFFFFF;
        }
        double a = alpha / 255.0;
        int r = (int) Math.round(((argb >> 16) & 0xFF) * a + 255.0 * (1.0 - a));
        int g = (int) Math.round(((argb >> 8) & 0xFF) * a + 255.0 * (1.0 - a));
        int b = (int) Math.round((argb & 0xFF) * a + 255.0 * (1.0 - a));
        return ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
    }
}
