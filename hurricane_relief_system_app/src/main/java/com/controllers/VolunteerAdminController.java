package com.controllers;

import java.util.ArrayList;

import com.model.CommunicationManager;
import com.model.Coordinator;
import com.model.CoordinatorRole;
import com.model.Credential;
import com.model.DataLoader;
import com.model.DataWriter;
import com.model.HurricaneReliefApplication;
import com.model.Location;
import com.model.User;
import com.model.Volunteer;
import com.model.VolunteerManager;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Controller for the Volunteer Approvals screen, opened from the volunteer coordinator
 * dashboard. Volunteer coordinators approve credentials and background checks and
 * grant coordinator roles to approved applicants.
 * @author Nicolas Gauvin
 */
public class VolunteerAdminController {

    private static final String[] ROLES = {"Aid Coordinator", "Volunteer Coordinator", "Shelter Coordinator"};
    private static final CoordinatorRole[] ROLE_VALUES = {CoordinatorRole.AID, CoordinatorRole.VOLUNTEER,
            CoordinatorRole.SHELTER};

    @FXML private SharedNavigationController navigationController;
    @FXML private Label accessMessage;
    @FXML private HBox reviewArea;
    @FXML private Label pendingTitle;
    @FXML private Label approvedTitle;
    @FXML private ListView<Volunteer> pendingList;
    @FXML private ListView<Volunteer> approvedList;
    @FXML private Label detailName;
    @FXML private Label detailStatus;
    @FXML private VBox detailBox;
    @FXML private Label detailContact;
    @FXML private Label detailLocation;
    @FXML private Label detailAvailability;
    @FXML private Label detailSkills;
    @FXML private Label detailSupplies;
    @FXML private VBox credentialRows;
    @FXML private CheckBox backgroundCheck;
    @FXML private Button approveButton;
    @FXML private Button rejectButton;
    @FXML private Button suspendButton;
    @FXML private Label feedback;
    @FXML private VBox roleCard;
    @FXML private TextField roleUsername;
    @FXML private ComboBox<String> roleChoice;
    @FXML private Button grantButton;
    @FXML private Label roleFeedback;

    private Coordinator coordinator;
    private Volunteer selected;

    /**
     * Checks the coordinator's role and loads the volunteer lists.
     */
    @FXML
    private void initialize() {
        navigationController.setActivePage("account");
        roleChoice.getItems().setAll(ROLES);
        pendingList.setCellFactory(list -> new VolunteerCell());
        approvedList.setCellFactory(list -> new VolunteerCell());
        pendingList.getSelectionModel().selectedItemProperty().addListener((observable, oldValue, volunteer) -> {
            if (volunteer != null) {
                approvedList.getSelectionModel().clearSelection();
                showVolunteer(volunteer);
            }
        });
        approvedList.getSelectionModel().selectedItemProperty().addListener((observable, oldValue, volunteer) -> {
            if (volunteer != null) {
                pendingList.getSelectionModel().clearSelection();
                showVolunteer(volunteer);
            }
        });

        User user = HurricaneReliefApplication.getInstance().getCurrentUser();
        if (user instanceof Coordinator) {
            coordinator = (Coordinator) user;
        }
        if (coordinator == null || coordinator.getRole() != CoordinatorRole.VOLUNTEER) {
            coordinator = null;
            accessMessage.setText("Only volunteer coordinators can review volunteers.");
            accessMessage.setVisible(true);
            accessMessage.setManaged(true);
            setShown(reviewArea, false);
            setShown(roleCard, false);
            return;
        }
        refreshLists();
    }

    /**
     * Splits the volunteers into pending and approved lists.
     */
    private void refreshLists() {
        ArrayList<Volunteer> pending = new ArrayList<Volunteer>();
        ArrayList<Volunteer> approved = new ArrayList<Volunteer>();
        for (Volunteer volunteer : VolunteerManager.getInstance().getVolunteers()) {
            if (volunteer.isVerified()) {
                approved.add(volunteer);
            } else {
                pending.add(volunteer);
            }
        }
        pendingList.getItems().setAll(pending);
        approvedList.getItems().setAll(approved);
        pendingTitle.setText("Pending Review (" + pending.size() + ")");
        int active = 0;
        for (Volunteer volunteer : approved) {
            if (volunteer.isAvailability()) {
                active++;
            }
        }
        approvedTitle.setText("Approved Volunteers (" + active + " active, " + (approved.size() - active) + " inactive)");
        if (selected != null) {
            showVolunteer(selected);
        }
    }

