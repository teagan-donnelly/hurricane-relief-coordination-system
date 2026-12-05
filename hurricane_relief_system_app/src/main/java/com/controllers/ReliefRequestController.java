package com.controllers;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.UUID;

import com.location.Address;
import com.location.Coordinates;
import com.location.DeviceLocation;
import com.location.MapTools;
import com.hurricane_relief_system.App;
import com.model.AidRequester;
import com.model.AssistanceType;
import com.model.HazardType;
import com.model.GuestUser;
import com.model.DataWriter;
import com.model.HelpRequest;
import com.model.HurricaneReliefApplication;
import com.model.InfrustructureRequest;
import com.model.Location;
import com.model.PersonalRequest;
import com.model.RequestManager;
import com.model.RequestStatus;
import com.model.RequestType;
import com.model.User;
import com.model.Urgency;

import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.TitledPane;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.stage.FileChooser;
import javafx.stage.Window;

/**
 * Controller for personal requests, quick requests, and hazard reports.
 */
public class ReliefRequestController {

    @FXML
    private ScrollPane pageScroll;

    @FXML
    private VBox pageContent;

    @FXML
    private VBox sideNavigation;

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
    private Button step1;

    @FXML
    private Button step2;

    @FXML
    private Button step3;

    @FXML
    private Button step4;

    @FXML
    private Button step5;

    @FXML
    private Button submitButton;

    @FXML
    private SharedNavigationController navigationController;

    @FXML
    private ToggleButton personalTypeToggle;

    @FXML
    private ToggleButton infrastructureTypeToggle;

    @FXML
    private ToggleButton quickTypeToggle;

    @FXML
    private Label pageTitle;

    @FXML
    private Label pageDescription;

    @FXML
    private Label detailsTitle;

    @FXML
    private Label descriptionLabel;

    @FXML
    private Label guestNotice;

    @FXML
    private Label quickUrgentNotice;

    @FXML
    private Label locationInstructions;

    @FXML
    private Label locationFeedback;

    @FXML
    private Label confirmationMessage;

    @FXML
    private HBox formBody;

    @FXML
    private HBox submitActions;

    @FXML
    private FlowPane coordinateFields;

    @FXML
    private TextField latitude;

    @FXML
    private TextField longitude;

    @FXML
    private Button locateButton;

    @FXML
    private VBox guestContactSection;

    @FXML
    private TextField guestName;

    @FXML
    private TextField guestPhone;

    @FXML
    private TextField guestEmail;

    @FXML
    private TextField reportLookup;

    @FXML
    private TextField reportCode;

    @FXML
    private VBox confirmationSection;

    @FXML
    private TextArea followUp;

    @FXML
    private Button saveFollowUpButton;

    @FXML
    private TitledPane addressPane;

    @FXML
    private ComboBox<String> assistance;

    @FXML
    private ComboBox<String> infrastructureHazard;

    @FXML
    private ComboBox<String> state;

    @FXML
    private ComboBox<String> totalPeople;

    @FXML
    private ComboBox<String> adults;

    @FXML
    private ComboBox<String> children;

    @FXML
    private ComboBox<String> seniors;

    @FXML
    private TextArea description;

    @FXML
    private TextArea members;

    @FXML
    private TextArea extraDetails;

    @FXML
    private TextField street;

    @FXML
    private TextField unit;

    @FXML
    private TextField city;

    @FXML
    private TextField zip;

    @FXML
    private TextField access;

    @FXML
    private TextField medicalDetails;

    @FXML
    private CheckBox urgent;

    @FXML
    private CheckBox medical;

    @FXML
    private CheckBox mobility;

    @FXML
    private CheckBox transport;

    @FXML
    private CheckBox pets;

    @FXML
    private CheckBox food;

    @FXML
    private CheckBox shelter;

    @FXML
    private CheckBox power;

    @FXML
    private CheckBox debris;

    @FXML
    private CheckBox other;

    @FXML
    private VBox uploadBox;

    @FXML
    private Label photoName;

    @FXML
    private Label feedback;


    private File selectedPhoto;
    private double sideNavigationStartY = Double.NaN;
    private ToggleGroup requestTypeToggleGroup;
    private VBox infrastructureSection;
    private VBox hazardField;
    private VBox severityField;
    private Label infrastructureTitle;
    private ComboBox<String> severity;
    private Label reportTimeNote;
    private TitledPane quickOptions;
    private VBox quickOptionalFields;
    private VBox descriptionPanel;
    private HelpRequest submittedRequest;
    private VBox extraDetailsPanel;
    private VBox photoPanel;
    private int extraDetailsIndex;
    private int photoPanelIndex;

