package com.controllers;

import com.location.Address;
import com.location.Coordinates;
import com.location.MapTools;
import com.hurricane_relief_system.App;
import com.model.AidRequester;
import com.model.AssistanceType;
import com.model.HazardType;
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
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Controller for the help request form and its navigation. */
public class ReliefRequestController {
    @FXML private ScrollPane pageScroll;
    @FXML private VBox pageContent;
    @FXML private VBox sideNavigation;
    @FXML private VBox detailsSection;
    @FXML private VBox locationSection;
    @FXML private VBox householdSection;
    @FXML private VBox needsSection;
    @FXML private VBox reviewSection;
    @FXML private Button step1;
    @FXML private Button step2;
    @FXML private Button step3;
    @FXML private Button step4;
    @FXML private Button step5;
    @FXML private Button submitButton;
    @FXML private SharedNavigationController navigationController;
    @FXML private ToggleButton personalTypeToggle;
    @FXML private ToggleButton infrastructureTypeToggle;
    @FXML private ComboBox<String> assistance;
    @FXML private ComboBox<String> infrastructureHazard;
    @FXML private ComboBox<String> state;
    @FXML private ComboBox<String> totalPeople;
    @FXML private ComboBox<String> adults;
    @FXML private ComboBox<String> children;
    @FXML private ComboBox<String> seniors;
    @FXML private TextArea description;
    @FXML private TextArea members;
    @FXML private TextArea extraDetails;
    @FXML private TextField street;
    @FXML private TextField unit;
    @FXML private TextField city;
    @FXML private TextField zip;
    @FXML private TextField access;
    @FXML private TextField medicalDetails;
    @FXML private CheckBox urgent;
    @FXML private CheckBox medical;
    @FXML private CheckBox mobility;
    @FXML private CheckBox transport;
    @FXML private CheckBox pets;
    @FXML private CheckBox food;
    @FXML private CheckBox shelter;
    @FXML private CheckBox power;
    @FXML private CheckBox debris;
    @FXML private CheckBox other;
    @FXML private VBox uploadBox;
    @FXML private Label photoName;
    @FXML private Label feedback;

    private File selectedPhoto;
    private double sideNavigationStartY = Double.NaN;
    private ToggleGroup requestTypeToggleGroup;
    private VBox infrastructureSection;
    private VBox extraDetailsPanel;
    private VBox photoPanel;
    private int extraDetailsIndex;
    private int photoPanelIndex;

    @FXML
    private void initialize() {
        navigationController.setActivePage("request-help");
        assistance.getItems().setAll(List.of(AssistanceType.values()).stream()
                .map(ReliefRequestController::formatAssistance).collect(Collectors.toList()));
        state.getItems().setAll("AL", "FL", "GA", "LA", "MS", "NC", "SC", "TX", "VA");
        List<String> householdCounts = IntStream.rangeClosed(0, 12).mapToObj(String::valueOf).collect(Collectors.toList());
        totalPeople.getItems().setAll(householdCounts);
        adults.getItems().setAll(householdCounts);
        children.getItems().setAll(householdCounts);
        seniors.getItems().setAll(householdCounts);

        extraDetailsPanel = (VBox) extraDetails.getParent();
        photoPanel = (VBox) uploadBox.getParent();
        extraDetailsIndex = needsSection.getChildren().indexOf(extraDetailsPanel);
        photoPanelIndex = needsSection.getChildren().indexOf(photoPanel);
        infrastructureSection = createInfrastructureSection();
        VBox formSections = (VBox) detailsSection.getParent();
        int householdIndex = formSections.getChildren().indexOf(householdSection);
        formSections.getChildren().add(householdIndex, infrastructureSection);

        requestTypeToggleGroup = new ToggleGroup();
        personalTypeToggle.setToggleGroup(requestTypeToggleGroup);
        infrastructureTypeToggle.setToggleGroup(requestTypeToggleGroup);
        requestTypeToggleGroup.selectedToggleProperty().addListener((observable, oldToggle, newToggle) -> {
            if (newToggle == null && oldToggle != null) {
                requestTypeToggleGroup.selectToggle(oldToggle);
                return;
            }
            updateRequestType();
        });
        requestTypeToggleGroup.selectToggle(personalTypeToggle);

        pageScroll.vvalueProperty().addListener((observable, oldValue, newValue) -> updateSectionNavigation());
        Platform.runLater(this::updateSectionNavigation);
    }

