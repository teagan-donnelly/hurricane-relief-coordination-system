package com.controllers;

import com.hurricane_relief_system.App;
import com.location.DrivingDistanceService;
import com.model.HelpRequest;
import com.model.HurricaneReliefApplication;
import com.model.Location;
import com.model.PersonalRequest;
import com.model.RequestManager;
import com.model.Shelter;
import com.model.ShelterStatus;
import com.model.User;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Slider;
import javafx.scene.control.Spinner;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Controller for the Shelter Search / Selection screen.
 * Filters open shelters by pets, medical staff, available space and driving
 * distance, and lets the user assign the chosen shelter to a help request.
 */
public class ShelterSearchController {
    private static final double METERS_PER_MILE = 1609.344;
    private static final double EARTH_RADIUS_MILES = 3958.8;
    /** Slider value that means "no distance limit". */
    private static final double ANY_DISTANCE = 100;
    private static final String SORT_NEAREST = "Nearest first";
    private static final String SORT_SPACE = "Most open beds";
    private static final String SORT_NAME = "Name (A-Z)";

    @FXML private SharedNavigationController navigationController;
    @FXML private Label breadcrumb, prefillNote, petHint, distanceValue;
    @FXML private Label selectedName, selectedDetails, resultCount, originLabel, distanceSource;
    @FXML private CheckBox petFilter, medicalFilter;
    @FXML private Spinner<Integer> minBedsSpinner;
    @FXML private Slider distanceSlider;
    @FXML private ComboBox<String> sortBox;
    @FXML private VBox resultsList, emptyState;
    @FXML private Button confirmButton;
    @FXML private Hyperlink backLink;

    private final List<Shelter> shelters = new ArrayList<>();
    private final Map<UUID, Double> drivingMiles = new ConcurrentHashMap<>();
    private volatile int distanceGeneration;
    private HelpRequest request;
    private Location origin;
    private Shelter selected;
    private int petsNeeded = 1;
    private boolean applyingDefaults;

    @FXML
    private void initialize() {
        sortBox.getItems().setAll(SORT_NEAREST, SORT_SPACE, SORT_NAME);
        sortBox.setValue(SORT_NEAREST);
        petFilter.selectedProperty().addListener((obs, was, now) -> refresh());
        medicalFilter.selectedProperty().addListener((obs, was, now) -> refresh());
        minBedsSpinner.valueProperty().addListener((obs, was, now) -> refresh());
        sortBox.valueProperty().addListener((obs, was, now) -> refresh());
        distanceSlider.valueProperty().addListener((obs, was, now) -> {
            updateDistanceLabel();
            refresh();
        });
        // Commit typed spinner values when focus leaves the field.
        minBedsSpinner.focusedProperty().addListener((obs, was, now) -> {
            if (!now) commitSpinnerText();
        });
        configure(null);
    }

    /**
     * Shows shelters for a specific request. Filters are pre-filled from the
     * request and "Confirm Shelter" assigns the selection to it.
     * @param helpRequest the request to choose a shelter for, or null to just browse
     */
    public void configure(HelpRequest helpRequest) {
        this.request = helpRequest;
        navigationController.setActivePage(helpRequest == null ? "resources" : "my-requests");
        backLink.setText(helpRequest == null ? "‹  Back to Resources" : "‹  Back to Request Details");
        breadcrumb.setText(helpRequest == null
            ? "Home / Shelters"
            : "Home / My Requests / " + helpRequest.getRequestID() + " / Shelters");

        shelters.clear();
        List<Shelter> loaded = HurricaneReliefApplication.getInstance().findShelters();
        if (loaded != null) {
            loaded.stream()
                .filter(s -> s != null && s.getLocation() != null && s.getStatus() != ShelterStatus.CLOSED)
                .forEach(shelters::add);
        }

        origin = resolveOrigin();
        originLabel.setText(origin == null
            ? "No starting address on file, so distance can't be calculated."
            : "Distances from: " + formatAddress(origin));
        distanceSlider.setDisable(origin == null);

        selected = null;
        if (helpRequest != null && helpRequest.getSelectedShelterID() != null) {
            selected = shelters.stream()
                .filter(s -> helpRequest.getSelectedShelterID().equals(s.getId()))
                .findFirst().orElse(null);
        }

        applyDefaults();
        loadDrivingDistances();
        refresh();
    }

    // ---------- Filters ----------

