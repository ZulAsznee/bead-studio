package com.dishvets.beadstudio.model;

/**
 * Single row in the generated pattern legend and Bill of Materials (BOM).
 */
public class LegendEntry {
    private int id;
    private String symbol;
    private BeadArticle article;
    private int count;
    private double avgDeltaE;

    public LegendEntry() {
    }

    /**
     * Creates a legend entry with its symbol, bead article, usage count, and mean color error.
     *
     * @param id zero-based legend index stored in {@code gridMatrix}
     * @param symbol chart symbol character
     * @param article catalog bead article assigned to this entry
     * @param count number of beads using this entry on the grid
     * @param avgDeltaE mean CIEDE2000 difference for cells mapped to this entry
     */
    public LegendEntry(int id, String symbol, BeadArticle article, int count, double avgDeltaE) {
        this.id = id;
        this.symbol = symbol;
        this.article = article;
        this.count = count;
        this.avgDeltaE = avgDeltaE;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }

    public BeadArticle getArticle() { return article; }
    public void setArticle(BeadArticle article) { this.article = article; }

    public int getCount() { return count; }
    public void setCount(int count) { this.count = count; }

    public double getAvgDeltaE() { return avgDeltaE; }
    public void setAvgDeltaE(double avgDeltaE) { this.avgDeltaE = avgDeltaE; }

    /**
     * Calculates total estimated bead weight in grams including the reserve percentage.
     *
     * @param avgBeadWeightGrams average weight of a single bead in grams
     * @param reservePercent extra reserve percentage (e.g., 15 for +15%)
     * @return estimated weight in grams
     */
    public double weightWithReserve(double avgBeadWeightGrams, double reservePercent) {
        return count * avgBeadWeightGrams * (1.0 + reservePercent / 100.0);
    }
}
