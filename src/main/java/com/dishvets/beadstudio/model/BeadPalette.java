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
    /**
     * Returns the human-readable palette label with country of origin.
     *
     * @return formatted palette display name
     */
    public String displayName() {
        return name + " (" + country + ")";
    }

    /**
     * Returns {@link #displayName()} for UI combo boxes.
     *
     * @return palette display name
     */
    @Override
    public String toString() {
        return displayName();
    }
}
