package com.controllers;

import com.hurricane_relief_system.App;
import com.location.Address;
import com.location.Coordinates;
import com.location.MapTools;
import com.model.AidRequester;
import com.model.CoordinatorRole;
import com.model.HurricaneReliefApplication;
import com.model.Location;
import com.model.NotificationType;
import com.model.User;
import com.model.Volunteer;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/**
 * Shows the signed-in user's account and handles profile edits, password changes,
 * volunteer registration, coordinator applications, and signing out.
 */
public class MyAccountController {
    private static final String VOLUNTEER_TEXT =
            "Share your time and skills to help people recover from the storm.";
    private static final String MATCHED_SKILLS = "Food Distribution, Shelter Assistance, Construction, "
            + "Debris Removal, Transportation, Medical Supply Delivery, Animal Care";
    private static final int MAX_REASON_LENGTH = 500;
    private static final double MAX_TRAVEL_MILES = 500;

    @FXML private Label initials, fullName, accountType, firstName, lastName, birthDate, phone, email;
    @FXML private Label streetAddress, apartment, city, state, zipCode;
    @FXML private Label username, notificationPreference, accountId, volunteerDescription;
    @FXML private VBox emergencyContacts, coordinatorCard;
    @FXML private Button editProfileButton, volunteerButton, coordinatorButton, signOutButton;
    @FXML private Hyperlink changePasswordLink;
    @FXML private SharedNavigationController navigationController;

    private AccountViewData account;
    private String editProfileText;
    private boolean saving;

    @FXML private void initialize() {
        navigationController.setActivePage("account");
        editProfileText = editProfileButton.getText();
        setAccountActionsDisabled(true);
        emergencyContacts.getChildren().setAll(new Label("No account loaded."));
    }

    /**
     * Shows an account's details. Call after FXMLLoader.load(); the screen calls it
     * again itself after a successful profile update.
     * @param data the account details to show
     */
    public void setAccountData(AccountViewData data) {
        account = Objects.requireNonNull(data);
        String displayName = (clean(data.firstName()) + " " + clean(data.lastName())).trim();
        fullName.setText(displayName.isEmpty() ? "My Account" : displayName);
        accountType.setText(data.accountType().label() + " account");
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
        setAccountActionsDisabled(saving);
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
        if (disabled || account == null) {
            volunteerButton.setDisable(true);
            coordinatorButton.setDisable(true);
        } else {
            updateGetInvolved(account.accountType());
        }
        // Sign Out stays available even if profile loading fails.
    }

    /** Offers volunteer registration to requesters and coordinator applications to non-coordinators. */
    private void updateGetInvolved(AccountViewData.AccountType type) {
        if (type == AccountViewData.AccountType.AID_REQUESTER) {
            volunteerDescription.setText(VOLUNTEER_TEXT);
            volunteerButton.setText("Register as a Volunteer");
            volunteerButton.setDisable(false);
        } else if (type == AccountViewData.AccountType.VOLUNTEER) {
            volunteerDescription.setText("This account is already registered as a volunteer. "
                    + "Find requests to help with on your volunteer dashboard.");
            volunteerButton.setText("Already a Volunteer");
            volunteerButton.setDisable(true);
        } else {
            volunteerDescription.setText("Volunteer registration is for aid requester accounts. "
                    + "Coordinators manage volunteers from their own account.");
            volunteerButton.setText("Not Available");
            volunteerButton.setDisable(true);
        }
        boolean canApply = type == AccountViewData.AccountType.AID_REQUESTER
                || type == AccountViewData.AccountType.VOLUNTEER;
        coordinatorCard.setVisible(canApply);
        coordinatorCard.setManaged(canApply);
        coordinatorButton.setDisable(!canApply);
    }

    /** Shows that an address lookup is running and blocks other account changes until it ends. */
    private void setSaving(boolean value) {
        saving = value;
        editProfileButton.setText(value ? "Saving..." : editProfileText);
        setAccountActionsDisabled(value);
    }

    @FXML private void editProfile() {
        User user = signedInUser();
        if (user != null && !saving) {
            openProfileDialog(user, ProfileForm.from(user));
        }
    }