    /**
     * Shows a volunteer's profile and the approval controls.
     * @param volunteer the selected volunteer
     */
    private void showVolunteer(Volunteer volunteer) {
        selected = volunteer;
        hideFeedback();
        setShown(detailBox, true);
        detailName.setText(volunteer.getFirstName() + " " + volunteer.getLastName());
        detailStatus.getStyleClass().removeAll("status-approved", "status-pending");
        if (volunteer.isVerified()) {
            detailStatus.setText("Approved" + (volunteer.isDispatched() ? " - on an assignment" : ""));
            detailStatus.getStyleClass().add("status-approved");
        } else {
            detailStatus.setText("Pending coordinator review");
            detailStatus.getStyleClass().add("status-pending");
        }
        detailContact.setText(value(volunteer.getPhone()) + "  |  " + value(volunteer.getEmail()));
        Location location = volunteer.getLocation();
        detailLocation.setText(location == null ? "Not provided"
                : value(location.getStreetAddress()) + ", " + value(location.getCity()) + ", "
                + value(location.getState()) + " " + value(location.getZipcode()));
        String travel = volunteer.getTravelDistance() > 0
                ? String.format("travels up to %.0f miles", volunteer.getTravelDistance()) : "no travel limit";
        detailAvailability.setText((volunteer.isAvailability() ? "Available" : "Not available") + ", " + travel);
        detailSkills.setText(list(volunteer.getSkills()));
        detailSupplies.setText(list(volunteer.getSupplies()));

        credentialRows.getChildren().clear();
        if (volunteer.getCredentials() == null || volunteer.getCredentials().isEmpty()) {
            credentialRows.getChildren().add(new Label("No credentials listed."));
        } else {
            for (int i = 0; i < volunteer.getCredentials().size(); i++) {
                credentialRows.getChildren().add(credentialRow(volunteer, i));
            }
        }
        backgroundCheck.setSelected(volunteer.isVerified());
        backgroundCheck.setDisable(volunteer.isVerified());
        setShown(approveButton, !volunteer.isVerified());
        setShown(rejectButton, !volunteer.isVerified());
        setShown(suspendButton, volunteer.isVerified());
    }

