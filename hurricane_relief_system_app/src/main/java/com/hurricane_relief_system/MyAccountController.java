package com.hurricane_relief_system;

import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;
import com.controllers.SharedNavigationController;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

public class MyAccountController {
    @FXML private Label initials, fullName, firstName, lastName, birthDate, phone, email;
    @FXML private Label streetAddress, apartment, city, state, zipCode;
    @FXML private Label username, notificationPreference, accountId;
    @FXML private VBox emergencyContacts;
    @FXML private Button editProfileButton, volunteerButton, coordinatorButton, signOutButton;
    @FXML private Label accountRole, sideTitle;
    @FXML private VBox volunteerProfileCard, volunteerCard, coordinatorCard, adminCard;
    @FXML private Button adminButton;
    @FXML private Label volunteerStatus, volunteerAvailability, volunteerTravel, volunteerSkills;
    @FXML private Label volunteerCredentials, volunteerSupplies, volunteerHours;
    @FXML private Button editVolunteerButton;
    @FXML private Hyperlink changePasswordLink;
    @FXML private SharedNavigationController navigationController;

    private AccountViewData account;
    private Consumer<AccountViewData> editHandler =
        data -> showMessage("Profile editing is coming soon.");
    private Runnable passwordHandler =
        () -> showMessage("Password changes are coming soon.");
    private Consumer<AccountViewData> volunteerHandler =
        data -> showMessage("Volunteer registration is coming soon.");
    private Consumer<AccountViewData> coordinatorHandler =
        data -> showMessage("Coordinator applications are coming soon.");
    private Runnable adminHandler =
        () -> showMessage("Volunteer approvals are coming soon.");
    private Runnable signOutHandler =
        () -> showMessage("Connect Sign Out to your session manager and login screen. You are still signed in.");

    @FXML private void initialize() {
        navigationController.setActivePage("account");
        setAccountActionsDisabled(true);
        emergencyContacts.getChildren().setAll(new Label("No account loaded."));
    }

    /** Call after FXMLLoader.load(), then again after successful profile updates. */
    public void setAccountData(AccountViewData data) {
        account = Objects.requireNonNull(data);
        String displayName = (clean(data.firstName()) + " " + clean(data.lastName())).trim();
        fullName.setText(displayName.isEmpty() ? "My Account" : displayName);
        String letters = firstLetter(data.firstName()) + firstLetter(data.lastName());
        initials.setText(letters.isEmpty() ? "?" : letters);
        firstName.setText(value(data.firstName()));
        lastName.setText(value(data.lastName()));
        birthDate.setText(data.birthDate() == null ? "Not provided" :
            data.birthDate().format(DateTimeFormatter.ofPattern("MMMM d, uuuu", Locale.US)));
        phone.setText(value(data.phone()));
        email.setText(value(data.email()));
        streetAddress.setText(value(data.streetAddress()));
        apartment.setText(value(data.apartment()));
        city.setText(value(data.city()));
        state.setText(value(data.state()));
        zipCode.setText(value(data.zipCode()));
        username.setText(value(data.username()));
        notificationPreference.setText(value(data.notificationPreference()));
        accountId.setText(value(data.userId()));
        emergencyContacts.getChildren().clear();
        if (data.emergencyContacts().isEmpty()) {
            Label empty = new Label("No emergency contact provided.");
            empty.setWrapText(true);
            emergencyContacts.getChildren().add(empty);
        } else {
            for (int i = 0; i < data.emergencyContacts().size(); i++) {
                AccountViewData.EmergencyContact contact = data.emergencyContacts().get(i);
                VBox block = new VBox(12);
                if (data.emergencyContacts().size() > 1) {
                    Label title = new Label("Contact " + (i + 1));
                    title.getStyleClass().add("account-key");
                    block.getChildren().add(title);
                }
                block.getChildren().addAll(
                    detail("Name", contact.name()),
                    detail("Phone Number", contact.phone()),
                    detail("Email Address", contact.email()));
                emergencyContacts.getChildren().add(block);
                if (i < data.emergencyContacts().size() - 1)
                    emergencyContacts.getChildren().add(new Separator());
            }
        }
        showRoleCards(data);
        setAccountActionsDisabled(false);
    }