    @FXML private void changePassword() {
        User user = signedInUser();
        if (user == null || saving) {
            return;
        }
        Dialog<ButtonType> dialog = createDialog("Change Password", "Change your password", "Change Password");
        PasswordField current = passwordField("Current password");
        PasswordField next = passwordField("New password");
        PasswordField confirm = passwordField("Confirm new password");
        Label error = errorLabel();
        VBox content = new VBox(12,
                field("Current Password", current),
                field("New Password", next),
                hint("Use at least " + AccountValidation.MIN_PASSWORD_LENGTH + " characters."),
                field("Confirm New Password", confirm),
                error);
        content.setPrefWidth(400);
        dialog.getDialogPane().setContent(content);
        confirmButton(dialog).addEventFilter(ActionEvent.ACTION, event -> {
            String problem = "";
            if (current.getText().isEmpty() || next.getText().isEmpty() || confirm.getText().isEmpty()) {
                problem = "Complete all three password fields.";
            } else if (!user.passwordMatches(current.getText())) {
                problem = "Your current password is incorrect.";
            } else if (!AccountValidation.isValidPassword(next.getText())) {
                problem = "Your new password must be at least " + AccountValidation.MIN_PASSWORD_LENGTH + " characters.";
            } else if (next.getText().equals(current.getText())) {
                problem = "Choose a new password that is different from your current one.";
            } else if (!next.getText().equals(confirm.getText())) {
                problem = "The new passwords do not match.";
            }
            if (!problem.isEmpty()) {
                showDialogError(error, problem);
                event.consume();
            }
        });
        Platform.runLater(current::requestFocus);
        if (!accepted(dialog.showAndWait())) {
            return;
        }
        if (HurricaneReliefApplication.getInstance().changePassword(user, current.getText(), next.getText())) {
            showInformation("Password changed",
                    "Your password was changed. Use your new password the next time you sign in.");
        } else {
            showError("Password not changed",
                    "Your new password could not be saved, so your current password still works. Please try again.");
        }
    }

    @FXML private void registerVolunteer() {
        User user = signedInUser();
        if (user == null || saving) {
            return;
        }
        if (!(user instanceof AidRequester)) {
            showInformation("Volunteer registration", "Only aid requester accounts can register as volunteers.");
            return;
        }
        HurricaneReliefApplication application = HurricaneReliefApplication.getInstance();
        if (application.hasOpenRequests(user)) {
            showError("Open requests",
                    "You still have open help requests. Wait until they are completed, or cancel them from "
                    + "My Requests, before registering as a volunteer.");
            return;
        }
        if (user.getLocation() == null) {
            showError("Address needed", "Add your home address with Edit Profile first. "
                    + "Volunteers are matched to nearby requests by distance.");
            return;
        }

        Dialog<ButtonType> dialog = createDialog("Become a Volunteer", "Register as a volunteer", "Register");
        TextField skills = textField("", "Food Distribution, Transportation");
        TextField distance = textField("", "25");
        TextField supplies = textField("", "Pickup truck, chainsaw, first aid kit");
        CheckBox available = new CheckBox("I am available to help now");
        available.setSelected(true);
        Label error = errorLabel();
        String accountNote = "Your account becomes a volunteer account with the same username, password, "
                + "and contact details. A coordinator must approve it before you can accept requests.";
        if (!hasCoordinates(user.getLocation())) {
            accountNote += " Your saved address does not have a confirmed map location yet, so distance "
                    + "matching will not work until you update it with Edit Profile.";
        }
        VBox content = new VBox(12,
                field("Skills", skills),
                hint("Separate skills with commas. Requests are matched using: " + MATCHED_SKILLS + "."),
                field("Maximum Travel Distance (miles)", distance),
                field("Supplies or Vehicle (optional)", supplies),
                available,
                hint(accountNote),
                error);
        content.setPrefWidth(460);
        dialog.getDialogPane().setContent(content);
        confirmButton(dialog).addEventFilter(ActionEvent.ACTION, event -> {
            String problem = "";
            if (splitList(skills.getText()).isEmpty()) {
                problem = "Enter at least one skill.";
            } else if (travelMiles(distance.getText()) <= 0) {
                problem = "Enter a travel distance in miles, greater than 0 and no more than "
                        + (int) MAX_TRAVEL_MILES + ".";
            }
            if (!problem.isEmpty()) {
                showDialogError(error, problem);
                event.consume();
            }
        });
        Platform.runLater(skills::requestFocus);
        if (!accepted(dialog.showAndWait())) {
            return;
        }

        Volunteer volunteer;
        try {
            volunteer = application.becomeVolunteer((AidRequester) user, splitList(skills.getText()),
                    travelMiles(distance.getText()), splitList(supplies.getText()), available.isSelected());
        } catch (IllegalStateException | IllegalArgumentException exception) {
            showError("Registration not completed", exception.getMessage());
            return;
        }
        if (volunteer == null) {
            showError("Registration not saved",
                    "Your volunteer registration could not be saved, so your account was not changed. Please try again.");
            return;
        }
        showInformation("Welcome, volunteer", "You are now registered as a volunteer. "
                + "A coordinator must approve your account before you can accept requests.");
        try {
            App.showSignedInHome();
        } catch (IOException exception) {
            showError("Navigation error", "Could not open the volunteer dashboard.\n" + exception.getMessage());
        }
    }

