package com.controllers;

import java.time.LocalDate;
import java.util.ArrayList;

import com.hurricane_relief_system.AccountViewData;
import com.hurricane_relief_system.App;
import com.model.HurricaneReliefApplication;
import com.model.Location;
import com.model.User;
import com.model.Volunteer;

import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/**
 * Controller for the Edit Profile screen. Users can change their personal
 * information, address, emergency contact, and password.
 * @author Nicolas Gauvin
 */
public class EditAccountController {

    @FXML private SharedNavigationController navigationController;
    @FXML private ScrollPane scroll;
    @FXML private TextField firstName;
    @FXML private TextField lastName;
    @FXML private DatePicker birthDate;
    @FXML private TextField phone;
    @FXML private TextField email;
    @FXML private ComboBox<String> notificationPreference;
    @FXML private TextField street;
    @FXML private TextField unit;
    @FXML private TextField city;
    @FXML private ComboBox<String> state;
    @FXML private TextField zip;
    @FXML private TextField contactName;
    @FXML private TextField contactPhone;
    @FXML private TextField contactEmail;
    @FXML private VBox passwordSection;
    @FXML private PasswordField currentPassword;
    @FXML private PasswordField newPassword;
    @FXML private PasswordField confirmPassword;
    @FXML private Label feedback;
    @FXML private Button saveButton;

    private User user;
    private boolean saving;

    /**
     * Fills the form with the signed-in user's saved information.
     */
    @FXML
    private void initialize() {
        navigationController.setActivePage("account");
        state.getItems().setAll(AccountFormHelper.STATES);
        notificationPreference.getItems().setAll(AccountFormHelper.NOTIFICATION_CHOICES);
        birthDate.setDayCellFactory(picker -> new DateCell() {
            @Override
            public void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                setDisable(empty || date.isAfter(LocalDate.now()));
            }
        });

        user = HurricaneReliefApplication.getInstance().getCurrentUser();
        // Coordinators approve volunteers through the volunteer manager's copy, so start from
        // that copy to keep the newest approval and credential status.
        if (user instanceof Volunteer && App.getCurrentVolunteer() != null) {
            user = App.getCurrentVolunteer();
        }
        if (user == null) {
            saveButton.setDisable(true);
            showError("Please sign in to edit your profile.");
            return;
        }
        firstName.setText(AccountFormHelper.text(user.getFirstName()));
        lastName.setText(AccountFormHelper.text(user.getLastName()));
        birthDate.setValue(user.getBirthDate());
        phone.setText(AccountFormHelper.text(user.getPhone()));
        email.setText(AccountFormHelper.text(user.getEmail()));
        notificationPreference.setValue(AccountFormHelper.choiceFor(user.getNotificationPreference()));

        Location location = user.getLocation();
        if (location != null) {
            street.setText(AccountFormHelper.text(location.getStreetAddress()));
            if (location.getApartmentNum() > 0) {
                unit.setText(String.valueOf(location.getApartmentNum()));
            }
            city.setText(AccountFormHelper.text(location.getCity()));
            if (location.getState() != null && !location.getState().isEmpty()) {
                if (!state.getItems().contains(location.getState())) {
                    state.getItems().add(location.getState());
                }
                state.setValue(location.getState());
            }
            zip.setText(AccountFormHelper.text(location.getZipcode()));
        }