    /**
     * Makes one credential row with its status and approve/reject buttons.
     * @param volunteer the volunteer
     * @param index which credential
     * @return the row
     */
    private HBox credentialRow(Volunteer volunteer, int index) {
        Credential credential = volunteer.getCredentials().get(index);
        Label name = new Label(words(credential.getType().name()));
        name.setMinWidth(200);
        Label status = new Label(value(credential.getStatus()));
        status.getStyleClass().add(statusStyle(credential.getStatus()));
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        Button approve = new Button("Approve");
        approve.getStyleClass().addAll("account-outline", "account-small-button");
        approve.setDisable("Valid".equalsIgnoreCase(credential.getStatus()));
        approve.setOnAction(event -> setCredential(volunteer, index, true));
        Button reject = new Button("Reject");
        reject.getStyleClass().addAll("account-signout", "account-small-button");
        reject.setDisable("Rejected".equalsIgnoreCase(credential.getStatus()));
        reject.setOnAction(event -> setCredential(volunteer, index, false));
        HBox row = new HBox(12, name, status, space, approve, reject);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    /**
     * Approves or rejects one credential after the coordinator checks its proof.
     * @param volunteer the volunteer
     * @param index which credential
     * @param valid true to approve it
     */
    private void setCredential(Volunteer volunteer, int index, boolean valid) {
        Credential old = volunteer.getCredentials().get(index);
        boolean approved = coordinator.verifyCertification(volunteer, valid);
        volunteer.getCredentials().set(index, new Credential(old.getType(), approved ? "Valid" : "Rejected"));
        if (!DataWriter.saveVolunteer(volunteer)) {
            volunteer.getCredentials().set(index, old);
            showError("The credential could not be saved. Please try again.");
            return;
        }
        showVolunteer(volunteer);
        showSuccess(words(old.getType().name()) + (approved ? " approved." : " rejected."));
    }

    /**
     * Approves the selected volunteer once the background check and credentials are done.
     */
    @FXML
    private void approveVolunteer() {
        if (selected == null || coordinator == null) {
            return;
        }
        if (!backgroundCheck.isSelected()) {
            showError("Confirm that the background check passed before approving.");
            return;
        }
        for (Credential credential : selected.getCredentials()) {
            if ("Pending".equalsIgnoreCase(credential.getStatus())) {
                showError("Approve or reject each pending credential first.");
                return;
            }
        }
        if (!coordinator.runBackgroundCheck(selected, true)) {
            return;
        }
        selected.setVerified(true);
        if (!DataWriter.saveVolunteer(selected)) {
            selected.setVerified(false);
            showError("The approval could not be saved. Please try again.");
            return;
        }
        notify(selected, "Volunteer profile approved", "A coordinator approved your volunteer profile. "
                + "You can now accept requests that match your specialties and credentials.");
        refreshLists();
        showSuccess(selected.getFirstName() + " is now an approved volunteer.");
    }

    /**
     * Rejects the selected volunteer's application.
     */
    @FXML
    private void rejectVolunteer() {
        if (selected == null || coordinator == null || !confirm("Reject this volunteer?",
                "Any pending credentials will be marked Rejected. The volunteer can update their profile and ask again.")) {
            return;
        }
        ArrayList<Credential> before = new ArrayList<Credential>(selected.getCredentials());
        coordinator.runBackgroundCheck(selected, false);
        for (int i = 0; i < selected.getCredentials().size(); i++) {
            Credential credential = selected.getCredentials().get(i);
            if ("Pending".equalsIgnoreCase(credential.getStatus())) {
                selected.getCredentials().set(i, new Credential(credential.getType(), "Rejected"));
            }
        }
        selected.setVerified(false);
        if (!DataWriter.saveVolunteer(selected)) {
            selected.getCredentials().clear();
            selected.getCredentials().addAll(before);
            showError("The decision could not be saved. Please try again.");
            return;
        }
        notify(selected, "Volunteer profile not approved", "A coordinator could not approve your volunteer "
                + "profile. Update your credentials on My Account or contact a volunteer coordinator.");
        refreshLists();
        showSuccess("The volunteer was notified.");
    }

    /**
     * Removes approval from a volunteer, for example after a credential expires.
     */
    @FXML
    private void suspendVolunteer() {
        if (selected == null || coordinator == null) {
            return;
        }
        if (selected.isDispatched() || VolunteerManager.getInstance().getCurrentAssignment(selected) != null) {
            showError("This volunteer is on an assignment. Wait until it is finished or reassigned.");
            return;
        }
        if (!confirm("Remove approval?", "The volunteer won't be able to accept requests until approved again.")) {
            return;
        }
        selected.setVerified(false);
        if (!DataWriter.saveVolunteer(selected)) {
            selected.setVerified(true);
            showError("The change could not be saved. Please try again.");
            return;
        }
        notify(selected, "Volunteer approval removed", "A coordinator removed your volunteer approval. "
                + "Contact a volunteer coordinator for details.");
        refreshLists();
        showSuccess("Approval removed.");
    }

    /**
     * Gives a user a coordinator role after their application is approved.
     */
    @FXML
    private void grantRole() {
        if (coordinator == null) {
            return;
        }
        String username = roleUsername.getText().trim();
        CoordinatorRole role = null;
        for (int i = 0; i < ROLES.length; i++) {
            if (ROLES[i].equals(roleChoice.getValue())) {
                role = ROLE_VALUES[i];
            }
        }
        if (username.isEmpty() || role == null) {
            showRoleMessage("Enter a username and choose a role.", true);
            return;
        }
        User target = null;
        for (User user : DataLoader.getAllUsers()) {
            if (user.getUserName() != null && user.getUserName().equalsIgnoreCase(username)) {
                target = user;
            }
        }
        if (target == null) {
            showRoleMessage("No account has that username.", true);
            return;
        }
        if (target.getUserId().equals(coordinator.getUserId())) {
            showRoleMessage("You can't change your own role.", true);
            return;
        }
        if (target instanceof Coordinator && ((Coordinator) target).getRole() == role) {
            showRoleMessage("That user already has this role.", true);
            return;
        }
        for (Volunteer volunteer : VolunteerManager.getInstance().getVolunteers()) {
            if (volunteer.getUserId().equals(target.getUserId())
                    && (volunteer.isDispatched() || VolunteerManager.getInstance().getCurrentAssignment(volunteer) != null)) {
                showRoleMessage("This volunteer is on an assignment. Wait until it is finished.", true);
                return;
            }
        }
        if (!confirm("Grant " + roleChoice.getValue() + " role?", target.getFirstName() + " " + target.getLastName()
                + " will become a " + roleChoice.getValue() + " and will be able to see other users' information.")) {
            return;
        }

        Coordinator updated = new Coordinator(role, target.getFirstName(), target.getLastName(), target.getUserId(),
                target.getEmail(), target.getPhone(), target.getUserName(), target.getPassword(), target.getLocation(),
                target.getBirthDate(), target.getNotificationPreference(), target.getEmergencyContacts(),
                VolunteerManager.getInstance());
        if (!HurricaneReliefApplication.getInstance().updateAccount(updated)) {
            showRoleMessage("The role could not be saved. Please try again.", true);
            return;
        }
        notify(updated, "Coordinator role approved", "You are now a " + roleChoice.getValue()
                + ". Sign out and sign back in to use your coordinator tools.");
        roleUsername.clear();
        roleChoice.setValue(null);
        selected = null;
        setShown(detailBox, false);
        detailName.setText("Select a volunteer");
        detailStatus.setText("");
        refreshLists();
        showRoleMessage(updated.getFirstName() + " " + updated.getLastName() + " is now a coordinator.", false);
    }

    /**
     * Returns to the volunteer coordinator dashboard.
     */
    @FXML
    private void backToDashboard() {
        try {
            CoordinatorNavigation.show(approveButton.getScene());
        } catch (java.io.IOException | RuntimeException exception) {
            showError("Could not open the dashboard. " + exception.getMessage());
        }
    }

    /**
     * Sends an in-app notification to one user.
     */
    private void notify(User user, String title, String text) {
        ArrayList<User> users = new ArrayList<User>();
        users.add(user);
        CommunicationManager.getInstance().notifyUsers(users, title, text);
    }

    private boolean confirm(String heading, String text) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, text, ButtonType.CANCEL, ButtonType.OK);
        alert.initOwner(approveButton.getScene().getWindow());
        alert.setHeaderText(heading);
        return alert.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    private String statusStyle(String status) {
        if ("Valid".equalsIgnoreCase(status)) {
            return "status-approved";
        }
        if ("Rejected".equalsIgnoreCase(status)) {
            return "status-rejected";
        }
        return "status-pending";
    }

