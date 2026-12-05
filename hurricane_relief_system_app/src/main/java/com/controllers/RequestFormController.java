package com.controllers;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.UUID;
import java.util.regex.Pattern;

import com.hurricane_relief_system.App;
import com.location.Address;
import com.location.Coordinates;
import com.location.MapTools;
import com.model.AssistanceType;
import com.model.DataWriter;
import com.model.HelpRequest;
import com.model.HurricaneReliefApplication;
import com.model.Location;
import com.model.PersonalRequest;
import com.model.RequestManager;
import com.model.RequestStatus;
import com.model.RequestType;
import com.model.Urgency;
import com.model.User;

import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.util.StringConverter;

/**
 * Controller for creating and editing a personal relief request.
 */
public class RequestFormController {

    @FXML
    private BorderPane root;

    @FXML
    private ScrollPane scroll;

    @FXML
    private VBox pageContent;

    @FXML
    private GridPane navBar;

    @FXML
    private VBox brandName;

    @FXML
    private HBox navLinks;

    @FXML
    private Button accountButton;

    @FXML
    private VBox headerText;

    @FXML
    private Label breadcrumb;

    @FXML
    private Label pageTitle;

    @FXML
    private Label pageDescription;

    @FXML
    private Pane photoPane;

    @FXML
    private ImageView headerPhoto;

    @FXML
    private Region photoTint;

    @FXML
    private Region photoFade;

    @FXML
    private GridPane mainContent;

    @FXML
    private VBox sectionLinks;

    @FXML
    private VBox form;

    @FXML
    private VBox detailsSection;

    @FXML
    private VBox locationSection;

    @FXML
    private VBox householdSection;

    @FXML
    private VBox needsSection;

    @FXML
    private VBox reviewSection;

    @FXML
    private GridPane locationFields;

    @FXML
    private GridPane householdFields;

    @FXML
    private ComboBox<AssistanceType> assistance;

    @FXML
    private TextArea description;

    @FXML
    private CheckBox urgent;

    @FXML
    private TextField street;

    @FXML
    private TextField apartment;

    @FXML
    private TextField city;

    @FXML
    private ComboBox<String> state;

    @FXML
    private TextField zip;

    @FXML
    private TextArea access;

    @FXML
    private TextField people;

    @FXML
    private TextField children;

    @FXML
    private TextField pets;

    @FXML
    private TextArea members;

    @FXML
    private TextArea medical;

    @FXML
    private TextArea petNames;

    @FXML
    private Button photoButton;

    @FXML
    private Label photoName;

    @FXML
    private Button removePhotoButton;

    @FXML
    private Label contact;

    @FXML
    private Label review;

    @FXML
    private Label errorMessage;

    @FXML
    private Label saveMessage;

    @FXML
    private Button saveButton;

    @FXML
    private GridPane footer;

    @FXML
    private VBox footerText;

    @FXML
    private HBox footerLinks;

    private PersonalRequest original;
    private User owner;
    private Location savedLocation;
    private String photo = "";
    private boolean dirty;
    private boolean saving;
    private boolean loading;
    private boolean available;

