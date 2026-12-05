package com.controllers;

import java.util.ArrayList;

import com.model.CommunicationManager;
import com.model.Coordinator;
import com.model.CoordinatorRole;
import com.model.DataLoader;
import com.model.HurricaneReliefApplication;
import com.model.User;

import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

/**
 * Controller for the coordinator application. The application is sent to the
 * aid coordinators' inbox, and an aid coordinator grants the role on the
 * Volunteer Approvals screen.
 * @author Nicolas Gauvin
 */
public class CoordinatorApplicationController {

    private static final String[] ROLES = {"Aid Coordinator", "Volunteer Coordinator", "Shelter Coordinator"};
    private static final String[] DESCRIPTIONS = {
        "Reviews incoming requests, sets urgency, and dispatches volunteers.",
        "Approves volunteer credentials and background checks and keeps track of volunteers.",
        "Manages a shelter's information, capacity, and check-ins."};

    @FXML private SharedNavigationController navigationController;
    @FXML private ComboBox<String> role;
    @FXML private Label roleDescription;
    @FXML private TextField organization;
    @FXML private TextArea experience;
    @FXML private CheckBox agree;
    @FXML private Label feedback;
    @FXML private Button submitButton;

    private User user;

    /**
     * Sets up the role choices.
     */
    @FXML
    private void initialize() {
        navigationController.setActivePage("account");
        role.getItems().setAll(ROLES);
        role.valueProperty().addListener((observable, oldValue, newValue) -> {
            for (int i = 0; i < ROLES.length; i++) {
                if (ROLES[i].equals(newValue)) {
                    roleDescription.setText(DESCRIPTIONS[i]);
                }
            }
        });
        user = HurricaneReliefApplication.getInstance().getCurrentUser();
        if (user == null || user instanceof Coordinator) {
            submitButton.setDisable(true);
            showError(user == null ? "Please sign in to apply." : "You already have a coordinator account.");
        }
    }

    /**
     * Sends the application to the aid coordinators.
     */
    @FXML
    private void submit() {
        if (user == null || user instanceof Coordinator) {
            return;
        }
        if (role.getValue() == null) {
            showError("Choose the coordinator role you are applying for.");
            return;
        }
        if (experience.getText().trim().length() < 20) {
            showError("Describe your experience in at least a sentence or two.");
            return;
        }
        if (experience.getText().trim().length() > 1500) {
            showError("Keep your experience to 1,500 characters or fewer.");
            return;
        }
        if (!agree.isSelected()) {
            showError("Check the box to agree to the coordinator responsibilities.");
            return;
        }

        ArrayList<User> aidCoordinators = new ArrayList<User>();
        for (Coordinator coordinator : DataLoader.getCoordinators()) {
            if (coordinator.getRole() == CoordinatorRole.AID) {
                aidCoordinators.add(coordinator);
            }
        }
        if (aidCoordinators.isEmpty()) {
            showError("No aid coordinators are available to review applications right now.");
            return;
        }
        String org = organization.getText().trim().isEmpty() ? "None listed" : organization.getText().trim();
        String message = user.getFirstName() + " " + user.getLastName() + " (username: " + user.getUserName()
                + ") applied to be a " + role.getValue() + ". Organization: " + org + ". Experience: "
                + experience.getText().trim() + " Grant the role on the Volunteer Approvals screen if approved.";
        boolean sent;
        try {
            sent = CommunicationManager.getInstance().notifyUsers(aidCoordinators, "Coordinator application", message);
        } catch (IllegalArgumentException exception) {
            showError(exception.getMessage());
            return;
        }
        if (!sent) {
            showError("Your application could not be sent. Please try again.");
            return;
        }
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(submitButton.getScene().getWindow());
        alert.setTitle("Application Sent");
        alert.setHeaderText("Your application was sent to the aid coordinators.");
        alert.setContentText("You'll get a notification in your inbox when your role is approved. "
                + "Sign out and back in after that to use your coordinator tools.");
        alert.showAndWait();
        AccountFormHelper.goToMyAccount();
    }

    /**
     * Returns to My Account without applying.
     */
    @FXML
    private void cancel() {
        AccountFormHelper.goToMyAccount();
    }

    private void showError(String message) {
        feedback.setText(message);
        feedback.setVisible(true);
        feedback.setManaged(true);
    }
}