    private void applyDefaults() {
        applyingDefaults = true;
        int beds = 1;
        boolean pets = false;
        boolean medical = false;
        petsNeeded = 1;
        List<String> notes = new ArrayList<>();
        if (request instanceof PersonalRequest) {
            PersonalRequest personal = (PersonalRequest) request;
            if (personal.getHouseholdSize() > 0) {
                beds = personal.getHouseholdSize();
                notes.add(beds + (beds == 1 ? " person" : " people"));
            }
            if (personal.getPets() > 0) {
                pets = true;
                petsNeeded = personal.getPets();
                notes.add(petsNeeded + (petsNeeded == 1 ? " pet" : " pets"));
            }
            String medicalNote = personal.getMedicalNote();
            if (medicalNote != null && !medicalNote.isBlank()
                    && !medicalNote.trim().equalsIgnoreCase("none")) {
                medical = true;
                notes.add("medical needs");
            }
        }
        petFilter.setSelected(pets);
        medicalFilter.setSelected(medical);
        minBedsSpinner.getValueFactory().setValue(beds);
        distanceSlider.setValue(ANY_DISTANCE);
        sortBox.setValue(SORT_NEAREST);
        petHint.setText(petsNeeded > 1
            ? "Shelter accepts pets and has room for " + petsNeeded + " pets."
            : "Shelter accepts pets and has open pet space.");
        boolean showNote = !notes.isEmpty();
        prefillNote.setText("Filters pre-filled from your request: " + String.join(", ", notes) + ".");
        prefillNote.setVisible(showNote);
        prefillNote.setManaged(showNote);
        updateDistanceLabel();
        applyingDefaults = false;
    }

    @FXML
    private void resetFilters() {
        applyDefaults();
        refresh();
    }

    private boolean matches(Shelter shelter) {
        if (petFilter.isSelected()
                && (!shelter.isPetFriendly() || shelter.getAvailablePetSpace() < petsNeeded)) {
            return false;
        }
        if (medicalFilter.isSelected() && !shelter.hasMedicalStaff()) {
            return false;
        }
        int minBeds = minBedsSpinner.getValue() == null ? 0 : minBedsSpinner.getValue();
        if (shelter.getAvailableSpace() < minBeds) {
            return false;
        }
        double maxMiles = distanceSlider.getValue();
        if (origin != null && maxMiles < ANY_DISTANCE) {
            Double miles = milesTo(shelter);
            return miles != null && miles <= maxMiles;
        }
        return true;
    }

    private Comparator<Shelter> sortOrder() {
        Comparator<Shelter> byName = Comparator.comparing(
            s -> s.getName() == null ? "" : s.getName(), String.CASE_INSENSITIVE_ORDER);
        String sort = sortBox.getValue();
        if (SORT_SPACE.equals(sort)) {
            return Comparator.comparingInt(Shelter::getAvailableSpace).reversed().thenComparing(byName);
        }
        if (SORT_NAME.equals(sort)) {
            return byName;
        }
        return Comparator.comparing((Shelter s) -> milesTo(s),
            Comparator.nullsLast(Comparator.naturalOrder())).thenComparing(byName);
    }

    private void updateDistanceLabel() {
        double miles = distanceSlider.getValue();
        distanceValue.setText(miles >= ANY_DISTANCE ? "Any distance" : "Within " + Math.round(miles) + " mi");
    }

    private void commitSpinnerText() {
        String text = minBedsSpinner.getEditor().getText();
        try {
            int value = Math.max(0, Integer.parseInt(text.trim()));
            minBedsSpinner.getValueFactory().setValue(value);
        } catch (NumberFormatException ignored) {
            minBedsSpinner.getEditor().setText(String.valueOf(minBedsSpinner.getValue()));
        }
    }

    // ---------- Results ----------

    private void refresh() {
        if (applyingDefaults) return;
        List<Shelter> results = shelters.stream()
            .filter(this::matches)
            .sorted(sortOrder())
            .collect(Collectors.toList());
        resultsList.getChildren().setAll(results.stream().map(this::buildCard).collect(Collectors.toList()));
        resultCount.setText(results.size() + (results.size() == 1 ? " shelter matches" : " shelters match"));
        boolean empty = results.isEmpty();
        emptyState.setVisible(empty);
        emptyState.setManaged(empty);
        updateSelection();
    }