    /**
     * Loads the form choices and listens for changes and window resizing.
     */
    @FXML
    private void initialize() {
        assistance.getItems().addAll(AssistanceType.values());
        assistance.setConverter(new StringConverter<AssistanceType>() {
            @Override
            public String toString(AssistanceType type) {
                return assistanceName(type);
            }

            @Override
            public AssistanceType fromString(String text) {
                return null;
            }
        });
        state.getItems().addAll("AL", "AK", "AZ", "AR", "CA", "CO", "CT", "DE", "DC",
                "FL", "GA", "HI", "ID", "IL", "IN", "IA", "KS", "KY", "LA", "ME", "MD",
                "MA", "MI", "MN", "MS", "MO", "MT", "NE", "NV", "NH", "NJ", "NM", "NY",
                "NC", "ND", "OH", "OK", "OR", "PA", "RI", "SC", "SD", "TN", "TX", "UT",
                "VT", "VA", "WA", "WV", "WI", "WY");
        for (Node field : new Node[]{assistance, description, street, apartment, city, state,
                zip, access, people, children, pets, members, medical, petNames, photoButton}) {
            VBox group = (VBox) field.getParent();
            Label label = (Label) group.getChildren().get(0);
            label.setLabelFor(field);
        }

        for (TextField field : new TextField[]{street, apartment, city, zip, people, children, pets}) {
            field.textProperty().addListener((observable, oldText, newText) -> {
                formChanged();
            });
        }
        for (TextArea field : new TextArea[]{description, access, members, medical, petNames}) {
            field.textProperty().addListener((observable, oldText, newText) -> {
                formChanged();
            });
        }
        assistance.valueProperty().addListener((observable, oldValue, newValue) -> {
            formChanged();
        });
        state.valueProperty().addListener((observable, oldValue, newValue) -> {
            formChanged();
        });
        urgent.selectedProperty().addListener((observable, oldValue, newValue) -> {
            formChanged();
        });
        scroll.viewportBoundsProperty().addListener((observable, oldBounds, newBounds) -> {
            pageContent.setMinHeight(newBounds.getHeight());
            if (oldBounds.getWidth() != newBounds.getWidth()) {
                layoutFor(newBounds.getWidth());
            }
            updateSectionNavigation();
        });
        scroll.vvalueProperty().addListener((observable, oldValue, newValue) -> updateSectionNavigation());
        pageContent.layoutBoundsProperty().addListener((observable, oldBounds, newBounds) -> updateSectionNavigation());
        form.layoutBoundsProperty().addListener((observable, oldBounds, newBounds) -> updateSectionNavigation());
        sectionLinks.layoutBoundsProperty().addListener((observable, oldBounds, newBounds) -> updateSectionNavigation());
        photoButton.setOnDragOver(event -> {
            if (!saving && event.getDragboard().hasFiles()) {
                event.acceptTransferModes(TransferMode.COPY);
            }
            event.consume();
        });
        photoButton.setOnDragDropped(event -> {
            boolean accepted = false;
            if (!saving && event.getDragboard().hasFiles()) {
                accepted = selectPhoto(event.getDragboard().getFiles().get(0));
            }
            event.setDropCompleted(accepted);
            event.consume();
        });
        layoutFor(1440);
        Platform.runLater(this::updateSectionNavigation);
    }

    /**
     * Fills in the saved request, or starts a new request for the current user.
     * @param requestID request to edit, or null to create a request
     */
    public void loadRequest(UUID requestID) {
        loading = true;
        available = false;
        owner = HurricaneReliefApplication.getInstance().getCurrentUser();
        if (owner == null) {
            blockForm("Sign in before creating or editing a request.");
            return;
        }
        contact.setText(owner.getFirstName() + " " + owner.getLastName()
                + "\nPhone: " + optionalText(owner.getPhone()) + "\nEmail: " + optionalText(owner.getEmail()));
        savedLocation = owner.getLocation();
        people.setText("1");
        children.setText("0");
        pets.setText("0");

        if (requestID != null) {
            HelpRequest request = RequestManager.getInstance().getRequest(requestID);
            if (!(request instanceof PersonalRequest) || !isOwner(request) || isClosed(request)) {
                blockForm("This request is unavailable or can no longer be edited. Return to My Requests.");
                return;
            }
            original = (PersonalRequest) request;
            savedLocation = original.getLocation();
            pageTitle.setText("Edit Your Relief Request");
            breadcrumb.setText("Home  /  My Requests  /  Edit Request");
            pageDescription.setText("Update your details so the relief team has the information they need.");
            saveButton.setText("Save Changes");
            assistance.setValue(original.getAssistanceType());
            description.setText(original.getComment());
            urgent.setSelected(original.isUrgent(original.getUrgency()));
            people.setText(String.valueOf(original.getHouseholdSize()));
            children.setText(String.valueOf(original.getChildren()));
            pets.setText(String.valueOf(original.getPets()));
            members.setText(String.join("\n", original.getHouseholdMembers()));
            petNames.setText(String.join("\n", original.getPetNames()));
            medical.setText(original.getMedicalNote());
            access.setText(original.getAccessInstructions());
            photo = original.getPhoto();
            if (photo == null) {
                photo = "";
            }
        }
        if (savedLocation != null) {
            street.setText(streetAddress(savedLocation.getStreetAddress(), savedLocation.getCity(),
                    savedLocation.getState(), savedLocation.getZipcode()));
            city.setText(savedLocation.getCity());
            state.setValue(savedLocation.getState());
            zip.setText(savedLocation.getZipcode());
            if (savedLocation.getApartmentNum() > 0) {
                apartment.setText(String.valueOf(savedLocation.getApartmentNum()));
            }
        }
        updatePhotoName();
        loading = false;
        available = true;
        dirty = false;
        updateReview();
    }

