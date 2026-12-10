package com.dishvets.beadstudio.model;

/**
 * Pattern generation and BOM calculation parameters.
 */
public class PatternSettings {
    private int width = 28;
    private int height = 28;
    private int maxColors = 8;
    private int paletteId = 1;
    private boolean adaptiveDownscaling = true;
    private double deltaEMergeThreshold = 2.3;
    private double reservePercent = 15.0;
    private boolean despeckle = false;

    public PatternSettings() {
    }

    public PatternSettings(int width, int height, int maxColors, int paletteId,
                           boolean adaptiveDownscaling, double deltaEMergeThreshold,
                           double reservePercent, boolean despeckle) {
        this.width = width;
        this.height = height;
        this.maxColors = maxColors;
        this.paletteId = paletteId;
        this.adaptiveDownscaling = adaptiveDownscaling;
        this.deltaEMergeThreshold = deltaEMergeThreshold;
        this.reservePercent = reservePercent;
        this.despeckle = despeckle;
    }

    public int getWidth() { return width; }
    public void setWidth(int width) { this.width = width; }

    public int getHeight() { return height; }
    public void setHeight(int height) { this.height = height; }

    public int getMaxColors() { return maxColors; }
    public void setMaxColors(int maxColors) { this.maxColors = maxColors; }

    public int getPaletteId() { return paletteId; }
    public void setPaletteId(int paletteId) { this.paletteId = paletteId; }

    public boolean isAdaptiveDownscaling() { return adaptiveDownscaling; }
    public void setAdaptiveDownscaling(boolean adaptiveDownscaling) { this.adaptiveDownscaling = adaptiveDownscaling; }

    public double getDeltaEMergeThreshold() { return deltaEMergeThreshold; }
    public void setDeltaEMergeThreshold(double deltaEMergeThreshold) { this.deltaEMergeThreshold = deltaEMergeThreshold; }

    public double getReservePercent() { return reservePercent; }
    public void setReservePercent(double reservePercent) { this.reservePercent = reservePercent; }

    public boolean isDespeckle() { return despeckle; }
    public void setDespeckle(boolean despeckle) { this.despeckle = despeckle; }

    /**
     * Creates a deep copy of these pattern generation settings.
     *
     * @return cloned settings instance
     */
    public PatternSettings copy() {
        return new PatternSettings(width, height, maxColors, paletteId,
                adaptiveDownscaling, deltaEMergeThreshold, reservePercent, despeckle);
    }
}
