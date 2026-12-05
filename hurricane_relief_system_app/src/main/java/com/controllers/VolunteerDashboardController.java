package com.controllers;

import com.hurricane_relief_system.App;
import com.model.CommunicationManager;
import com.model.DataWriter;
import com.model.HelpRequest;
import com.model.RequestManager;
import com.model.Volunteer;
import com.model.VolunteerManager;
import java.util.ArrayList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.geometry.Pos;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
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
    private Label approvalStatus;
    @FXML
    private Label travelRadius;
    @FXML
    private Label specialties;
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
        welcome.setText("Welcome, " + volunteer.getFirstName());
        approvalStatus.setText(volunteer.isVerified() ? "Approved" : "Pending review");
        approvalStatus.getStyleClass().removeAll("work-badge-green", "work-badge-amber");
        approvalStatus.getStyleClass().add(volunteer.isVerified() ? "work-badge-green" : "work-badge-amber");
        String skills = "No specialties saved";
        if (volunteer.getSkills() != null && !volunteer.getSkills().isEmpty()) {
            skills = String.join(", ", volunteer.getSkills());
        }
        specialties.setText(skills);
        travelRadius.setText(radiusText());
        available.setSelected(volunteer.isAvailability());
        currentAssignment.getChildren().clear();
        HelpRequest current = manager.getCurrentAssignment(volunteer);
        if (current == null) {
            currentAssignment.getChildren().add(empty("No current assignment. Choose a request below to help."));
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
            return "No limit";
        }
        return String.format("%.0f miles", volunteer.getTravelDistance());
    }

    private void renderRequests(VBox container, ArrayList<HelpRequest> requests,
            boolean showReason, String emptyMessage) {
        container.getChildren().clear();
        for (HelpRequest request : requests) {
            addRequest(container, request, showReason);
        }
        if (requests.isEmpty()) {
            container.getChildren().add(empty(emptyMessage));
        }
    }

    private void addRequest(VBox container, HelpRequest request, boolean showReason) {
        RequestViewData data = RequestViewData.from(request);
        Label title = new Label("REQ-" + data.id() + "  ·  " + data.assistanceType());
        title.getStyleClass().add("work-title");
        title.setWrapText(true);
        Label status = badge(words(request.getRequestStatus().name()), "work-badge-blue");
        boolean urgent = request.isUrgent(request.getUrgency());
        Label urgency = badge(request.getUrgency() == null ? "No urgency" : words(request.getUrgency().name()),
                urgent ? "work-badge-amber" : "work-badge-gray");
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        HBox header = new HBox(10, title, space, status, urgency);
        header.setAlignment(Pos.CENTER_LEFT);
        Label location = new Label(data.address());
        location.setWrapText(true);
        location.getStyleClass().add("work-meta");
        Label description = new Label(data.description());
        description.setWrapText(true);
        VBox row = new VBox(10, header, location, description);
        row.getStyleClass().add("work-card");
        if (showReason) {
            Label reason = new Label(manager.getMatchReason(volunteer, request));
            reason.setWrapText(true);
            reason.getStyleClass().add("match-reason");
            row.getChildren().add(reason);
        }
        Button details = new Button("View Request / Trip");
        details.getStyleClass().add("work-outline");
        details.setOnAction(event -> App.showVolunteerAssignment(request));
        HBox actions = new HBox(details);
        actions.setAlignment(Pos.CENTER_RIGHT);
        row.getChildren().add(actions);
        container.getChildren().add(row);
    }

    private Label badge(String text, String color) {
        Label badge = new Label(text);
        badge.getStyleClass().addAll("work-badge", color);
        return badge;
    }

    /** Makes the gray "nothing here yet" box used when a list is empty. */
    private Label empty(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setMaxWidth(Double.MAX_VALUE);
        label.getStyleClass().add("work-empty");
        return label;
    }

    /** Changes an enum name like IN_PROGRESS into "In progress". */
    private String words(String name) {
        String text = name.toLowerCase().replace('_', ' ');
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