        AccountViewData data = AccountViewData.from(user);
        if (!data.emergencyContacts().isEmpty()) {
            AccountViewData.EmergencyContact contact = data.emergencyContacts().get(0);
            contactName.setText(AccountFormHelper.text(contact.name()));
            contactPhone.setText(AccountFormHelper.text(contact.phone()));
            contactEmail.setText(AccountFormHelper.text(contact.email()));
        }
    }

    /**
     * Scrolls down to the password fields. Used by the Change Password link on My Account.
     */
    public void focusPassword() {
        Platform.runLater(() -> {
            scroll.setVvalue(1);
            currentPassword.requestFocus();
        });
    }

    /**
     * Checks the form, finds the address if it changed, and saves the account.
     */
    @FXML
    private void save() {
        if (saving || user == null || !validate()) {
            return;
        }
        String streetValue = street.getText().trim();
        if (streetValue.isEmpty()) {
            finishSave(null);
            return;
        }
        int apartment = apartmentNumber();
        String cityValue = city.getText().trim();
        String stateValue = state.getValue();
        String zipValue = zip.getText().trim();
        if (AccountFormHelper.sameAddress(user.getLocation(), streetValue, apartment, cityValue, stateValue, zipValue)) {
            finishSave(user.getLocation());
            return;
        }

        setSaving(true);
        showMessage("Checking your address...", false);
        Task<Location> lookup = new Task<Location>() {
            @Override
            protected Location call() throws Exception {
                return AccountFormHelper.findLocation(streetValue, apartment, cityValue, stateValue, zipValue);
            }
        };
        lookup.setOnSucceeded(event -> {
            setSaving(false);
            finishSave(lookup.getValue());
        });
        lookup.setOnFailed(event -> {
            setSaving(false);
            showError("We couldn't find that address. Check it and your internet connection, then try again.");
        });
        Thread thread = new Thread(lookup, "profile-address-lookup");
        thread.setDaemon(true);
        thread.start();
    }

    /**
     * Builds the updated account and saves it.
     * @param location the user's location, or null if no address was entered
     */
    private void finishSave(Location location) {
        String password = user.getPassword();
        if (!newPassword.getText().isEmpty()) {
            password = newPassword.getText();
        }
        ArrayList<String> contacts = AccountFormHelper.contactList(contactName.getText().trim(),
                contactPhone.getText().trim(), contactEmail.getText().trim());
        User updated = AccountFormHelper.withProfile(user, firstName.getText().trim(), lastName.getText().trim(),
                email.getText().trim(), phone.getText().trim(), location, birthDate.getValue(), password,
                AccountFormHelper.notificationFor(notificationPreference.getValue()), contacts);

        if (!HurricaneReliefApplication.getInstance().updateAccount(updated)) {
            showError("Your changes could not be saved. Please try again.");
            return;
        }
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(saveButton.getScene().getWindow());
        alert.setTitle("Profile Updated");
        alert.setHeaderText("Your profile has been updated.");
        alert.showAndWait();
        AccountFormHelper.goToMyAccount();
    }

    /**
     * Checks the required fields and shows the first problem.
     * @return true if the form can be saved
     */
    private boolean validate() {
        if (firstName.getText().isBlank() || lastName.getText().isBlank() || birthDate.getValue() == null
                || phone.getText().isBlank() || email.getText().isBlank()
                || contactName.getText().isBlank() || contactPhone.getText().isBlank()
                || notificationPreference.getValue() == null) {
            return invalid("Complete all required fields marked with *.");
        }
        if (birthDate.getValue().isAfter(LocalDate.now())) {
            return invalid("Date of birth must be in the past.");
        }
        if (!AccountFormHelper.isEmail(email.getText().trim())) {
            return invalid("Enter a valid email address.");
        }
        if (!AccountFormHelper.isPhone(phone.getText()) || !AccountFormHelper.isPhone(contactPhone.getText())) {
            return invalid("Enter a valid 10-digit phone number for you and your emergency contact.");
        }
        if (!contactEmail.getText().isBlank() && !AccountFormHelper.isEmail(contactEmail.getText().trim())) {
            return invalid("Enter a valid emergency contact email address, or leave it blank.");
        }

        boolean anyAddress = !street.getText().isBlank() || !unit.getText().isBlank() || !city.getText().isBlank()
                || state.getValue() != null || !zip.getText().isBlank();
        if (anyAddress) {
            if (street.getText().isBlank() || city.getText().isBlank() || state.getValue() == null) {
                return invalid("Enter a street address, city, and state, or clear the address fields.");
            }
            if (!zip.getText().trim().matches("\\d{5}")) {
                return invalid("Enter a 5-digit ZIP code.");
            }
            if (!unit.getText().isBlank() && !unit.getText().trim().matches("\\d{1,9}")) {
                return invalid("Use numbers only for the apartment or unit.");
            }
        }

        boolean changingPassword = !newPassword.getText().isEmpty() || !confirmPassword.getText().isEmpty();
        if (changingPassword) {
            if (!currentPassword.getText().equals(user.getPassword())) {
                return invalid("Your current password is not correct.");
            }
            if (newPassword.getText().length() < 8) {
                return invalid("Your new password must be at least 8 characters.");
            }
            if (!newPassword.getText().equals(confirmPassword.getText())) {
                return invalid("The new passwords do not match.");
            }
        }
        return true;
    }

    /**
     * Gets the apartment number, or 0 if it was left blank.
     * @return the apartment number
     */
    private int apartmentNumber() {
        if (unit.getText().isBlank()) {
            return 0;
        }
        return Integer.parseInt(unit.getText().trim());
    }

    /**
     * Disables the form while the address is checked.
     * @param active true while saving
     */
    private void setSaving(boolean active) {
        saving = active;
        saveButton.setDisable(active);
    }

    /**
     * Returns to My Account without saving.
     */
    @FXML
    private void cancel() {
        if (!saving) {
            AccountFormHelper.goToMyAccount();
        }
    }

    /**
     * Shows a validation problem.
     * @param message the problem
     * @return false so validate can return it directly
     */
    private boolean invalid(String message) {
        showError(message);
        return false;
    }

    /**
     * Shows an error message under the form.
     * @param message the message
     */
    private void showError(String message) {
        showMessage(message, true);
    }

    /**
     * Shows an error or progress message under the form.
     * @param message the message
     * @param error true to style it as an error
     */
    private void showMessage(String message, boolean error) {
        feedback.setText(message);
        feedback.getStyleClass().removeAll("form-error", "form-success");
        feedback.getStyleClass().add(error ? "form-error" : "form-success");
        feedback.setVisible(true);
        feedback.setManaged(true);
    }
}