    @FXML private void registerCoordinator() {
        User user = signedInUser();
        if (user == null || saving || account.accountType() == AccountViewData.AccountType.COORDINATOR) {
            return;
        }
        HurricaneReliefApplication application = HurricaneReliefApplication.getInstance();
        Dialog<ButtonType> dialog = createDialog("Become a Coordinator", "Apply to be a coordinator",
                "Send Application");
        ComboBox<CoordinatorRole> role = new ComboBox<>();
        role.getItems().setAll(CoordinatorRole.values());
        role.setPromptText("Choose a role");
        role.setConverter(new StringConverter<CoordinatorRole>() {
            @Override
            public String toString(CoordinatorRole value) {
                return value == null ? "" : roleName(value) + " - " + roleDescription(value);
            }

            @Override
            public CoordinatorRole fromString(String text) {
                return null;
            }
        });
        TextArea reason = new TextArea();
        reason.setPromptText("Describe your experience and why you want this role.");
        reason.setWrapText(true);
        reason.setPrefRowCount(5);
        Label error = errorLabel();
        VBox content = new VBox(12,
                field("Coordinator Role", role),
                field("Why do you want this role?", reason),
                hint("Up to " + MAX_REASON_LENGTH + " characters. Your application and contact details are "
                        + "sent to the coordinators' inboxes for review."),
                error);
        content.setPrefWidth(480);
        dialog.getDialogPane().setContent(content);
        confirmButton(dialog).addEventFilter(ActionEvent.ACTION, event -> {
            String problem = "";
            if (role.getValue() == null) {
                problem = "Choose the coordinator role you are applying for.";
            } else if (reason.getText().trim().isEmpty()) {
                problem = "Tell the coordinators why you want this role.";
            } else if (reason.getText().trim().length() > MAX_REASON_LENGTH) {
                problem = "Keep your reason to " + MAX_REASON_LENGTH + " characters or fewer.";
            } else if (application.hasCoordinatorApplication(user, role.getValue())) {
                problem = "You already applied for this role. A coordinator will review it.";
            }
            if (!problem.isEmpty()) {
                showDialogError(error, problem);
                event.consume();
            }
        });
        if (!accepted(dialog.showAndWait())) {
            return;
        }

        boolean sent;
        try {
            sent = application.applyForCoordinator(user, role.getValue(), reason.getText());
        } catch (IllegalStateException | IllegalArgumentException exception) {
            showError("Application not sent", exception.getMessage());
            return;
        }
        if (sent) {
            showInformation("Application sent", "Your application to be a " + roleName(role.getValue())
                    + " was sent to the coordinators. They will contact you using the details on your account.");
        } else {
            showError("Application not sent", "Your application could not be saved. Please try again.");
        }
    }

    @FXML private void signOut() {
        HurricaneReliefApplication.getInstance().logout();
        returnToLogin();
    }

    // --- Edit Profile ---