    private static String formatAssistance(AssistanceType type) {
        return formatEnumName(type.name());
    }

    private static String formatEnumName(String name) {
        String[] words = name.toLowerCase().split("_");
        StringBuilder label = new StringBuilder();
        for (String word : words) {
            if (label.length() > 0) label.append(' ');
            label.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return label.toString();
    }

    private VBox createInfrastructureSection() {
        VBox section = new VBox(16);
        section.getStyleClass().add("card");

        Label title = new Label("Infrastructure Details");
        title.getStyleClass().add("card-title");
        Label hazardLabel = new Label("Hazard Type *");
        hazardLabel.getStyleClass().add("field-label");
        infrastructureHazard = new ComboBox<>();
        infrastructureHazard.getItems().setAll(Arrays.stream(HazardType.values())
                .map(type -> formatEnumName(type.name())).collect(Collectors.toList()));
        infrastructureHazard.setMaxWidth(Double.MAX_VALUE);
        infrastructureHazard.setPromptText("Select a hazard type");

        VBox hazardField = new VBox(7, hazardLabel, infrastructureHazard);
        Label reportTimeNote = new Label("The report time is recorded when you submit.");
        reportTimeNote.getStyleClass().add("muted");
        section.getChildren().addAll(title, hazardField, reportTimeNote);
        return section;
    }

    private void updateRequestType() {
        boolean infrastructure = isInfrastructureRequest();
        setSectionVisible(infrastructureSection, infrastructure);
        setSectionVisible(householdSection, !infrastructure);
        setSectionVisible(needsSection, !infrastructure);
        setSectionVisible(step4, !infrastructure);

        if (infrastructure) {
            if (extraDetailsPanel.getParent() == needsSection) {
                needsSection.getChildren().remove(extraDetailsPanel);
                needsSection.getChildren().remove(photoPanel);
                infrastructureSection.getChildren().addAll(extraDetailsPanel, photoPanel);
            }
            step3.setText("Infrastructure Details");
            step3.setUserData("infrastructure");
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

        updateStepNumbers();
        setActiveStep(step3);
        Platform.runLater(this::updateSectionNavigation);
    }

    private static void setSectionVisible(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }

    private boolean isInfrastructureRequest() {
        return infrastructureTypeToggle.isSelected();
    }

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

    @FXML
    private void goToSection(ActionEvent event) {
        Button selected = (Button) event.getSource();
        String target = String.valueOf(selected.getUserData());
        VBox section;
        switch (target) {
            case "details": section = detailsSection; break;
            case "location": section = locationSection; break;
            case "infrastructure": section = infrastructureSection; break;
            case "household": section = householdSection; break;
            case "needs": section = needsSection; break;
            default: section = reviewSection;
        }
        Bounds bounds = pageContent.sceneToLocal(section.localToScene(section.getBoundsInLocal()));
        double scrollableHeight = pageContent.getHeight() - pageScroll.getViewportBounds().getHeight();
        if (scrollableHeight > 0) pageScroll.setVvalue(Math.max(0, Math.min(1, bounds.getMinY() / scrollableHeight)));
        setActiveStep(selected);
    }

    /** Keeps the section list in view and marks the section currently being read. */
    private void updateSectionNavigation() {
        if (pageContent == null || sideNavigation == null || pageScroll == null) return;
        double scrollableHeight = Math.max(0,
                pageContent.getHeight() - pageScroll.getViewportBounds().getHeight());
        double scrollOffset = pageScroll.getVvalue() * scrollableHeight;
        if (Double.isNaN(sideNavigationStartY)) {
            sideNavigationStartY = pageContent.sceneToLocal(sideNavigation.localToScene(0, 0)).getY();
        }
        double stickyTop = 14;
        sideNavigation.setTranslateY(Math.max(0, scrollOffset - (sideNavigationStartY - stickyTop)));

        double activeLine = scrollOffset + Math.min(100, pageScroll.getViewportBounds().getHeight() * 0.2);
        List<VBox> sections = new ArrayList<>(Arrays.asList(detailsSection, locationSection));
        List<Button> steps = new ArrayList<>(Arrays.asList(step1, step2));
        if (isInfrastructureRequest()) {
            sections.add(infrastructureSection);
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
            if (bounds.getMinY() <= activeLine) active = steps.get(i);
        }
        setActiveStep(active);
    }

    private void setActiveStep(Button active) {
        for (Node node : sideNavigation.getChildren()) {
            node.getStyleClass().remove("selected-step");
        }
        active.getStyleClass().add("selected-step");
    }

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

    @FXML
    private void choosePhoto(ActionEvent event) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Choose a request photo");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Images (JPG, PNG)", "*.jpg", "*.jpeg", "*.png"));
        Window window = ((Node) event.getSource()).getScene().getWindow();
        File candidate = chooser.showOpenDialog(window);
        if (candidate == null) return;
        if (candidate.length() > 10L * 1024 * 1024) {
            showFeedback("Please choose an image smaller than 10 MB.");
            return;
        }
        selectedPhoto = candidate;
        photoName.setText(candidate.getName());
    }

    @FXML
    private void removePhoto() {
        selectedPhoto = null;
        photoName.setText("No photo selected");
    }

    @FXML
    private void cancel() throws IOException {
        App.setRoot("home");
    }

    @FXML
    private void submitRequest() {
        boolean infrastructure = isInfrastructureRequest();
        if (!validateRequestForm(infrastructure)) {
            return;
        }

        HurricaneReliefApplication application = HurricaneReliefApplication.getInstance();
        User currentUser = application.getCurrentUser();
        if (currentUser == null || (!infrastructure && !(currentUser instanceof AidRequester))) {
            showFeedback(infrastructure
                    ? "Sign in before submitting an infrastructure report."
                    : "Sign in to an aid requester account before submitting your request.");
            return;
        }

        AssistanceType assistanceType = selectedAssistanceType();
        HazardType hazardType = selectedHazardType();
        Urgency urgency = urgent.isSelected() ? Urgency.URGENT_PRIORITY : Urgency.MODERATE_PRIORITY;
        int householdSize = infrastructure ? 0 : Integer.parseInt(totalPeople.getValue());
        int childCount = infrastructure ? 0 : Integer.parseInt(children.getValue());
        int petCount = !infrastructure && pets.isSelected() ? 1 : 0;
        String streetAddress = street.getText().trim();
        String unitValue = unit.getText().trim();
        if (!unitValue.isEmpty()) {
            streetAddress += ", " + unitValue;
        }
        final String requestStreetAddress = streetAddress;
        String cityValue = city.getText().trim();
        String stateValue = state.getValue();
        String zipValue = zip.getText().trim();
        String accessValue = access.getText().trim();
        String photoPath = selectedPhoto == null ? null : selectedPhoto.getAbsolutePath();
        String medicalNote = infrastructure ? "" : medicalDetails.getText().trim();
        String comment = buildRequestComment(infrastructure, accessValue);
        List<String> householdMembers = infrastructure ? new ArrayList<>()
                : Arrays.stream(members.getText().trim().split("[,\\r\\n]+"))
                        .map(String::trim)
                        .filter(member -> !member.isEmpty())
                        .collect(Collectors.toList());
        LocalDateTime reportTime = LocalDateTime.now();
        Address requestAddress = new Address(streetAddress, cityValue, stateValue, zipValue);

        setSubmissionInProgress(true);
        showFeedback("Verifying the address and submitting your request...");

        Task<Location> locationTask = new Task<Location>() {
            @Override
            protected Location call() throws Exception {
                Coordinates coordinates = MapTools.getInstance().getCoordinates(requestAddress);
                return new Location(coordinates.getLatitude(), coordinates.getLongitude(),
                        requestStreetAddress, 0, cityValue, stateValue, zipValue);
            }
        };
        locationTask.setOnSucceeded(event -> {
            HelpRequest request;
            if (infrastructure) {
                request = new InfrustructureRequest(UUID.randomUUID(), RequestType.INFRASTRUCTURE,
                        currentUser, comment, assistanceType, urgency, RequestStatus.PENDING_REVIEW,
                        locationTask.getValue(), photoPath, hazardType, reportTime);
            } else {
                PersonalRequest personalRequest = new PersonalRequest(UUID.randomUUID(),
                        RequestType.PERSONAL, currentUser, comment, assistanceType, urgency,
                        RequestStatus.PENDING_REVIEW, locationTask.getValue(), photoPath,
                        householdSize, accessValue, petCount, childCount);
                for (String householdMember : householdMembers) {
                    personalRequest.addHouseholdMember(householdMember);
                }
                personalRequest.setMedicalNote(medicalNote);
                request = personalRequest;
            }

            RequestManager requestManager = RequestManager.getInstance();
            if (!requestManager.validateRequest(request)) {
                setSubmissionInProgress(false);
                showFeedback("We couldn't submit this request. Please review the required details and try again.");
                return;
            }
            requestManager.addRequest(request);
            if (!requestManager.saveRequests()) {
                setSubmissionInProgress(false);
                showFeedback("Your request was created, but couldn't be saved. Please try submitting again.");
                return;
            }
            showFeedback("Your relief request has been submitted.");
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

    private void setSubmissionInProgress(boolean inProgress) {
        submitButton.setDisable(inProgress);
        personalTypeToggle.setDisable(inProgress);
        infrastructureTypeToggle.setDisable(inProgress);
    }

    private boolean validateRequestForm(boolean infrastructure) {
        if (selectedAssistanceType() == null || isBlank(description.getText())
                || isBlank(street.getText()) || isBlank(city.getText())
                || state.getValue() == null || !zip.getText().trim().matches("\\d{5}")) {
            showFeedback("Complete all required fields and enter a valid 5-digit ZIP code.");
            return false;
        }

        if (infrastructure) {
            if (selectedHazardType() == null) {
                showFeedback("Select a hazard type before submitting the infrastructure report.");
                return false;
            }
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

    private HazardType selectedHazardType() {
        String selected = infrastructureHazard.getValue();
        for (HazardType type : HazardType.values()) {
            if (formatEnumName(type.name()).equals(selected)) {
                return type;
            }
        }
        return null;
    }

    private AssistanceType selectedAssistanceType() {
        String selected = assistance.getValue();
        for (AssistanceType type : AssistanceType.values()) {
            if (formatAssistance(type).equals(selected)) {
                return type;
            }
        }
        return null;
    }

    private String buildRequestComment(boolean infrastructure, String accessInstructions) {
        StringBuilder comment = new StringBuilder(description.getText().trim());
        if (!infrastructure) {
            comment.append("\nHousehold composition: ")
                    .append(adults.getValue()).append(" adults, ")
                    .append(children.getValue()).append(" children, ")
                    .append(seniors.getValue()).append(" seniors.");
            List<String> additionalNeeds = new ArrayList<>();
            if (medical.isSelected()) additionalNeeds.add("Medical care or medication");
            if (mobility.isSelected()) additionalNeeds.add("Mobility or accessibility support");
            if (transport.isSelected()) additionalNeeds.add("Transportation");
            if (pets.isSelected()) additionalNeeds.add("Pet care or evacuation");
            if (food.isSelected()) additionalNeeds.add("Food and drinking water");
            if (shelter.isSelected()) additionalNeeds.add("Temporary shelter");
            if (power.isSelected()) additionalNeeds.add("Power or device charging");
            if (debris.isSelected()) additionalNeeds.add("Debris or tree removal");
            if (other.isSelected()) additionalNeeds.add("Other");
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
        if (infrastructure && !accessInstructions.isEmpty()) {
            comment.append("\nAccess instructions: ").append(accessInstructions);
        }
        return comment.toString();
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private void showFeedback(String message) {
        feedback.setText(message);
        feedback.setManaged(true);
        feedback.setVisible(true);
    }
}