    /**
     * Sets up the request options, shared fields, and section navigation.
     */
    @FXML
    private void initialize() {
        navigationController.setActivePage("request-help");
        state.getItems().setAll("AL", "FL", "GA", "LA", "MS", "NC", "SC", "TX", "VA");
        for (int i = 0; i <= 12; i++) {
            String count = String.valueOf(i);
            totalPeople.getItems().add(count);
            adults.getItems().add(count);
            children.getItems().add(count);
            seniors.getItems().add(count);
        }

        extraDetailsPanel = (VBox) extraDetails.getParent();
        photoPanel = (VBox) uploadBox.getParent();
        extraDetailsIndex = needsSection.getChildren().indexOf(extraDetailsPanel);
        photoPanelIndex = needsSection.getChildren().indexOf(photoPanel);
        infrastructureSection = createInfrastructureSection();
        VBox formSections = (VBox) detailsSection.getParent();
        int householdIndex = formSections.getChildren().indexOf(householdSection);
        formSections.getChildren().add(householdIndex, infrastructureSection);
        descriptionPanel = (VBox) description.getParent();
        quickOptionalFields = new VBox(16);
        quickOptions = new TitledPane("Add details, a photo, or contact information (optional)", quickOptionalFields);
        quickOptions.getStyleClass().add("quick-options");
        quickOptions.setExpanded(false);
        formSections.getChildren().add(formSections.getChildren().indexOf(reviewSection), quickOptions);

        requestTypeToggleGroup = new ToggleGroup();
        personalTypeToggle.setToggleGroup(requestTypeToggleGroup);
        infrastructureTypeToggle.setToggleGroup(requestTypeToggleGroup);
        quickTypeToggle.setToggleGroup(requestTypeToggleGroup);
        requestTypeToggleGroup.selectedToggleProperty().addListener((observable, oldToggle, newToggle) -> {
            if (newToggle == null && oldToggle != null) {
                requestTypeToggleGroup.selectToggle(oldToggle);
                return;
            }
            updateRequestType();
        });
        boolean guest = HurricaneReliefApplication.getInstance().getCurrentUser() == null;
        if (guest) {
            requestTypeToggleGroup.selectToggle(quickTypeToggle);
        } else {
            requestTypeToggleGroup.selectToggle(personalTypeToggle);
        }
        assistance.valueProperty().addListener((observable, oldValue, newValue) -> {
            updateHazardFields();
        });
        pageScroll.widthProperty().addListener((observable, oldValue, newValue) -> {
            setSectionVisible(sideNavigation, submittedRequest == null && newValue.doubleValue() >= 1100);
            if (newValue.doubleValue() < 1100) {
                formBody.setStyle("-fx-padding: 24 30 40 30;");
            } else {
                formBody.setStyle("");
            }
        });

        pageScroll.vvalueProperty().addListener((observable, oldValue, newValue) -> {
            updateSectionNavigation();
        });
        Platform.runLater(() -> {
            updateSectionNavigation();
        });
    }

    /**
     * Formats an assistance type for the dropdown.
     * @param type the assistance type
     * @return the assistance name shown on the form
     */
    private static String formatAssistance(AssistanceType type) {
        return formatEnumName(type.name());
    }