    /** Opens the Edit Profile dialog with the given values and saves them when confirmed. */
    private void openProfileDialog(User user, ProfileForm initial) {
        Dialog<ButtonType> dialog = createDialog("Edit Profile", "Update your account details", "Save Changes");
        TextField first = textField(initial.firstName, "First name");
        TextField last = textField(initial.lastName, "Last name");
        TextField phoneField = textField(initial.phone, "843-555-0100");
        TextField emailField = textField(initial.email, "name@example.com");
        TextField street = textField(initial.street, "Street address");
        TextField apartmentField = textField(initial.apartment, "Optional");
        TextField cityField = textField(initial.city, "City");
        ComboBox<String> stateField = new ComboBox<>();
        stateField.getItems().setAll(AccountValidation.STATE_CODES);
        stateField.setPromptText("State");
        stateField.setValue(initial.state.isEmpty() ? null : initial.state);
        TextField zip = textField(initial.zip, "5-digit ZIP");
        ComboBox<NotificationType> notification = new ComboBox<>();
        notification.getItems().setAll(NotificationType.values());
        notification.setPromptText("Choose a preference");
        notification.setConverter(new StringConverter<NotificationType>() {
            @Override
            public String toString(NotificationType value) {
                return value == null ? "" : notificationName(value);
            }

            @Override
            public NotificationType fromString(String text) {
                return null;
            }
        });
        notification.setValue(initial.notification);
        TextField contactName = textField(initial.contactName, "Full name");
        TextField contactPhone = textField(initial.contactPhone, "843-555-0100");
        TextField contactEmail = textField(initial.contactEmail, "Optional");
        Label error = errorLabel();

        GridPane personal = twoColumns();
        personal.addRow(0, field("First Name *", first), field("Last Name *", last));
        personal.addRow(1, field("Phone Number *", phoneField), field("Email Address *", emailField));
        GridPane address = twoColumns();
        address.add(field("Street Address", street), 0, 0, 2, 1);
        address.addRow(1, field("Apartment / Unit", apartmentField), field("City", cityField));
        address.addRow(2, field("State", stateField), field("ZIP Code", zip));
        GridPane contact = twoColumns();
        contact.add(field("Name *", contactName), 0, 0, 2, 1);
        contact.addRow(1, field("Phone Number *", contactPhone), field("Email Address", contactEmail));
        boolean volunteer = user instanceof Volunteer;
        String addressHint = volunteer
                ? "Required for volunteers so nearby requests can be matched."
                : "Optional. Leave every address field blank to remove your saved address.";

        VBox content = new VBox(12,
                section("Personal Information"), personal,
                section("Address"), hint(addressHint), address,
                section("Notifications"), field("Notification Preference *", notification),
                section("Emergency Contact"), contact,
                hint("Fields marked * are required."),
                error);
        content.setPadding(new Insets(0, 14, 4, 0));
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setPrefViewportWidth(560);
        double windowHeight = signOutButton.getScene() == null ? 900 : signOutButton.getScene().getHeight();
        scroll.setPrefViewportHeight(Math.max(240, Math.min(560, windowHeight - 250)));
        dialog.getDialogPane().setContent(scroll);

        Supplier<ProfileForm> entered = () -> new ProfileForm(first.getText(), last.getText(),
                phoneField.getText(), emailField.getText(), street.getText(), apartmentField.getText(),
                cityField.getText(), stateField.getValue(), zip.getText(), notification.getValue(),
                contactName.getText(), contactPhone.getText(), contactEmail.getText());
        confirmButton(dialog).addEventFilter(ActionEvent.ACTION, event -> {
            String problem = validateProfile(entered.get(), volunteer);
            if (!problem.isEmpty()) {
                showDialogError(error, problem);
                event.consume();
            }
        });
        Platform.runLater(first::requestFocus);
        if (accepted(dialog.showAndWait())) {
            saveProfile(user, entered.get());
        }
    }

    /** Applies the sign-up rules to the Edit Profile values. */
    private String validateProfile(ProfileForm form, boolean volunteer) {
        if (form.firstName.isEmpty() || form.lastName.isEmpty() || form.phone.isEmpty() || form.email.isEmpty()
                || form.contactName.isEmpty() || form.contactPhone.isEmpty()) {
            return "Complete all required fields before saving.";
        }
        if (!AccountValidation.isValidEmail(form.email)) {
            return "Enter a valid email address.";
        }
        if (!AccountValidation.isValidPhone(form.phone) || !AccountValidation.isValidPhone(form.contactPhone)) {
            return "Enter a valid 10-digit phone number for you and your emergency contact.";
        }
        if (!form.contactEmail.isEmpty() && !AccountValidation.isValidEmail(form.contactEmail)) {
            return "Enter a valid emergency contact email address.";
        }
        if (volunteer && !form.hasAddress()) {
            return "Volunteers need a home address so nearby requests can be matched.";
        }
        if (form.hasAddress()) {
            if (form.street.isEmpty() || form.city.isEmpty() || form.state.isEmpty()) {
                return volunteer
                        ? "Enter a street address, city, and state."
                        : "Enter a street address, city, and state, or leave the whole address blank.";
            }
            if (!AccountValidation.STATE_CODES.contains(form.state)) {
                return "Choose a state from the list.";
            }
            if (!AccountValidation.isValidZip(form.zip)) {
                return "Enter a 5-digit ZIP code.";
            }
            if (!AccountValidation.isValidApartment(form.apartment)) {
                return "Use a numeric apartment number.";
            }
        }
        if (form.notification == null) {
            return "Choose how you want to be notified.";
        }
        return "";
    }

