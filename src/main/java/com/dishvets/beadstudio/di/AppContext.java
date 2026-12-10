package com.dishvets.beadstudio.di;

import com.dishvets.beadstudio.algorithm.PatternGeneratorService;
import com.dishvets.beadstudio.persistence.CatalogRepository;
import com.dishvets.beadstudio.persistence.DatabaseManager;
import com.dishvets.beadstudio.persistence.ExportService;
import com.dishvets.beadstudio.persistence.ProjectFileService;
import com.dishvets.beadstudio.ui.MainController;

/**
 * Lightweight dependency injection container and JavaFX FXMLLoader controller factory.
 * Keeps startup fast with zero reflection frameworks or external containers.
 */
public final class AppContext {

    private final DatabaseManager databaseManager;
    private final CatalogRepository catalogRepository;
    private final PatternGeneratorService patternGeneratorService;
    private final ProjectFileService projectFileService;
    private final ExportService exportService;

    public AppContext() {
        this.databaseManager = new DatabaseManager();
        this.databaseManager.initialize();
        this.catalogRepository = new CatalogRepository(databaseManager);
        this.patternGeneratorService = new PatternGeneratorService();
        this.projectFileService = new ProjectFileService();
        this.exportService = new ExportService();
    }

    public DatabaseManager databaseManager() {
        return databaseManager;
    }

    public CatalogRepository catalogRepository() {
        return catalogRepository;
    }

    public PatternGeneratorService patternGeneratorService() {
        return patternGeneratorService;
    }

    public ProjectFileService projectFileService() {
        return projectFileService;
    }

    public ExportService exportService() {
        return exportService;
    }

    /**
     * Controller factory method passed to {@link javafx.fxml.FXMLLoader#setControllerFactory}.
     */
    public Object createController(Class<?> controllerClass) {
        if (controllerClass == MainController.class) {
            return new MainController(
                    catalogRepository,
                    patternGeneratorService,
                    projectFileService,
                    exportService
            );
        }
        try {
            return controllerClass.getDeclaredConstructor().newInstance();
        } catch (Exception e) {
            throw new IllegalStateException("Cannot instantiate controller: " + controllerClass.getName(), e);
        }
    }
}
