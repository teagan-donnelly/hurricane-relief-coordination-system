package com.controllers;

import com.hurricane_relief_system.App;
import com.model.*;
import java.io.IOException;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;

/** Front-end routing; leaves the application's existing model and App class intact. */
public final class CoordinatorNavigation {
    private CoordinatorNavigation() {}
    public static void show(Scene scene) throws IOException {
        User user = HurricaneReliefApplication.getInstance().getCurrentUser();
        if (!(user instanceof Coordinator)) {
            if (user == null) App.setRoot("login"); else App.showMyAccount();
            return;
        }
        CoordinatorRole role = ((Coordinator) user).getRole();
        if (role == null) throw new IllegalStateException("The coordinator has no role assigned.");
        String file = role == CoordinatorRole.VOLUNTEER ? "volunteer-coordinator.fxml"
            : role == CoordinatorRole.SHELTER ? "shelter-coordinator.fxml" : "aid-coordinator.fxml";
        FXMLLoader loader = new FXMLLoader(App.class.getResource(file));
        Parent page = loader.load();
        if (role == CoordinatorRole.AID) ((DonationsController) loader.getController()).configureForCoordinator();
        scene.setRoot(page);
    }
    public static void signOut(Scene scene) {
        HurricaneReliefApplication.getInstance().logout();
        try { App.setRoot("login"); }
        catch (IOException ex) { CoordinatorUi.error(scene, "You are signed out, but the login screen could not be opened."); }
    }
}
