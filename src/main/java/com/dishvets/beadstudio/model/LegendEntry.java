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

    public double weightWithReserve(double avgBeadWeightGrams, double reservePercent) {
        return count * avgBeadWeightGrams * (1.0 + reservePercent / 100.0);
    }
}
