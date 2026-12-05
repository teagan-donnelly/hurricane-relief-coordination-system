package com.controllers;

import java.io.IOException;
import java.util.Optional;
import java.util.Random;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;

import com.hurricane_relief_system.App;
import com.model.Coordinator;
import com.model.HurricaneReliefApplication;
import com.model.User;

/**
 * Controller for the login screen.
 */
public class LoginController {

    @FXML
    private TextField txt_username;

    @FXML
    private PasswordField txt_password;

    @FXML
    private TextField txt_password_visible;

    @FXML
    private CheckBox chk_remember_me;

    @FXML
    private CheckBox chk_show_password;

    @FXML
    private Label lbl_error;

    @FXML private SharedNavigationController navigationController;

    /**
     * Runs when the screen is loaded.
     * Links the hidden and visible password boxes so they always have the same text.
     */
    @FXML
    private void initialize() {
        navigationController.setActivePage("login");
        txt_password_visible.textProperty().bindBidirectional(txt_password.textProperty());
    }

    /**
     * Tries to log the user in when the Sign In button is clicked.
     * @param event The button click
     * @throws IOException if the user home screen cannot be loaded
     */
    @FXML
    private void btnLoginClicked(ActionEvent event) throws IOException {
        String username = txt_username.getText().trim();
        String password = txt_password.getText();

        if (username.isEmpty() || password.isEmpty()) {
            showError("Please enter your username and password.");
            return;
        }

        HurricaneReliefApplication hra = HurricaneReliefApplication.getInstance();

        if (!hra.login(username, password)) {
            showError("Invalid login credentials");
            return;
        }

        // Coordinators can see other users' personal information, so they need a second step.
        if (hra.getCurrentUser() instanceof Coordinator && !checkVerificationCode(hra.getCurrentUser())) {
            hra.logout();
            showError("Sign-in canceled. Coordinators must enter the verification code to sign in.");
            return;
        }

        if (hra.getCurrentUser() instanceof Coordinator) {
            CoordinatorNavigation.show(txt_username.getScene());
        } else {
            App.showSignedInHome();
        }
    }

    /**
     * Asks a coordinator for a one-time 6-digit code. The app has no email or text
     * service, so the code is printed to the console and shown as a demo hint.
     * @param user the coordinator signing in
     * @return true if the right code was entered within 3 tries
     */
    private boolean checkVerificationCode(User user) {
        String code = String.format("%06d", new Random().nextInt(1000000));
        System.out.println("Verification code for " + user.getUserName() + ": " + code);
        String hint = "We sent a 6-digit code to the email and phone on your account.";
        for (int attempt = 1; attempt <= 3; attempt++) {
            TextInputDialog dialog = new TextInputDialog();
            if (txt_username.getScene() != null) {
                dialog.initOwner(txt_username.getScene().getWindow());
            }
            dialog.setTitle("Verification Code");
            dialog.setHeaderText("Enter your verification code");
            dialog.setContentText(hint + "\n(Demo code: " + code + ")\nCode:");
            Optional<String> entered = dialog.showAndWait();
            if (entered.isEmpty()) {
                return false;
            }
            if (code.equals(entered.get().trim())) {
                return true;
            }
            hint = "That code didn't match. Try again (" + (3 - attempt) + " tries left).";
        }
        return false;
    }

    /**
     * Shows or hides the password depending on the show password checkbox.
     */
    @FXML
    private void togglePassword() {
        boolean show = chk_show_password.isSelected();

        txt_password_visible.setVisible(show);
        txt_password_visible.setManaged(show);
        txt_password.setVisible(!show);
        txt_password.setManaged(!show);
    }

    /**
     * Switches back to the home screen.
     * @throws IOException if the home screen cannot be loaded
     */
    @FXML
    private void switchToPrimary() throws IOException {
        App.setRoot("home");
    }

    /**
     * Switches to the resources screen.
     * @throws IOException if the resources screen cannot be loaded
     */
    @FXML
    private void switchToResources() throws IOException {
        App.showResources();
    }

    /** Opens the help request form. */
    @FXML
    private void switchToRequestHelp() throws IOException {
        App.setRoot("relief-request");
    }

    @FXML
    private void switchToMyRequests() throws IOException {
        if (HurricaneReliefApplication.getInstance().getCurrentUser() == null) {
            showError("Please sign in to view your requests.");
            return;
        }
        App.showMyRequests();
    }

    /**
     * Goes to the create account screen.
     * @throws IOException if the create account screen cannot be loaded
     */
    @FXML
    private void goToCreateAccount() throws IOException {
        App.setRoot("signup");
    }

    /**
     * Shows an error message above the Sign In button.
     * @param message The message to show
     */
    private void showError(String message) {
        lbl_error.setText(message);
        lbl_error.setVisible(true);
        lbl_error.setManaged(true);
    }
}
