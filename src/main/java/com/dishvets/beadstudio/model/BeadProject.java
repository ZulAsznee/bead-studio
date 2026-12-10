package com.dishvets.beadstudio.model;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Root project model persisted inside `.beadproj` ZIP archives as `project.json`.
 */
public class BeadProject {
    private int formatVersion = 1;
    private String name = "Новий проєкт";
    private PatternSettings settings = new PatternSettings();
    private List<LegendEntry> legend = new ArrayList<>();
    private int[][] gridMatrix = new int[0][0];
    private double avgDeltaE;
    private Instant createdAt = Instant.now();
    private Instant updatedAt = Instant.now();

    public BeadProject() {
    }

    public int getFormatVersion() { return formatVersion; }
    public void setFormatVersion(int formatVersion) { this.formatVersion = formatVersion; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public PatternSettings getSettings() { return settings; }
    public void setSettings(PatternSettings settings) { this.settings = settings; }

    public List<LegendEntry> getLegend() { return legend; }
    public void setLegend(List<LegendEntry> legend) { this.legend = legend; }

    public int[][] getGridMatrix() { return gridMatrix; }
    public void setGridMatrix(int[][] gridMatrix) { this.gridMatrix = gridMatrix; }

    public double getAvgDeltaE() { return avgDeltaE; }
    public void setAvgDeltaE(double avgDeltaE) { this.avgDeltaE = avgDeltaE; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    /**
     * Returns the number of bead rows in {@code gridMatrix}.
     *
     * @return grid height in beads
     */
    @JsonIgnore
    public int getGridHeight() {
        return gridMatrix == null ? 0 : gridMatrix.length;
    }

    /**
     * Returns the number of bead columns in {@code gridMatrix}.
     *
     * @return grid width in beads
     */
    @JsonIgnore
    public int getGridWidth() {
        return (gridMatrix == null || gridMatrix.length == 0) ? 0 : gridMatrix[0].length;
    }

    /**
     * Builds a lookup map from legend ID to {@link LegendEntry}.
     *
     * @return map keyed by {@link LegendEntry#getId()}
     */
    @JsonIgnore
    public Map<Integer, LegendEntry> legendMap() {
        Map<Integer, LegendEntry> map = new HashMap<>();
        for (LegendEntry entry : legend) {
            map.put(entry.getId(), entry);
        }
        return map;
    }

    /**
     * Recalculates bead counts for every legend entry directly from `gridMatrix`.
     */
    public void recalculateCounts() {
        Map<Integer, LegendEntry> byId = legendMap();
        for (LegendEntry entry : legend) {
            entry.setCount(0);
        }
        if (gridMatrix == null) {
            return;
        }
        for (int[] row : gridMatrix) {
            for (int cellId : row) {
                LegendEntry entry = byId.get(cellId);
                if (entry != null) {
                    entry.setCount(entry.getCount() + 1);
                }
            }
        }
        this.updatedAt = Instant.now();
    }

    /**
     * Resizes the matrix to new dimensions, preserving existing top-left cells and filling new cells
     * with the first legend ID (or 0).
     *
     * @param newWidth target width in beads
     * @param newHeight target height in beads
     */
    public void resizeGrid(int newWidth, int newHeight) {
        int defaultId = legend.isEmpty() ? 0 : legend.get(0).getId();
        int[][] next = new int[newHeight][newWidth];
        int oldH = getGridHeight();
        int oldW = getGridWidth();
        for (int r = 0; r < newHeight; r++) {
            for (int c = 0; c < newWidth; c++) {
                next[r][c] = (r < oldH && c < oldW) ? gridMatrix[r][c] : defaultId;
            }
        }
        this.gridMatrix = next;
        this.settings.setWidth(newWidth);
        this.settings.setHeight(newHeight);
        recalculateCounts();
    }
}
