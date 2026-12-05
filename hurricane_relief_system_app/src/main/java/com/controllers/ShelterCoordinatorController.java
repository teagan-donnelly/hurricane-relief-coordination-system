package com.controllers;

import com.model.*;
import java.util.*;
import java.util.stream.Collectors;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

public class ShelterCoordinatorController {
    @FXML private SharedNavigationController navigationController;
    @FXML private Label welcome, feedback, emptyMessage, shelterName, shelterAddress, occupantNames, petNames;
    @FXML private ComboBox<Shelter> shelterChoice;
    @FXML private VBox shelterBody;
    @FXML private TextField capacity, occupancy, petCapacity, petOccupancy;
    @FXML private ComboBox<ShelterStatus> status;
    @FXML private CheckBox petFriendly, power, medical;
    @FXML private TextArea accessibility;
    @FXML private TableView<PersonalRequest> incomingTable;
    private CoordinatorOperations operations;

    @FXML private void initialize() {
        navigationController.setActivePage("coordinator-dashboard");
        operations=CoordinatorOperations.live();
        status.getItems().setAll(ShelterStatus.values());
        shelterChoice.setConverter(new StringConverter<Shelter>() {
            public String toString(Shelter s) { return s==null ? "" : s.getName(); }
            public Shelter fromString(String s) { return null; }
        });
        shelterChoice.valueProperty().addListener((o,old,value) -> showShelter());
        CoordinatorUi.column(incomingTable,"Request",CoordinatorUi::id);
        CoordinatorUi.column(incomingTable,"Requester",r -> CoordinatorUi.name(r.getUser()));
        CoordinatorUi.column(incomingTable,"Household",r -> r.getHouseholdSize()+" people · "+r.getPets()+" pets");
        CoordinatorUi.column(incomingTable,"Response",r -> CoordinatorUi.readable(r.getRequestStatus()));
        CoordinatorUi.column(incomingTable,"Arrival",r -> shelterChoice.getValue()!=null
            && operations.checkedIn(shelterChoice.getValue().getId(),r) ? "Checked in" : "Expected");
        TableColumn<PersonalRequest,Void> action=new TableColumn<>("Actions");
        action.setCellFactory(col -> new TableCell<PersonalRequest,Void>() {
            private final Button view=new Button("View");
            private final Button arrive=new Button("Check In");
            private final javafx.scene.layout.HBox buttons=new javafx.scene.layout.HBox(6,view,arrive);
            {
                view.getStyleClass().add("coordinator-secondary");
                arrive.getStyleClass().add("coordinator-primary");
                view.setOnAction(e -> { if(getTableRow().getItem()!=null) viewHousehold(getTableRow().getItem()); });
                arrive.setOnAction(e -> { if(getTableRow().getItem()!=null) checkIn(getTableRow().getItem()); });
            }
            @Override protected void updateItem(Void item,boolean empty) {
                super.updateItem(item,empty);
                PersonalRequest r=getTableRow()==null ? null : getTableRow().getItem();
                setGraphic(empty || r==null ? null : buttons);
                if(r!=null && shelterChoice.getValue()!=null)
                    arrive.setDisable(operations.checkedIn(shelterChoice.getValue().getId(),r));
            }
        });
        incomingTable.getColumns().add(action);
        CoordinatorUi.table(incomingTable,"No active households are assigned to this shelter.");
        refresh();
    }
    @FXML private void refresh() {
        try {
            Coordinator actor=operations.require(CoordinatorRole.SHELTER);
            welcome.setText("Signed in as "+CoordinatorUi.name(actor)+" · Shelter coordinator");
            Shelter previous=shelterChoice.getValue();
            List<Shelter> values=operations.shelters();
            shelterChoice.setItems(FXCollections.observableArrayList(values));
            Shelter selected=previous==null ? null : values.stream().filter(s -> s.getId().equals(previous.getId())).findFirst().orElse(null);
            if(selected==null && !values.isEmpty()) selected=values.get(0);
            shelterChoice.setValue(selected);
            emptyMessage.setVisible(values.isEmpty()); emptyMessage.setManaged(values.isEmpty());
            showShelter();
        } catch(RuntimeException e) {
            shelterChoice.getItems().clear(); shelterBody.setVisible(false); shelterBody.setManaged(false);
            message(e.getMessage());
        }
    }
    private void showShelter() {
        Shelter s=shelterChoice.getValue();
        shelterBody.setVisible(s!=null); shelterBody.setManaged(s!=null);
        if(s==null) return;
        shelterName.setText(s.getName());
        shelterAddress.setText(CoordinatorUi.address(s.getLocation()));
        capacity.setText(""+s.getCapacity()); occupancy.setText(""+s.getCurrentOccupancy());
        petCapacity.setText(""+s.getPetCapacity()); petOccupancy.setText(""+s.getCurrentPetOccupancy());
        petFriendly.setSelected(s.isPetFriendly()); power.setSelected(s.hasPower()); medical.setSelected(s.hasMedicalStaff());
        status.setValue(s.getStatus());
        accessibility.setText(s.getAccessibilityInfo()==null ? "" : String.join("\n",s.getAccessibilityInfo()));
        occupantNames.setText(s.getOccupants().isEmpty() ? "No individual names recorded." : String.join("\n",s.getOccupants()));
        petNames.setText(s.getPets().isEmpty() ? "No pet names recorded." : "Pets: "+String.join(", ",s.getPets()));
        incomingTable.setItems(FXCollections.observableArrayList(operations.incoming(s.getId())));
    }
    @FXML private void saveShelter() {
        Shelter s=shelterChoice.getValue(); if(s==null) return;
        try {
            operations.updateShelter(s.getId(),integer(capacity,"People capacity"),integer(occupancy,"Current occupancy"),
                integer(petCapacity,"Pet capacity"),integer(petOccupancy,"Current pet occupancy"),
                petFriendly.isSelected(),power.isSelected(),medical.isSelected(),status.getValue(),
                Arrays.stream(accessibility.getText().split("\\R")).map(String::trim).filter(t -> !t.isEmpty()).collect(Collectors.toList()));
            message("Shelter information saved."); showShelter();
        } catch(RuntimeException e) { CoordinatorUi.error(welcome.getScene(),e.getMessage()); }
    }
    private int integer(TextField field,String name) {
        try { return Integer.parseInt(field.getText().trim()); }
        catch(NumberFormatException e) { throw new IllegalArgumentException(name+" must be a whole number."); }
    }
    private void viewHousehold(PersonalRequest r) {
        try {
            operations.require(CoordinatorRole.SHELTER);
            if(shelterChoice.getValue()==null || !shelterChoice.getValue().isManagedBy(operations.require(CoordinatorRole.SHELTER))) return;
            Dialog<ButtonType> dialog=CoordinatorUi.dialog(welcome.getScene(),"Incoming household");
            dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
            dialog.getDialogPane().setContent(CoordinatorUi.requestDetails(r));
            dialog.showAndWait();
        } catch(RuntimeException e) { CoordinatorUi.error(welcome.getScene(),e.getMessage()); }
    }
    private void checkIn(PersonalRequest r) {
        Shelter s=shelterChoice.getValue(); if(s==null) return;
        if(!CoordinatorUi.confirm(welcome.getScene(),"Check in "+r.getHouseholdSize()+" people and "+r.getPets()+" pets for "+CoordinatorUi.id(r)+"?")) return;
        try {
            operations.checkIn(s.getId(),r.getRequestID());
            message("Household checked in and shelter occupancy saved."); showShelter();
        } catch(RuntimeException e) { CoordinatorUi.error(welcome.getScene(),e.getMessage()); }
    }
    private void message(String text) { feedback.setText(text); feedback.setManaged(true); feedback.setVisible(true); }
    @FXML private void signOut() { CoordinatorNavigation.signOut(welcome.getScene()); }
}
