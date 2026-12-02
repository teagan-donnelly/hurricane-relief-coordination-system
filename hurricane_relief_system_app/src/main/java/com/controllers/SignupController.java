package com.controllers;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.UUID;

import com.hurricane_relief_system.App;
import com.model.AidRequester;
import com.model.HurricaneReliefApplication;
import com.model.NotificationType;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.SVGPath;

/** Handles account creation from the sign-up form. */
public class SignupController {

    @FXML private TextField firstName;
    @FXML private TextField lastName;
    @FXML private DatePicker birthDate;
    @FXML private TextField phone;
    @FXML private TextField email;
    @FXML private TextField username;
    @FXML private PasswordField password;
    @FXML private PasswordField confirmPassword;
    @FXML private ComboBox<String> notificationPreference;
    @FXML private TextField passwordVisible;
    @FXML private TextField confirmPasswordVisible;
    @FXML private CheckBox showPassword;
    @FXML private TextField contactName;
    @FXML private TextField contactPhone;
    @FXML private TextField contactEmail;
    @FXML private CheckBox acceptTerms;
    @FXML private Label feedback;
    @FXML private SharedNavigationController navigationController;
    @FXML private StackPane photoContainer;
    @FXML private Label photoFallback;
    @FXML private ImageView stormPhoto;
    @FXML private Pane waveContainer;
    @FXML private SVGPath blueWave;
    @FXML private SVGPath sageWave;

