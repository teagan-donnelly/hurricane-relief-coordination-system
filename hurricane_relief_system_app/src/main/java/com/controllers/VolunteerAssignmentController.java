package com.controllers;

import com.hurricane_relief_system.App;
import com.location.Address;
import com.model.CommunicationManager;
import com.model.HelpRequest;
import com.model.RequestStatus;
import com.model.Shelter;
import com.model.ShelterManager;
import com.model.User;
import com.model.Volunteer;
import com.model.VolunteerManager;
import java.io.File;
import java.io.IOException;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.stage.FileChooser;

/**
 * Shows a request before acceptance and the trip controls after acceptance.
 */
public class VolunteerAssignmentController {
    @FXML
    private SharedNavigationController navigationController;
    @FXML
    private Label title;
    @FXML
    private Label status;
    @FXML
    private Label requestInformation;
    @FXML
    private Label householdInformation;
    @FXML
    private Label contactInformation;
    @FXML
    private Label shelterInformation;
    @FXML
    private Label qualification;
    @FXML
    private Label feedback;
    @FXML
    private ScrollPane pageScroll;
    @FXML
    private Button acceptButton;
    @FXML
    private Button nextButton;
    @FXML
    private Button releaseButton;
    @FXML
    private Button shelterButton;
    @FXML
    private Button pickupButton;
    @FXML
    private Button shelterDirectionsButton;
    @FXML
    private Button exportButton;
    @FXML
    private Button messagesButton;
    @FXML
    private Button completeButton;
    @FXML
    private Button helpButton;
    @FXML
    private TextArea helpText;

    private HelpRequest request;
    private Volunteer volunteer;
    private Shelter shelter;
    private VolunteerManager manager = VolunteerManager.getInstance();

    /**
     * Displays the selected saved request.
     */
    public void configure(HelpRequest request) {
        this.request = request;
        feedback.managedProperty().bind(feedback.textProperty().isNotEmpty());
        feedback.visibleProperty().bind(feedback.managedProperty());
        volunteer = App.getCurrentVolunteer();
        navigationController.setActivePage("my-requests");
        render();
    }

    private void render() {
        boolean assigned = volunteer.getUserId().equals(request.getAssignedVolunteerID());
        boolean active = assigned && !manager.isClosed(request);
        RequestViewData data = RequestViewData.from(request);
        title.setText("Request " + data.id());
        status.setText(request.getRequestStatus().name().replace('_', ' '));
        requestInformation.setText(data.assistanceType() + "\n" + value(data.description())
                + "\n\nPickup: " + value(data.address())
                + "\nAccess instructions: " + value(data.accessInstructions()));
        householdInformation.setText("People needing help: " + data.totalPeople()
                + "\nHousehold: " + value(data.householdMembers())
                + "\nMedical needs: " + value(data.medicalNeeds()) + "\nPets: " + value(data.pets())
                + "\nYour vehicle / supplies: " + volunteerSupplies()
                + "\n\nBefore accepting, confirm that your vehicle and supplies can meet these needs.");
        contactInformation.setText("Contact details become available after you accept this request.");
        if (assigned) {
            User requester = request.getUser();
            if (requester != null) {
                String contacts = "";
                if (requester.getEmergencyContacts() != null) {
                    contacts = String.join("\n", requester.getEmergencyContacts());
                }
                contactInformation.setText(value(requester.getFirstName() + " " + requester.getLastName())
                        + "\nPhone: " + value(requester.getPhone()) + "\nEmail: " + value(requester.getEmail())
                        + "\nEmergency contact: " + value(contacts));
            }
        }
        shelter = new ShelterManager().findShelter(request.getSelectedShelterID());
        shelterInformation.setText("No shelter selected. Choose one if this request needs shelter transportation.");
        if (shelter != null) {
            shelterInformation.setText(shelter.getName() + "\n" + shelter.getLocation().getStreetAddress()
                    + ", " + shelter.getLocation().getCity() + "\nPeople spaces: " + shelter.getAvailableSpace()
                    + " | Pet spaces: " + shelter.getAvailablePetSpace());
        }
        String problem = manager.getAcceptanceProblem(volunteer, request);
        qualification.setText(manager.getMatchReason(volunteer, request));
        if (!assigned && !problem.isEmpty()) {
            qualification.setText(problem);
        }
        acceptButton.setVisible(!assigned && !manager.isClosed(request));
        acceptButton.setManaged(acceptButton.isVisible());
        acceptButton.setDisable(!problem.isEmpty());
        nextButton.setDisable(!active || request.getRequestStatus() == RequestStatus.IN_PROGRESS);
        if (request.getRequestStatus() == RequestStatus.EN_ROUTE) {
            nextButton.setText("I've Arrived");
        } else if (request.getRequestStatus() == RequestStatus.ARRIVED) {
            nextButton.setText("Start Assisting");
        } else if (request.getRequestStatus() == RequestStatus.IN_PROGRESS) {
            nextButton.setText("Assistance in Progress");
        } else {
            nextButton.setText("Start Travel");
        }
        releaseButton.setDisable(!active || (request.getRequestStatus() != RequestStatus.ASSIGNED
                && request.getRequestStatus() != RequestStatus.EN_ROUTE));
        shelterButton.setDisable(!active);
        pickupButton.setDisable(!assigned || request.getLocation() == null || volunteer.getLocation() == null);
        shelterDirectionsButton.setDisable(!assigned || shelter == null);
        exportButton.setDisable(!assigned);
        messagesButton.setDisable(!assigned);
        completeButton.setDisable(!active);
        helpButton.setDisable(!active);
        helpText.setDisable(!active);
    }

