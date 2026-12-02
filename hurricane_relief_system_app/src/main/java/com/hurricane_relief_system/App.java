package com.hurricane_relief_system;

import com.controllers.MapController;
import com.controllers.ResourcesController;
import com.location.Address;
import javafx.application.Application;
import javafx.application.HostServices;
import javafx.application.Platform;
import javafx.animation.PauseTransition;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import javafx.stage.Screen;
import javafx.util.Duration;

import java.io.IOException;

/**
 * JavaFX App
 */
public class App extends Application {

    private static Scene scene;
    private static HostServices hostServices;
    private PauseTransition splashDelay;

    /**
     * Starts the JavaFX app and shows the primary screen.
     * @param stage Main window of the app
     * @throws IOException if the fxml file cannot be loaded
     */
    @Override
    public void start(Stage stage) throws IOException {
        hostServices = getHostServices();
        if (getParameters().getRaw().contains("--map-demo")) {
            showMapDemo(stage);
            return;
        }

        var bounds = Screen.getPrimary().getVisualBounds();
        // Leave room for window decorations and keep larger screens useful for
        // the login layout, while capping the window to the usable desktop.
        double windowWidth = Math.min(1440, Math.max(320, bounds.getWidth() - 32));
        double windowHeight = Math.min(900, Math.max(240, bounds.getHeight() - 72));
        scene = new Scene(loadFXML("splash"), windowWidth, windowHeight);
        stage.setScene(scene);
        stage.setMaxWidth(bounds.getWidth());
        stage.setMaxHeight(bounds.getHeight());
        stage.setX(bounds.getMinX() + Math.max(0, (bounds.getWidth() - windowWidth) / 2));
        stage.setY(bounds.getMinY() + Math.max(0, (bounds.getHeight() - windowHeight) / 2));
        stage.show();

        splashDelay = new PauseTransition(Duration.seconds(5));
        splashDelay.setOnFinished(event -> {
            try {
                setRoot("login");
            } catch (IOException e){
                e.printStackTrace();
            }
        });

        // Start the timer after JavaFX has had a pulse to render the splash.
        Platform.runLater(() -> splashDelay.play());
    }

    /**
     * Changes the screen that is currently being shown.
     * @param fxml Name of the fxml file to show
     * @throws IOException if the fxml file cannot be loaded
     */
    public static void setRoot(String fxml) throws IOException {
        scene.setRoot(loadFXML(fxml));
    }

    /** Shows the splash while the Resources screen and its shelter map initialize. */
    public static void showResources() throws IOException {
        setRoot("splash");
        Parent loadingScreen = scene.getRoot();
        FXMLLoader loader = new FXMLLoader(App.class.getResource("resources.fxml"));
        Parent resourcesScreen = loader.load();
        ResourcesController controller = loader.getController();
        controller.whenShelterMapReady(() -> Platform.runLater(() -> {
            // Leave the user's current screen alone if they navigated elsewhere
            // while the map was loading.
            if (scene.getRoot() == loadingScreen) {
                scene.setRoot(resourcesScreen);
            }
        }));
    }

    /** Opens a resource link in the user's default browser. */
    public static void openWebPage(String url) {
        if (hostServices != null) {
            hostServices.showDocument(url);
        }
    }

    /** Loads a screen from the existing FXML resources. */
    private static Parent loadFXML(String fxml) throws IOException {
        return new FXMLLoader(App.class.getResource(fxml + ".fxml")).load();
    }

    /** Preserves the map demonstration as an optional launch mode. */
    private void showMapDemo(Stage stage) throws IOException {
        FXMLLoader loader = new FXMLLoader(App.class.getResource("map_view.fxml"));
        Parent root = loader.load();
        Address userAddress = new Address("1 Vendue Range", "Charleston", "SC", "29401");
        Address shelterAddress = new Address("2950 Carner Avenue", "North Charleston", "SC", "29405");
        scene = new Scene(root, 900, 650);
        stage.setScene(scene);
        stage.setTitle("Hurricane Relief Map");
        stage.show();
         MapController controller = loader.getController();
        controller.showRouteOnMap(userAddress, shelterAddress);
    }

    /** Launches JavaFX. */
    public static void main(String[] args) {
        launch(args);
    }
}
