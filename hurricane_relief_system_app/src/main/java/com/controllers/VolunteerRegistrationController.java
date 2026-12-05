package com.controllers;

import java.util.ArrayList;

import com.hurricane_relief_system.App;
import com.model.CommunicationManager;
import com.model.Coordinator;
import com.model.Credential;
import com.model.CredentialType;
import com.model.HurricaneReliefApplication;
import com.model.Location;
import com.model.User;
import com.model.Volunteer;

import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

/**
 * Controller for volunteer registration. An aid requester uses it to become a
 * volunteer, and a volunteer uses it to edit their volunteer profile.
 * @author Nicolas Gauvin
 */
public class VolunteerRegistrationController {

    /** Skills that match the volunteer matching rules in Coordinator.isQualified, plus a few common ones. */
    private static final String[] SKILLS = {"First Aid", "Animal Care", "Food Distribution", "Shelter Assistance",
            "Transportation", "Medical Supply Delivery", "Construction", "Debris Removal", "Childcare",
            "Search and Rescue Support"};
    private static final String[] DISTANCES = {"No limit", "25 miles", "50 miles", "100 miles", "Other distance"};
    private static final String VEHICLE = "Vehicle: ";
    private static final String EQUIPMENT = "Equipment: ";

    @FXML private SharedNavigationController navigationController;
    @FXML private Label breadcrumb;
    @FXML private Label pageTitle;
    @FXML private Label pageDescription;
    @FXML private FlowPane skillOptions;
    @FXML private TextField otherSkills;
    @FXML private FlowPane credentialOptions;
    @FXML private TextField vehicles;
    @FXML private TextField equipment;
    @FXML private RadioButton availableNow;
    @FXML private RadioButton notAvailable;
    @FXML private ComboBox<String> travelDistance;
    @FXML private VBox customDistanceBox;
    @FXML private TextField customDistance;
    @FXML private TextField street;
    @FXML private TextField unit;
    @FXML private TextField city;
    @FXML private ComboBox<String> state;
    @FXML private TextField zip;
    @FXML private CheckBox backgroundConsent;
    @FXML private Label approvalNote;
    @FXML private Label feedback;
    @FXML private Button submitButton;

    private ArrayList<CheckBox> skillBoxes = new ArrayList<CheckBox>();
    private ArrayList<CheckBox> credentialBoxes = new ArrayList<CheckBox>();
    private User user;
    private Volunteer existing;
    private boolean saving;

    /**
     * Builds the checkbox lists and fills in any saved volunteer information.
     */
    @FXML
    private void initialize() {
        navigationController.setActivePage("account");
        for (String skill : SKILLS) {
            CheckBox box = new CheckBox(skill);
            skillBoxes.add(box);
            skillOptions.getChildren().add(box);
        }
        for (CredentialType type : CredentialType.values()) {
            CheckBox box = new CheckBox(words(type.name()));
            box.setUserData(type);
            credentialBoxes.add(box);
            credentialOptions.getChildren().add(box);
        }
        ToggleGroup availability = new ToggleGroup();
        availableNow.setToggleGroup(availability);
        notAvailable.setToggleGroup(availability);
        availableNow.setSelected(true);
        travelDistance.getItems().setAll(DISTANCES);
        travelDistance.setValue("25 miles");
        travelDistance.valueProperty().addListener((observable, oldValue, newValue) -> {
            boolean custom = "Other distance".equals(newValue);
            customDistanceBox.setVisible(custom);
            customDistanceBox.setManaged(custom);
        });
        state.getItems().setAll(AccountFormHelper.STATES);

        user = HurricaneReliefApplication.getInstance().getCurrentUser();
        if (user == null || user instanceof Coordinator) {
            submitButton.setDisable(true);
            showError(user == null ? "Please sign in to register as a volunteer."
                    : "Coordinator accounts can't register as volunteers.");
            return;
        }
        fillAddress(user.getLocation());
        if (user instanceof Volunteer) {
            existing = App.getCurrentVolunteer();
            if (existing == null) {
                existing = (Volunteer) user;
            }
            loadVolunteer(existing);
        } else {
            approvalNote.setText("After you submit, your account becomes a volunteer account. Requests you already "
                    + "made stay saved for coordinators, but My Requests will show your volunteer dashboard instead.");
        }
    }

