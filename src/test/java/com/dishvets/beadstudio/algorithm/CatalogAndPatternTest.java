package com.dishvets.beadstudio.algorithm;

import com.dishvets.beadstudio.model.BeadArticle;
import com.dishvets.beadstudio.model.BeadPalette;
import com.dishvets.beadstudio.model.BeadProject;
import com.dishvets.beadstudio.model.LegendEntry;
import com.dishvets.beadstudio.model.PatternSettings;
import com.dishvets.beadstudio.model.SymbolDef;
import com.dishvets.beadstudio.persistence.CatalogRepository;
import com.dishvets.beadstudio.persistence.DatabaseManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogAndPatternTest {

    @Test
    void seedsCatalogAndGeneratesValidPattern(@TempDir Path tempDir) {
        DatabaseManager db = new DatabaseManager(tempDir.resolve("test-catalog.db"));
        db.initialize();
        CatalogRepository repo = new CatalogRepository(db);

        List<BeadPalette> palettes = repo.findAllPalettes();
        assertTrue(palettes.size() >= 3);

        List<BeadArticle> preciosa = repo.findArticlesByPalette(1);
        assertTrue(preciosa.size() >= 30);

        List<SymbolDef> symbols = repo.findAllSymbols();
        assertTrue(symbols.size() >= 30);

        BufferedImage img = PresetImageFactory.createPresetImage(PresetImageFactory.PresetType.FLORAL);
        PatternSettings settings = new PatternSettings(28, 28, 8, 1, true, 2.3, 15.0, false);

        PatternGeneratorService generator = new PatternGeneratorService();
        BeadProject project = generator.generate(img, settings, preciosa, symbols, "Тест квітка", null);

        assertEquals(28, project.getGridWidth());
        assertEquals(28, project.getGridHeight());
        assertFalse(project.getLegend().isEmpty());
        assertTrue(project.getLegend().size() <= 8);

        int sumCounts = project.getLegend().stream().mapToInt(LegendEntry::getCount).sum();
        assertEquals(28 * 28, sumCounts);

        Set<String> usedSymbols = new HashSet<>();
        for (LegendEntry entry : project.getLegend()) {
            assertTrue(usedSymbols.add(entry.getSymbol()), "Symbols must be unique");
            assertTrue(entry.getCount() > 0);
        }
        assertTrue(project.getAvgDeltaE() >= 0.0 && project.getAvgDeltaE() < 25.0);
    }
}
