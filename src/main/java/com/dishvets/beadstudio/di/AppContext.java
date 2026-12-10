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

    /**
     * Creates the application context, initializes the embedded SQLite catalog,
     * and wires core service singletons.
     */
    public AppContext() {
        this.databaseManager = new DatabaseManager();
        this.databaseManager.initialize();
        this.catalogRepository = new CatalogRepository(databaseManager);
        this.patternGeneratorService = new PatternGeneratorService();
        this.projectFileService = new ProjectFileService();
        this.exportService = new ExportService();
    }

    /**
     * Returns the embedded SQLite database manager.
     *
     * @return the initialized {@link DatabaseManager}
     */
    public DatabaseManager databaseManager() {
        return databaseManager;
    }

    /**
     * Returns the repository for reading bead catalogs and symbols.
     *
     * @return the {@link CatalogRepository} instance
     */
    public CatalogRepository catalogRepository() {
        return catalogRepository;
    }

    /**
     * Returns the service responsible for generating bead patterns from raster images.
     *
     * @return the {@link PatternGeneratorService} instance
     */
    public PatternGeneratorService patternGeneratorService() {
        return patternGeneratorService;
    }

    /**
     * Returns the service for saving and loading {@code .beadproj} project archives.
     *
     * @return the {@link ProjectFileService} instance
     */
    public ProjectFileService projectFileService() {
        return projectFileService;
    }

    /**
     * Returns the service for exporting BOM CSV files and printable pattern sheets.
     *
     * @return the {@link ExportService} instance
     */
    public ExportService exportService() {
        return exportService;
    }

    /**
     * Controller factory method passed to {@link javafx.fxml.FXMLLoader#setControllerFactory}.
     *
     * @param controllerClass FXML controller class requested by the loader
     * @return instantiated controller with its required dependencies injected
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