    /**
     * Accepts a request after confirming passenger, pet, and medical needs.
     */
    @FXML
    private void acceptRequest() {
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION,
                "Confirm that you can meet this request's passenger, pet, medical, and equipment needs.",
                ButtonType.CANCEL, ButtonType.OK);
        confirmation.setHeaderText("Accept this relief request?");
        confirmation.initOwner(acceptButton.getScene().getWindow());
        if (confirmation.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }
        try {
            if (!manager.acceptRequest(volunteer, request)) {
                showFeedback("The assignment was not saved. Please try again.");
                return;
            }
            showSavedUpdate("Volunteer assigned", volunteer.getFirstName() + " " + volunteer.getLastName()
                    + " accepted your request. Contact phone: " + value(volunteer.getPhone()));
        } catch (IllegalStateException exception) {
            showFeedback(exception.getMessage());
        }
        render();
    }

    /**
     * Saves the next travel or arrival step and notifies the requester.
     */
    @FXML
    private void nextStep() {
        RequestStatus next = RequestStatus.EN_ROUTE;
        if (request.getRequestStatus() == RequestStatus.EN_ROUTE) {
            next = RequestStatus.ARRIVED;
        } else if (request.getRequestStatus() == RequestStatus.ARRIVED) {
            next = RequestStatus.IN_PROGRESS;
        }
        try {
            if (!manager.updateAssignment(volunteer, request, next)) {
                showFeedback("The status was not saved. Please try again.");
                return;
            }
            showSavedUpdate("Assignment update", "Request status: " + next.name().replace('_', ' '));
        } catch (IllegalStateException exception) {
            showFeedback(exception.getMessage());
        }
        render();
    }

    /**
     * Returns the request to the open list if the volunteer cannot make the trip.
     */
    @FXML
    private void releaseRequest() {
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION,
                "The request will become available to another volunteer, and the requester will be notified.",
                ButtonType.CANCEL, ButtonType.OK);
        confirmation.setHeaderText("Release this assignment?");
        confirmation.initOwner(releaseButton.getScene().getWindow());
        if (confirmation.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }
        try {
            if (!manager.releaseAssignment(volunteer, request)) {
                showFeedback("The assignment could not be released. Please try again.");
                return;
            }
            showSavedUpdate("Volunteer assignment released", "The volunteer can no longer respond. "
                    + "Your request is available for reassignment.");
        } catch (IllegalStateException exception) {
            showFeedback(exception.getMessage());
        }
        render();
    }

    /**
     * Uses the existing permission check and shows its result in the GUI.
     */
    @FXML
    private void completeRequest() {
        if (!request.markComplete(volunteer)) {
            showFeedback("Permission denied: volunteers cannot complete relief requests. "
                    + "An authorized coordinator must approve completion. The request is unchanged.");
        }
    }

    /**
     * Saves a safety message for the requester and coordinators.
     */
    @FXML
    private void requestHelp() {
        try {
            if (!CommunicationManager.getInstance().requestHelp(volunteer, request, helpText.getText())) {
                showFeedback("Your safety message was not saved. Please try again. In an emergency, call 911.");
                return;
            }
            helpText.clear();
            showFeedback("Your safety / additional-help message was saved to the request conversation.");
        } catch (IllegalArgumentException | IllegalStateException exception) {
            showFeedback(exception.getMessage());
        }
    }

    private void showSavedUpdate(String title, String text) {
        if (CommunicationManager.getInstance().notifyRequest(request, title, text)) {
            showFeedback("Saved. Request participants were notified in the app.");
        } else {
            showFeedback("The assignment was saved, but its notification could not be saved. "
                    + "Use the request conversation to follow up.");
        }
        navigationController.refreshInbox();
    }

    /**
     * Opens the existing shelter filters for this assignment.
     */
    @FXML
    private void chooseShelter() {
        App.showShelterSearch(request);
    }

    /**
     * Shows the existing map from the volunteer's location to pickup.
     */
    @FXML
    private void pickupDirections() {
        App.showShelterDirections(toAddress(volunteer.getLocation()), toAddress(request.getLocation()));
    }

    /**
     * Shows the existing map from pickup to the selected shelter.
     */
    @FXML
    private void shelterDirections() {
        if (shelter != null) {
            App.showShelterDirections(toAddress(request.getLocation()), toAddress(shelter.getLocation()));
        }
    }

    /**
     * Writes the existing trip export in a background task so directions cannot freeze the screen.
     */
    @FXML
    private void exportTrip() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save Trip Information");
        chooser.setInitialFileName("trip-" + RequestViewData.from(request).id() + ".txt");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Text files", "*.txt"));
        File file = chooser.showSaveDialog(exportButton.getScene().getWindow());
        if (file == null) {
            return;
        }
        exportButton.setDisable(true);
        showFeedback("Preparing the trip sheet and driving directions...");
        Task<Boolean> task = new Task<Boolean>() {
            @Override
            protected Boolean call() {
                return volunteer.exportTripInfo(request, shelter, file.getAbsolutePath());
            }
        };
        task.setOnSucceeded(event -> {
            render();
            if (task.getValue()) {
                showFeedback("Trip information saved to " + file.getAbsolutePath()
                        + ". If directions were unavailable, the trip sheet says so.");
            } else {
                showFeedback("The trip sheet could not be saved. Choose another file location and try again.");
            }
        });
        task.setOnFailed(event -> {
            render();
            showFeedback("The trip sheet could not be created. Check the request's locations and try again.");
        });
        Thread worker = new Thread(task);
        worker.setDaemon(true);
        worker.start();
    }

    private Address toAddress(com.model.Location location) {
        return new Address(location.getStreetAddress(), location.getCity(), location.getState(), location.getZipcode());
    }

    /** Brings each action's response into view, including repeated errors. */
    private void showFeedback(String message) {
        feedback.setText(message);
        pageScroll.setVvalue(0);
        feedback.requestFocus();
    }

    private String value(String text) {
        if (text == null || text.trim().isEmpty()) {
            return "Not provided";
        }
        return text;
    }

    private String volunteerSupplies() {
        if (volunteer.getSupplies() == null || volunteer.getSupplies().isEmpty()) {
            return "Not provided";
        }
        return String.join(", ", volunteer.getSupplies());
    }

    @FXML
    private void openMessages() throws IOException {
        App.showNotifications(request);
    }

    @FXML
    private void backToDashboard() throws IOException {
        App.showVolunteerDashboard();
    }
}
