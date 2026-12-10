package com.dishvets.beadstudio.model;

/**
 * Bead manufacturer stored in the SQLite reference catalog.
 */
public record Manufacturer(int id, String name, String country) {
    /**
     * Returns the manufacturer display label including country.
     *
     * @return formatted display string
     */
    @Override
    public String toString() {
        return name + " (" + country + ")";
    }
}