    /**
     * Fills the form with a volunteer's saved profile.
     * @param volunteer the signed-in volunteer
     */
    private void loadVolunteer(Volunteer volunteer) {
        breadcrumb.setText("Home / My Account / Volunteer Profile");
        pageTitle.setText("Edit Volunteer Profile");
        pageDescription.setText("Keep your specialties, credentials, and availability up to date so you get the right requests.");
        submitButton.setText("Save Volunteer Profile");
        backgroundConsent.setSelected(true);
        backgroundConsent.setDisable(true);
        if (volunteer.isVerified()) {
            approvalNote.setText("Approval status: Approved. New credentials stay Pending until a coordinator reviews them.");
        } else {
            approvalNote.setText("Approval status: Pending coordinator review.");
        }

        ArrayList<String> extraSkills = new ArrayList<String>();
        if (volunteer.getSkills() != null) {
            for (String skill : volunteer.getSkills()) {
                boolean found = false;
                for (CheckBox box : skillBoxes) {
                    if (box.getText().equalsIgnoreCase(skill)) {
                        box.setSelected(true);
                        found = true;
                    }
                }
                if (!found) {
                    extraSkills.add(skill);
                }
            }
        }
        otherSkills.setText(String.join(", ", extraSkills));

        if (volunteer.getCredentials() != null) {
            for (Credential credential : volunteer.getCredentials()) {
                for (CheckBox box : credentialBoxes) {
                    if (box.getUserData() == credential.getType()) {
                        box.setSelected(true);
                        box.setText(words(credential.getType().name()) + " (" + credential.getStatus() + ")");
                    }
                }
            }
        }

        ArrayList<String> vehicleList = new ArrayList<String>();
        ArrayList<String> equipmentList = new ArrayList<String>();
        if (volunteer.getSupplies() != null) {
            for (String supply : volunteer.getSupplies()) {
                if (supply.startsWith(VEHICLE)) {
                    vehicleList.add(supply.substring(VEHICLE.length()));
                } else if (supply.startsWith(EQUIPMENT)) {
                    equipmentList.add(supply.substring(EQUIPMENT.length()));
                } else {
                    equipmentList.add(supply);
                }
            }
        }
        vehicles.setText(String.join(", ", vehicleList));
        equipment.setText(String.join(", ", equipmentList));

        if (volunteer.isAvailability()) {
            availableNow.setSelected(true);
        } else {
            notAvailable.setSelected(true);
        }
        double miles = volunteer.getTravelDistance();
        if (miles <= 0) {
            travelDistance.setValue("No limit");
        } else if (miles == 25 || miles == 50 || miles == 100) {
            travelDistance.setValue((int) miles + " miles");
        } else {
            travelDistance.setValue("Other distance");
            customDistance.setText(String.valueOf(miles));
        }
    }

    /**
     * Puts a saved location into the address fields.
     * @param location the saved location, or null
     */
    private void fillAddress(Location location) {
        if (location == null) {
            return;
        }
        street.setText(AccountFormHelper.text(location.getStreetAddress()));
        if (location.getApartmentNum() > 0) {
            unit.setText(String.valueOf(location.getApartmentNum()));
        }
        city.setText(AccountFormHelper.text(location.getCity()));
        String savedState = location.getState();
        if (savedState != null && !savedState.isEmpty()) {
            if (!state.getItems().contains(savedState)) {
                state.getItems().add(savedState);
            }
            state.setValue(savedState);
        }
        zip.setText(AccountFormHelper.text(location.getZipcode()));
    }