    /**
     * Changes an enum name into words with spaces.
     * @param name the enum name
     * @return the formatted name
     */
    private static String formatEnumName(String name) {
        String[] words = name.toLowerCase().split("_");
        StringBuilder label = new StringBuilder();
        for (String word : words) {
            if (label.length() > 0) {
                label.append(' ');
            }
            label.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return label.toString();
    }

    /**
     * Creates the hazard type and severity fields used by the shared form.
     * @return the hazard details section
     */
    private VBox createInfrastructureSection() {
        VBox section = new VBox(16);
        section.getStyleClass().add("card");

        infrastructureTitle = new Label("Hazard Details");
        infrastructureTitle.getStyleClass().add("card-title");
        Label hazardLabel = new Label("Hazard Type *");
        hazardLabel.getStyleClass().add("field-label");
        infrastructureHazard = new ComboBox<>();
        for (HazardType type : HazardType.values()) {
            infrastructureHazard.getItems().add(formatHazard(type));
        }
        infrastructureHazard.setMaxWidth(Double.MAX_VALUE);
        infrastructureHazard.setPromptText("Select a hazard type");

        hazardField = new VBox(7, hazardLabel, infrastructureHazard);
        severity = new ComboBox<>();
        severity.getItems().setAll("Low", "Moderate", "High", "Urgent");
        severity.valueProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue != null && "Select the severity of the hazard.".equals(feedback.getText())) {
                feedback.setManaged(false);
                feedback.setVisible(false);
            }
        });
        severity.setPromptText("Select severity");
        severity.setMaxWidth(Double.MAX_VALUE);
        Label severityLabel = new Label("Severity *");
        severityLabel.getStyleClass().add("field-label");
        severityField = new VBox(7, severityLabel, severity);
        reportTimeNote = new Label("The report time is recorded when you submit.");
        reportTimeNote.getStyleClass().add("muted");
        section.getChildren().addAll(infrastructureTitle, hazardField, severityField, reportTimeNote);
        return section;
    }

    /**
     * Shows the fields needed for the selected type of request.
     */
    private void updateRequestType() {
        boolean infrastructure = isInfrastructureRequest();
        boolean quick = isQuickRequest();
        boolean shortForm = infrastructure || quick;
        VBox formSections = (VBox) detailsSection.getParent();
        if (quick && infrastructureSection.getParent() != quickOptionalFields) {
            detailsSection.getChildren().remove(descriptionPanel);
            formSections.getChildren().remove(infrastructureSection);
            reviewSection.getChildren().remove(guestContactSection);
            quickOptionalFields.getChildren().addAll(descriptionPanel, infrastructureSection, guestContactSection);
        } else if (!quick && infrastructureSection.getParent() == quickOptionalFields) {
            quickOptionalFields.getChildren().clear();
            detailsSection.getChildren().add(2, descriptionPanel);
            formSections.getChildren().add(formSections.getChildren().indexOf(householdSection), infrastructureSection);
            reviewSection.getChildren().add(0, guestContactSection);
        }
        setSectionVisible(quickOptions, quick);
        addressPane.setExpanded(!shortForm);
        addressPane.setCollapsible(shortForm);
        setSectionVisible(infrastructureSection, shortForm);
        setSectionVisible(householdSection, !shortForm);
        setSectionVisible(needsSection, !shortForm);
        setSectionVisible(step4, !shortForm);
        setSectionVisible(coordinateFields, shortForm);
        setSectionVisible(locationFeedback, shortForm);
        setSectionVisible(guestContactSection, HurricaneReliefApplication.getInstance().getCurrentUser() == null && shortForm);
        updateRequestLabels(infrastructure, quick);
        assistance.getItems().clear();
        if (quick) {
            assistance.getItems().addAll("Medical Emergency", "Severe Hazard");
        } else {
            for (AssistanceType type : AssistanceType.values()) {
                assistance.getItems().add(formatAssistance(type));
            }
        }
        urgent.setSelected(quick);
        urgent.setDisable(quick);
        setSectionVisible(urgent.getParent(), !shortForm);
        setSectionVisible(quickUrgentNotice, quick);

        if (shortForm) {
            if (extraDetailsPanel.getParent() == needsSection) {
                needsSection.getChildren().remove(extraDetailsPanel);
                needsSection.getChildren().remove(photoPanel);
                infrastructureSection.getChildren().addAll(extraDetailsPanel, photoPanel);
            }
            if (infrastructure) {
                step3.setText("Hazard Details");
                step3.setUserData("infrastructure");
            } else {
                step3.setText("Additional Details");
                step3.setUserData("quick-options");
            }
        } else {
            if (extraDetailsPanel.getParent() == infrastructureSection) {
                infrastructureSection.getChildren().remove(extraDetailsPanel);
                infrastructureSection.getChildren().remove(photoPanel);
                needsSection.getChildren().add(extraDetailsIndex, extraDetailsPanel);
                needsSection.getChildren().add(photoPanelIndex, photoPanel);
            }
            step3.setText("Household");
            step3.setUserData("household");
        }

        updateHazardFields();
        updateStepNumbers();
        setActiveStep(step3);
        Platform.runLater(() -> {
            updateSectionNavigation();
        });
    }

    /**
     * Updates the headings and instructions for the selected request type.
     * @param infrastructure true for a hazard report
     * @param quick true for a quick request
     */
    private void updateRequestLabels(boolean infrastructure, boolean quick) {
        if (infrastructure || quick) {
            addressPane.setText("Use a street address instead");
            locationInstructions.setText("Use coordinates OR complete the street address below. Confirm this is where help is needed.");
            guestNotice.setText("No account is needed. Contact information, a description, and a photo are optional. In an emergency, call 911.");
            descriptionLabel.setText("Description (optional)");
        } else {
            addressPane.setText("Street Address");
            locationInstructions.setText("Enter the address where your household needs help.");
            guestNotice.setText("Personal requests require an aid requester account. Choose Quick / Guest to report without signing in.");
            descriptionLabel.setText("Description of Need *");
        }

        if (quick) {
            pageTitle.setText("Quick Help Request");
            pageDescription.setText("Tell us what happened and where help is needed. You can add more information later.");
            detailsTitle.setText("Quick Request Details");
            submitButton.setText("Submit Quick Request");
        } else if (infrastructure) {
            pageTitle.setText("Report a Hazard");
            pageDescription.setText("Share the hazard location and severity so relief teams can review it.");
            detailsTitle.setText("Request Details");
            submitButton.setText("Submit Hazard Report");
        } else {
            pageTitle.setText("Create a Relief Request");
            pageDescription.setText("Provide details about your situation so we can connect you with the right support.");
            detailsTitle.setText("Request Details");
            submitButton.setText("Submit Request");
        }
    }

    /**
     * Shows or hides a section and its space in the form.
     * @param node the section to update
     * @param visible true to show the section
     */
    private static void setSectionVisible(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }

    /**
     * Checks whether the hazard report option is selected.
     * @return true for a hazard report
     */
    private boolean isInfrastructureRequest() {
        return infrastructureTypeToggle.isSelected();
    }

    /**
     * Checks whether the quick request option is selected.
     * @return true for a quick request
     */
    private boolean isQuickRequest() {
        return quickTypeToggle.isSelected();
    }

    /**
     * Updates the hazard fields when the request or assistance type changes.
     */
    private void updateHazardFields() {
        boolean hazard = isInfrastructureRequest() || "Severe Hazard".equals(assistance.getValue());
        setSectionVisible(hazardField, hazard);
        setSectionVisible(severityField, isInfrastructureRequest());
        setSectionVisible(reportTimeNote, hazard);
        if (isInfrastructureRequest()) {
            infrastructureTitle.setText("Hazard Details");
        } else {
            infrastructureTitle.setText("Additional Details (optional)");
        }
        Label hazardLabel = (Label) hazardField.getChildren().get(0);
        if (isQuickRequest()) {
            hazardLabel.setText("Hazard Type (optional)");
        } else {
            hazardLabel.setText("Hazard Type *");
        }
    }

    /**
     * Opens the screen selected in the navigation.
     * @param event the navigation button click
     * @throws IOException if the screen cannot be loaded
     */
    @FXML
    private void navigate(ActionEvent event) throws IOException {
        String destination = String.valueOf(((Node) event.getSource()).getUserData());
        switch (destination) {
            case "home":
                App.setRoot("home");
                break;
            case "request-help":
                App.setRoot("relief-request");
                break;
            case "resources":
                App.showResources();
                break;
            case "my-requests":
                App.showMyRequests();
                break;
            case "account":
                if (HurricaneReliefApplication.getInstance().getCurrentUser() == null) {
                    App.setRoot("login");
                } else {
                    App.showMyAccount();
                }
                break;
            case "login":
                App.setRoot("login");
                break;
            default:
                Alert alert = new Alert(Alert.AlertType.INFORMATION);
                alert.setHeaderText(destination.replace('-', ' '));
                alert.setContentText("This information will be available soon.");
                alert.showAndWait();
        }
    }

    /**
     * Scrolls to the section selected in the section list.
     * @param event the section button click
     */
    @FXML
    private void goToSection(ActionEvent event) {
        Button selected = (Button) event.getSource();
        String target = String.valueOf(selected.getUserData());
        VBox section;
        switch (target) {
            case "details":
                section = detailsSection;
                break;
            case "location":
                section = locationSection;
                break;
            case "infrastructure":
                section = infrastructureSection;
                break;
            case "quick-options":
                quickOptions.setExpanded(true);
                section = quickOptionalFields;
                break;
            case "household":
                section = householdSection;
                break;
            case "needs":
                section = needsSection;
                break;
            default:
                section = reviewSection;
                break;
        }
        Bounds bounds = pageContent.sceneToLocal(section.localToScene(section.getBoundsInLocal()));
        double scrollableHeight = pageContent.getHeight() - pageScroll.getViewportBounds().getHeight();
        if (scrollableHeight > 0) {
            double scrollPosition = bounds.getMinY() / scrollableHeight;
            pageScroll.setVvalue(Math.max(0, Math.min(1, scrollPosition)));
        }
        setActiveStep(selected);
    }

    /**
     * Keeps the section list in view and marks the section currently being read.
     */
    private void updateSectionNavigation() {
        if (pageContent == null || sideNavigation == null || pageScroll == null || submittedRequest != null) {
            return;
        }
        double scrollableHeight = Math.max(0,
                pageContent.getHeight() - pageScroll.getViewportBounds().getHeight());
        double scrollOffset = pageScroll.getVvalue() * scrollableHeight;
        if (Double.isNaN(sideNavigationStartY)) {
            sideNavigationStartY = pageContent.sceneToLocal(sideNavigation.localToScene(0, 0)).getY();
        }
        double stickyTop = 14;
        sideNavigation.setTranslateY(Math.max(0, scrollOffset - (sideNavigationStartY - stickyTop)));

        double activeLine = scrollOffset + Math.min(100, pageScroll.getViewportBounds().getHeight() * 0.2);
        ArrayList<VBox> sections = new ArrayList<VBox>();
        sections.add(detailsSection);
        sections.add(locationSection);
        ArrayList<Button> steps = new ArrayList<Button>();
        steps.add(step1);
        steps.add(step2);
        if (isInfrastructureRequest() || isQuickRequest()) {
            if (isQuickRequest()) {
                sections.add(quickOptionalFields);
            } else {
                sections.add(infrastructureSection);
            }
            steps.add(step3);
        } else {
            sections.add(householdSection);
            sections.add(needsSection);
            steps.add(step3);
            steps.add(step4);
        }
        sections.add(reviewSection);
        steps.add(step5);

        Button active = steps.get(0);
        for (int i = 0; i < sections.size(); i++) {
            Bounds bounds = pageContent.sceneToLocal(
                    sections.get(i).localToScene(sections.get(i).getBoundsInLocal()));
            if (bounds.getMinY() <= activeLine) {
                active = steps.get(i);
            }
        }
        setActiveStep(active);
    }

    /**
     * Highlights the selected section button.
     * @param active the button to highlight
     */
    private void setActiveStep(Button active) {
        for (Node node : sideNavigation.getChildren()) {
            node.getStyleClass().remove("selected-step");
        }
        active.getStyleClass().add("selected-step");
    }

    /**
     * Numbers the visible section buttons in order.
     */
    private void updateStepNumbers() {
        int visibleStepNumber = 1;
        for (int i = 0; i < sideNavigation.getChildren().size(); i++) {
            Button button = (Button) sideNavigation.getChildren().get(i);
            if (!button.isManaged()) {
                button.setGraphic(null);
                continue;
            }
            Circle circle = new Circle(9);
            circle.getStyleClass().add("step-number-circle");
            Label number = new Label(String.valueOf(visibleStepNumber++));
            number.getStyleClass().add("step-number-label");
            StackPane numberBadge = new StackPane(circle, number);
            numberBadge.getStyleClass().add("step-number");
            button.setGraphic(numberBadge);
            button.setGraphicTextGap(10);
        }
    }

    /**
     * Lets the user choose a photo for the request.
     * @param event the photo button click
     */
    @FXML
    private void choosePhoto(ActionEvent event) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Choose a request photo");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Images (JPG, PNG)", "*.jpg", "*.jpeg", "*.png"));
        Window window = ((Node) event.getSource()).getScene().getWindow();
        File candidate = chooser.showOpenDialog(window);
        if (candidate == null) {
            return;
        }
        if (candidate.length() > 10L * 1024 * 1024) {
            showFeedback("Please choose an image smaller than 10 MB.");
            return;
        }
        selectedPhoto = candidate;
        photoName.setText(candidate.getName());
    }

    /**
     * Removes the photo selected for the request.
     */
    @FXML
    private void removePhoto() {
        selectedPhoto = null;
        photoName.setText("No photo selected");
    }

    /**
     * Returns to the home screen without submitting the form.
     * @throws IOException if the home screen cannot be loaded
     */
    @FXML
    private void cancel() throws IOException {
        App.setRoot("home");
    }

    /**
     * Checks the form, looks up the location, and saves the request.
     */
    @FXML
    private void submitRequest() {
        if (submittedRequest != null) {
            return;
        }
        boolean infrastructure = isInfrastructureRequest();
        if (!validateRequestForm(infrastructure)) {
            return;
        }

        User currentUser = HurricaneReliefApplication.getInstance().getCurrentUser();
        if (!infrastructure && !isQuickRequest() && !(currentUser instanceof AidRequester)) {
            showFeedback("Sign in to an aid requester account, or choose Quick / Guest to submit without an account.");
            return;
        }
        final User reporter = getReporter(currentUser);

        String streetAddress = street.getText().trim();
        String unitValue = unit.getText().trim();
        if (!unitValue.isEmpty()) {
            streetAddress += ", " + unitValue;
        }
        final String requestStreetAddress = streetAddress;
        String cityValue = city.getText().trim();
        String selectedState = state.getValue();
        if (selectedState == null) {
            selectedState = "";
        }
        final String stateValue = selectedState;
        String zipValue = zip.getText().trim();
        boolean useCoordinates = (infrastructure || isQuickRequest()) && !isBlank(latitude.getText());
        final Coordinates enteredCoordinates;
        if (useCoordinates) {
            double enteredLatitude = Double.parseDouble(latitude.getText().trim());
            double enteredLongitude = Double.parseDouble(longitude.getText().trim());
            enteredCoordinates = new Coordinates(enteredLatitude, enteredLongitude);
        } else {
            enteredCoordinates = null;
        }
        Address requestAddress = new Address(streetAddress, cityValue, stateValue, zipValue);

        setSubmissionInProgress(true);
        if (useCoordinates) {
            showFeedback("Submitting your report...");
        } else {
            showFeedback("Verifying the address and submitting your request...");
        }

        Task<Location> locationTask = new Task<Location>() {
            @Override
            protected Location call() throws Exception {
                Coordinates coordinates;
                if (useCoordinates) {
                    coordinates = enteredCoordinates;
                } else {
                    coordinates = MapTools.getInstance().getCoordinates(requestAddress);
                }
                String locationStreet = requestStreetAddress;
                if (locationStreet.isEmpty()) {
                    locationStreet = "Geographic coordinates";
                }
                return new Location(coordinates.getLatitude(), coordinates.getLongitude(),
                        locationStreet, 0, cityValue, stateValue, zipValue);
            }
        };
        locationTask.setOnSucceeded(event -> {
            HelpRequest request = buildRequest(reporter, locationTask.getValue());

            RequestManager requestManager = RequestManager.getInstance();
            if (!requestManager.validateRequest(request)) {
                setSubmissionInProgress(false);
                showFeedback("We couldn't submit this request. Please review the required details and try again.");
                return;
            }
            boolean combineDuplicates = true;
            if (reporter instanceof GuestUser || isQuickRequest()) {
                combineDuplicates = false;
            }
            HelpRequest saved = requestManager.submitRequest(request, combineDuplicates);
            if (saved == null) {
                setSubmissionInProgress(false);
                showFeedback("Your report could not be saved. Your information is still here; try submitting again.");
                return;
            }
            submittedRequest = saved;
            if (isQuickRequest() || infrastructure) {
                showConfirmation(saved);
            }
            showFeedback("Your request has been saved for coordinator review. Submission does not confirm that help has been dispatched.");
        });
        locationTask.setOnFailed(event -> {
            setSubmissionInProgress(false);
            if (locationTask.getException() instanceof IllegalStateException) {
                showFeedback("Address lookup is unavailable. Please check the map service configuration.");
            } else {
                showFeedback("We couldn't verify this address. Please check it and try again.");
            }
        });

        Thread locationThread = new Thread(locationTask, "relief-request-location-lookup");
        locationThread.setDaemon(true);
        locationThread.start();
    }

    /**
     * Uses the signed-in user or makes a guest contact for this report.
     * @param currentUser the signed-in user, or null for a guest
     * @return the user submitting the report
     */
    private User getReporter(User currentUser) {
        if (currentUser != null) {
            return currentUser;
        }
        String name = guestName.getText().trim();
        if (isBlank(name)) {
            name = "Guest";
        }
        return new GuestUser(name, guestEmail.getText().trim(), guestPhone.getText().trim());
    }

    /**
     * Disables the form while the location is checked and the request is saved.
     * @param inProgress true while the request is being submitted
     */
    private void setSubmissionInProgress(boolean inProgress) {
        quickOptions.setDisable(inProgress);
        submitButton.setDisable(inProgress);
        personalTypeToggle.setDisable(inProgress);
        infrastructureTypeToggle.setDisable(inProgress);
        quickTypeToggle.setDisable(inProgress);
        reportLookup.setDisable(inProgress);
        detailsSection.setDisable(inProgress);
        locationSection.setDisable(inProgress);
        householdSection.setDisable(inProgress);
        needsSection.setDisable(inProgress);
        infrastructureSection.setDisable(inProgress);
        guestContactSection.setDisable(inProgress);
    }

    /**
     * Checks the required fields for the selected request type.
     * @param infrastructure true for a hazard report
     * @return true if the form contains valid information
     */
    private boolean validateRequestForm(boolean infrastructure) {
        boolean shortForm = infrastructure || isQuickRequest();
        if (selectedAssistanceType() == null || (!shortForm && isBlank(description.getText()))) {
            if (shortForm) {
                showFeedback("Choose the assistance you need.");
            } else {
                showFeedback("Choose the assistance you need and describe your situation.");
            }
            return false;
        }
        boolean coordinatesEntered = shortForm && (!isBlank(latitude.getText()) || !isBlank(longitude.getText()));
        if (coordinatesEntered && !validCoordinates()) {
            showFeedback("Enter a latitude from -90 to 90 and longitude from -180 to 180, or clear both to use an address.");
            return false;
        }
        if (!coordinatesEntered && (isBlank(street.getText()) || isBlank(city.getText())
                || state.getValue() == null || !zip.getText().trim().matches("\\d{5}"))) {
            addressPane.setExpanded(true);
            showFeedback("Complete all required fields and enter a valid 5-digit ZIP code.");
            return false;
        }
        if (guestContactSection.isManaged()) {
            if (!isBlank(guestEmail.getText()) && !guestEmail.getText().trim().matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
                quickOptions.setExpanded(true);
                showFeedback("Check the contact email address, or leave it blank.");
                return false;
            }
            if (!isBlank(guestPhone.getText()) && !guestPhone.getText().replaceAll("[^0-9]", "").matches("[0-9]{10,15}")) {
                quickOptions.setExpanded(true);
                showFeedback("Enter a contact phone number with 10 to 15 digits, or leave it blank.");
                return false;
            }
        }

        if (infrastructure) {
            if (selectedHazardType() == null) {
                showFeedback("Select a hazard type before submitting the infrastructure report.");
                return false;
            }
            if (severity.getValue() == null) {
                showFeedback("Select the severity of the hazard.");
                return false;
            }
            return true;
        }
        if (isQuickRequest()) {
            return true;
        }

        if (totalPeople.getValue() == null || adults.getValue() == null
                || children.getValue() == null || seniors.getValue() == null
                || isBlank(members.getText())) {
            showFeedback("Complete the required household information.");
            return false;
        }

        int householdSize = Integer.parseInt(totalPeople.getValue());
        int adultCount = Integer.parseInt(adults.getValue());
        int childCount = Integer.parseInt(children.getValue());
        int seniorCount = Integer.parseInt(seniors.getValue());
        if (householdSize < 1 || householdSize != adultCount + childCount + seniorCount) {
            showFeedback("The adult, child, and senior counts must add up to the total household size.");
            return false;
        }
        return true;
    }

    /**
     * Makes a request using the shared location, photo, and description fields.
     * @param reporter the user submitting the request
     * @param location the location where help is needed
     * @return the new personal, quick, or hazard request
     */
    private HelpRequest buildRequest(User reporter, Location location) {
        boolean infrastructure = isInfrastructureRequest()
                || (isQuickRequest() && "Severe Hazard".equals(assistance.getValue()));
        Urgency urgency = Urgency.MODERATE_PRIORITY;
        if (urgent.isSelected()) {
            urgency = Urgency.URGENT_PRIORITY;
        }
        if (isInfrastructureRequest()) {
            String selectedSeverity = severity.getValue();
            if (selectedSeverity.equals("Low")) {
                urgency = Urgency.LOW_PRIORITY;
            } else if (selectedSeverity.equals("Moderate")) {
                urgency = Urgency.MODERATE_PRIORITY;
            } else if (selectedSeverity.equals("High")) {
                urgency = Urgency.HIGH_PRIORITY;
            } else if (selectedSeverity.equals("Urgent")) {
                urgency = Urgency.URGENT_PRIORITY;
            }
        }
        String comment = buildRequestComment(infrastructure, access.getText().trim());
        String photo = null;
        if (selectedPhoto != null) {
            photo = selectedPhoto.getAbsolutePath();
        }
        if (infrastructure) {
            HazardType hazard = selectedHazardType();
            if (hazard == null) {
                hazard = HazardType.OTHER;
            }
            return new InfrustructureRequest(UUID.randomUUID(), RequestType.INFRASTRUCTURE,
                    reporter, comment, selectedAssistanceType(), urgency, RequestStatus.PENDING_REVIEW,
                    location, photo, hazard, LocalDateTime.now());
        }
        if (isQuickRequest()) {
            return new HelpRequest(UUID.randomUUID(), RequestType.QUICK, reporter, comment,
                    selectedAssistanceType(), urgency, RequestStatus.PENDING_REVIEW, location, photo);
        }
        int petCount = 0;
        if (pets.isSelected()) {
            petCount = 1;
        }
        int householdSize = Integer.parseInt(totalPeople.getValue());
        int childCount = Integer.parseInt(children.getValue());
        PersonalRequest request = new PersonalRequest(UUID.randomUUID(), RequestType.PERSONAL,
                reporter, comment, selectedAssistanceType(), urgency, RequestStatus.PENDING_REVIEW,
                location, photo, householdSize, access.getText().trim(), petCount, childCount);
        for (String member : members.getText().split("[,\\r\\n]+")) {
            if (!member.trim().isEmpty()) {
                request.addHouseholdMember(member.trim());
            }
        }
        request.setMedicalNote(medicalDetails.getText().trim());
        return request;
    }

    /**
     * Checks that both coordinates are numbers within the allowed ranges.
     * @return true if the latitude and longitude are valid
     */
    private boolean validCoordinates() {
        try {
            double lat = Double.parseDouble(latitude.getText().trim());
            double lon = Double.parseDouble(longitude.getText().trim());
            return Double.isFinite(lat) && Double.isFinite(lon) && Math.abs(lat) <= 90 && Math.abs(lon) <= 180;
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    /**
     * Reads the device location without blocking the form.
     */
    @FXML
    private void useMyLocation() {
        locateButton.setDisable(true);
        submitButton.setDisable(true);
        locationFeedback.setText("Waiting for device location. Allow location access if Windows asks.");
        Task<Coordinates> locationTask = new Task<Coordinates>() {
            @Override
            protected Coordinates call() throws Exception {
                return DeviceLocation.getCurrentCoordinates();
            }
        };
        locationTask.setOnSucceeded(event -> {
            latitude.setText(String.valueOf(locationTask.getValue().getLatitude()));
            longitude.setText(String.valueOf(locationTask.getValue().getLongitude()));
            locateButton.setDisable(false);
            submitButton.setDisable(false);
            locationFeedback.setText("Device location added. Confirm that help is needed here before submitting.");
        });
        locationTask.setOnFailed(event -> {
            locateButton.setDisable(false);
            submitButton.setDisable(false);
            locationFeedback.setText("Device location is unavailable or permission was denied. Enter an address or coordinates instead.");
        });
        Thread thread = new Thread(locationTask, "request-device-location");
        thread.setDaemon(true);
        thread.start();
    }

    /**
     * Clears the coordinates so the street address can be used instead.
     */
    @FXML
    private void useAddress() {
        latitude.clear();
        longitude.clear();
        locationFeedback.setText("Complete the address below. We will verify it when you submit.");
        street.requestFocus();
    }

    /**
     * Shows the saved report code and the form for adding information.
     * @param request the saved request
     */
    private void showConfirmation(HelpRequest request) {
        submittedRequest = request;
        setSubmissionInProgress(true);
        setSectionVisible(detailsSection, false);
        setSectionVisible(locationSection, false);
        setSectionVisible(householdSection, false);
        setSectionVisible(needsSection, false);
        setSectionVisible(infrastructureSection, false);
        setSectionVisible(guestContactSection, false);
        setSectionVisible(sideNavigation, false);
        setSectionVisible(submitActions, false);
        setSectionVisible(quickOptions, false);
        setSectionVisible(confirmationSection, true);
        reportLookup.setDisable(false);
        reportCode.setText(request.getRequestID().toString());
        confirmationMessage.setText("Saved for coordinator review. This does not confirm that help has been dispatched. "
                + "In an emergency, call 911. You can add information to this report below.");
        followUp.clear();
        saveFollowUpButton.setDisable(false);
        Platform.runLater(() -> {
            pageScroll.setVvalue(1);
        });
    }

    /**
     * Finds a guest report by its full code, or a signed-in user's own report.
     */
    @FXML
    private void findReport() {
        if (submitButton.isDisabled() && submittedRequest == null) {
            return;
        }
        HelpRequest request;
        try {
            request = RequestManager.getInstance().getRequest(UUID.fromString(reportLookup.getText().trim()));
        } catch (IllegalArgumentException exception) {
            showFeedback("Enter the full report code you received after submitting.");
            return;
        }
        User current = HurricaneReliefApplication.getInstance().getCurrentUser();
        if (!canUpdateReport(request, current)) {
            showFeedback("No accessible quick request or guest hazard report matches that code.");
            return;
        }
        if (isClosed(request)) {
            showFeedback("This report is closed and cannot receive more information. Submit a new report if you still need help.");
            return;
        }
        showConfirmation(request);
        showFeedback("Report found. Add new information below.");
    }

    /**
     * Checks whether the report can be accessed from this form.
     * @param request the report found by its code
     * @param currentUser the signed-in user, or null for a guest
     * @return true for a guest report or the signed-in user's own report
     */
    private boolean canUpdateReport(HelpRequest request, User currentUser) {
        if (request == null || request.getUser() == null) {
            return false;
        }
        if (request.getRequestType() != RequestType.QUICK
                && request.getRequestType() != RequestType.INFRASTRUCTURE) {
            return false;
        }
        if (request.getUser() instanceof GuestUser) {
            return true;
        }
        if (currentUser == null) {
            return false;
        }
        return currentUser.getUserId().equals(request.getUser().getUserId());
    }

    /**
     * Saves additional information on the same report without changing its assignments.
     */
    @FXML
    private void saveFollowUp() {
        if (submittedRequest == null || isClosed(submittedRequest)) {
            showFeedback("This report is closed and cannot receive more information.");
            return;
        }
        if (isBlank(followUp.getText())) {
            showFeedback("Enter the new information before saving.");
            followUp.requestFocus();
            return;
        }
        HelpRequest original = submittedRequest;
        String comment = original.getComment();
        if (comment == null) {
            comment = "";
        }
        comment += "\nUpdate (" + LocalDateTime.now().withNano(0) + "): " + followUp.getText().trim();
        HelpRequest updated;
        if (original instanceof InfrustructureRequest) {
            InfrustructureRequest hazard = (InfrustructureRequest) original;
            updated = new InfrustructureRequest(original.getRequestID(), original.getRequestType(), original.getUser(),
                    comment, original.getAssistanceType(), original.getUrgency(), original.getRequestStatus(),
                    original.getLocation(), original.getPhoto(), hazard.getHazardType(), hazard.getReportTime());
        } else {
            updated = new HelpRequest(original.getRequestID(), original.getRequestType(), original.getUser(),
                    comment, original.getAssistanceType(), original.getUrgency(), original.getRequestStatus(),
                    original.getLocation(), original.getPhoto());
        }
        updated.setAssignedVolunteerID(original.getAssignedVolunteerID());
        updated.setSelectedShelterID(original.getSelectedShelterID());
        if (!DataWriter.saveRequest(updated)) {
            showFeedback("The update could not be saved. Your information is still here; try again.");
            return;
        }
        original.updateRequest(comment, original.getAssistanceType(), original.getLocation(), original.getPhoto());
        followUp.clear();
        showFeedback("Your additional information has been saved to the same report.");
    }

    /**
     * Checks whether a report has been completed, canceled, or denied.
     * @param request the report to check
     * @return true if the report is closed
     */
    private boolean isClosed(HelpRequest request) {
        return request.getRequestStatus() == RequestStatus.COMPLETED
                || request.getRequestStatus() == RequestStatus.CANCELED
                || request.getRequestStatus() == RequestStatus.DENIED;
    }

    /**
     * Gets the hazard type selected on the form.
     * @return the selected hazard type, or null if none was selected
     */
    private HazardType selectedHazardType() {
        String selected = infrastructureHazard.getValue();
        for (HazardType type : HazardType.values()) {
            if (formatHazard(type).equals(selected)) {
                return type;
            }
        }
        return null;
    }

    /**
     * Formats a hazard type for the dropdown.
     * @param type the hazard type
     * @return the hazard name shown on the form
     */
    private static String formatHazard(HazardType type) {
        switch (type) {
            case ELECTRICAL_HAZARD:
                return "Downed Power Lines";
            case ROAD_HAZARD:
                return "Road Damage";
            case WATER_HAZARD:
                return "Flooding / Water Hazard";
            case FALLEN_TREE:
                return "Fallen Trees";
            default:
                return "Other";
        }
    }

    /**
     * Gets the assistance type selected on the form.
     * @return the selected assistance type, or null if none was selected
     */
    private AssistanceType selectedAssistanceType() {
        String selected = assistance.getValue();
        if (isQuickRequest()) {
            if ("Medical Emergency".equals(selected)) {
                return AssistanceType.MEDICAL;
            }
            if ("Severe Hazard".equals(selected)) {
                return AssistanceType.PROPERTY_DAMAGE;
            }
            return null;
        }
        for (AssistanceType type : AssistanceType.values()) {
            if (formatAssistance(type).equals(selected)) {
                return type;
            }
        }
        return null;
    }

    /**
     * Combines the description and extra details into the request comment.
     * @param infrastructure true for a hazard report
     * @param accessInstructions instructions for reaching the location
     * @return the complete request comment
     */
    private String buildRequestComment(boolean infrastructure, String accessInstructions) {
        StringBuilder comment = new StringBuilder(description.getText().trim());
        if (!infrastructure && !isQuickRequest()) {
            comment.append("\nHousehold composition: ")
                    .append(adults.getValue()).append(" adults, ")
                    .append(children.getValue()).append(" children, ")
                    .append(seniors.getValue()).append(" seniors.");
            ArrayList<String> additionalNeeds = new ArrayList<String>();
            if (medical.isSelected()) {
                additionalNeeds.add("Medical care or medication");
            }
            if (mobility.isSelected()) {
                additionalNeeds.add("Mobility or accessibility support");
            }
            if (transport.isSelected()) {
                additionalNeeds.add("Transportation");
            }
            if (pets.isSelected()) {
                additionalNeeds.add("Pet care or evacuation");
            }
            if (food.isSelected()) {
                additionalNeeds.add("Food and drinking water");
            }
            if (shelter.isSelected()) {
                additionalNeeds.add("Temporary shelter");
            }
            if (power.isSelected()) {
                additionalNeeds.add("Power or device charging");
            }
            if (debris.isSelected()) {
                additionalNeeds.add("Debris or tree removal");
            }
            if (other.isSelected()) {
                additionalNeeds.add("Other");
            }
            if (!additionalNeeds.isEmpty()) {
                comment.append("\nAdditional needs: ").append(String.join(", ", additionalNeeds));
            }
            if (!medicalDetails.getText().trim().isEmpty()) {
                comment.append("\nMedical details: ").append(medicalDetails.getText().trim());
            }
        }
        if (!extraDetails.getText().trim().isEmpty()) {
            comment.append("\nAdditional details: ").append(extraDetails.getText().trim());
        }
        if ((infrastructure || isQuickRequest()) && !accessInstructions.isEmpty()) {
            comment.append("\nAccess instructions: ").append(accessInstructions);
        }
        return comment.toString();
    }

    /**
     * Checks whether a field is missing or only contains spaces.
     * @param value the field text
     * @return true if the text is blank
     */
    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    /**
     * Shows a validation, error, or confirmation message on the form.
     * @param message the message to display
     */
    private void showFeedback(String message) {
        feedback.setText(message);
        feedback.setManaged(true);
        feedback.setVisible(true);
    }
}