    /**
     * Stops submission when the request or signed-in account is unavailable.
     */
    private void blockForm(String message) {
        loading = false;
        pageTitle.setText("Request Unavailable");
        pageDescription.setText(message);
        errorMessage.setText(message);
        errorMessage.setVisible(true);
        errorMessage.setManaged(true);
        for (VBox section : new VBox[]{detailsSection, locationSection, householdSection, needsSection}) {
            section.setDisable(true);
        }
        saveButton.setDisable(true);
    }

    /**
     * Remembers edits and keeps the review section up to date.
     */
    private void formChanged() {
        if (!loading) {
            dirty = true;
            updateReview();
        }
    }

    /**
     * Builds the review from the information currently on the form.
     */
    private void updateReview() {
        if (assistance.getValue() == null && description.getText().isBlank()) {
            review.setText("Your request summary will appear here as you complete the form.");
            return;
        }
        String urgency = "Standard request";
        if (urgent.isSelected()) {
            urgency = "Urgent request";
        }
        String address = streetAddress(street.getText(), city.getText(), state.getValue(), zip.getText());
        String cityState = city.getText().trim() + ", " + optionalText(state.getValue()) + " " + zip.getText().trim();
        if (!address.toLowerCase().endsWith(cityState.toLowerCase())) {
            address += ", " + cityState;
        }
        if (!apartment.getText().isBlank()) {
            address += "\nApartment: " + apartment.getText().trim();
        }
        String attachment = "None provided";
        if (!photo.isBlank()) {
            attachment = new File(photo).getName();
        }
        review.setText(assistanceName(assistance.getValue()) + "\n" + urgency
                + "\n\n" + optionalText(description.getText())
                + "\n\n" + address
                + "\nPeople needing help: " + people.getText()
                + "  |  Children: " + children.getText() + "  |  Pets: " + pets.getText()
                + "\n\nHousehold:\n" + members.getText().trim()
                + "\n\nMedical needs: " + optionalText(medical.getText())
                + "\nPets: " + optionalText(petNames.getText())
                + "\nAccess instructions: " + optionalText(access.getText())
                + "\nPhoto: " + attachment);
    }

    /**
     * Describes optional information without displaying an empty value.
     */
    private String optionalText(String text) {
        if (text == null || text.isBlank()) {
            return "None provided";
        }
        return text.trim();
    }

    /**
     * Checks required fields and explains the first problem next to the form.
     */
    private boolean validateForm() {
        errorMessage.setVisible(false);
        errorMessage.setManaged(false);
        if (assistance.getValue() == null) {
            return invalid("Choose the type of assistance you need.", assistance);
        }
        if (description.getText().isBlank()) {
            return invalid("Describe the help you need.", description);
        }
        if (streetAddress(street.getText(), city.getText(), state.getValue(), zip.getText()).isBlank()
                || city.getText().isBlank() || state.getValue() == null) {
            return invalid("Enter a street address, city, and state.", street);
        }
        if (!zip.getText().trim().matches("[0-9]{5}")) {
            return invalid("Enter a 5-digit ZIP code.", zip);
        }
        if (!apartment.getText().isBlank() && !apartment.getText().trim().matches("[0-9]{1,9}")) {
            return invalid("Use a numeric apartment number. Put a lettered unit in Access Instructions.", apartment);
        }
        if (!people.getText().trim().matches("[0-9]{1,3}") || Integer.parseInt(people.getText().trim()) < 1) {
            return invalid("Enter a total of 1 to 999 people needing assistance.", people);
        }
        if (!children.getText().trim().matches("[0-9]{1,3}")
                || Integer.parseInt(children.getText().trim()) > Integer.parseInt(people.getText().trim())) {
            return invalid("The number of children must be between 0 and the total number of people.", children);
        }
        if (!pets.getText().trim().matches("[0-9]{1,3}")) {
            return invalid("Enter a number from 0 to 999 for pets.", pets);
        }
        if (lines(members.getText()).size() != Integer.parseInt(people.getText().trim())) {
            return invalid("List each person's name and age on a separate line, matching the total number of people.", members);
        }
        if (lines(petNames.getText()).size() != Integer.parseInt(pets.getText().trim())) {
            return invalid("List each pet on a separate line, matching the number of pets. Leave the list empty for 0 pets.", petNames);
        }
        return true;
    }

    /**
     * Shows a validation message and brings its field into view.
     */
    private boolean invalid(String message, Node field) {
        errorMessage.setText(message);
        errorMessage.setVisible(true);
        errorMessage.setManaged(true);
        scrollTo(reviewSection);
        field.requestFocus();
        return false;
    }