    /** Looks up coordinates for a changed address, then saves the profile. */
    private void saveProfile(User user, ProfileForm form) {
        if (!form.hasAddress()) {
            commitProfile(user, form, null, "");
            return;
        }
        Location current = user.getLocation();
        if (form.sameAddress(current) && hasCoordinates(current)) {
            commitProfile(user, form, form.toLocation(current.getLatitude(), current.getLongitude()), "");
            return;
        }
        Address address = new Address(form.street, form.city, form.state, form.zip);
        Task<Coordinates> lookup = new Task<Coordinates>() {
            @Override
            protected Coordinates call() throws Exception {
                return MapTools.getInstance().getCoordinates(address);
            }
        };
        setSaving(true);
        lookup.setOnSucceeded(event -> {
            setSaving(false);
            if (HurricaneReliefApplication.getInstance().getCurrentUser() != user) {
                return;
            }
            Coordinates coordinates = lookup.getValue();
            if (coordinates == null) {
                handleAddressLookupFailure(user, form);
                return;
            }
            commitProfile(user, form, form.toLocation(coordinates.getLatitude(), coordinates.getLongitude()), "");
        });
        lookup.setOnFailed(event -> {
            setSaving(false);
            if (HurricaneReliefApplication.getInstance().getCurrentUser() == user) {
                handleAddressLookupFailure(user, form);
            }
        });
        Thread thread = new Thread(lookup, "account-address-lookup");
        thread.setDaemon(true);
        thread.start();
    }

    /**
     * Volunteers need real coordinates for distance matching, so their edit is not saved.
     * Other accounts keep the address without a map location; the request form checks it again.
     */
    private void handleAddressLookupFailure(User user, ProfileForm form) {
        if (user instanceof Volunteer) {
            showError("Address not confirmed", "We couldn't confirm this address, so your profile was not changed. "
                    + "Volunteers need a confirmed address so nearby requests can be matched. "
                    + "Check the address and your connection, then try again.");
            openProfileDialog(user, form);
            return;
        }
        commitProfile(user, form, form.toLocation(0, 0), "Your address was saved, but its map location "
                + "could not be confirmed. It will be checked again when you request help.");
    }

    /** Saves the profile through the application and refreshes the screen. */
    private void commitProfile(User user, ProfileForm form, Location location, String note) {
        String contact = AccountValidation.formatEmergencyContact(form.contactName, form.contactPhone,
                form.contactEmail);
        ArrayList<String> contacts = new ArrayList<>();
        if (user.getEmergencyContacts() != null) {
            contacts.addAll(user.getEmergencyContacts());
        }
        int first = -1;
        for (int i = 0; i < contacts.size() && first < 0; i++) {
            if (contacts.get(i) != null && !contacts.get(i).trim().isEmpty()) {
                first = i;
            }
        }
        // Only the first contact is edited here; any additional saved contacts are kept.
        if (first < 0) {
            contacts.add(0, contact);
        } else {
            contacts.set(first, contact);
        }

        boolean saved = HurricaneReliefApplication.getInstance().updateProfile(user, form.firstName,
                form.lastName, form.email, form.phone, location, form.notification, contacts);
        if (!saved) {
            showError("Profile not saved",
                    "Your changes could not be saved, so your account was not changed. Please try again.");
            return;
        }
        setAccountData(AccountViewData.from(user));
        showInformation("Profile updated", note.isEmpty()
                ? "Your account details were saved."
                : "Your account details were saved. " + note);
    }

    private static boolean hasCoordinates(Location location) {
        return location != null && Double.isFinite(location.getLatitude())
                && Double.isFinite(location.getLongitude())
                && Math.abs(location.getLatitude()) <= 90 && Math.abs(location.getLongitude()) <= 180
                && (location.getLatitude() != 0 || location.getLongitude() != 0);
    }

