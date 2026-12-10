package com.dishvets.beadstudio.model;

/**
 * Bead palette belonging to a manufacturer (e.g., Preciosa Ornela 10/0).
 */
public record BeadPalette(
        int id,
        int manufacturerId,
        String manufacturerName,
        String country,
        String name,
        String beadSize,
        double avgBeadWeightGrams
) {
    public String displayName() {
        return name + " (" + country + ")";
    }

    @Override
    public String toString() {
        return displayName();
    }
}