    private String list(ArrayList<String> values) {
        if (values == null || values.isEmpty()) {
            return "None listed";
        }
        return String.join(", ", values);
    }

    private String value(String text) {
        if (text == null || text.trim().isEmpty()) {
            return "Not provided";
        }
        return text.trim();
    }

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

    private void setShown(javafx.scene.Node node, boolean shown) {
        node.setVisible(shown);
        node.setManaged(shown);
    }

    private void hideFeedback() {
        feedback.setVisible(false);
        feedback.setManaged(false);
    }

    private void showError(String message) {
        showFeedback(feedback, message, true);
    }

    private void showSuccess(String message) {
        showFeedback(feedback, message, false);
    }

    private void showRoleMessage(String message, boolean error) {
        showFeedback(roleFeedback, message, error);
    }

    private void showFeedback(Label label, String message, boolean error) {
        label.setText(message);
        label.getStyleClass().removeAll("form-error", "form-success");
        label.getStyleClass().add(error ? "form-error" : "form-success");
        label.setVisible(true);
        label.setManaged(true);
    }

    /**
     * Shows a volunteer in the lists as "Name - Active/Inactive".
     */
    private static class VolunteerCell extends ListCell<Volunteer> {
        @Override
        protected void updateItem(Volunteer volunteer, boolean empty) {
            super.updateItem(volunteer, empty);
            if (empty || volunteer == null) {
                setText(null);
            } else {
                String state = volunteer.isAvailability() ? "Active" : "Inactive";
                setText(volunteer.getFirstName() + " " + volunteer.getLastName() + "  -  " + state);
            }
        }
    }
}
