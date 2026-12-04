package com.hurricane_relief_system;

import java.io.IOException;
import java.util.UUID;
import com.controllers.MapController;
import com.controllers.RequestFormController;
import com.location.Address;
import com.model.HurricaneReliefApplication;
import javafx.application.Application;
import javafx.application.HostServices;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/** Launches the homepage and handles navigation between the existing screens. */
public class App extends Application {

    private static Scene scene;
    private static HostServices hostServices;

    /** Starts the app, or the existing map demo when --map-demo is supplied. */
    @Override
    public void start(Stage stage) throws IOException {
        hostServices = getHostServices();
        if (getParameters().getRaw().contains("--map-demo")) {
            showMapDemo(stage);
            return;
        }
        scene = new Scene(loadFXML("home"), 1440, 1000);
        stage.setScene(scene);
        stage.setTitle("Hurricane Relief Coordination System");
        stage.setMinWidth(360);
        stage.setMinHeight(600);
        stage.show();
    }

    /** Changes the screen being displayed. */
    public static void setRoot(String fxml) throws IOException {
        scene.setRoot(loadFXML(fxml));
    }

    /** Opens the request form, using the saved request when an ID is supplied. */
    public static void openRequestForm(UUID requestID) throws IOException {
        if (HurricaneReliefApplication.getInstance().getCurrentUser() == null) {
            setRoot("login");
            return;
        }
        FXMLLoader loader = new FXMLLoader(App.class.getResource("request_form.fxml"));
        Parent root = loader.load();
        RequestFormController controller = loader.getController();
        controller.loadRequest(requestID);
        scene.setRoot(root);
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
