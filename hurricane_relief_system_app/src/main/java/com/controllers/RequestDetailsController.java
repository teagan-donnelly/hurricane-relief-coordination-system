package com.controllers;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import com.model.PersonalRequest;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

public class RequestDetailsController {
    @FXML private Label breadcrumb, requestTitle, requestType, submittedDate, statusBadge;
    @FXML private Label assistanceType, description, address, accessInstructions;
    @FXML private Label totalPeople, householdMembers, medicalNeeds, pets;
    @FXML private Label volunteerName, volunteerPhone, volunteerEmail, shelterName, shelterAddress;
    @FXML private GridPane timeline;
    @FXML private Button editButton, cancelButton;
    @FXML private SharedNavigationController navigationController;
    private RequestViewData request;
    private RequestScreens screens;

    public void configure(RequestScreens screens, RequestViewData request) {
        this.screens = screens;
        this.request = request;
        navigationController.setActivePage("my-requests");
        breadcrumb.setText("Home / My Requests / " + request.id());
        requestTitle.setText("Request " + request.id());
        requestType.setText(request.assistanceType());
        submittedDate.setText(request.submittedAt() == null
            ? "Submission date unavailable"
            : "Submitted: " + request.submittedAt().format(
                DateTimeFormatter.ofPattern("MMM d, uuuu 'at' h:mm a", Locale.US)));
        request.status().applyTo(statusBadge);
        assistanceType.setText(request.assistanceType());
        description.setText(value(request.description(), "No description provided."));
        address.setText(value(request.address(), "Not provided"));
        accessInstructions.setText(value(request.accessInstructions(), "None provided"));
        totalPeople.setText(String.valueOf(request.totalPeople()));
        householdMembers.setText(value(request.householdMembers(), "Not provided"));
        medicalNeeds.setText(value(request.medicalNeeds(), "None reported"));
        pets.setText(value(request.pets(), "None reported"));
        RequestViewData.VolunteerInfo volunteer = request.volunteer();
        volunteerName.setText(volunteer == null ? "Not yet assigned" : value(volunteer.name(), "Not provided"));
        volunteerPhone.setText(volunteer == null ? "" : value(volunteer.phone(), "Phone not provided"));
        volunteerEmail.setText(volunteer == null ? "" : value(volunteer.email(), "Email not provided"));
        RequestViewData.ShelterInfo shelter = request.shelter();
        shelterName.setText(shelter == null ? "Not yet assigned" : value(shelter.name(), "Not provided"));
        shelterAddress.setText(shelter == null ? "" : value(shelter.address(), "Address not provided"));
        editButton.setDisable(request.status().isHistory()
                || !(request.modelRequest() instanceof PersonalRequest));
        cancelButton.setDisable(request.status().isHistory());
        renderTimeline();
    }

    private void renderTimeline() {
        timeline.getChildren().clear();
        boolean cancelled = request.status() == RequestDisplayStatus.CANCELLED;
        timeline.setManaged(!cancelled);
        timeline.setVisible(!cancelled);
        if (cancelled) return;
        RequestDisplayStatus[] stages = {RequestDisplayStatus.SUBMITTED, RequestDisplayStatus.ASSIGNED,
            RequestDisplayStatus.IN_PROGRESS, RequestDisplayStatus.NEAR_COMPLETION, RequestDisplayStatus.COMPLETED};
        int current = request.status().timelineIndex();
        for (int i = 0; i < stages.length; i++) {
            RequestDisplayStatus stage = stages[i];
            HBox marker = new HBox(0);
            marker.setAlignment(Pos.CENTER);
            Region before = line(i > 0 && i <= current);
            Region after = line(i < current);
            if (i == 0) before.setOpacity(0);
            if (i == stages.length - 1) after.setOpacity(0);
            Label dot = new Label(i < current || current == 4 ? "✓" : i == current ? "•" : "");
            dot.getStyleClass().add("timeline-dot");
            if (i < current || current == 4) dot.getStyleClass().add("timeline-done");
            else if (i == current) dot.getStyleClass().add("timeline-current");
            marker.getChildren().addAll(before, dot, after);
            Label name = new Label(stage.label());
            name.getStyleClass().add("timeline-name");
            name.setWrapText(true);
            LocalDateTime date = request.milestones().get(stage);
            if (date == null && stage == RequestDisplayStatus.SUBMITTED) date = request.submittedAt();
            String caption = date == null ? "" : date.format(DateTimeFormatter.ofPattern("MMM d", Locale.US));
            if (i == current && current < 4) caption = "Current step" + (caption.isEmpty() ? "" : " · " + caption);
            Label sub = new Label(caption);
            sub.getStyleClass().add("muted");
            sub.setWrapText(true);
            VBox cell = new VBox(8, marker, name, sub);
            cell.setAlignment(Pos.TOP_CENTER);
            timeline.add(cell, i, 0);
        }
    }
    private Region line(boolean done) {
        Region line = new Region();
        line.getStyleClass().add("timeline-line");
        if (done) line.getStyleClass().add("timeline-line-done");
        line.setMinWidth(0);
        HBox.setHgrow(line, Priority.ALWAYS);
        return line;
    }
    private String value(String text, String fallback) {
        return text == null || text.isBlank() ? fallback : text;
    }
    @FXML private void backToRequests() { screens.showMyRequests(); }
    @FXML private void navigate(ActionEvent event) {
        screens.navigate(String.valueOf(((Node) event.getSource()).getUserData()));
    }
    @FXML private void editRequest() { screens.edit(request); }
    /** Opens the conversation shared with the assigned volunteer and coordinators. */
    @FXML
    private void openMessages() {
        try {
            com.hurricane_relief_system.App.showNotifications(request.modelRequest());
        } catch (java.io.IOException exception) {
            new Alert(Alert.AlertType.ERROR, "Could not open request messages. " + exception.getMessage()).showAndWait();
        }
    }
    @FXML private void cancelRequest() {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION,
            "Cancel request " + request.id() + "?", ButtonType.CANCEL, ButtonType.OK);
        alert.initOwner(cancelButton.getScene().getWindow());
        alert.setHeaderText("Cancel relief request");
        if (alert.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) screens.cancel(request);
    }
}