    /**
     * Shows only the cards that fit the account type. Volunteers see their volunteer
     * profile instead of "Become a Volunteer", and coordinators don't see either sign-up card.
     */
    private void showRoleCards(AccountViewData data) {
        accountRole.setText(data.roleName() + " account");
        setShown(volunteerCard, data.isRequester());
        setShown(coordinatorCard, !data.isCoordinator());
        setShown(volunteerProfileCard, data.isVolunteer());
        setShown(adminCard, data.canReviewVolunteers());
        if (data.isVolunteer()) {
            volunteerStatus.setText(value(data.approvalStatus()));
            volunteerStatus.getStyleClass().removeAll("status-approved", "status-pending");
            volunteerStatus.getStyleClass().add("Approved".equals(data.approvalStatus())
                    ? "status-approved" : "status-pending");
            volunteerAvailability.setText(value(data.availability()));
            volunteerTravel.setText(value(data.travelDistance()));
            volunteerSkills.setText(value(data.skills()));
            volunteerCredentials.setText(value(data.credentials()));
            volunteerSupplies.setText(value(data.supplies()));
            volunteerHours.setText(value(data.volunteerHours()));
        }
        sideTitle.setText(data.isRequester() ? "Get Involved" : data.roleName());
    }

    private void setShown(VBox card, boolean shown) {
        card.setVisible(shown);
        card.setManaged(shown);
    }

    private HBox detail(String keyText, String text) {
        Label key = new Label(keyText);
        key.setMinWidth(145);
        key.setPrefWidth(145);
        key.getStyleClass().add("account-key");
        Label value = new Label(value(text));
        value.setWrapText(true);
        value.setMinWidth(0);
        value.setMaxWidth(Double.MAX_VALUE);
        value.getStyleClass().add("account-value");
        HBox.setHgrow(value, Priority.ALWAYS);
        return new HBox(18, key, value);
    }

    private String clean(String text) { return text == null ? "" : text.trim(); }
    private String value(String text) { return clean(text).isEmpty() ? "Not provided" : clean(text); }
    private String firstLetter(String text) {
        String cleaned = clean(text);
        if (cleaned.isEmpty()) return "";
        return new String(Character.toChars(cleaned.codePointAt(0))).toUpperCase(Locale.ROOT);
    }
    private void setAccountActionsDisabled(boolean disabled) {
        editProfileButton.setDisable(disabled);
        changePasswordLink.setDisable(disabled);
        volunteerButton.setDisable(disabled);
        coordinatorButton.setDisable(disabled);
        editVolunteerButton.setDisable(disabled);
        adminButton.setDisable(disabled);
        // Sign Out stays available even if profile loading fails.
    }

    @FXML private void editProfile() { if (account != null) editHandler.accept(account); }
    @FXML private void changePassword() { if (account != null) passwordHandler.run(); }
    @FXML private void registerVolunteer() { if (account != null) volunteerHandler.accept(account); }
    @FXML private void registerCoordinator() { if (account != null) coordinatorHandler.accept(account); }
    @FXML private void signOut() { signOutHandler.run(); }
    @FXML private void openAdmin() { if (account != null) adminHandler.run(); }
    public void setAdminHandler(Runnable handler) { adminHandler = Objects.requireNonNull(handler); }

    public void setEditProfileHandler(Consumer<AccountViewData> handler) { editHandler = Objects.requireNonNull(handler); }
    public void setChangePasswordHandler(Runnable handler) { passwordHandler = Objects.requireNonNull(handler); }
    public void setVolunteerRegistrationHandler(Consumer<AccountViewData> handler) { volunteerHandler = Objects.requireNonNull(handler); }
    public void setCoordinatorRegistrationHandler(Consumer<AccountViewData> handler) { coordinatorHandler = Objects.requireNonNull(handler); }
    public void setSignOutHandler(Runnable handler) { signOutHandler = Objects.requireNonNull(handler); }

    private void showMessage(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK);
        if (signOutButton.getScene() != null && signOutButton.getScene().getWindow() != null)
            alert.initOwner(signOutButton.getScene().getWindow());
        alert.setHeaderText("Account");
        alert.showAndWait();
    }
}
