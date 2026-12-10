package com.dishvets.beadstudio.model;

/**
 * Chart symbol definition stored in SQLite for pattern legend mapping.
 */
public record SymbolDef(int id, String character, int sortOrder) {
}