    /**
     * Makes one saved entry for each nonempty line.
     */
    private ArrayList<String> lines(String text) {
        ArrayList<String> entries = new ArrayList<String>();
        for (String line : text.split("\\R")) {
            if (!line.isBlank()) {
                entries.add(line.trim());
            }
        }
        return entries;
    }

    /**
     * Submits the request after checking its owner, fields, and location.
     */
    @FXML
    private void saveRequest() {
        if (saving || !canSave() || !validateForm()) {
            return;
        }
        HelpRequest duplicate = findDuplicate();
        if (duplicate != null) {
            invalid("You already have an active request for this assistance at this address. Edit it from My Requests.", assistance);
            return;
        }
        if (sameAddress(savedLocation) && validCoordinates(savedLocation.getLatitude(), savedLocation.getLongitude())) {
            finishSave(savedLocation.getLatitude(), savedLocation.getLongitude());
            return;
        }

        Address address = new Address(streetAddress(street.getText(), city.getText(), state.getValue(), zip.getText()), city.getText().trim(),
                state.getValue(), zip.getText().trim());
        Task<Coordinates> lookup = new Task<Coordinates>() {
            @Override
            protected Coordinates call() throws Exception {
                return MapTools.getInstance().getCoordinates(address);
            }
        };
        setSaving(true);
        lookup.setOnSucceeded(event -> {
            Coordinates coordinates = lookup.getValue();
            finishSave(coordinates.getLatitude(), coordinates.getLongitude());
        });
        lookup.setOnFailed(event -> {
            setSaving(false);
            invalid("We couldn't confirm this address. Check the address and your connection, then try again. You can also use your saved address.", street);
        });
        Thread thread = new Thread(lookup, "request-location");
        thread.setDaemon(true);
        thread.start();
    }

    /**
     * Checks ownership again before saving, including after an address lookup.
     */
    private boolean canSave() {
        if (!available) {
            return false;
        }
        User current = HurricaneReliefApplication.getInstance().getCurrentUser();
        if (current == null || owner == null || !current.getUserId().equals(owner.getUserId())) {
            return invalid("Your sign-in has changed. Return to My Requests and sign in again.", saveButton);
        }
        if (original != null && (!isOwner(original) || isClosed(original)
                || RequestManager.getInstance().getRequest(original.getRequestID()) != original)) {
            return invalid("This request can no longer be edited. Return to My Requests to refresh its status.", saveButton);
        }
        return true;
    }

    /**
     * Saves one JSON record before changing the request held in memory.
     */
    private void finishSave(double latitude, double longitude) {
        setSaving(false);
        if (!canSave()) {
            return;
        }
        if (!validCoordinates(latitude, longitude)) {
            invalid("We couldn't confirm this location. Check the address and try again.", street);
            return;
        }
        Location location = new Location(latitude, longitude,
                streetAddress(street.getText(), city.getText(), state.getValue(), zip.getText()),
                apartmentNumber(), city.getText().trim(), state.getValue(), zip.getText().trim());
        UUID id = UUID.randomUUID();
        RequestStatus status = RequestStatus.PENDING_REVIEW;
        Urgency priority = Urgency.MODERATE_PRIORITY;
        if (original != null) {
            id = original.getRequestID();
            status = original.getRequestStatus();
            priority = original.getUrgency();
        }
        if (urgent.isSelected()) {
            if (original == null || !original.isUrgent(priority)) {
                priority = Urgency.URGENT_PRIORITY;
            }
        } else if (priority == null || priority == Urgency.HIGH_PRIORITY || priority == Urgency.URGENT_PRIORITY) {
            priority = Urgency.MODERATE_PRIORITY;
        }
        PersonalRequest request = new PersonalRequest(id, RequestType.PERSONAL, owner,
                description.getText().trim(), assistance.getValue(), priority, status, location, photo,
                Integer.parseInt(people.getText().trim()), access.getText().trim(),
                Integer.parseInt(pets.getText().trim()), Integer.parseInt(children.getText().trim()));
        request.getHouseholdMembers().addAll(lines(members.getText()));
        request.getPetNames().addAll(lines(petNames.getText()));
        request.setMedicalNote(medical.getText().trim());
        if (original != null) {
            request.setAssignedVolunteerID(original.getAssignedVolunteerID());
            request.setSelectedShelterID(original.getSelectedShelterID());
        }

        if (!DataWriter.saveRequest(request)) {
            invalid("Your request could not be saved. Your entries are still here; please try again.", saveButton);
            return;
        }
        if (original == null) {
            RequestManager.getInstance().getRequests().add(request);
        } else {
            original.updateRequest(request.getComment(), request.getAssistanceType(), location, photo);
            original.updateHousehold(request.getHouseholdSize(), request.getAccessInstructions(),
                    request.getPets(), request.getChildren());
            original.setUrgency(priority);
            original.getHouseholdMembers().clear();
            original.getHouseholdMembers().addAll(request.getHouseholdMembers());
            original.getPetNames().clear();
            original.getPetNames().addAll(request.getPetNames());
            original.setMedicalNote(request.getMedicalNote());
        }
        dirty = false;
        Alert confirmation = dialog(Alert.AlertType.INFORMATION, "Request Saved");
        String heading = "Your request has been submitted.";
        if (original != null) {
            heading = "Your changes have been saved.";
        }
        confirmation.setHeaderText(heading);
        confirmation.setContentText("REQ-" + id.toString().substring(0, 8).toUpperCase()
                + "\nYou can view your request in My Requests.");
        confirmation.showAndWait();
        try {
            App.showMyRequests();
        } catch (IOException e) {
            saveButton.setDisable(true);
            saveMessage.setText("Saved successfully. Select My Requests to return to your list.");
            saveMessage.setVisible(true);
            saveMessage.setManaged(true);
        }
    }