    private Node buildCard(Shelter shelter) {
        boolean isSelected = selected != null && selected.getId().equals(shelter.getId());

        Label name = new Label(shelter.getName());
        name.getStyleClass().add("result-name");
        name.setWrapText(true);
        Label address = new Label(formatAddress(shelter.getLocation()));
        address.getStyleClass().addAll("muted", "body-small");
        VBox title = new VBox(4, name, address);
        HBox.setHgrow(title, Priority.ALWAYS);

        Label status = new Label();
        status.getStyleClass().add("status-pill");
        int open = shelter.getAvailableSpace();
        int capacity = shelter.getCapacity();
        if (shelter.getStatus() == ShelterStatus.FULL || open <= 0) {
            status.setText("Full");
            status.getStyleClass().add("status-full");
        } else if (capacity > 0 && (double) open / capacity < 0.15) {
            status.setText("Limited space");
            status.getStyleClass().add("status-limited");
        } else {
            status.setText("Open");
            status.getStyleClass().add("status-open");
        }
        HBox header = new HBox(12, title, status);
        header.setAlignment(Pos.TOP_LEFT);

        FlowPane features = new FlowPane(8, 8);
        features.getChildren().add(shelter.isPetFriendly()
            ? chip("✓ Pets welcome · " + Math.max(0, shelter.getAvailablePetSpace()) + " spots", "feature-yes")
            : chip("No pets", "feature-no"));
        features.getChildren().add(shelter.hasMedicalStaff()
            ? chip("✓ Medical staff", "feature-yes")
            : chip("No medical staff", "feature-no"));
        features.getChildren().add(shelter.hasPower()
            ? chip("✓ Power", "feature-yes")
            : chip("No power", "feature-no"));
        if (shelter.getAccessibilityInfo() != null) {
            shelter.getAccessibilityInfo().stream()
                .filter(info -> info != null && !info.isBlank())
                .forEach(info -> features.getChildren().add(chip(info, null)));
        }

        Label beds = new Label(Math.max(0, open) + " of " + capacity + " beds open");
        beds.getStyleClass().add("body-small");
        ProgressBar bar = new ProgressBar(capacity > 0 ? Math.min(1.0, (double) shelter.getCurrentOccupancy() / capacity) : 0);
        bar.getStyleClass().add("capacity-bar");
        if (open <= 0) bar.getStyleClass().add("capacity-full");
        else if (capacity > 0 && (double) open / capacity < 0.15) bar.getStyleClass().add("capacity-tight");
        bar.setMaxWidth(Double.MAX_VALUE);
        VBox capacityBox = new VBox(6, beds, bar);
        HBox.setHgrow(capacityBox, Priority.ALWAYS);

        Label distance = new Label(distanceText(shelter));
        distance.getStyleClass().add("distance-label");

        Button select = new Button(isSelected ? "✓ Selected" : "Select");
        select.getStyleClass().add("select-button");
        if (isSelected) select.getStyleClass().add("selected");
        select.setOnAction(event -> select(shelter));

        HBox footer = new HBox(16, capacityBox, distance, select);
        footer.setAlignment(Pos.CENTER_LEFT);

        VBox card = new VBox(12, header, features, footer);
        card.getStyleClass().add("shelter-result");
        if (isSelected) card.getStyleClass().add("selected");
        card.setOnMouseClicked(event -> select(shelter));
        return card;
    }

    private Label chip(String text, String variant) {
        Label chip = new Label(text);
        chip.getStyleClass().add("feature-chip");
        if (variant != null) chip.getStyleClass().add(variant);
        return chip;
    }

    // ---------- Selection ----------

    private void select(Shelter shelter) {
        selected = shelter;
        refresh();
    }

    private void updateSelection() {
        if (selected == null) {
            selectedName.setText("No shelter selected");
            selectedDetails.setText("Choose a shelter from the results below.");
            confirmButton.setDisable(true);
            return;
        }
        selectedName.setText(selected.getName());
        String details = formatAddress(selected.getLocation()) + "  ·  " + distanceText(selected);
        if (request == null) {
            details += "\nOpen this screen from a request to assign a shelter.";
        } else if (selected.getId().equals(request.getSelectedShelterID())) {
            details += "\nThis shelter is already assigned to your request.";
        }
        selectedDetails.setText(details);
        confirmButton.setDisable(request == null || selected.getId().equals(request.getSelectedShelterID()));
    }

    @FXML
    private void confirmSelection() {
        if (request == null || selected == null) return;
        User user = HurricaneReliefApplication.getInstance().getCurrentUser();
        if (!com.model.CommunicationManager.getInstance().canViewRequest(user, request)
                || com.model.VolunteerManager.getInstance().isClosed(request)) {
            new Alert(Alert.AlertType.ERROR, "You cannot change the shelter for this request.").showAndWait();
            return;
        }
        if (request instanceof PersonalRequest) {
            PersonalRequest personal = (PersonalRequest) request;
            boolean needsMedical = request.getAssistanceType() == com.model.AssistanceType.MEDICAL
                    || (personal.getMedicalNote() != null && !personal.getMedicalNote().trim().isEmpty());
            String problem = new com.model.ShelterManager().getProblem(selected, personal, needsMedical);
            if (problem != null) {
                new Alert(Alert.AlertType.WARNING, "Choose another shelter: " + problem).showAndWait();
                return;
            }
        }
        UUID previousShelter = request.getSelectedShelterID();
        request.setSelectedShelterID(selected.getId());
        if (!RequestManager.getInstance().saveRequests()) {
            request.setSelectedShelterID(previousShelter);
            Alert alert = new Alert(Alert.AlertType.WARNING,
                "The shelter selection could not be saved. Please try again.");
            alert.setHeaderText("Shelter not saved");
            alert.initOwner(confirmButton.getScene().getWindow());
            alert.showAndWait();
            return;
        }
        com.model.CommunicationManager.getInstance().notifyRequest(request, "Shelter selected",
                selected.getName() + " was selected for your relief request.");
        App.showRequestDetails(request);
    }