    /** Values entered in the Edit Profile dialog. */
    private static final class ProfileForm {
        final String firstName;
        final String lastName;
        final String phone;
        final String email;
        final String street;
        final String apartment;
        final String city;
        final String state;
        final String zip;
        final NotificationType notification;
        final String contactName;
        final String contactPhone;
        final String contactEmail;

        ProfileForm(String firstName, String lastName, String phone, String email, String street,
                    String apartment, String city, String state, String zip, NotificationType notification,
                    String contactName, String contactPhone, String contactEmail) {
            this.firstName = AccountValidation.clean(firstName);
            this.lastName = AccountValidation.clean(lastName);
            this.phone = AccountValidation.clean(phone);
            this.email = AccountValidation.clean(email);
            this.street = AccountValidation.clean(street);
            this.apartment = AccountValidation.clean(apartment);
            this.city = AccountValidation.clean(city);
            this.state = AccountValidation.clean(state).toUpperCase(Locale.ROOT);
            this.zip = AccountValidation.clean(zip);
            this.notification = notification;
            this.contactName = AccountValidation.clean(contactName);
            this.contactPhone = AccountValidation.clean(contactPhone);
            this.contactEmail = AccountValidation.clean(contactEmail);
        }

        /** Fills the form from the account's saved details. */
        static ProfileForm from(User user) {
            Location location = user.getLocation();
            AccountViewData data = AccountViewData.from(user);
            AccountViewData.EmergencyContact contact = data.emergencyContacts().isEmpty()
                    ? null : data.emergencyContacts().get(0);
            return new ProfileForm(user.getFirstName(), user.getLastName(), user.getPhone(), user.getEmail(),
                    location == null ? "" : location.getStreetAddress(),
                    location == null || location.getApartmentNum() <= 0
                            ? "" : String.valueOf(location.getApartmentNum()),
                    location == null ? "" : location.getCity(),
                    location == null ? "" : location.getState(),
                    location == null ? "" : location.getZipcode(),
                    user.getNotificationPreference(),
                    contact == null ? "" : contact.name(),
                    contact == null ? "" : contact.phone(),
                    contact == null ? "" : contact.email());
        }

        boolean hasAddress() {
            return !street.isEmpty() || !apartment.isEmpty() || !city.isEmpty() || !state.isEmpty()
                    || !zip.isEmpty();
        }

        int apartmentNumber() {
            return apartment.isEmpty() ? 0 : Integer.parseInt(apartment);
        }

        boolean sameAddress(Location location) {
            return location != null
                    && street.equalsIgnoreCase(AccountValidation.clean(location.getStreetAddress()))
                    && apartmentNumber() == Math.max(0, location.getApartmentNum())
                    && city.equalsIgnoreCase(AccountValidation.clean(location.getCity()))
                    && state.equalsIgnoreCase(AccountValidation.clean(location.getState()))
                    && zip.equals(AccountValidation.clean(location.getZipcode()));
        }

        Location toLocation(double latitude, double longitude) {
            return new Location(latitude, longitude, street, apartmentNumber(), city, state, zip);
        }
    }

    // --- Dialog helpers ---

