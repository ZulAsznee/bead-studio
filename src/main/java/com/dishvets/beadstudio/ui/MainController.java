package com.dishvets.beadstudio.ui;

import com.dishvets.beadstudio.algorithm.PatternGeneratorService;
import com.dishvets.beadstudio.algorithm.PresetImageFactory;
import com.dishvets.beadstudio.algorithm.PresetImageFactory.PresetType;
import com.dishvets.beadstudio.model.BeadArticle;
import com.dishvets.beadstudio.model.BeadPalette;
import com.dishvets.beadstudio.model.BeadProject;
import com.dishvets.beadstudio.model.LegendEntry;
import com.dishvets.beadstudio.model.PatternSettings;
import com.dishvets.beadstudio.model.SymbolDef;
import com.dishvets.beadstudio.persistence.CatalogRepository;
import com.dishvets.beadstudio.persistence.ExportService;
import com.dishvets.beadstudio.persistence.ProjectFileService;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.embed.swing.SwingFXUtils;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.print.PageLayout;
import javafx.print.PrinterJob;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Slider;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.Window;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Primary JavaFX controller injected via {@link com.dishvets.beadstudio.di.AppContext}.
 */
public final class MainController {

    private interface UndoableAction {
        void undo();
        void redo();
    }

    private final CatalogRepository catalogRepository;
    private final PatternGeneratorService generatorService;
    private final ProjectFileService projectFileService;
    private final ExportService exportService;

    // FXML Controls
    @FXML private BorderPane rootPane;
    @FXML private SplitPane mainSplitPane;
    @FXML private MenuItem menuUndo;
    @FXML private MenuItem menuRedo;

    @FXML private Button btnGenerateTop;
    @FXML private Button btnGenerateLeft;
    @FXML private Label zoomLabel;
    @FXML private ToggleButton btnGridToggle;
    @FXML private ToggleButton btnSymbolsToggle;
    @FXML private Rectangle brushSwatch;
    @FXML private Label brushLabel;

    @FXML private ComboBox<PresetType> presetCombo;
    @FXML private Spinner<Integer> widthSpinner;
    @FXML private Spinner<Integer> heightSpinner;
    @FXML private Slider maxColorsSlider;
    @FXML private Label maxColorsLabel;
    @FXML private ComboBox<BeadPalette> paletteCombo;
    @FXML private CheckBox adaptiveCheck;
    @FXML private CheckBox despeckleCheck;
    @FXML private TextField deltaEField;
    @FXML private TextField reserveField;

    @FXML private HBox inspectorSwatchBox;
    @FXML private Rectangle inspectorSwatch;
    @FXML private Label cellInspectorLabel;

    @FXML private StackPane editorCanvasHolder;
    @FXML private ImageView originalImageView;
    @FXML private StackPane compareSchemeHolder;

    @FXML private TableView<LegendEntry> legendTable;
    @FXML private TableColumn<LegendEntry, String> colSymbol;
    @FXML private TableColumn<LegendEntry, LegendEntry> colArticle;
    @FXML private TableColumn<LegendEntry, String> colColor;
    @FXML private TableColumn<LegendEntry, String> colCount;
    @FXML private TableColumn<LegendEntry, String> colWeight;
    @FXML private TableColumn<LegendEntry, LegendEntry> colAction;

    @FXML private Label bomColorsCountLabel;
    @FXML private Label bomBeadsCountLabel;
    @FXML private Label bomTotalWeightLabel;

    @FXML private Circle statusDot;
    @FXML private Label statusLabel;
    @FXML private Label metricsLabel;
    @FXML private ProgressBar progressBar;

    // Runtime state
    private final BeadPatternCanvas editorCanvas = new BeadPatternCanvas();
    private final BeadPatternCanvas compareCanvas = new BeadPatternCanvas();
    private final ObservableList<LegendEntry> legendItems = FXCollections.observableArrayList();
    private final Deque<UndoableAction> undoStack = new ArrayDeque<>();
    private final Deque<UndoableAction> redoStack = new ArrayDeque<>();