    /**
     * Checks the form, confirms the account change, and saves the volunteer profile.
     */
    @FXML
    private void submit() {
        if (saving || user == null || !validate()) {
            return;
        }
        if (existing == null) {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                    "Your account will become a volunteer account. A coordinator must approve your "
                    + "credentials and background check before you can accept requests.",
                    ButtonType.CANCEL, ButtonType.OK);
            confirm.initOwner(submitButton.getScene().getWindow());
            confirm.setHeaderText("Register as a volunteer?");
            if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
                return;
            }
        }

        String streetValue = street.getText().trim();
        int apartment = unit.getText().isBlank() ? 0 : Integer.parseInt(unit.getText().trim());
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
        Thread thread = new Thread(lookup, "volunteer-address-lookup");
        thread.setDaemon(true);
        thread.start();
    }

    /**
     * Builds the volunteer and saves it.
     * @param location the volunteer's home base
     */
    private void finishSave(Location location) {
        ArrayList<String> skills = new ArrayList<String>();
        for (CheckBox box : skillBoxes) {
            if (box.isSelected()) {
                skills.add(box.getText());
            }
        }
        for (String skill : splitList(otherSkills.getText())) {
            if (!skills.contains(skill)) {
                skills.add(skill);
            }
        }

        ArrayList<Credential> credentials = new ArrayList<Credential>();
        for (CheckBox box : credentialBoxes) {
            if (box.isSelected()) {
                CredentialType type = (CredentialType) box.getUserData();
                credentials.add(new Credential(type, savedStatus(type)));
            }
        }

        ArrayList<String> supplies = new ArrayList<String>();
        for (String vehicle : splitList(vehicles.getText())) {
            supplies.add(VEHICLE + vehicle);
        }
        for (String item : splitList(equipment.getText())) {
            supplies.add(EQUIPMENT + item);
        }

        boolean verified = existing != null && existing.isVerified();
        boolean dispatched = existing != null && existing.isDispatched();
        double hours = existing == null ? 0 : existing.getVolunteerHours();
        Volunteer volunteer = new Volunteer(user.getFirstName(), user.getLastName(), user.getUserId(),
                user.getEmail(), user.getPhone(), location, user.getBirthDate(), user.getUserName(),
                user.getPassword(), user.getNotificationPreference(), user.getEmergencyContacts(),
                availableNow.isSelected(), travelMiles(), skills, credentials, supplies, verified, dispatched, hours);

        if (!HurricaneReliefApplication.getInstance().updateAccount(volunteer)) {
            showError("Your volunteer profile could not be saved. Please try again.");
            return;
        }
        String heading;
        if (existing == null) {
            CommunicationManager.getInstance().notifyUsers(AccountFormHelper.reviewers(), "New volunteer to review",
                    volunteer.getFirstName() + " " + volunteer.getLastName() + " registered as a volunteer. "
                    + "Review their credentials and background check on the Volunteer Approvals screen.");
            heading = "Thanks for registering! A coordinator will review your profile.";
        } else {
            heading = "Your volunteer profile has been saved.";
        }
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(submitButton.getScene().getWindow());
        alert.setTitle("Volunteer Profile");
        alert.setHeaderText(heading);
        alert.setContentText("You can check your approval status on My Account.");
        alert.showAndWait();
        AccountFormHelper.goToMyAccount();
    }

    /**
     * Keeps the status of a credential the volunteer already had. New ones start as Pending.
     * @param type the credential type
     * @return the status to save
     */
    private String savedStatus(CredentialType type) {
        if (existing != null && existing.getCredentials() != null) {
            for (Credential credential : existing.getCredentials()) {
                if (credential.getType() == type && credential.getStatus() != null) {
                    return credential.getStatus();
                }
            }
        }
        return "Pending";
    }

    /**
     * Gets the travel distance in miles. 0 means no limit.
     * @return the travel distance
     */
    private double travelMiles() {
        String choice = travelDistance.getValue();
        if ("No limit".equals(choice)) {
            return 0;
        }
        if ("Other distance".equals(choice)) {
            return Double.parseDouble(customDistance.getText().trim());
        }
        return Double.parseDouble(choice.replace(" miles", ""));
    }

    /**
     * Checks the required fields and shows the first problem.
     * @return true if the form can be saved
     */
    private boolean validate() {
        boolean anySkill = !splitList(otherSkills.getText()).isEmpty();
        for (CheckBox box : skillBoxes) {
            anySkill = anySkill || box.isSelected();
        }
        for (CheckBox box : credentialBoxes) {
            anySkill = anySkill || box.isSelected();
        }
        if (!anySkill) {
            return invalid("Choose at least one specialty or credential.");
        }
        if (travelDistance.getValue() == null) {
            return invalid("Choose how far you will travel.");
        }
        if ("Other distance".equals(travelDistance.getValue())) {
            try {
                double miles = Double.parseDouble(customDistance.getText().trim());
                if (miles <= 0 || miles > 1000) {
                    return invalid("Enter a travel distance from 1 to 1000 miles.");
                }
            } catch (NumberFormatException exception) {
                return invalid("Enter the travel distance as a number of miles.");
            }
        }
        if (street.getText().isBlank() || city.getText().isBlank() || state.getValue() == null) {
            return invalid("Enter your street address, city, and state.");
        }
        if (!zip.getText().trim().matches("\\d{5}")) {
            return invalid("Enter a 5-digit ZIP code.");
        }
        if (!unit.getText().isBlank() && !unit.getText().trim().matches("\\d{1,9}")) {
            return invalid("Use numbers only for the apartment or unit.");
        }
        if (!backgroundConsent.isSelected()) {
            return invalid("You must agree to a background check to volunteer.");
        }
        return true;
    }

    /**
     * Splits a comma separated list into entries.
     * @param text the text to split
     * @return the nonempty entries
     */
    private ArrayList<String> splitList(String text) {
        ArrayList<String> entries = new ArrayList<String>();
        if (text == null) {
            return entries;
        }
        for (String entry : text.split(",")) {
            if (!entry.trim().isEmpty()) {
                entries.add(entry.trim());
            }
        }
        return entries;
    }

    /**
     * Changes an enum name like SEARCH_AND_RESCUE into "Search And Rescue".
     * @param name the enum name
     * @return the formatted name
     */
    private static String words(String name) {
        StringBuilder text = new StringBuilder();
        for (String part : name.toLowerCase().split("_")) {
            if (text.length() > 0) {
                text.append(' ');
            }
            text.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return text.toString();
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

    private void setSaving(boolean active) {
        saving = active;
        submitButton.setDisable(active);
    }

    private boolean invalid(String message) {
        showError(message);
        return false;
    }

    private void showError(String message) {
        showMessage(message, true);
    }

    private void showMessage(String message, boolean error) {
        feedback.setText(message);
        feedback.getStyleClass().removeAll("form-error", "form-success");
        feedback.getStyleClass().add(error ? "form-error" : "form-success");
        feedback.setVisible(true);
        feedback.setManaged(true);
    }
}