    @FXML
    private void initialize() {
        navigationController.setActivePage("signup");
        notificationPreference.getItems().setAll(
                "Email and text messages", "Email only", "Text messages only");
        notificationPreference.getSelectionModel().selectFirst();
        passwordVisible.textProperty().bindBidirectional(password.textProperty());
        confirmPasswordVisible.textProperty().bindBidirectional(confirmPassword.textProperty());
        showPassword.selectedProperty().addListener((obs, oldValue, visible) -> updatePasswordVisibility(visible));
        birthDate.setDayCellFactory(view -> new javafx.scene.control.DateCell() {
            @Override
            public void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                setDisable(empty || date.isAfter(LocalDate.now()));
            }
        });
        Image photo = new Image(App.class.getResource(
                "/com/hurricane_relief_system/images/home-hero.png").toExternalForm(), false);
        stormPhoto.setImage(photo);
        stormPhoto.fitWidthProperty().bind(photoContainer.widthProperty());
        stormPhoto.fitHeightProperty().bind(photoContainer.heightProperty());
        stormPhoto.setVisible(true);
        stormPhoto.setManaged(true);
        photoFallback.setVisible(false);
        photoFallback.setManaged(false);
        waveContainer.widthProperty().addListener((obs, oldWidth, width) -> updateWaves(width.doubleValue()));
        updateWaves(waveContainer.getPrefWidth());
    }

    private void updatePasswordVisibility(boolean visible) {
        password.setVisible(!visible);
        password.setManaged(!visible);
        passwordVisible.setVisible(visible);
        passwordVisible.setManaged(visible);
        confirmPassword.setVisible(!visible);
        confirmPassword.setManaged(!visible);
        confirmPasswordVisible.setVisible(visible);
        confirmPasswordVisible.setManaged(visible);
    }

    private void updateWaves(double width) {
        if (width <= 0) {
            return;
        }
        blueWave.setContent(String.format(java.util.Locale.ROOT,
                "M0,32 Q%.1f,-12 %.1f,30 T%.1f,32 L%.1f,100 L0,100 Z",
                width * 0.25, width * 0.5, width, width));
        sageWave.setContent(String.format(java.util.Locale.ROOT,
                "M0,58 Q%.1f,20 %.1f,56 T%.1f,58 L%.1f,100 L0,100 Z",
                width * 0.25, width * 0.5, width, width));
    }

    @FXML
    private void createAccount() throws IOException {
        String first = value(firstName);
        String last = value(lastName);
        String emailAddress = value(email);
        String phoneNumber = value(phone);
        String userName = value(username);
        String contact = value(contactName);
        String contactNumber = value(contactPhone);
        String contactAddress = value(contactEmail);
        String chosenPassword = password.getText();

        if (first.isEmpty() || last.isEmpty() || birthDate.getValue() == null
                || emailAddress.isEmpty() || phoneNumber.isEmpty() || userName.isEmpty()
                || chosenPassword.isEmpty() || contact.isEmpty() || contactNumber.isEmpty()) {
            showError("Complete all required fields before creating your account.");
            return;
        }
        if (birthDate.getValue().isAfter(LocalDate.now())) {
            showError("Date of birth must be in the past.");
            return;
        }
        if (!emailAddress.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            showError("Enter a valid email address.");
            return;
        }
        if (digits(phoneNumber).length() < 10 || digits(contactNumber).length() < 10) {
            showError("Enter a valid 10-digit phone number for you and your emergency contact.");
            return;
        }
        if (!contactAddress.isEmpty() && !contactAddress.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            showError("Enter a valid emergency contact email address.");
            return;
        }
        if (chosenPassword.length() < 8) {
            showError("Your password must be at least 8 characters.");
            return;
        }
        if (!chosenPassword.equals(confirmPassword.getText())) {
            showError("The passwords do not match.");
            return;
        }
        if (!acceptTerms.isSelected()) {
            showError("Please agree to the Terms of Use and Privacy Policy.");
            return;
        }

        ArrayList<String> contacts = new ArrayList<>();
        String emergencyContact = contact + ": " + contactNumber;
        if (!contactAddress.isEmpty()) {
            emergencyContact += " (" + contactAddress + ")";
        }
        contacts.add(emergencyContact);

        NotificationType notification = selectedNotification();
        AidRequester requester = new AidRequester(first, last, UUID.randomUUID(), emailAddress,
                phoneNumber, null, birthDate.getValue(), userName, chosenPassword,
                notification, contacts, 1, null, new ArrayList<>());

        HurricaneReliefApplication application = HurricaneReliefApplication.getInstance();
        if (!application.registerRequester(requester)) {
            showError("That username is already in use, or the account could not be saved. Try another username.");
            return;
        }

        Alert success = new Alert(Alert.AlertType.INFORMATION);
        success.setTitle("Account Created");
        success.setHeaderText("Your account is ready");
        success.setContentText("You can now sign in with your new username and password.");
        success.showAndWait();
        App.setRoot("login");
    }

    private NotificationType selectedNotification() {
        String selection = notificationPreference.getValue();
        if ("Email only".equals(selection)) {
            return NotificationType.EMAIL;
        }
        if ("Text messages only".equals(selection)) {
            return NotificationType.SMS;
        }
        return NotificationType.EMAIL_AND_SMS;
    }

    private static String value(TextField field) {
        return field.getText() == null ? "" : field.getText().trim();
    }

    private static String digits(String phoneNumber) {
        return phoneNumber.replaceAll("\\D", "");
    }

    private void showError(String message) {
        feedback.setText(message);
        feedback.setManaged(true);
        feedback.setVisible(true);
    }

    @FXML
    private void navigate(ActionEvent event) throws IOException {
        String destination = String.valueOf(((javafx.scene.Node) event.getSource()).getUserData());
        switch (destination) {
            case "home":
                App.setRoot("home");
                break;
            case "resources":
                App.showResources();
                break;
            case "request-help":
                App.setRoot("relief-request");
                break;
            case "my-requests":
                App.showMyRequests();
                break;
            case "login":
                App.setRoot("login");
                break;
            default:
                Alert information = new Alert(Alert.AlertType.INFORMATION);
                information.setHeaderText(destination.replace('-', ' '));
                information.setContentText("This information will be available soon.");
                information.showAndWait();
                break;
        }
    }
}