    /**
     * Prevents the existing duplicate-merge behavior from discarding household details.
     */
    private HelpRequest findDuplicate() {
        for (HelpRequest request : RequestManager.getInstance().getRequests()) {
            if (request != original && request != null && isOwner(request) && !isClosed(request)
                    && request.getAssistanceType() == assistance.getValue() && sameAddress(request.getLocation())) {
                return request;
            }
        }
        return null;
    }

    /**
     * Uses stored coordinates only when the street, city, state, and ZIP still match.
     */
    private boolean sameAddress(Location location) {
        return location != null && streetAddress(street.getText(), city.getText(), state.getValue(), zip.getText())
                .equalsIgnoreCase(streetAddress(location.getStreetAddress(), location.getCity(),
                        location.getState(), location.getZipcode()))
                && city.getText().trim().equalsIgnoreCase(location.getCity())
                && state.getValue() != null && state.getValue().equalsIgnoreCase(location.getState())
                && zip.getText().trim().equals(location.getZipcode());
    }

    /**
     * Removes a repeated city, state, and ZIP from older street-address records.
     * The other address fields are still compared separately before reusing coordinates.
     */
    private String streetAddress(String address, String city, String state, String zip) {
        if (address == null) {
            return "";
        }
        String street = address.trim().replaceAll("\\s+", " ");
        if (city == null || state == null || zip == null) {
            return street;
        }
        String suffix = ",\\s*" + Pattern.quote(city.trim()) + "\\s*,\\s*"
                + Pattern.quote(state.trim()) + "\\s+" + Pattern.quote(zip.trim()) + "$";
        return street.replaceFirst("(?i)" + suffix, "").trim();
    }

    /**
     * Keeps an unknown or invalid coordinate pair out of the saved request.
     */
    private boolean validCoordinates(double latitude, double longitude) {
        return Double.isFinite(latitude) && Double.isFinite(longitude)
                && latitude >= -90 && latitude <= 90 && longitude >= -180 && longitude <= 180
                && !(latitude == 0 && longitude == 0);
    }

    /**
     * Checks that the request belongs to the user who opened the form.
     */
    private boolean isOwner(HelpRequest request) {
        return owner != null && request.getUser() != null
                && owner.getUserId().equals(request.getUser().getUserId());
    }

    /**
     * Keeps completed, canceled, and denied requests read-only.
     */
    private boolean isClosed(HelpRequest request) {
        return request.getRequestStatus() == RequestStatus.COMPLETED
                || request.getRequestStatus() == RequestStatus.CANCELED
                || request.getRequestStatus() == RequestStatus.DENIED;
    }

    /**
     * Converts the optional numeric apartment number to the model's format.
     */
    private int apartmentNumber() {
        if (apartment.getText().isBlank()) {
            return 0;
        }
        return Integer.parseInt(apartment.getText().trim());
    }

    /**
     * Keeps the form unchanged while the address is checked in the background.
     */
    private void setSaving(boolean active) {
        saving = active;
        form.setDisable(active);
        sectionLinks.setDisable(active);
        saveMessage.setText("Checking your address...");
        saveMessage.setVisible(active);
        saveMessage.setManaged(active);
    }