    private BufferedImage currentSourceImage;
    private BeadProject currentProject;
    private Path currentProjectFile;
    private boolean dirty = false;
    private double zoomScale = 1.0;
    private int activeLegendId = 0;
    private boolean suppressPresetListener = false;

    /**
     * Constructs the controller with injected application services.
     *
     * @param catalogRepository SQLite catalog repository
     * @param generatorService raster-to-bead pattern generation service
     * @param projectFileService {@code .beadproj} archive persistence service
     * @param exportService CSV/PNG export and sheet rendering service
     */
    public MainController(CatalogRepository catalogRepository,
                          PatternGeneratorService generatorService,
                          ProjectFileService projectFileService,
                          ExportService exportService) {
        this.catalogRepository = catalogRepository;
        this.generatorService = generatorService;
        this.projectFileService = projectFileService;
        this.exportService = exportService;
    }

    /**
     * Initializes FXML controls, binds canvas callbacks, loads catalog palettes,
     * and generates the initial sample preset pattern.
     */
    @FXML
    public void initialize() {
        setupCanvases();
        setupLeftParameterControls();
        setupLegendTable();
        setupSplitPaneDefaults();
        setupShortcutsWhenSceneReady();

        // Load initial preset pattern on startup
        loadPreset(PresetType.FLORAL);
        runGenerationAsync(false);
    }

    private void setupCanvases() {
        editorCanvasHolder.getChildren().add(editorCanvas);
        compareCanvas.setInteractive(false);
        compareCanvas.setShowRulers(false);
        compareCanvas.setZoomScale(0.65);
        compareSchemeHolder.getChildren().add(compareCanvas);

        editorCanvas.setOnCellHover(this::updateCellInspector);
        editorCanvas.setOnLiveCellPainted(() -> {
            if (currentProject != null) {
                currentProject.recalculateCounts();
                refreshLegendAndBom();
                compareCanvas.redraw();
            }
        });
        editorCanvas.setOnStrokeCommitted(changes -> {
            pushUndoAction(new UndoableAction() {
                @Override
                public void undo() {
                    int[][] m = currentProject.getGridMatrix();
                    for (int i = changes.size() - 1; i >= 0; i--) {
                        BeadPatternCanvas.CellChange ch = changes.get(i);
                        m[ch.row()][ch.col()] = ch.oldLegendId();
                    }
                    afterMatrixEdited();
                }

                @Override
                public void redo() {
                    int[][] m = currentProject.getGridMatrix();
                    for (BeadPatternCanvas.CellChange ch : changes) {
                        m[ch.row()][ch.col()] = ch.newLegendId();
                    }
                    afterMatrixEdited();
                }
            });
            markDirty();
        });
    }

