package com.dishvets.beadstudio.model;

/**
 * Bead manufacturer stored in the SQLite reference catalog.
 */
public record Manufacturer(int id, String name, String country) {
    @Override
    public String toString() {
        return name + " (" + country + ")";
    }
}