    private Dialog<ButtonType> createDialog(String title, String header, String confirmText) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.setHeaderText(header);
        dialog.getDialogPane().getButtonTypes().addAll(
                new ButtonType(confirmText, ButtonBar.ButtonData.OK_DONE), ButtonType.CANCEL);
        styleDialog(dialog);
        return dialog;
    }

    /** Gives a dialog the My Account look and keeps it in front of the main window. */
    private void styleDialog(Dialog<?> dialog) {
        DialogPane pane = dialog.getDialogPane();
        pane.getStylesheets().add(App.class.getResource("my-account.css").toExternalForm());
        pane.getStyleClass().add("account-dialog");
        if (signOutButton.getScene() != null && signOutButton.getScene().getWindow() != null) {
            dialog.initOwner(signOutButton.getScene().getWindow());
        }
    }

    private Button confirmButton(Dialog<ButtonType> dialog) {
        for (ButtonType type : dialog.getDialogPane().getButtonTypes()) {
            if (type.getButtonData() == ButtonBar.ButtonData.OK_DONE) {
                return (Button) dialog.getDialogPane().lookupButton(type);
            }
        }
        throw new IllegalStateException("The dialog has no confirm button.");
    }

    private static boolean accepted(Optional<ButtonType> result) {
        return result.isPresent() && result.get().getButtonData() == ButtonBar.ButtonData.OK_DONE;
    }

    private TextField textField(String value, String prompt) {
        TextField field = new TextField(value == null ? "" : value);
        field.setPromptText(prompt);
        return field;
    }

    private PasswordField passwordField(String prompt) {
        PasswordField field = new PasswordField();
        field.setPromptText(prompt);
        return field;
    }

    private VBox field(String labelText, Control control) {
        Label label = new Label(labelText);
        label.getStyleClass().add("account-key");
        label.setLabelFor(control);
        control.setMaxWidth(Double.MAX_VALUE);
        return new VBox(6, label, control);
    }

    private GridPane twoColumns() {
        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(12);
        for (int i = 0; i < 2; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(50);
            column.setHgrow(Priority.ALWAYS);
            grid.getColumnConstraints().add(column);
        }
        return grid;
    }

    private Label section(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("account-dialog-section");
        return label;
    }

    private Label hint(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.getStyleClass().add("account-dialog-hint");
        return label;
    }

    private Label errorLabel() {
        Label label = new Label();
        label.setWrapText(true);
        label.getStyleClass().add("account-dialog-error");
        label.setVisible(false);
        label.setManaged(false);
        return label;
    }

    private void showDialogError(Label label, String message) {
        label.setText(message);
        label.setVisible(true);
        label.setManaged(true);
    }

    private void showInformation(String header, String message) {
        showAlert(Alert.AlertType.INFORMATION, header, message);
    }

    private void showError(String header, String message) {
        showAlert(Alert.AlertType.ERROR, header, message);
    }

    private void showAlert(Alert.AlertType type, String header, String message) {
        Alert alert = new Alert(type, message, ButtonType.OK);
        alert.setTitle("My Account");
        alert.setHeaderText(header);
        styleDialog(alert);
        alert.getDialogPane().setPrefWidth(460);
        alert.showAndWait();
    }

    // --- Account helpers ---

    /** Gets the signed-in account, or returns to sign in if the session has ended. */
    private User signedInUser() {
        User user = HurricaneReliefApplication.getInstance().getCurrentUser();
        if (user == null || account == null) {
            showError("Signed out", "Please sign in again to manage your account.");
            returnToLogin();
            return null;
        }
        return user;
    }

    private void returnToLogin() {
        try {
            App.setRoot("login");
        } catch (IOException exception) {
            showError("Navigation error", "Could not return to sign in.\n" + exception.getMessage());
        }
    }

    private static ArrayList<String> splitList(String text) {
        ArrayList<String> values = new ArrayList<>();
        for (String part : AccountValidation.clean(text).split(",")) {
            String value = part.trim();
            boolean duplicate = false;
            for (String existing : values) {
                duplicate = duplicate || existing.equalsIgnoreCase(value);
            }
            if (!value.isEmpty() && !duplicate) {
                values.add(value);
            }
        }
        return values;
    }

    /** Reads a travel distance, returning -1 when it is missing or out of range. */
    private static double travelMiles(String text) {
        String value = AccountValidation.clean(text);
        if (!value.matches("[0-9]{1,4}(\\.[0-9]{1,2})?")) {
            return -1;
        }
        double miles = Double.parseDouble(value);
        return miles > 0 && miles <= MAX_TRAVEL_MILES ? miles : -1;
    }

    private static String notificationName(NotificationType type) {
        switch (type) {
            case EMAIL:
                return "Email only";
            case SMS:
                return "Text messages only";
            case EMAIL_AND_SMS:
                return "Email and text messages";
            case APP_PUSH:
                return "In-app notifications";
            default:
                return type.name();
        }
    }

    private static String roleName(CoordinatorRole role) {
        switch (role) {
            case SHELTER:
                return "Shelter Coordinator";
            case AID:
                return "Aid Coordinator";
            case VOLUNTEER:
                return "Volunteer Coordinator";
            default:
                return role.name();
        }
    }

    private static String roleDescription(CoordinatorRole role) {
        switch (role) {
            case SHELTER:
                return "manages shelters and occupancy";
            case AID:
                return "reviews and prioritizes relief requests";
            case VOLUNTEER:
                return "approves and assigns volunteers";
            default:
                return "";
        }
    }
}
