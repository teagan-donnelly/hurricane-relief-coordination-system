package com.controllers;

import com.model.*;
import java.util.*;
import java.util.stream.Collectors;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

public class VolunteerCoordinatorController {
    @FXML private SharedNavigationController navigationController;
    @FXML private Label welcome, feedback, pendingCount, activeCount, volunteerCount, inactiveCount, approvalsSummary;
    @FXML private TableView<HelpRequest> pendingTable, activeTable;
    @FXML private TableView<Volunteer> volunteerTable, inactiveTable;
    private CoordinatorOperations operations;

    @FXML private void initialize() {
        navigationController.setActivePage("coordinator-dashboard");
        operations = CoordinatorOperations.live();
        for (TableView<HelpRequest> table : Arrays.asList(pendingTable,activeTable)) {
            CoordinatorUi.column(table,"Request",CoordinatorUi::id);
            CoordinatorUi.column(table,"Assistance",r -> CoordinatorUi.readable(r.getAssistanceType()));
            CoordinatorUi.column(table,"Requester",r -> CoordinatorUi.name(r.getUser()));
            CoordinatorUi.column(table,"Urgency",r -> CoordinatorUi.readable(r.getUrgency()));
            CoordinatorUi.column(table,"Status",r -> CoordinatorUi.readable(r.getRequestStatus()));
            TableColumn<HelpRequest,Void> action = new TableColumn<>("Details");
            action.setCellFactory(col -> new TableCell<HelpRequest,Void>() {
                private final Button view = new Button("View");
                { view.getStyleClass().add("coordinator-secondary");
                  view.setOnAction(event -> { HelpRequest r=getTableRow().getItem(); if(r!=null) viewRequest(r); }); }
                @Override protected void updateItem(Void item, boolean empty) {
                    super.updateItem(item,empty); setGraphic(empty ? null : view);
                }
            });
            table.getColumns().add(action);
            CoordinatorUi.table(table,"No requests in this group.");
            table.setOnMouseClicked(event -> {
                if(event.getClickCount()==2 && table.getSelectionModel().getSelectedItem()!=null)
                    viewRequest(table.getSelectionModel().getSelectedItem());
            });
        }
        for(TableView<Volunteer> table : Arrays.asList(volunteerTable,inactiveTable)) {
            CoordinatorUi.column(table,"Volunteer",CoordinatorUi::name);
            CoordinatorUi.column(table,"Response status",v -> v.isDispatched() ? "On assignment" : v.isAvailability() ? "Available" : "Unavailable");
            CoordinatorUi.column(table,"Verification",v -> v.isVerified() ? "Verified" : "Not verified");
            CoordinatorUi.column(table,"Skills",v -> v.getSkills()==null ? "None listed" : String.join(", ",v.getSkills()));
            CoordinatorUi.column(table,"Phone",v -> CoordinatorUi.text(v.getPhone()));
            CoordinatorUi.table(table,"No volunteers in this group.");
        }
        refresh();
    }
    @FXML private void refresh() {
        try {
            Coordinator actor=operations.require(CoordinatorRole.VOLUNTEER);
            welcome.setText("Signed in as " + CoordinatorUi.name(actor) + " · Volunteer coordinator");
            List<HelpRequest> requests=operations.requests();
            List<HelpRequest> pending=requests.stream().filter(CoordinatorOperations::pending).collect(Collectors.toList());
            List<HelpRequest> active=requests.stream().filter(r -> !CoordinatorOperations.pending(r)).collect(Collectors.toList());
            pendingTable.setItems(FXCollections.observableArrayList(pending));
            activeTable.setItems(FXCollections.observableArrayList(active));
            List<Volunteer> all=operations.volunteers();
            List<Volunteer> available=all.stream().filter(CoordinatorOperations::activeVolunteer).collect(Collectors.toList());
            List<Volunteer> inactive=all.stream().filter(v -> !CoordinatorOperations.activeVolunteer(v)).collect(Collectors.toList());
            volunteerTable.setItems(FXCollections.observableArrayList(available));
            inactiveTable.setItems(FXCollections.observableArrayList(inactive));
            pendingCount.setText(""+pending.size()); activeCount.setText(""+active.size());
            volunteerCount.setText(""+available.size()); inactiveCount.setText(""+inactive.size());
            long waiting=all.stream().filter(v -> !v.isVerified()).count();
            approvalsSummary.setText(waiting==1 ? "1 volunteer is waiting for review" : waiting+" volunteers are waiting for review");
        } catch (RuntimeException e) {
            pendingTable.getItems().clear(); activeTable.getItems().clear();
            volunteerTable.getItems().clear(); inactiveTable.getItems().clear();
            message(e.getMessage());
        }
    }
    private void viewRequest(HelpRequest r) {
        try {
            operations.require(CoordinatorRole.VOLUNTEER);
            Dialog<ButtonType> dialog=CoordinatorUi.dialog(welcome.getScene(),"Coordinate request");
            VBox content=new VBox(18,CoordinatorUi.requestDetails(r));
            boolean assignable=CoordinatorOperations.pending(r) && r.getAssignedVolunteerID()==null;
            ButtonType assign=new ButtonType(r.getRequestStatus()==RequestStatus.PENDING_REVIEW ? "Approve & Assign" : "Assign Volunteer",ButtonBar.ButtonData.OK_DONE);
            if(assignable) {
                content.getChildren().add(CoordinatorUi.label("Recommended Volunteers","h2"));
                content.getChildren().add(CoordinatorUi.label(
                    "Only verified, available volunteers with the required skills or valid credentials are listed. "
                    + "Qualified responders are ordered by estimated straight-line distance; confirm travel conditions before dispatch.",
                    "body-small","muted"));
                TableView<CoordinatorOperations.Candidate> candidates=new TableView<>();
                candidates.setPrefHeight(240);
                CoordinatorUi.column(candidates,"Volunteer",c -> CoordinatorUi.name(c.volunteer()));
                CoordinatorUi.column(candidates,"Qualifications",c -> qualifications(c.volunteer()));
                CoordinatorUi.column(candidates,"Distance",CoordinatorOperations.Candidate::distance);
                CoordinatorUi.column(candidates,"Phone",c -> CoordinatorUi.text(c.volunteer().getPhone()));
                CoordinatorUi.table(candidates,"No qualified, available volunteers match this request.");
                candidates.setItems(FXCollections.observableArrayList(operations.candidates(r.getRequestID())));
                content.getChildren().add(candidates);
                dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CLOSE,assign);
                Button assignButton=(Button)dialog.getDialogPane().lookupButton(assign);
                assignButton.getStyleClass().add("coordinator-primary");
                assignButton.disableProperty().bind(candidates.getSelectionModel().selectedItemProperty().isNull());
                assignButton.addEventFilter(ActionEvent.ACTION,event -> {
                    CoordinatorOperations.Candidate c=candidates.getSelectionModel().getSelectedItem();
                    if(c==null || !CoordinatorUi.confirm(welcome.getScene(),
                        "Assign " + CoordinatorUi.name(c.volunteer()) + " to " + CoordinatorUi.id(r)
                        + (r.getRequestStatus()==RequestStatus.PENDING_REVIEW ? " and approve this pending request?" : "?"))) {
                        event.consume(); return;
                    }
                    try {
                        operations.assign(r.getRequestID(),c.volunteer().getUserId());
                        message("Volunteer assigned and request saved.");
                        refresh();
                    } catch(RuntimeException e) {
                        CoordinatorUi.error(welcome.getScene(),e.getMessage());
                        event.consume();
                    }
                });
            } else {
                String assigned=r.getAssignedVolunteerID()==null ? "No volunteer assigned" :
                    operations.volunteers().stream().filter(v -> v.getUserId().equals(r.getAssignedVolunteerID()))
                        .map(CoordinatorUi::name).findFirst().orElse("Volunteer ID: "+r.getAssignedVolunteerID());
                content.getChildren().add(CoordinatorUi.label("Assigned responder: "+assigned));
                dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
            }
            ScrollPane body=new ScrollPane(content);
            body.setFitToWidth(true); body.setPrefViewportHeight(Math.min(590,Math.max(250,welcome.getScene().getHeight()-200)));
            dialog.getDialogPane().setContent(body);
            dialog.showAndWait();
        } catch(RuntimeException e) { CoordinatorUi.error(welcome.getScene(),e.getMessage()); }
    }
    private String qualifications(Volunteer v) {
        List<String> values=new ArrayList<>();
        if(v.getCredentials()!=null) v.getCredentials().stream().filter(c -> c!=null && "Valid".equalsIgnoreCase(c.getStatus()))
            .forEach(c -> values.add(CoordinatorUi.readable(c.getType())));
        if(v.getSkills()!=null) values.addAll(v.getSkills());
        return String.join(", ",values);
    }
    /** Opens the Volunteer Approvals screen, which belongs to the volunteer coordinator dashboard. */
    @FXML private void openApprovals() { com.hurricane_relief_system.App.showAccountScreen("volunteer-admin"); }
    private void message(String text) { feedback.setText(text); feedback.setManaged(true); feedback.setVisible(true); }
}