    /**
     * Opens the native photo picker.
     */
    @FXML
    private void choosePhoto() {
        FileChooser picker = new FileChooser();
        picker.setTitle("Attach a Request Photo");
        picker.getExtensionFilters().add(new FileChooser.ExtensionFilter("JPG or PNG images", "*.jpg", "*.jpeg", "*.png"));
        File selected = picker.showOpenDialog(scroll.getScene().getWindow());
        if (selected != null) {
            selectPhoto(selected);
        }
    }

    /**
     * Accepts a readable JPG or PNG up to 10 MB and keeps its local file path.
     */
    private boolean selectPhoto(File selected) {
        String name = selected.getName().toLowerCase();
        if (!selected.isFile() || !selected.canRead() || selected.length() > 10 * 1024 * 1024
                || !(name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".png"))) {
            return invalid("Choose a readable JPG or PNG image no larger than 10 MB.", photoButton);
        }
        Image image = new Image(selected.toURI().toString(), 100, 100, true, true);
        if (image.isError()) {
            return invalid("This image could not be opened. Choose another JPG or PNG.", photoButton);
        }
        photo = selected.getAbsolutePath();
        updatePhotoName();
        formChanged();
        return true;
    }

    /**
     * Removes the attachment from this form without deleting the image file.
     */
    @FXML
    private void removePhoto() {
        photo = "";
        updatePhotoName();
        formChanged();
    }

    /**
     * Shows the chosen filename and the attachment removal control.
     */
    private void updatePhotoName() {
        boolean attached = !photo.isBlank();
        photoName.setText("No photo attached");
        if (attached) {
            photoName.setText(new File(photo).getName());
        }
        removePhotoButton.setVisible(attached);
        removePhotoButton.setManaged(attached);
    }

    /**
     * Sizes the form, section links, navigation, and footer for the window.
     */
    private void layoutFor(double width) {
        if (width <= 0) {
            return;
        }
        double padding = 120;
        if (width < 1200) {
            padding = 48;
        }
        if (width < 900) {
            padding = 24;
        }
        mainContent.setPadding(new Insets(48, padding, 64, padding));
        headerText.setPadding(new Insets(24, padding, 24, padding));
        setLayoutClass("requests-compact", width < 1100);
        setLayoutClass("requests-mobile", width < 600);
        setLayoutClass("form-narrow", width < 700);
        brandName.setVisible(width >= 600);
        brandName.setManaged(width >= 600);
        sectionLinks.setVisible(width >= 1000);
        sectionLinks.setManaged(width >= 1000);
        mainContent.getColumnConstraints().clear();
        if (width >= 1000) {
            mainContent.getColumnConstraints().add(new ColumnConstraints(240));
            GridPane.setColumnIndex(form, 1);
        } else {
            GridPane.setColumnIndex(form, 0);
        }
        ColumnConstraints flexible = new ColumnConstraints(0, 100, Double.MAX_VALUE);
        flexible.setHgrow(Priority.ALWAYS);
        mainContent.getColumnConstraints().add(flexible);
        layoutFields(locationFields, width < 700, 2);
        layoutFields(householdFields, width < 700, 3);

        navBar.getColumnConstraints().clear();
        if (width < 1100) {
            ColumnConstraints brandColumn = new ColumnConstraints();
            brandColumn.setHgrow(Priority.ALWAYS);
            navBar.getColumnConstraints().addAll(brandColumn, new ColumnConstraints());
            GridPane.setColumnIndex(navLinks, 0);
            GridPane.setRowIndex(navLinks, 1);
            GridPane.setColumnSpan(navLinks, 2);
            GridPane.setColumnIndex(accountButton, 1);
            navLinks.setSpacing(20);
            if (width < 600) {
                navLinks.setSpacing(12);
            }
        } else {
            for (double share : new double[]{32, 36, 32}) {
                ColumnConstraints column = new ColumnConstraints();
                column.setPercentWidth(share);
                navBar.getColumnConstraints().add(column);
            }
            GridPane.setColumnIndex(navLinks, 1);
            GridPane.setRowIndex(navLinks, 0);
            GridPane.setColumnSpan(navLinks, 1);
            GridPane.setColumnIndex(accountButton, 2);
            navLinks.setSpacing(40);
        }
        footer.setPadding(new Insets(28, padding, 28, padding));
        GridPane.setRowIndex(footerLinks, 0);
        GridPane.setColumnIndex(footerLinks, 1);
        GridPane.setColumnSpan(footerLinks, 1);
        GridPane.setColumnSpan(footerText, 1);
        footerLinks.setAlignment(Pos.CENTER_RIGHT);
        if (width < 700) {
            GridPane.setRowIndex(footerLinks, 1);
            GridPane.setColumnIndex(footerLinks, 0);
            GridPane.setColumnSpan(footerLinks, 2);
            GridPane.setColumnSpan(footerText, 2);
            footerLinks.setAlignment(Pos.CENTER_LEFT);
        }
        layoutPhoto(width);
    }

    /**
     * Stacks related input fields when they would be too narrow.
     */
    private void layoutFields(GridPane grid, boolean narrow, int columns) {
        if (narrow) {
            columns = 1;
        }
        grid.getColumnConstraints().clear();
        for (int i = 0; i < columns; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(100.0 / columns);
            column.setMinWidth(0);
            grid.getColumnConstraints().add(column);
        }
        for (int i = 0; i < grid.getChildren().size(); i++) {
            GridPane.setColumnIndex(grid.getChildren().get(i), i % columns);
            GridPane.setRowIndex(grid.getChildren().get(i), i / columns);
        }
    }

    /**
     * Reuses the page-header photograph without stretching it.
     */
    private void layoutPhoto(double width) {
        photoPane.setVisible(width >= 900);
        photoPane.setManaged(width >= 900);
        if (width < 900) {
            return;
        }
        double photoWidth = Math.min(620, width * 0.43);
        Image image = headerPhoto.getImage();
        double cropHeight = image.getWidth() * 180 / photoWidth;
        headerPhoto.setViewport(new Rectangle2D(0, image.getHeight() - cropHeight,
                image.getWidth(), cropHeight));
        headerPhoto.setFitWidth(photoWidth);
        headerPhoto.setFitHeight(180);
        photoPane.setPrefWidth(photoWidth);
        photoPane.setMaxWidth(photoWidth);
        photoTint.setPrefWidth(photoWidth);
        photoFade.setPrefWidth(Math.min(240, photoWidth));
    }

    /**
     * Applies a responsive style while its size is active.
     */
    private void setLayoutClass(String style, boolean active) {
        if (active && !root.getStyleClass().contains(style)) {
            root.getStyleClass().add(style);
        } else if (!active) {
            root.getStyleClass().remove(style);
        }
    }

    /**
     * Scrolls to the selected form section.
     */
    private void scrollTo(Node section) {
        pageContent.applyCss();
        pageContent.layout();
        double top = pageContent.sceneToLocal(section.localToScene(0, 0)).getY();
        double range = pageContent.getLayoutBounds().getHeight() - scroll.getViewportBounds().getHeight();
        if (range > 0) {
            double fraction = Math.max(0, Math.min(1, (top - 14) / range));
            scroll.setVvalue(scroll.getVmin() + fraction * (scroll.getVmax() - scroll.getVmin()));
        }
        updateSectionNavigation();
    }

    /**
     * Follows the form while scrolling and highlights the section being read.
     * Measurements use layout bounds so translating the sidebar cannot enlarge
     * the scrollable content or move its own starting anchor.
     */
    private void updateSectionNavigation() {
        if (pageContent.getScene() == null || scroll.getViewportBounds().getHeight() <= 0) {
            return;
        }
        double viewportHeight = scroll.getViewportBounds().getHeight();
        double range = Math.max(0, pageContent.getLayoutBounds().getHeight() - viewportHeight);
        double valueRange = scroll.getVmax() - scroll.getVmin();
        double fraction = valueRange <= 0 ? 0 : (scroll.getVvalue() - scroll.getVmin()) / valueRange;
        double offset = Math.max(0, Math.min(1, fraction)) * range;

        if (sectionLinks.isManaged() && sectionLinks.getHeight() + 28 <= viewportHeight) {
            double start = pageContent.sceneToLocal(sectionLinks.localToScene(0, 0)).getY()
                    - sectionLinks.getTranslateY();
            // Stop at the bottom of the form, leaving the footer unobstructed.
            double maxTranslation = Math.max(0, form.getHeight() - sectionLinks.getHeight());
            sectionLinks.setTranslateY(Math.max(0, Math.min(maxTranslation, offset + 14 - start)));
        } else {
            sectionLinks.setTranslateY(0);
        }

        VBox[] sections = {detailsSection, locationSection, householdSection, needsSection, reviewSection};
        double activeLine = offset + Math.min(100, viewportHeight * 0.2);
        int active = 0;
        for (int i = 0; i < sections.length; i++) {
            double top = pageContent.sceneToLocal(sections[i].localToScene(0, 0)).getY();
            if (top <= activeLine) {
                active = i;
            }
        }
        // The last section may be too short to reach the reading line.
        if (range > 0 && offset >= range - 1) {
            active = sections.length - 1;
        }
        int index = 0;
        for (Node node : sectionLinks.getChildren()) {
            if (node instanceof Button) {
                boolean selected = index++ == active;
                if (selected && !node.getStyleClass().contains("selected-step")) {
                    node.getStyleClass().add("selected-step");
                } else if (!selected) {
                    node.getStyleClass().remove("selected-step");
                }
            }
        }
    }

    /** Moves to the request details. */
    @FXML
    private void showDetails() {
        scrollTo(detailsSection);
    }

    /** Moves to the location information. */
    @FXML
    private void showLocation() {
        scrollTo(locationSection);
    }

    /** Moves to the household information. */
    @FXML
    private void showHousehold() {
        scrollTo(householdSection);
    }

    /** Moves to medical, pet, and photo information. */
    @FXML
    private void showNeeds() {
        scrollTo(needsSection);
    }

    /** Moves to the current summary before submission. */
    @FXML
    private void showReview() {
        updateReview();
        scrollTo(reviewSection);
    }

    /**
     * Confirms before leaving a changed form. Address checks finish first.
     */
    private boolean canLeave() {
        if (saving) {
            return false;
        }
        if (!dirty) {
            return true;
        }
        ButtonType discard = new ButtonType("Discard Changes", ButtonBar.ButtonData.OK_DONE);
        Alert confirmation = dialog(Alert.AlertType.CONFIRMATION, "Unsaved Changes");
        confirmation.setHeaderText("Leave without saving?");
        confirmation.setContentText("Your changes to this form will be discarded.");
        confirmation.getButtonTypes().setAll(ButtonType.CANCEL, discard);
        return confirmation.showAndWait().orElse(ButtonType.CANCEL) == discard;
    }

    /** Returns to the homepage after checking unsaved changes. */
    @FXML
    private void goHome() throws IOException {
        if (canLeave()) {
            App.setRoot("home");
        }
    }

    /** Returns to the request list without saving the form. */
    @FXML
    private void goMyRequests() throws IOException {
        if (canLeave()) {
            if (HurricaneReliefApplication.getInstance().getCurrentUser() == null) {
                App.setRoot("login");
            } else {
                App.showMyRequests();
            }
        }
    }

    /** Opens Resources after checking unsaved changes. */
    @FXML
    private void goResources() throws IOException {
        if (canLeave()) {
            App.showResources();
        }
    }

    /** Starts a new request after checking unsaved changes. */
    @FXML
    private void createRequest() throws IOException {
        if (canLeave()) {
            App.openRequestForm(null);
        }
    }

    /** Shows the current account and offers sign out. */
    @FXML
    private void showAccount() throws IOException {
        if (canLeave()) {
            App.showMyAccount();
        }
    }

    /**
     * Styles a native dialog with the shared fonts and colors.
     */
    private Alert dialog(Alert.AlertType type, String title) {
        Alert dialog = new Alert(type);
        dialog.initOwner(scroll.getScene().getWindow());
        dialog.setTitle(title);
        dialog.getDialogPane().getStylesheets().addAll(
                App.class.getResource("resources.css").toExternalForm(),
                App.class.getResource("request_form.css").toExternalForm());
        dialog.getDialogPane().getStyleClass().add("resources-page");
        dialog.getDialogPane().setPrefWidth(Math.min(580, scroll.getScene().getWidth() - 32));
        return dialog;
    }

    /**
     * Displays assistance choices using the same names as My Requests.
     */
    private String assistanceName(AssistanceType type) {
        if (type == null) {
            return "Choose an assistance type";
        }
        switch (type) {
            case MEDICAL:
                return "Medical Assistance";
            case MEDICAL_SUPPLIES:
                return "Medical Supplies";
            case RESCUE:
                return "Rescue Assistance";
            case PROPERTY_DAMAGE:
                return "Property Damage";
            case PET_INJURY:
                return "Pet Assistance";
            case CHILD_INJURY:
                return "Child Assistance";
            case FLOOD:
                return "Flood Assistance";
            case FOOD_SUPPLY:
                return "Food & Supplies";
            case TRANSPORT:
                return "Transportation";
            case SHELTER:
                return "Shelter Assistance";
            default:
                return "Relief Assistance";
        }
    }
}
