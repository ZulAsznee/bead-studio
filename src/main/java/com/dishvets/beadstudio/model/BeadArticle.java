package com.dishvets.beadstudio.model;

import com.dishvets.beadstudio.color.LabColor;
import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * Catalog bead article with its hex display color and precomputed CIELAB coordinates.
 */
public record BeadArticle(
        int id,
        int paletteId,
        String code,
        String name,
        String hexColor,
        double labL,
        double labA,
        double labB,
        boolean textDark
) {
    /**
     * Returns this bead's precomputed color as a {@link LabColor} value.
     *
     * @return CIELAB color coordinates
     */
    @JsonIgnore
    public LabColor labColor() {
        return new LabColor(labL, labA, labB);
    }
}
