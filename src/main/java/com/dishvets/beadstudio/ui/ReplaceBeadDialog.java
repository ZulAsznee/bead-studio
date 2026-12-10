package com.dishvets.beadstudio.ui;

import com.dishvets.beadstudio.color.ColorMetrics;
import com.dishvets.beadstudio.model.BeadArticle;
import com.dishvets.beadstudio.model.LegendEntry;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Modal dialog allowing the user to replace a bead article in the pattern legend
 * with another article from the active SQLite catalog, sorted by CIEDE2000 closeness.
 */
public final class ReplaceBeadDialog {

    private record Candidate(BeadArticle article, double deltaE) {
    }

    private BeadArticle selectedArticle;

    private ReplaceBeadDialog() {
    }

    /**
     * Displays a modal dialog allowing the user to pick a replacement bead article from the catalog.
     *
     * @param owner parent window for modality
     * @param currentEntry legend entry being replaced
     * @param catalog available bead articles in the active palette
     * @return chosen replacement article, or empty if cancelled
     */
    public static Optional<BeadArticle> show(Window owner, LegendEntry currentEntry, List<BeadArticle> catalog) {
        ReplaceBeadDialog dialog = new ReplaceBeadDialog();
        return dialog.open(owner, currentEntry, catalog);
    }

    private Optional<BeadArticle> open(Window owner, LegendEntry currentEntry, List<BeadArticle> catalog) {
        Stage stage = new Stage();
        stage.initOwner(owner);
        stage.initModality(Modality.WINDOW_MODAL);
        stage.setTitle("Заміна артикулу бісеру в легенді");
        stage.setMinWidth(440);
        stage.setMinHeight(460);

        BeadArticle current = currentEntry.getArticle();

        // Current article banner
        Rectangle currentSwatch = new Rectangle(18, 18, Color.web(current.hexColor()));
        currentSwatch.setStroke(Color.web("#64748B"));
        currentSwatch.setArcWidth(3);
        currentSwatch.setArcHeight(3);

        Label symLbl = new Label(currentEntry.getSymbol());
        symLbl.setStyle("-fx-font-weight: bold; -fx-background-color: white; -fx-border-color: #CBD5E1; -fx-padding: 2 7; -fx-background-radius: 4; -fx-border-radius: 4;");

        Label curTitle = new Label(current.code() + " — " + current.name());
        curTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 12px;");
        Label curCount = new Label("Використано на схемі: " + currentEntry.getCount() + " біс.");
        curCount.setStyle("-fx-text-fill: #64748B; -fx-font-size: 11px;");
        VBox curText = new VBox(2, curTitle, curCount);

        HBox currentBox = new HBox(10, symLbl, currentSwatch, curText);
        currentBox.setAlignment(Pos.CENTER_LEFT);
        currentBox.setPadding(new Insets(10));
        currentBox.setStyle("-fx-background-color: #F8FAFC; -fx-border-color: #E2E8F0; -fx-border-radius: 6; -fx-background-radius: 6;");

        // Search filter
        TextField searchField = new TextField();
        searchField.setPromptText("Пошук за артикулом або назвою...");

        List<Candidate> allCandidates = catalog.stream()
                .map(art -> new Candidate(art, ColorMetrics.ciede2000(current.labColor(), art.labColor())))
                .sorted(Comparator.comparingDouble(Candidate::deltaE))
                .toList();

        ObservableList<Candidate> items = FXCollections.observableArrayList(allCandidates);
        ListView<Candidate> listView = new ListView<>(items);
        VBox.setVgrow(listView, Priority.ALWAYS);

        searchField.textProperty().addListener((obs, oldV, q) -> {
            String query = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
            if (query.isEmpty()) {
                items.setAll(allCandidates);
            } else {
                items.setAll(allCandidates.stream()
                        .filter(c -> c.article().code().toLowerCase(Locale.ROOT).contains(query)
                                || c.article().name().toLowerCase(Locale.ROOT).contains(query))
                        .toList());
            }
        });

        listView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Candidate item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                BeadArticle art = item.article();
                Rectangle swatch = new Rectangle(16, 16, Color.web(art.hexColor()));
                swatch.setStroke(Color.web("#64748B"));
                swatch.setArcWidth(3);
                swatch.setArcHeight(3);

                Label codeLbl = new Label(art.code());
                codeLbl.setStyle("-fx-font-weight: bold; -fx-min-width: 72;");

                Label nameLbl = new Label(art.name());
                nameLbl.setStyle("-fx-text-fill: #334155;");

                Region spacer = new Region();
                HBox.setHgrow(spacer, Priority.ALWAYS);

                Label deLbl = new Label(String.format(Locale.US, "ΔE00: %.1f", item.deltaE()));
                deLbl.setStyle("-fx-text-fill: #64748B; -fx-font-size: 11px;");

                HBox row = new HBox(8, swatch, codeLbl, nameLbl, spacer, deLbl);
                row.setAlignment(Pos.CENTER_LEFT);
                row.setPadding(new Insets(3, 4, 3, 4));
                setGraphic(row);
            }
        });

        listView.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                Candidate chosen = listView.getSelectionModel().getSelectedItem();
                if (chosen != null) {
                    selectedArticle = chosen.article();
                    stage.close();
                }
            }
        });

        Button btnSelect = new Button("Обрати");
        btnSelect.getStyleClass().add("jfx-btn-primary");
        btnSelect.disableProperty().bind(listView.getSelectionModel().selectedItemProperty().isNull());
        btnSelect.setOnAction(e -> {
            Candidate chosen = listView.getSelectionModel().getSelectedItem();
            if (chosen != null) {
                selectedArticle = chosen.article();
                stage.close();
            }
        });

        Button btnCancel = new Button("Скасувати");
        btnCancel.setOnAction(e -> stage.close());

        HBox footer = new HBox(8, btnSelect, btnCancel);
        footer.setAlignment(Pos.CENTER_RIGHT);

        VBox root = new VBox(10,
                currentBox,
                new Label("Оберіть новий артикул із каталогу (відсортовано за близькістю ΔE00):"),
                searchField,
                listView,
                footer
        );
        root.setPadding(new Insets(14));

        Scene scene = new Scene(root, 480, 500);
        var cssUrl = ReplaceBeadDialog.class.getResource("/com/dishvets/beadstudio/ui/styles.css");
        if (cssUrl != null) {
            scene.getStylesheets().add(cssUrl.toExternalForm());
        }
        stage.setScene(scene);
        stage.showAndWait();
        return Optional.ofNullable(selectedArticle);
    }
}