    @FXML
    private void goBack() {
        distanceGeneration++; // stop any pending distance updates
        if (request != null) {
            App.showRequestDetails(request);
        } else {
            new RequestScreens().navigate("resources");
        }
    }

    // ---------- Distance ----------

    private Location resolveOrigin() {
        Location location = request == null ? null : request.getLocation();
        if (!hasCoordinates(location)) {
            User user = HurricaneReliefApplication.getInstance().getCurrentUser();
            location = user == null ? null : user.getLocation();
        }
        return hasCoordinates(location) ? location : null;
    }

    private static boolean hasCoordinates(Location location) {
        return location != null && (location.getLatitude() != 0 || location.getLongitude() != 0);
    }

    /** Driving miles when known, otherwise straight-line miles; null without an origin. */
    private Double milesTo(Shelter shelter) {
        Double driving = drivingMiles.get(shelter.getId());
        if (driving != null) return driving;
        if (origin == null || shelter.getLocation() == null) return null;
        return straightLineMiles(origin, shelter.getLocation());
    }

    private String distanceText(Shelter shelter) {
        Double driving = drivingMiles.get(shelter.getId());
        if (driving != null) return String.format("%.1f mi drive", driving);
        Double miles = milesTo(shelter);
        return miles == null ? "Distance unknown" : String.format("≈ %.1f mi away", miles);
    }

    private static double straightLineMiles(Location from, Location to) {
        double lat1 = Math.toRadians(from.getLatitude());
        double lat2 = Math.toRadians(to.getLatitude());
        double dLat = lat2 - lat1;
        double dLon = Math.toRadians(to.getLongitude() - from.getLongitude());
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
            + Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * EARTH_RADIUS_MILES * Math.asin(Math.sqrt(a));
    }

    /**
     * Looks up real driving distances in the background when a map API key is
     * configured. Cards show straight-line estimates until each result arrives.
     */
    private void loadDrivingDistances() {
        int generation = ++distanceGeneration;
        drivingMiles.clear();
        String apiKey = System.getenv("MAP_API_KEY");
        if (origin == null) {
            distanceSource.setText("");
            return;
        }
        if (apiKey == null || apiKey.isBlank()) {
            distanceSource.setText("Distances are straight-line estimates. Driving distances need a map API key.");
            return;
        }
        distanceSource.setText("Calculating driving distances…");
        Location from = origin;
        List<Shelter> targets = new ArrayList<>(shelters);
        Thread worker = new Thread(() -> {
            DrivingDistanceService service = new DrivingDistanceService();
            int failures = 0;
            for (Shelter shelter : targets) {
                if (generation != distanceGeneration) return;
                try {
                    double meters = service.getDistance(from.getLatitude(), from.getLongitude(),
                        shelter.getLocation().getLatitude(), shelter.getLocation().getLongitude());
                    if (generation != distanceGeneration) return;
                    drivingMiles.put(shelter.getId(), meters / METERS_PER_MILE);
                    Platform.runLater(() -> {
                        if (generation == distanceGeneration) refresh();
                    });
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    return;
                } catch (IOException | RuntimeException exception) {
                    failures++;
                }
            }
            int failed = failures;
            Platform.runLater(() -> {
                if (generation != distanceGeneration) return;
                distanceSource.setText(failed == 0
                    ? "Showing driving distances."
                    : "Showing driving distances where available; others are straight-line estimates.");
            });
        }, "shelter-driving-distances");
        worker.setDaemon(true);
        worker.start();
    }

    private static String formatAddress(Location location) {
        if (location == null) return "Address unavailable";
        StringBuilder text = new StringBuilder();
        if (location.getStreetAddress() != null) text.append(location.getStreetAddress());
        if (location.getApartmentNum() > 0) text.append(" Apt ").append(location.getApartmentNum());
        if (location.getCity() != null && !location.getCity().isBlank()) {
            if (text.length() > 0) text.append(", ");
            text.append(location.getCity());
        }
        if (location.getState() != null && !location.getState().isBlank()) {
            text.append(", ").append(location.getState());
        }
        if (location.getZipcode() != null && !location.getZipcode().isBlank()) {
            text.append(' ').append(location.getZipcode());
        }
        return text.length() == 0 ? "Address unavailable" : text.toString();
    }
}
