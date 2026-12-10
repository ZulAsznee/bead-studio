package com.dishvets.beadstudio.persistence;

import com.dishvets.beadstudio.model.BeadArticle;
import com.dishvets.beadstudio.model.BeadPalette;
import com.dishvets.beadstudio.model.Manufacturer;
import com.dishvets.beadstudio.model.SymbolDef;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC repository for static/reference bead catalogs stored in embedded SQLite.
 */
public final class CatalogRepository {

    private final DatabaseManager db;

    /**
     * Creates a catalog repository backed by the given database manager.
     *
     * @param db database manager providing SQLite connections
     */
    public CatalogRepository(DatabaseManager db) {
        this.db = db;
    }

    /**
     * Retrieves all bead manufacturers ordered by ID.
     *
     * @return list of manufacturers in the catalog
     */
    public List<Manufacturer> findAllManufacturers() {
        String sql = "SELECT id, name, country FROM manufacturers ORDER BY id";
        List<Manufacturer> list = new ArrayList<>();
        try (Connection conn = db.openConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new Manufacturer(
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getString("country")
                ));
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to load manufacturers", e);
        }
    }

    /**
     * Retrieves all bead palettes joined with their manufacturer details.
     *
     * @return list of available bead palettes ordered by ID
     */
    public List<BeadPalette> findAllPalettes() {
        String sql = """
                SELECT p.id, p.manufacturer_id, m.name AS manufacturer_name, m.country,
                       p.name, p.bead_size, p.avg_bead_weight_grams
                FROM palettes p
                JOIN manufacturers m ON m.id = p.manufacturer_id
                ORDER BY p.id
                """;
        List<BeadPalette> list = new ArrayList<>();
        try (Connection conn = db.openConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new BeadPalette(
                        rs.getInt("id"),
                        rs.getInt("manufacturer_id"),
                        rs.getString("manufacturer_name"),
                        rs.getString("country"),
                        rs.getString("name"),
                        rs.getString("bead_size"),
                        rs.getDouble("avg_bead_weight_grams")
                ));
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to load palettes", e);
        }
    }

    /**
     * Looks up a single bead palette by its ID.
     *
     * @param paletteId unique palette identifier
     * @return matching palette if present
     */
    public Optional<BeadPalette> findPaletteById(int paletteId) {
        return findAllPalettes().stream().filter(p -> p.id() == paletteId).findFirst();
    }

    /**
     * Retrieves all bead articles belonging to a specific palette.
     *
     * @param paletteId unique palette identifier
     * @return list of bead articles in the palette ordered by ID
     */
    public List<BeadArticle> findArticlesByPalette(int paletteId) {
        String sql = """
                SELECT id, palette_id, code, name, hex_color, lab_l, lab_a, lab_b, text_dark
                FROM bead_articles
                WHERE palette_id = ?
                ORDER BY id
                """;
        List<BeadArticle> list = new ArrayList<>();
        try (Connection conn = db.openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, paletteId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new BeadArticle(
                            rs.getInt("id"),
                            rs.getInt("palette_id"),
                            rs.getString("code"),
                            rs.getString("name"),
                            rs.getString("hex_color"),
                            rs.getDouble("lab_l"),
                            rs.getDouble("lab_a"),
                            rs.getDouble("lab_b"),
                            rs.getInt("text_dark") != 0
                    ));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to load bead articles for palette " + paletteId, e);
        }
    }

    /**
     * Retrieves all chart symbols ordered by display priority.
     *
     * @return ordered list of symbol definitions
     */
    public List<SymbolDef> findAllSymbols() {
        String sql = "SELECT id, character, sort_order FROM symbols ORDER BY sort_order, id";
        List<SymbolDef> list = new ArrayList<>();
        try (Connection conn = db.openConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new SymbolDef(
                        rs.getInt("id"),
                        rs.getString("character"),
                        rs.getInt("sort_order")
                ));
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to load symbols", e);
        }
    }
}
