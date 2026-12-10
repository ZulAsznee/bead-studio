package com.dishvets.beadstudio;

import com.dishvets.beadstudio.di.AppContext;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.net.URL;

/**
 * BeadScheme Studio JavaFX Application entry point.
 */
public class App extends Application {

    private AppContext appContext;

    /**
     * Initializes the application dependency context and SQLite catalog before the UI starts.
     */
    @Override
    public void init() {
        this.appContext = new AppContext();
    }

    /**
     * Loads the main FXML layout, applies stylesheets, and displays the primary stage.
     *
     * @param primaryStage primary JavaFX window created by the runtime
     * @throws Exception if the FXML resource cannot be loaded
     */
    @Override
    public void start(Stage primaryStage) throws Exception {
        URL fxmlUrl = App.class.getResource("/com/dishvets/beadstudio/ui/main-view.fxml");
        if (fxmlUrl == null) {
            throw new IllegalStateException("FXML resource /com/dishvets/beadstudio/ui/main-view.fxml not found");
        }

        FXMLLoader loader = new FXMLLoader(fxmlUrl);
        loader.setControllerFactory(appContext::createController);
        Parent root = loader.load();

        Scene scene = new Scene(root, 1280, 780);
        URL cssUrl = App.class.getResource("/com/dishvets/beadstudio/ui/styles.css");
        if (cssUrl != null) {
            scene.getStylesheets().add(cssUrl.toExternalForm());
        }

        primaryStage.setTitle("BeadScheme Studio — Генератор схем вишивки бісером");
        primaryStage.setMinWidth(980);
        primaryStage.setMinHeight(640);
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    /**
     * Launches the JavaFX application.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
