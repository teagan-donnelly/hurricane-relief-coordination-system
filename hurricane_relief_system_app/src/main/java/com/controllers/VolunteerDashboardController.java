package com.controllers;

import com.hurricane_relief_system.App;
import com.model.CommunicationManager;
import com.model.DataWriter;
import com.model.HelpRequest;
import com.model.RequestManager;
import com.model.Volunteer;
import com.model.VolunteerManager;
import java.io.IOException;
import java.util.ArrayList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

/**
 * Shows available requests, match explanations, and the volunteer's assignment.
 */
public class VolunteerDashboardController {
    @FXML
    private SharedNavigationController navigationController;
    @FXML
    private Label welcome;
    @FXML
    private Label profileSummary;
    @FXML
    private Label feedback;
    @FXML
    private CheckBox available;
    @FXML
    private VBox currentAssignment;
    @FXML
    private VBox recommendedRequests;
    @FXML
    private VBox openRequests;
    @FXML
    private VBox assignmentHistory;

    private Volunteer volunteer;
    private VolunteerManager manager = VolunteerManager.getInstance();

    /**
     * Reads the saved volunteer account when the screen opens.
     */
    @FXML
    private void initialize() {
        navigationController.setActivePage("my-requests");
        feedback.managedProperty().bind(feedback.textProperty().isNotEmpty());
        feedback.visibleProperty().bind(feedback.managedProperty());
        volunteer = App.getCurrentVolunteer();
        if (volunteer != null) {
            refresh();
        }
    }

    /**
     * Rebuilds the lists from the current request records.
     */
    @FXML
    private void refresh() {
        if (volunteer == null) {
            return;
        }
        feedback.setText("");
        if (!manager.refreshDispatchStatus(volunteer)) {
            feedback.setText("Could not save your availability. Check the data files and refresh.");
        }
        welcome.setText("Volunteer Dashboard");
        String approval = "Approval pending";
        if (volunteer.isVerified()) {
            approval = "Approved volunteer";
        }
        String skills = "No specialties saved";
        if (volunteer.getSkills() != null && !volunteer.getSkills().isEmpty()) {
            skills = String.join(", ", volunteer.getSkills());
        }
        profileSummary.setText(volunteer.getFirstName() + " " + volunteer.getLastName()
                + " | " + approval + "\nSpecialties: " + skills
                + "\nTravel radius: " + radiusText());
        available.setSelected(volunteer.isAvailability());
        currentAssignment.getChildren().clear();
        HelpRequest current = manager.getCurrentAssignment(volunteer);
        if (current == null) {
            currentAssignment.getChildren().add(new Label("No current assignment. Choose a request below to help."));
        } else {
            addRequest(currentAssignment, current, false);
        }
        ArrayList<HelpRequest> recommended = manager.getRecommendedRequests(volunteer);
        renderRequests(recommendedRequests, recommended, true,
                "No matching requests are ready. Check your profile and refresh after requests are approved.");
        renderRequests(openRequests, manager.getOpenRequests(), true,
                "No requests are ready for volunteers. Requests awaiting coordinator review appear after approval.");
        ArrayList<HelpRequest> history = new ArrayList<HelpRequest>();
        for (HelpRequest request : RequestManager.getInstance().getRequests()) {
            if (volunteer.getUserId().equals(request.getAssignedVolunteerID()) && manager.isClosed(request)) {
                history.add(request);
            }
        }
        renderRequests(assignmentHistory, history, false, "Your closed assignments will appear here.");
        if (!CommunicationManager.getInstance().notifyNearbyRequests(volunteer)) {
            feedback.setText("Your dashboard loaded, but nearby-request notifications could not be saved.");
        }
        navigationController.refreshInbox();
    }

    /**
     * Saves availability without changing the rest of the volunteer profile.
     */
    @FXML
    private void changeAvailability() {
        if (volunteer == null) {
            return;
        }
        boolean previous = volunteer.isAvailability();
        volunteer.setAvailibility(available.isSelected());
        if (!DataWriter.saveVolunteer(volunteer)) {
            volunteer.setAvailibility(previous);
            available.setSelected(previous);
            feedback.setText("Availability was not saved. Please try again.");
            return;
        }
        refresh();
    }

    private String radiusText() {
        if (volunteer.getTravelDistance() <= 0) {
            return "No distance limit saved";
        }
        return volunteer.getTravelDistance() + " miles";
    }

    private void renderRequests(VBox container, ArrayList<HelpRequest> requests,
            boolean showReason, String emptyMessage) {
        container.getChildren().clear();
        for (HelpRequest request : requests) {
            addRequest(container, request, showReason);
        }
        if (requests.isEmpty()) {
            Label empty = new Label(emptyMessage);
            empty.setWrapText(true);
            container.getChildren().add(empty);
        }
    }

    private void addRequest(VBox container, HelpRequest request, boolean showReason) {
        RequestViewData data = RequestViewData.from(request);
        Label title = new Label("Request " + data.id() + " - " + data.assistanceType());
        title.getStyleClass().add("h3");
        title.setWrapText(true);
        Label status = new Label(request.getRequestStatus().name().replace('_', ' ')
                + " | " + request.getUrgency().name().replace('_', ' '));
        status.getStyleClass().add("body-small");
        Label description = new Label(data.description());
        description.setWrapText(true);
        Label location = new Label(data.address());
        location.setWrapText(true);
        VBox row = new VBox(10, title, status, description, location);
        row.getStyleClass().add("work-row");
        if (showReason) {
            Label reason = new Label(manager.getMatchReason(volunteer, request));
            reason.setWrapText(true);
            reason.getStyleClass().add("match-reason");
            row.getChildren().add(reason);
        }
        Button details = new Button("View Request / Trip");
        details.getStyleClass().add("work-outline");
        details.setOnAction(event -> App.showVolunteerAssignment(request));
        row.getChildren().add(new FlowPane(10, 10, details));
        container.getChildren().add(row);
    }

    /**
     * Opens the saved in-app alerts and request conversations.
     */
    @FXML
    private void openInbox() throws IOException {
        App.showNotifications(null);
    }
}