    private void setupLeftParameterControls() {
        presetCombo.setItems(FXCollections.observableArrayList(PresetType.values()));
        presetCombo.getSelectionModel().select(PresetType.FLORAL);
        presetCombo.valueProperty().addListener((obs, oldV, newV) -> {
            if (!suppressPresetListener && newV != null) {
                loadPreset(newV);
                runGenerationAsync(true);
            }
        });

        widthSpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(10, 150, 28));
        heightSpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(10, 150, 28));
        widthSpinner.setEditable(true);
        heightSpinner.setEditable(true);

        maxColorsLabel.setText(String.valueOf((int) maxColorsSlider.getValue()));
        maxColorsSlider.valueProperty().addListener((obs, oldV, newV) ->
                maxColorsLabel.setText(String.valueOf(newV.intValue())));

        List<BeadPalette> palettes = catalogRepository.findAllPalettes();
        paletteCombo.setItems(FXCollections.observableArrayList(palettes));
        if (!palettes.isEmpty()) {
            paletteCombo.getSelectionModel().selectFirst();
        }
        paletteCombo.valueProperty().addListener((obs, oldV, newV) -> {
            if (newV != null && currentProject != null && oldV != null && oldV.id() != newV.id()) {
                currentProject.getSettings().setPaletteId(newV.id());
                refreshLegendAndBom();
                setStatus("Обрано палітру: " + newV.displayName() + " — натисніть «Згенерувати схему»", false);
            }
        });

        reserveField.textProperty().addListener((obs, oldV, newV) -> {
            if (currentProject != null) {
                currentProject.getSettings().setReservePercent(parseReservePercent());
                refreshLegendAndBom();
            }
        });
    }

    private void setupLegendTable() {
        legendTable.setItems(legendItems);

        colSymbol.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getSymbol()));
        colSymbol.setStyle("-fx-alignment: CENTER; -fx-font-weight: bold;");

        colArticle.setCellValueFactory(data -> new javafx.beans.property.SimpleObjectProperty<>(data.getValue()));
        colArticle.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(LegendEntry item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    return;
                }
                Label code = new Label(item.getArticle().code());
                code.setStyle("-fx-font-weight: bold; -fx-font-size: 11px; -fx-text-fill: #0F172A;");
                Label name = new Label(item.getArticle().name());
                name.setStyle("-fx-font-size: 10px; -fx-text-fill: #64748B;");
                name.setMaxWidth(110);
                VBox box = new VBox(1, code, name);
                setGraphic(box);
            }
        });

        colColor.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getArticle().hexColor()));
        colColor.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String hex, boolean empty) {
                super.updateItem(hex, empty);
                if (empty || hex == null) {
                    setGraphic(null);
                    return;
                }
                Rectangle rect = new Rectangle(16, 16, Color.web(hex));
                rect.setStroke(Color.web("#64748B"));
                rect.setArcWidth(3);
                rect.setArcHeight(3);
                StackPane wrap = new StackPane(rect);
                wrap.setAlignment(Pos.CENTER);
                setGraphic(wrap);
            }
        });

        colCount.setCellValueFactory(data -> new SimpleStringProperty(String.valueOf(data.getValue().getCount())));
        colCount.setStyle("-fx-alignment: CENTER_RIGHT; -fx-font-family: monospace;");

        colWeight.setCellValueFactory(data -> {
            BeadPalette palette = paletteCombo.getValue();
            double avgW = palette != null ? palette.avgBeadWeightGrams() : 0.011;
            double reserve = parseReservePercent();
            double w = data.getValue().weightWithReserve(avgW, reserve);
            return new SimpleStringProperty(String.format(Locale.US, "%.1f г", w));
        });
        colWeight.setStyle("-fx-alignment: CENTER_RIGHT; -fx-font-family: monospace;");

        colAction.setCellValueFactory(data -> new javafx.beans.property.SimpleObjectProperty<>(data.getValue()));
        colAction.setCellFactory(col -> new TableCell<>() {
            private final Button btn = new Button("Замінити");
            {
                btn.getStyleClass().add("jfx-btn-small");
                btn.setOnAction(e -> {
                    LegendEntry entry = getItem();
                    if (entry != null) {
                        openReplaceArticleDialog(entry);
                    }
                });
            }

            @Override
            protected void updateItem(LegendEntry item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty || item == null ? null : btn);
            }
        });

        legendTable.setRowFactory(tv -> {
            TableRow<LegendEntry> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (!row.isEmpty()) {
                    selectActiveBrush(row.getItem().getId());
                }
            });
            return row;
        });
    }

    private void setupSplitPaneDefaults() {
        Platform.runLater(() -> mainSplitPane.setDividerPositions(0.24, 0.72));
    }

    private void setupShortcutsWhenSceneReady() {
        rootPane.sceneProperty().addListener((obs, oldScene, scene) -> {
            if (scene != null) {
                attachShortcuts(scene);
            }
        });
    }

    private void attachShortcuts(Scene scene) {
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.Z, KeyCombination.CONTROL_DOWN), this::onUndo);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.Y, KeyCombination.CONTROL_DOWN), this::onRedo);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.S, KeyCombination.CONTROL_DOWN), this::onSaveProject);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.O, KeyCombination.CONTROL_DOWN), this::onOpenProject);
    }

    // --- Actions ---

    /**
     * Opens a raster image file from disk and triggers pattern generation.
     */
    @FXML
    public void onOpenImage() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Відкрити растрове зображення");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Зображення (*.png, *.jpg, *.jpeg, *.bmp)", "*.png", "*.jpg", "*.jpeg", "*.bmp")
        );
        File file = chooser.showOpenDialog(window());
        if (file == null) {
            return;
        }
        try {
            BufferedImage img = ImageIO.read(file);
            if (img == null) {
                showError("Помилка читання", "Не вдалося розпізнати формат зображення: " + file.getName());
                return;
            }
            currentSourceImage = img;
            updateComparisonOriginalImage();
            currentProjectFile = null;

            // Preserve aspect ratio into default target dimensions (~40 beads on longer side)
            int maxDim = 48;
            if (img.getWidth() >= img.getHeight()) {
                int h = Math.max(12, (int) Math.round((double) img.getHeight() / img.getWidth() * maxDim));
                widthSpinner.getValueFactory().setValue(maxDim);
                heightSpinner.getValueFactory().setValue(h);
            } else {
                int w = Math.max(12, (int) Math.round((double) img.getWidth() / img.getHeight() * maxDim));
                widthSpinner.getValueFactory().setValue(w);
                heightSpinner.getValueFactory().setValue(maxDim);
            }

            runGenerationAsync(true);
        } catch (Exception ex) {
            showError("Помилка відкриття зображення", ex.getMessage());
        }
    }

    /**
     * Triggers asynchronous bead pattern generation from the active source image and UI settings.
     */
    @FXML
    public void onGeneratePattern() {
        runGenerationAsync(true);
    }

    /**
     * Opens an existing {@code .beadproj} archive and restores the project, source image, and controls.
     */
    @FXML
    public void onOpenProject() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Відкрити проєкт BeadScheme (.beadproj)");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("BeadScheme Project (*.beadproj)", "*.beadproj"));
        File file = chooser.showOpenDialog(window());
        if (file == null) {
            return;
        }
        try {
            ProjectFileService.LoadedProject loaded = projectFileService.load(file.toPath());
            BeadProject project = loaded.project();
            this.currentProject = project;
            this.currentSourceImage = loaded.sourceImage();
            this.currentProjectFile = file.toPath();
            this.dirty = false;
            undoStack.clear();
            redoStack.clear();
            updateUndoMenuState();

            syncControlsFromProject(project);
            updateComparisonOriginalImage();
            bindProjectToCanvases();
            refreshLegendAndBom();
            if (!project.getLegend().isEmpty()) {
                selectActiveBrush(project.getLegend().get(0).getId());
            }
            updateWindowTitle();
            setStatus("Проєкт завантажено: " + file.getName(), false);
        } catch (Exception ex) {
            showError("Помилка відкриття проєкту", ex.getMessage());
        }
    }

    /**
     * Saves the active project to its current {@code .beadproj} file or prompts via Save As.
     */
    @FXML
    public void onSaveProject() {
        if (currentProject == null) {
            return;
        }
        if (currentProjectFile == null) {
            onSaveProjectAs();
            return;
        }
        saveToFile(currentProjectFile);
    }

    /**
     * Prompts for a destination path and saves the active project as a {@code .beadproj} archive.
     */
    @FXML
    public void onSaveProjectAs() {
        if (currentProject == null) {
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Зберегти проєкт (.beadproj)");
        chooser.setInitialFileName(sanitizeFilename(currentProject.getName()) + ".beadproj");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("BeadScheme Project (*.beadproj)", "*.beadproj"));
        File file = chooser.showSaveDialog(window());
        if (file != null) {
            saveToFile(file.toPath());
        }
    }

    private void saveToFile(Path path) {
        try {
            projectFileService.save(path, currentProject, currentSourceImage);
            this.currentProjectFile = path;
            this.dirty = false;
            updateWindowTitle();
            setStatus("Проєкт збережено: " + path.getFileName(), false);
        } catch (Exception ex) {
            showError("Помилка збереження проєкту", ex.getMessage());
        }
    }

    /**
     * Exports the Bill of Materials (BOM) to a UTF-8 CSV file.
     */
    @FXML
    public void onExportBomCsv() {
        if (currentProject == null) {
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Експорт специфікації матеріалів (BOM CSV)");
        chooser.setInitialFileName("beadscheme_bom_specification.csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV (UTF-8)", "*.csv"));
        File file = chooser.showSaveDialog(window());
        if (file == null) {
            return;
        }
        try {
            exportService.exportBomCsv(file.toPath(), currentProject, paletteCombo.getValue());
            setStatus("Специфікацію матеріалів (BOM) збережено у CSV: " + file.getName(), false);
        } catch (Exception ex) {
            showError("Помилка експорту CSV", ex.getMessage());
        }
    }

    /**
     * Exports the pattern grid and legend as a printable PNG image.
     */
    @FXML
    public void onExportPng() {
        if (currentProject == null) {
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Експорт схеми з легендою у PNG");
        chooser.setInitialFileName(sanitizeFilename(currentProject.getName()) + "_scheme.png");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PNG зображення (*.png)", "*.png"));
        File file = chooser.showSaveDialog(window());
        if (file == null) {
            return;
        }
        try {
            exportService.exportPatternPng(
                    file.toPath(),
                    currentProject,
                    paletteCombo.getValue(),
                    btnGridToggle.isSelected(),
                    btnSymbolsToggle.isSelected()
            );
            setStatus("PNG-схему збережено: " + file.getName(), false);
        } catch (Exception ex) {
            showError("Помилка експорту PNG", ex.getMessage());
        }
    }

    /**
     * Prints or exports the pattern sheet to PDF via JavaFX {@link PrinterJob},
     * falling back to PNG export if no printers are configured.
     */
    @FXML
    public void onExportPdf() {
        if (currentProject == null) {
            return;
        }
        PrinterJob job = PrinterJob.createPrinterJob();
        if (job == null) {
            setStatus("Принтер PDF не знайдено — відкрито експорт схеми у PNG", false);
            onExportPng();
            return;
        }
        if (job.showPrintDialog(window())) {
            BufferedImage sheet = exportService.renderPatternSheet(
                    currentProject,
                    paletteCombo.getValue(),
                    btnGridToggle.isSelected(),
                    btnSymbolsToggle.isSelected()
            );
            ImageView printable = new ImageView(SwingFXUtils.toFXImage(sheet, null));
            printable.setPreserveRatio(true);

            PageLayout pageLayout = job.getJobSettings().getPageLayout();
            double scaleX = pageLayout.getPrintableWidth() / sheet.getWidth();
            double scaleY = pageLayout.getPrintableHeight() / sheet.getHeight();
            double scale = Math.min(1.0, Math.min(scaleX, scaleY));
            printable.setFitWidth(sheet.getWidth() * scale);
            printable.setFitHeight(sheet.getHeight() * scale);

            if (job.printPage(printable)) {
                job.endJob();
                setStatus("Схему передано на друк / експорт PDF", false);
            } else {
                job.cancelJob();
                setStatus("Друк / експорт PDF скасовано", false);
            }
        }
    }

    /**
     * Increases canvas zoom by 20%.
     */
    @FXML
    public void onZoomIn() {
        setZoom(zoomScale + 0.2);
    }

    /**
     * Decreases canvas zoom by 20%.
     */
    @FXML
    public void onZoomOut() {
        setZoom(zoomScale - 0.2);
    }

    /**
     * Resets canvas zoom to 100%.
     */
    @FXML
    public void onZoomReset() {
        setZoom(1.0);
    }

    private void setZoom(double nextZoom) {
        this.zoomScale = Math.max(0.6, Math.min(2.4, Math.round(nextZoom * 10.0) / 10.0));
        zoomLabel.setText(Math.round(zoomScale * 100) + "%");
        editorCanvas.setZoomScale(zoomScale);
    }

    /**
     * Toggles visibility of the 1x1 and 10x10 pattern grid lines.
     */
    @FXML
    public void onToggleGrid() {
        boolean active = btnGridToggle.isSelected();
        editorCanvas.setShowGrid(active);
    }

    /**
     * Toggles visibility of chart symbols inside bead cells.
     */
    @FXML
    public void onToggleSymbols() {
        boolean active = btnSymbolsToggle.isSelected();
        editorCanvas.setShowSymbols(active);
    }

    /**
     * Undoes the most recent canvas brush stroke or legend article replacement.
     */
    @FXML
    public void onUndo() {
        if (!undoStack.isEmpty()) {
            UndoableAction action = undoStack.pop();
            action.undo();
            redoStack.push(action);
            updateUndoMenuState();
            markDirty();
        }
    }

    /**
     * Redoes the most recently undone canvas stroke or article replacement.
     */
    @FXML
    public void onRedo() {
        if (!redoStack.isEmpty()) {
            UndoableAction action = redoStack.pop();
            action.redo();
            undoStack.push(action);
            updateUndoMenuState();
            markDirty();
        }
    }

    /**
     * Closes the application window.
     */
    @FXML
    public void onExit() {
        Window w = window();
        if (w instanceof Stage stage) {
            stage.close();
        }
    }

    /**
     * Displays application version and feature summary information.
     */
    @FXML
    public void onAbout() {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(window());
        alert.setTitle("Про програму — BeadScheme Studio");
        alert.setHeaderText("BeadScheme Studio v1.0");
        alert.setContentText("""
                Автономний десктопний застосунок на Java 21 + JavaFX
                для генерації та редагування схем вишивки бісером.

                • Content-Adaptive Downscaling у просторі CIELAB
                • Кластеризація K-Means++ та підбір артикулів за CIEDE2000
                • Вбудований каталог SQLite (Preciosa, Miyuki, Toho)
                • Збереження проєктів у .beadproj (ZIP: project.json + source.png)
                """);
        alert.showAndWait();
    }

    // --- Internal Logic ---

    private void loadPreset(PresetType preset) {
        suppressPresetListener = true;
        try {
            currentSourceImage = PresetImageFactory.createPresetImage(preset);
            widthSpinner.getValueFactory().setValue(preset.getDefaultWidth());
            heightSpinner.getValueFactory().setValue(preset.getDefaultHeight());
            updateComparisonOriginalImage();
        } finally {
            suppressPresetListener = false;
        }
    }

    private void runGenerationAsync(boolean markAsDirty) {
        if (currentSourceImage == null) {
            return;
        }
        BeadPalette palette = paletteCombo.getValue();
        if (palette == null) {
            return;
        }

        PatternSettings settings = collectSettingsFromUi(palette.id());
        List<BeadArticle> articles = catalogRepository.findArticlesByPalette(palette.id());
        List<SymbolDef> symbols = catalogRepository.findAllSymbols();
        String projectName = presetCombo.getValue() != null
                ? presetCombo.getValue().getLabel()
                : "Користувацька схема";

        setControlsBusy(true);

        Task<BeadProject> task = new Task<>() {
            @Override
            protected BeadProject call() {
                return generatorService.generate(
                        currentSourceImage,
                        settings,
                        articles,
                        symbols,
                        projectName,
                        (fraction, message) -> {
                            updateProgress(fraction, 1.0);
                            updateMessage(message);
                        }
                );
            }
        };

        progressBar.progressProperty().bind(task.progressProperty());
        task.messageProperty().addListener((obs, oldM, newM) -> {
            if (newM != null) {
                statusLabel.setText(newM);
            }
        });

        task.setOnSucceeded(e -> {
            progressBar.progressProperty().unbind();
            setControlsBusy(false);
            currentProject = task.getValue();
            undoStack.clear();
            redoStack.clear();
            updateUndoMenuState();

            bindProjectToCanvases();
            refreshLegendAndBom();
            if (!currentProject.getLegend().isEmpty()) {
                selectActiveBrush(currentProject.getLegend().get(0).getId());
            }
            if (markAsDirty) {
                markDirty();
            } else {
                dirty = false;
                updateWindowTitle();
            }
            setStatus("Схему успішно згенеровано", false);
        });

        task.setOnFailed(e -> {
            progressBar.progressProperty().unbind();
            setControlsBusy(false);
            Throwable ex = task.getException();
            setStatus("Помилка генерації схеми", true);
            showError("Помилка генерації", ex != null ? ex.getMessage() : "Невідома помилка");
        });

        Thread worker = new Thread(task, "pattern-generator-worker");
        worker.setDaemon(true);
        worker.start();
    }

    private PatternSettings collectSettingsFromUi(int paletteId) {
        int w = widthSpinner.getValue() != null ? widthSpinner.getValue() : 28;
        int h = heightSpinner.getValue() != null ? heightSpinner.getValue() : 28;
        int maxColors = (int) Math.round(maxColorsSlider.getValue());
        double deltaE = parseDoubleOrDefault(deltaEField.getText(), 2.3, 0.0, 15.0);
        double reserve = parseReservePercent();
        return new PatternSettings(w, h, maxColors, paletteId,
                adaptiveCheck.isSelected(), deltaE, reserve, despeckleCheck.isSelected());
    }

    private void syncControlsFromProject(BeadProject project) {
        PatternSettings s = project.getSettings();
        widthSpinner.getValueFactory().setValue(s.getWidth());
        heightSpinner.getValueFactory().setValue(s.getHeight());
        maxColorsSlider.setValue(s.getMaxColors());
        adaptiveCheck.setSelected(s.isAdaptiveDownscaling());
        despeckleCheck.setSelected(s.isDespeckle());
        deltaEField.setText(String.valueOf(s.getDeltaEMergeThreshold()));
        reserveField.setText(String.valueOf((int) Math.round(s.getReservePercent())));

        for (BeadPalette p : paletteCombo.getItems()) {
            if (p.id() == s.getPaletteId()) {
                paletteCombo.getSelectionModel().select(p);
                break;
            }
        }
    }

    private void bindProjectToCanvases() {
        editorCanvas.setProject(currentProject);
        compareCanvas.setProject(currentProject);
    }

    private void updateComparisonOriginalImage() {
        if (currentSourceImage != null) {
            originalImageView.setImage(SwingFXUtils.toFXImage(currentSourceImage, null));
        }
    }

    private void refreshLegendAndBom() {
        if (currentProject == null) {
            return;
        }
        legendItems.setAll(currentProject.getLegend());
        legendTable.refresh();

        BeadPalette palette = paletteCombo.getValue();
        double avgWeight = palette != null ? palette.avgBeadWeightGrams() : 0.011;
        double reservePct = parseReservePercent();

        int usedColors = 0;
        int totalBeads = 0;
        double totalWeight = 0.0;
        for (LegendEntry entry : currentProject.getLegend()) {
            if (entry.getCount() > 0) {
                usedColors++;
                totalBeads += entry.getCount();
                totalWeight += entry.weightWithReserve(avgWeight, reservePct);
            }
        }

        bomColorsCountLabel.setText(String.valueOf(usedColors));
        bomBeadsCountLabel.setText(String.format("%,d шт.", totalBeads));
        bomTotalWeightLabel.setText(String.format(Locale.US, "%.1f г (+%.0f%%)", totalWeight, reservePct));

        metricsLabel.setText(String.format(Locale.US,
                "Розмір сітки: %d × %d | Всього бісеру: %d шт. | ΔE00 сер.: %.2f",
                currentProject.getGridWidth(), currentProject.getGridHeight(),
                totalBeads, currentProject.getAvgDeltaE()));
    }

    private void selectActiveBrush(int legendId) {
        this.activeLegendId = legendId;
        editorCanvas.setActiveLegendId(legendId);
        Map<Integer, LegendEntry> map = currentProject.legendMap();
        LegendEntry entry = map.get(legendId);
        if (entry != null) {
            brushSwatch.setFill(Color.web(entry.getArticle().hexColor()));
            brushLabel.setText(entry.getArticle().code() + " (" + entry.getSymbol() + ")");
            legendTable.getSelectionModel().select(entry);
        }
    }

    private void openReplaceArticleDialog(LegendEntry entry) {
        BeadPalette palette = paletteCombo.getValue();
        if (palette == null) {
            return;
        }
        List<BeadArticle> catalog = catalogRepository.findArticlesByPalette(palette.id());
        ReplaceBeadDialog.show(window(), entry, catalog).ifPresent(newArticle -> {
            BeadArticle oldArticle = entry.getArticle();
            if (oldArticle.id() == newArticle.id()) {
                return;
            }
            entry.setArticle(newArticle);
            afterMatrixEdited();
            if (activeLegendId == entry.getId()) {
                selectActiveBrush(entry.getId());
            }

            pushUndoAction(new UndoableAction() {
                @Override
                public void undo() {
                    entry.setArticle(oldArticle);
                    afterMatrixEdited();
                    if (activeLegendId == entry.getId()) {
                        selectActiveBrush(entry.getId());
                    }
                }

                @Override
                public void redo() {
                    entry.setArticle(newArticle);
                    afterMatrixEdited();
                    if (activeLegendId == entry.getId()) {
                        selectActiveBrush(entry.getId());
                    }
                }
            });

            markDirty();
            setStatus("Артикул замінено на " + newArticle.code() + " (" + newArticle.name() + ")", false);
        });
    }

    private void afterMatrixEdited() {
        currentProject.recalculateCounts();
        editorCanvas.redraw();
        compareCanvas.redraw();
        refreshLegendAndBom();
    }

    private void updateCellInspector(BeadPatternCanvas.CellHoverInfo info) {
        if (info.entry() == null) {
            return;
        }
        BeadArticle art = info.entry().getArticle();
        inspectorSwatch.setFill(Color.web(art.hexColor()));
        inspectorSwatchBox.setVisible(true);
        inspectorSwatchBox.setManaged(true);
        cellInspectorLabel.setText(String.format("Рядок: %d, Стовпець: %d\nАртикул %s (%s) — %s",
                info.row() + 1, info.col() + 1, art.code(), info.entry().getSymbol(), art.name()));
    }

    private void pushUndoAction(UndoableAction action) {
        undoStack.push(action);
        redoStack.clear();
        updateUndoMenuState();
    }

    private void updateUndoMenuState() {
        if (menuUndo != null) {
            menuUndo.setDisable(undoStack.isEmpty());
        }
        if (menuRedo != null) {
            menuRedo.setDisable(redoStack.isEmpty());
        }
    }

    private void setControlsBusy(boolean busy) {
        btnGenerateTop.setDisable(busy);
        btnGenerateLeft.setDisable(busy);
        progressBar.setVisible(busy);
        progressBar.setManaged(busy);
        statusDot.setFill(busy ? Color.web("#F59E0B") : Color.web("#10B981"));
    }

    private void setStatus(String text, boolean error) {
        statusLabel.setText(text);
        statusDot.setFill(error ? Color.web("#EF4444") : Color.web("#10B981"));
    }

    private void markDirty() {
        this.dirty = true;
        updateWindowTitle();
    }

    private void updateWindowTitle() {
        if (window() instanceof Stage stage) {
            String filePart = currentProjectFile != null ? currentProjectFile.getFileName().toString() : "Новий проєкт";
            String star = dirty ? " *" : "";
            stage.setTitle("BeadScheme Studio — " + filePart + star);
        }
    }

    private double parseReservePercent() {
        return parseDoubleOrDefault(reserveField.getText(), 15.0, 0.0, 100.0);
    }

    private static double parseDoubleOrDefault(String text, double fallback, double min, double max) {
        try {
            double val = Double.parseDouble(text.trim().replace(',', '.'));
            return Math.max(min, Math.min(max, val));
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private static String sanitizeFilename(String name) {
        if (name == null || name.isBlank()) {
            return "beadscheme";
        }
        return name.replaceAll("[\\\\/:*?\"<>|()]", "_").trim().replaceAll("\\s+", "_");
    }

    private Window window() {
        return rootPane.getScene() != null ? rootPane.getScene().getWindow() : null;
    }

    private void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.initOwner(window());
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
