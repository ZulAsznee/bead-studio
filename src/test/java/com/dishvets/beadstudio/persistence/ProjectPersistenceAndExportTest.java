package com.dishvets.beadstudio.persistence;

import com.dishvets.beadstudio.algorithm.PatternGeneratorService;
import com.dishvets.beadstudio.algorithm.PresetImageFactory;
import com.dishvets.beadstudio.model.BeadProject;
import com.dishvets.beadstudio.model.PatternSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjectPersistenceAndExportTest {

    @Test
    void savesAndLoadsBeadProjZipAndExportsCsvPng(@TempDir Path tempDir) throws Exception {
        DatabaseManager db = new DatabaseManager(tempDir.resolve("catalog.db"));
        db.initialize();
        CatalogRepository repo = new CatalogRepository(db);

        BufferedImage source = PresetImageFactory.createPresetImage(PresetImageFactory.PresetType.HEART);
        PatternSettings settings = new PatternSettings(24, 22, 6, 1, true, 2.3, 15.0, false);
        BeadProject original = new PatternGeneratorService().generate(
                source, settings, repo.findArticlesByPalette(1), repo.findAllSymbols(), "Серце", null);

        Path archivePath = tempDir.resolve("heart.beadproj");
        ProjectFileService fileService = new ProjectFileService();
        fileService.save(archivePath, original, source);

        assertTrue(Files.exists(archivePath));
        try (ZipFile zip = new ZipFile(archivePath.toFile())) {
            assertNotNull(zip.getEntry(ProjectFileService.PROJECT_JSON_ENTRY));
            assertNotNull(zip.getEntry(ProjectFileService.SOURCE_IMAGE_ENTRY));
        }

        ProjectFileService.LoadedProject loaded = fileService.load(archivePath);
        assertNotNull(loaded.project());
        assertNotNull(loaded.sourceImage());
        assertEquals(original.getName(), loaded.project().getName());
        assertEquals(original.getGridWidth(), loaded.project().getGridWidth());
        assertEquals(original.getGridHeight(), loaded.project().getGridHeight());
        assertEquals(original.getLegend().size(), loaded.project().getLegend().size());
        assertArrayEquals(original.getGridMatrix(), loaded.project().getGridMatrix());
        assertEquals(source.getWidth(), loaded.sourceImage().getWidth());
        assertEquals(source.getHeight(), loaded.sourceImage().getHeight());

        ExportService exportService = new ExportService();
        var palette = repo.findPaletteById(1).orElseThrow();

        Path csvPath = tempDir.resolve("bom.csv");
        exportService.exportBomCsv(csvPath, loaded.project(), palette);
        String csvText = Files.readString(csvPath, StandardCharsets.UTF_8);
        assertTrue(csvText.startsWith("\uFEFFСимвол;Артикул;Назва;"));

        Path pngPath = tempDir.resolve("sheet.png");
        exportService.exportPatternPng(pngPath, loaded.project(), palette, true, true);
        BufferedImage renderedSheet = ImageIO.read(pngPath.toFile());
        assertNotNull(renderedSheet);
        assertTrue(renderedSheet.getWidth() >= 640);
    }
}
