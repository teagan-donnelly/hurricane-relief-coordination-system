package com.controllers;

import com.model.AssistanceType;
import com.model.Coordinator;
import com.model.DistributionRecord;
import com.model.DonationManager;
import com.model.EquipmentDonation;
import com.model.HelpRequest;
import com.model.HurricaneReliefApplication;
import com.model.RequestManager;
import com.model.RequestStatus;
import com.model.StagingSite;
import com.model.SupplyDonation;
import com.model.User;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/**
 * Controller for the Donations &amp; Equipment screen: registering supply and
 * equipment donations, viewing staging-site inventory, recording
 * distributions to help requests, and listing drop-off locations.
 * Anyone can register donations, browse inventory and see drop-off sites;
 * the distribution tab and equipment status changes are for coordinators,
 * because they show requesters' names and addresses and donors' contact details.
 */
public class DonationsController {
    private static final String ALL_SITES = "All sites";
    private static final String ALL_CATEGORIES = "All categories";
    private static final Set<RequestStatus> CLOSED_REQUESTS =
        EnumSet.of(RequestStatus.COMPLETED, RequestStatus.DENIED, RequestStatus.CANCELED);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM d, uuuu", Locale.US);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.US);

    @FXML private SharedNavigationController navigationController;
    @FXML private javafx.scene.layout.BorderPane root;
    @FXML private Label supplyUnitsStat, equipmentStat, sitesStat, pendingStat;
    @FXML private TabPane sectionTabs;
    @FXML private Tab distributionTab;

    // Register tab
    @FXML private ToggleGroup donationKind, ownershipGroup;
    @FXML private ToggleButton supplyToggle, equipmentToggle;
    @FXML private Label kindHint, registerMessage;
    @FXML private TextField donorName, donorContact, supplyItem, equipDescription, fuelPerDay;
    @FXML private ComboBox<StagingSite> dropOffSite;
    @FXML private VBox supplyFields, equipmentFields, neededList;
    @FXML private ComboBox<String> supplyCategory, supplyUnit, equipType, fuelType;
    @FXML private Spinner<Integer> supplyQuantity;
    @FXML private DatePicker supplyExpiration, returnBy;
    @FXML private RadioButton donatedRadio, loanedRadio;
    @FXML private ComboBox<EquipmentDonation.Condition> equipCondition;
    @FXML private TextArea maintenanceNotes;

    // Inventory tab
    @FXML private TextField inventorySearch;
    @FXML private ComboBox<String> inventorySite, inventoryCategory;
    @FXML private CheckBox lowStockOnly;
    @FXML private Label inventoryUpdated, equipmentDetail;
    @FXML private TableView<SupplyDonation> supplyTable;
    @FXML private TableColumn<SupplyDonation, String> supplyItemCol, supplyCategoryCol, supplyQuantityCol,
        supplySiteCol, supplyExpiresCol, supplyStatusCol;
    @FXML private TableView<EquipmentDonation> equipmentTable;
    @FXML private TableColumn<EquipmentDonation, String> equipNameCol, equipOwnershipCol, equipConditionCol,
        equipFuelCol, equipSiteCol, equipStatusCol;
    @FXML private Button markReadyButton, needsMaintenanceButton, returnEquipmentButton;

    // Distribution tab
    @FXML private ComboBox<HelpRequest> distRequest;
    @FXML private ComboBox<InventoryChoice> distItem;
    @FXML private Spinner<Integer> distQuantity;
    @FXML private TextField distNotes;
    @FXML private Label distRequestDetail, distMessage;
    @FXML private Button markDeliveredButton;
    @FXML private TableView<DistributionRecord> distTable;
    @FXML private TableColumn<DistributionRecord, String> distDateCol, distRequestCol, distRecipientCol,
        distItemCol, distQtyCol, distSiteCol, distStatusCol;

    // Drop-off tab
    @FXML private FlowPane siteCards;

    private final DonationManager donations = DonationManager.getInstance();
    /** True when a coordinator is signed in; guests and other users get the public view. */
    private boolean canManageInventory;

    @FXML
    private void initialize() {
        if ("aid-coordinator".equals(root.getUserData()) && !isAidCoordinator())
            throw new SecurityException("Sign in as an aid coordinator.");
        navigationController.setActivePage("resources");
        canManageInventory = HurricaneReliefApplication.getInstance().getCurrentUser() instanceof Coordinator;
        if (!canManageInventory) {
            hideCoordinatorTools();
        }
        setUpRegisterTab();
        setUpInventoryTab();
        setUpDistributionTab();
        refreshAll();
        sectionTabs.getTabs().get(2).setDisable(!isAidCoordinator());
    }

    public void configureForCoordinator() {
        if (!isAidCoordinator()) throw new SecurityException("Sign in as an aid coordinator.");
        navigationController.setActivePage("coordinator-dashboard");
        sectionTabs.getSelectionModel().select(2);
    }
    @FXML private void refreshCoordinator() {
        if (requireAidCoordinator()) refreshAll();
    }
    @FXML private void signOutCoordinator() {
        CoordinatorNavigation.signOut(root.getScene());
    }
    private boolean isAidCoordinator() {
        com.model.User current = com.model.HurricaneReliefApplication.getInstance().getCurrentUser();
        return current instanceof com.model.Coordinator
            && ((com.model.Coordinator) current).getRole() == com.model.CoordinatorRole.AID;
    }
    private boolean requireAidCoordinator() {
        if (isAidCoordinator()) return true;
        javafx.scene.control.Alert alert = new javafx.scene.control.Alert(
            javafx.scene.control.Alert.AlertType.WARNING, "Sign in as an aid coordinator to manage distributions or equipment.");
        if (root.getScene() != null) alert.initOwner(root.getScene().getWindow());
        alert.setHeaderText("Aid coordinator access required");
        alert.showAndWait();
        return false;
    }

    /** Removes the distribution tab and equipment status buttons from the public view. */
    private void hideCoordinatorTools() {
        sectionTabs.getTabs().remove(distributionTab);
        for (Button button : List.of(markReadyButton, needsMaintenanceButton, returnEquipmentButton)) {
            button.setVisible(false);
            button.setManaged(false);
        }
    }

    // =====================================================================
    // Register (DE01 / DE02 / DE03)
    // =====================================================================

    private void setUpRegisterTab() {
        supplyCategory.getItems().setAll(SupplyDonation.CATEGORIES);
        supplyUnit.getItems().setAll(SupplyDonation.UNITS);
        equipType.getItems().setAll(EquipmentDonation.TYPES);
        fuelType.getItems().setAll(EquipmentDonation.FUEL_TYPES);
        equipCondition.getItems().setAll(EquipmentDonation.Condition.values());
        equipCondition.setValue(EquipmentDonation.Condition.READY);

        keepOneSelected(donationKind);
        keepOneSelected(ownershipGroup);
        donationKind.selectedToggleProperty().addListener((obs, was, now) -> showDonationKind());
        ownershipGroup.selectedToggleProperty().addListener((obs, was, now) -> {
            boolean loaned = now == loanedRadio;
            returnBy.setDisable(!loaned);
            if (!loaned) returnBy.setValue(null);
        });
        commitOnFocusLoss(supplyQuantity);
        showDonationKind();
    }

    private void showDonationKind() {
        boolean equipment = equipmentToggle.isSelected();
        supplyFields.setVisible(!equipment);
        supplyFields.setManaged(!equipment);
        equipmentFields.setVisible(equipment);
        equipmentFields.setManaged(equipment);
        kindHint.setText(equipment
            ? "Chainsaws, generators, pumps and other tools, donated or loaned. Staff inspect equipment at drop-off."
            : "Food, water, clothing, hygiene and other material supplies.");
        hideMessage(registerMessage);
    }

    @FXML
    private void registerDonation() {
        StagingSite site = dropOffSite.getValue();
        String donor = donorName.getText().trim();
        String contact = donorContact.getText().trim();
        try {
            if (donor.isEmpty()) throw new IllegalArgumentException("Enter the donor or organization name.");
            if (site == null) throw new IllegalArgumentException("Choose a drop-off site.");
            String confirmation;
            if (equipmentToggle.isSelected()) {
                double fuel = parseFuel(fuelPerDay.getText());
                EquipmentDonation.Ownership ownership = loanedRadio.isSelected()
                    ? EquipmentDonation.Ownership.LOANED : EquipmentDonation.Ownership.DONATED;
                EquipmentDonation item = donations.registerEquipment(text(equipType.getEditor().getText(), equipType.getValue()),
                    equipDescription.getText(), ownership, donor, contact, returnBy.getValue(),
                    equipCondition.getValue(), fuelType.getValue(), fuel, maintenanceNotes.getText(), site.getId());
                confirmation = item.getDisplayName() + " registered at " + site.getName() + "."
                    + (item.canDeploy() ? "" : " It will be inspected before it is deployed.");
            } else {
                commit(supplyQuantity);
                LocalDate expires = supplyExpiration.getValue();
                if (expires != null && expires.isBefore(LocalDate.now())) {
                    throw new IllegalArgumentException("That expiration date has already passed. Expired items can't be accepted.");
                }
                SupplyDonation stock = donations.registerSupply(supplyItem.getText(), supplyCategory.getValue(),
                    supplyQuantity.getValue(), text(supplyUnit.getEditor().getText(), supplyUnit.getValue()),
                    site.getId(), donor, contact, expires);
                confirmation = supplyQuantity.getValue() + " " + stock.getUnit() + " of " + stock.getItemName()
                    + " registered at " + site.getName() + ". Stock is now " + stock.getQuantity() + " " + stock.getUnit() + ".";
            }
            if (!donations.save()) {
                showMessage(registerMessage, "The donation was registered for this session, but it could not be saved.", false);
            } else {
                showMessage(registerMessage, "Thank you! " + confirmation, true);
            }
            clearItemFields();
            refreshAll();
        } catch (IllegalArgumentException | IllegalStateException exception) {
            showMessage(registerMessage, exception.getMessage(), false);
        }
    }

    @FXML
    private void clearRegisterForm() {
        donorName.clear();
        donorContact.clear();
        dropOffSite.setValue(null);
        clearItemFields();
        hideMessage(registerMessage);
    }

    private void clearItemFields() {
        supplyCategory.setValue(null);
        supplyItem.clear();
        supplyQuantity.getValueFactory().setValue(1);
        supplyUnit.setValue(null);
        supplyUnit.getEditor().clear();
        supplyExpiration.setValue(null);
        equipType.setValue(null);
        equipType.getEditor().clear();
        equipDescription.clear();
        donatedRadio.setSelected(true);
        returnBy.setValue(null);
        equipCondition.setValue(EquipmentDonation.Condition.READY);
        fuelType.setValue(null);
        fuelPerDay.clear();
        maintenanceNotes.clear();
    }

    private static double parseFuel(String text) {
        if (text == null || text.isBlank()) return 0;
        try {
            double value = Double.parseDouble(text.trim());
            if (value < 0) throw new IllegalArgumentException("Fuel use can't be negative.");
            return value;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Fuel use must be a number, like 1.5.");
        }
    }

    private void refreshNeededList() {
        List<SupplyDonation> low = donations.getLowStockSupplies().stream()
            .sorted(Comparator.comparingInt(SupplyDonation::getQuantity))
            .limit(6)
            .collect(Collectors.toList());
        neededList.getChildren().clear();
        if (low.isEmpty()) {
            Label healthy = new Label("Stock levels are healthy right now. Thank you!");
            healthy.getStyleClass().addAll("muted", "body-small");
            neededList.getChildren().add(healthy);
            return;
        }
        for (SupplyDonation supply : low) {
            Label name = new Label(supply.getItemName());
            name.getStyleClass().add("needed-name");
            name.setWrapText(true);
            name.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(name, Priority.ALWAYS);
            HBox row = new HBox(8, name, stockPill(supply.getStockStatus()));
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("needed-row");
            neededList.getChildren().add(row);
        }
    }

    // =====================================================================
    // Inventory (DE03 / DE06)
    // =====================================================================

    private void setUpInventoryTab() {
        inventoryCategory.getItems().add(ALL_CATEGORIES);
        inventoryCategory.getItems().addAll(SupplyDonation.CATEGORIES);
        inventoryCategory.setValue(ALL_CATEGORIES);
        inventorySearch.textProperty().addListener((obs, was, now) -> refreshInventory());
        inventorySite.valueProperty().addListener((obs, was, now) -> refreshInventory());
        inventoryCategory.valueProperty().addListener((obs, was, now) -> refreshInventory());
        lowStockOnly.selectedProperty().addListener((obs, was, now) -> refreshInventory());

        column(supplyItemCol, SupplyDonation::getItemName);
        column(supplyCategoryCol, SupplyDonation::getCategory);
        column(supplyQuantityCol, s -> s.getQuantity() + " " + s.getUnit());
        column(supplySiteCol, s -> siteName(s.getSiteId()));
        column(supplyExpiresCol, s -> s.getExpirationDate() == null ? "—" : s.getExpirationDate().format(DATE));
        pillColumn(supplyStatusCol, SupplyDonation::getStockStatus);

        column(equipNameCol, EquipmentDonation::getDisplayName);
        column(equipOwnershipCol, e -> e.getOwnership() == EquipmentDonation.Ownership.LOANED && e.getReturnBy() != null
            ? "Loaned · return " + e.getReturnBy().format(DATE) : e.getOwnership().toString());
        column(equipConditionCol, e -> e.getCondition().toString());
        column(equipFuelCol, EquipmentDonation::getFuelSummary);
        column(equipSiteCol, e -> siteName(e.getSiteId()));
        pillColumn(equipStatusCol, e -> e.getStatus().toString());

        equipmentTable.getSelectionModel().selectedItemProperty().addListener((obs, was, now) -> updateEquipmentActions());
    }

    private void refreshInventory() {
        String query = inventorySearch.getText() == null ? "" : inventorySearch.getText().trim().toLowerCase(Locale.US);
        String siteFilter = inventorySite.getValue();
        String category = inventoryCategory.getValue();

        List<SupplyDonation> supplies = donations.getSupplies().stream()
            .filter(s -> siteFilter == null || ALL_SITES.equals(siteFilter) || siteFilter.equals(siteName(s.getSiteId())))
            .filter(s -> category == null || ALL_CATEGORIES.equals(category) || category.equals(s.getCategory()))
            .filter(s -> !lowStockOnly.isSelected() || s.isLowStock())
            .filter(s -> query.isEmpty() || (s.getItemName() + " " + s.getCategory()).toLowerCase(Locale.US).contains(query))
            .sorted(Comparator.comparing(SupplyDonation::getCategory).thenComparing(SupplyDonation::getItemName))
            .collect(Collectors.toList());
        supplyTable.setItems(FXCollections.observableArrayList(supplies));

        EquipmentDonation previouslySelected = equipmentTable.getSelectionModel().getSelectedItem();
        List<EquipmentDonation> equipment = donations.getEquipment().stream()
            .filter(e -> siteFilter == null || ALL_SITES.equals(siteFilter) || siteFilter.equals(siteName(e.getSiteId())))
            .filter(e -> query.isEmpty() || (e.getDisplayName() + " " + e.getFuelType()).toLowerCase(Locale.US).contains(query))
            .sorted(Comparator.comparing(EquipmentDonation::getEquipmentType))
            .collect(Collectors.toList());
        equipmentTable.setItems(FXCollections.observableArrayList(equipment));
        if (previouslySelected != null && equipment.contains(previouslySelected)) {
            equipmentTable.getSelectionModel().select(previouslySelected);
        }
        equipmentTable.refresh();
        inventoryUpdated.setText("Updated " + java.time.LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.US)));
        updateEquipmentActions();
    }

    private void updateEquipmentActions() {
        EquipmentDonation item = equipmentTable.getSelectionModel().getSelectedItem();
        markReadyButton.setDisable(!isAidCoordinator() || item == null || item.getCondition() == EquipmentDonation.Condition.READY);
        needsMaintenanceButton.setDisable(!isAidCoordinator() || item == null || item.getCondition() != EquipmentDonation.Condition.READY);
        returnEquipmentButton.setDisable(!isAidCoordinator() || item == null || item.getStatus() != EquipmentDonation.Status.DEPLOYED);
        if (item == null) {
            equipmentDetail.setText("Select equipment to see maintenance notes and loan details.");
            return;
        }
        StringBuilder detail = new StringBuilder(item.getDisplayName());
        detail.append("  ·  ").append(item.getOwnership()).append(" by ").append(value(item.getOwnerName(), "unknown"));
        if (canManageInventory && item.getOwnerContact() != null && !item.getOwnerContact().isBlank()) {
            detail.append(" (").append(item.getOwnerContact()).append(')');
        }
        if (item.getAssignedRequestId() != null) {
            detail.append("  ·  Deployed to ").append(shortId(item.getAssignedRequestId()));
        }
        detail.append("\nMaintenance: ").append(value(item.getMaintenanceNotes(), "None noted"));
        equipmentDetail.setText(detail.toString());
    }

    @FXML
    private void markEquipmentReady() {
        if (!requireAidCoordinator()) return;
        EquipmentDonation item = equipmentTable.getSelectionModel().getSelectedItem();
        if (item == null || !canManageInventory) return;
        item.updateCondition(EquipmentDonation.Condition.READY, null);
        saveAndRefresh();
    }

    @FXML
    private void markEquipmentNeedsMaintenance() {
        if (!requireAidCoordinator()) return;
        EquipmentDonation item = equipmentTable.getSelectionModel().getSelectedItem();
        if (item == null || !canManageInventory) return;
        TextInputDialog dialog = new TextInputDialog(value(item.getMaintenanceNotes(), ""));
        dialog.initOwner(equipmentTable.getScene().getWindow());
        dialog.setHeaderText("What maintenance does " + item.getDisplayName() + " need?");
        dialog.setContentText("Notes:");
        dialog.showAndWait().ifPresent(notes -> {
            item.updateCondition(EquipmentDonation.Condition.NEEDS_MAINTENANCE, notes);
            saveAndRefresh();
        });
    }

    @FXML
    private void returnEquipment() {
        if (!requireAidCoordinator()) return;
        EquipmentDonation item = equipmentTable.getSelectionModel().getSelectedItem();
        if (item == null || !canManageInventory) return;
        item.returnToSite();
        saveAndRefresh();
    }

    // =====================================================================
    // Distribution (DE04 / DE07)
    // =====================================================================

    private void setUpDistributionTab() {
        distRequest.setConverter(new StringConverter<>() {
            @Override public String toString(HelpRequest request) {
                return request == null ? "" : shortId(request.getRequestID()) + "  ·  "
                    + readable(request.getAssistanceType()) + "  ·  " + requesterName(request);
            }
            @Override public HelpRequest fromString(String text) { return null; }
        });
        distRequest.valueProperty().addListener((obs, was, now) -> {
            distRequestDetail.setText(now == null ? "" : requestDetail(now));
            refreshDistributionChoices();
        });
        distRequestDetail.managedProperty().bind(distRequestDetail.textProperty().isNotEmpty());
        distRequestDetail.visibleProperty().bind(distRequestDetail.textProperty().isNotEmpty());
        distItem.valueProperty().addListener((obs, was, now) -> updateQuantityLimit());
        commitOnFocusLoss(distQuantity);

        column(distDateCol, d -> d.getCreatedAt().format(DATE_TIME));
        column(distRequestCol, d -> shortId(d.getRequestId()));
        column(distRecipientCol, DistributionRecord::getRecipientName);
        column(distItemCol, DistributionRecord::getItemName);
        column(distQtyCol, d -> String.valueOf(d.getQuantity()));
        column(distSiteCol, d -> siteName(d.getSiteId()));
        pillColumn(distStatusCol, d -> d.getStatus().toString());
        distTable.getSelectionModel().selectedItemProperty().addListener((obs, was, now) ->
            markDeliveredButton.setDisable(now == null || now.getStatus() == DistributionRecord.Status.DELIVERED));
    }

    private void refreshDistribution() {
        HelpRequest selectedRequest = distRequest.getValue();
        List<HelpRequest> active = RequestManager.getInstance().getRequests().stream()
            .filter(r -> r != null && r.getRequestID() != null && !CLOSED_REQUESTS.contains(r.getRequestStatus()))
            .collect(Collectors.toList());
        distRequest.getItems().setAll(active);
        distRequest.setValue(active.contains(selectedRequest) ? selectedRequest : null);
        refreshDistributionChoices();

        List<DistributionRecord> log = new ArrayList<>(donations.getDistributions());
        log.sort(Comparator.comparing(DistributionRecord::getCreatedAt).reversed());
        distTable.setItems(FXCollections.observableArrayList(log));
        markDeliveredButton.setDisable(true);
    }

    /** Lists items in stock, with ones that suit the selected request first. */
    private void refreshDistributionChoices() {
        InventoryChoice previous = distItem.getValue();
        HelpRequest request = distRequest.getValue();
        AssistanceType type = request == null ? null : request.getAssistanceType();
        List<InventoryChoice> choices = new ArrayList<>();
        for (SupplyDonation supply : donations.getSupplies()) {
            if (supply.getQuantity() > 0 && (supply.getExpirationDate() == null
                    || !supply.getExpirationDate().isBefore(LocalDate.now()))) {
                choices.add(new InventoryChoice(supply, null, DonationManager.matches(supply, type)));
            }
        }
        for (EquipmentDonation item : donations.getEquipment()) {
            if (item.canDeploy()) {
                choices.add(new InventoryChoice(null, item, DonationManager.matches(item, type)));
            }
        }
        choices.sort(Comparator.comparing((InventoryChoice c) -> !c.suggested).thenComparing(InventoryChoice::toString));
        distItem.getItems().setAll(choices);
        InventoryChoice keep = previous == null ? null : choices.stream()
            .filter(c -> c.sameItem(previous)).findFirst().orElse(null);
        distItem.setValue(keep);
        updateQuantityLimit();
    }

    private void updateQuantityLimit() {
        InventoryChoice choice = distItem.getValue();
        SpinnerValueFactory.IntegerSpinnerValueFactory factory =
            (SpinnerValueFactory.IntegerSpinnerValueFactory) distQuantity.getValueFactory();
        if (choice != null && choice.equipment != null) {
            factory.setMax(1);
            factory.setValue(1);
            distQuantity.setDisable(true);
        } else {
            factory.setMax(choice == null ? 100000 : Math.max(1, choice.supply.getQuantity()));
            if (factory.getValue() > factory.getMax()) factory.setValue(factory.getMax());
            distQuantity.setDisable(false);
        }
    }

    @FXML
    private void recordDistribution() {
        if (!requireAidCoordinator()) return;
        HelpRequest request = distRequest.getValue();
        InventoryChoice choice = distItem.getValue();
        try {
            if (!canManageInventory) throw new IllegalStateException("Only coordinators can record distributions.");
            if (request == null) throw new IllegalArgumentException("Choose a help request.");
            HelpRequest liveRequest = RequestManager.getInstance().getRequest(request.getRequestID());
            if (liveRequest == null || CLOSED_REQUESTS.contains(liveRequest.getRequestStatus())
                    || liveRequest.getRequestStatus() == RequestStatus.PENDING_REVIEW)
                throw new IllegalStateException("Choose an approved, active request. Refresh if its status changed.");
            if (choice == null) throw new IllegalArgumentException("Choose an item or piece of equipment to send.");
            if (choice.supply != null && choice.supply.getExpirationDate() != null
                    && choice.supply.getExpirationDate().isBefore(LocalDate.now()))
                throw new IllegalStateException("This supply has expired and cannot be distributed.");
            commit(distQuantity);
            DistributionRecord record = choice.equipment != null
                ? donations.assignEquipment(choice.equipment, request, distNotes.getText())
                : donations.distributeSupply(choice.supply, distQuantity.getValue(), request, distNotes.getText());
            boolean saved = donations.save();
            distNotes.clear();
            distItem.setValue(null);
            refreshAll();
            showMessage(distMessage, saved
                ? "Recorded: " + record.getQuantity() + " × " + record.getItemName() + " for " + record.getRecipientName() + "."
                : "The distribution was recorded for this session, but it could not be saved.", saved);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            showMessage(distMessage, exception.getMessage(), false);
        }
    }

    @FXML
    private void markDelivered() {
        if (!requireAidCoordinator()) return;
        DistributionRecord record = distTable.getSelectionModel().getSelectedItem();
        if (record == null || !canManageInventory || record.getStatus() == DistributionRecord.Status.DELIVERED) return;
        record.markDelivered();
        saveAndRefresh();
    }

    private String requestDetail(HelpRequest request) {
        String status = request.getRequestStatus() == null ? "Status unknown" : readable(request.getRequestStatus());
        String address = request.getLocation() == null || request.getLocation().getStreetAddress() == null
            ? "No address on file"
            : request.getLocation().getStreetAddress() + ", " + value(request.getLocation().getCity(), "");
        return status + "  ·  " + address;
    }

    // =====================================================================
    // Drop-off locations (DE05)
    // =====================================================================

    private void refreshSiteCards() {
        siteCards.getChildren().clear();
        List<StagingSite> sites = new ArrayList<>(donations.getSites());
        sites.sort(Comparator.comparing((StagingSite s) -> !s.isAcceptingDonations()).thenComparing(StagingSite::getName));
        for (StagingSite site : sites) {
            Label name = new Label(site.getName());
            name.getStyleClass().add("h3");
            name.setWrapText(true);
            name.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(name, Priority.ALWAYS);
            Label status = stockPill(site.isAcceptingDonations() ? "Accepting donations" : "Paused");
            HBox header = new HBox(10, name, status);
            header.setAlignment(Pos.TOP_LEFT);

            Label address = new Label(site.getFullAddress());
            address.getStyleClass().add("body-small");
            Label hours = new Label(value(site.getHours(), "Hours not posted") + "  ·  " + value(site.getPhone(), "No phone listed"));
            hours.getStyleClass().addAll("muted", "body-small");

            FlowPane accepts = new FlowPane(8, 8);
            for (String kind : site.getAccepts()) {
                Label chip = new Label(kind);
                chip.getStyleClass().add("feature-chip");
                accepts.getChildren().add(chip);
            }

            int units = donations.getSupplies().stream()
                .filter(s -> site.getId().equals(s.getSiteId())).mapToInt(SupplyDonation::getQuantity).sum();
            long tools = donations.getEquipment().stream().filter(e -> site.getId().equals(e.getSiteId())).count();
            Label onHand = new Label("On hand: " + String.format("%,d", units) + " supply units, " + tools + " equipment items");
            onHand.getStyleClass().addAll("body-small");

            VBox card = new VBox(10, header, address, hours, accepts, onHand);
            if (site.getNotes() != null && !site.getNotes().isBlank()) {
                Label notes = new Label(site.getNotes());
                notes.getStyleClass().addAll("muted", "body-small");
                notes.setWrapText(true);
                card.getChildren().add(notes);
            }
            card.getStyleClass().addAll("card", "site-card");
            if (!site.isAcceptingDonations()) card.getStyleClass().add("site-paused");
            card.setPrefWidth(620);
            siteCards.getChildren().add(card);
        }
    }

    // =====================================================================
    // Shared
    // =====================================================================

    private void refreshAll() {
        supplyUnitsStat.setText(String.format("%,d", donations.getTotalSupplyUnits()));
        equipmentStat.setText(String.valueOf(donations.getDeployableEquipmentCount()));
        sitesStat.setText(String.valueOf(donations.getOpenSiteCount()));
        pendingStat.setText(String.valueOf(donations.getPendingDistributionCount()));

        StagingSite chosenSite = dropOffSite.getValue();
        List<StagingSite> openSites = donations.getSites().stream()
            .filter(StagingSite::isAcceptingDonations).collect(Collectors.toList());
        dropOffSite.getItems().setAll(openSites);
        dropOffSite.setValue(openSites.contains(chosenSite) ? chosenSite : null);

        String chosenFilter = inventorySite.getValue();
        inventorySite.getItems().setAll(ALL_SITES);
        donations.getSites().forEach(s -> inventorySite.getItems().add(s.getName()));
        inventorySite.setValue(chosenFilter == null || !inventorySite.getItems().contains(chosenFilter) ? ALL_SITES : chosenFilter);

        refreshNeededList();
        refreshInventory();
        if (canManageInventory) {
            refreshDistribution();
        }
        refreshSiteCards();
    }

    private void saveAndRefresh() {
        if (!donations.save()) {
            equipmentDetail.setText("Changes apply to this session but could not be saved.");
        }
        refreshAll();
    }

    private static <T> void column(TableColumn<T, String> column, Function<T, String> value) {
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue())));
    }

    /** A column that shows its text as a colored status pill. */
    private static <T> void pillColumn(TableColumn<T, String> column, Function<T, String> value) {
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(value.apply(cell.getValue())));
        column.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(null);
                setGraphic(empty || item == null ? null : stockPill(item));
            }
        });
    }

    private static Label stockPill(String status) {
        Label pill = new Label(status);
        pill.getStyleClass().add("stock-pill");
        switch (status) {
            case "In stock": case "Available": case "Delivered": case "Accepting donations":
                pill.getStyleClass().add("stock-ok");
                break;
            case "Low stock": case "In maintenance": case "Pending delivery":
                pill.getStyleClass().add("stock-low");
                break;
            case "Out of stock": case "Paused":
                pill.getStyleClass().add("stock-out");
                break;
            default:
                pill.getStyleClass().add("stock-neutral");
        }
        return pill;
    }

    private String siteName(UUID siteId) {
        StagingSite site = siteId == null ? null : donations.findSite(siteId);
        return site == null ? "Unknown site" : site.getName();
    }

    private static String shortId(UUID id) {
        return id == null ? "—" : "REQ-" + id.toString().substring(0, 8).toUpperCase(Locale.US);
    }

    private static String requesterName(HelpRequest request) {
        User user = request.getUser();
        if (user == null) return "Unknown requester";
        String name = (value(user.getFirstName(), "") + " " + value(user.getLastName(), "")).trim();
        return name.isEmpty() ? "Unknown requester" : name;
    }

    private static String readable(Enum<?> value) {
        if (value == null) return "Unspecified";
        String text = value.name().replace('_', ' ').toLowerCase(Locale.US);
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    private static String value(String text, String fallback) {
        return text == null || text.isBlank() ? fallback : text;
    }

    /** Prefers what the user typed into an editable ComboBox over its selected value. */
    private static String text(String typed, String selected) {
        return typed != null && !typed.isBlank() ? typed.trim() : selected;
    }

    private static void showMessage(Label label, String message, boolean success) {
        label.setText(message);
        label.getStyleClass().removeAll("message-error", "message-success");
        label.getStyleClass().add(success ? "message-success" : "message-error");
        label.setVisible(true);
        label.setManaged(true);
    }

    private static void hideMessage(Label label) {
        label.setVisible(false);
        label.setManaged(false);
    }

    /** Stops a toggle group from ending up with nothing selected. */
    private static void keepOneSelected(ToggleGroup group) {
        group.selectedToggleProperty().addListener((obs, was, now) -> {
            if (now == null && was != null) group.selectToggle(was);
        });
    }

    private static void commitOnFocusLoss(Spinner<Integer> spinner) {
        spinner.focusedProperty().addListener((obs, was, now) -> {
            if (!now) commit(spinner);
        });
    }

    /** Applies whatever is typed in an editable spinner, or restores the last valid value. */
    private static void commit(Spinner<Integer> spinner) {
        String typed = spinner.getEditor().getText();
        try {
            spinner.getValueFactory().setValue(Integer.parseInt(typed.trim()));
        } catch (NumberFormatException | NullPointerException exception) {
            spinner.getEditor().setText(String.valueOf(spinner.getValue()));
        }
    }

    /** One entry in the distribution item picker: either a supply or equipment. */
    private static final class InventoryChoice {
        private final SupplyDonation supply;
        private final EquipmentDonation equipment;
        private final boolean suggested;

        private InventoryChoice(SupplyDonation supply, EquipmentDonation equipment, boolean suggested) {
            this.supply = supply;
            this.equipment = equipment;
            this.suggested = suggested;
        }

        private boolean sameItem(InventoryChoice other) {
            return supply != null ? other.supply == supply : other.equipment == equipment;
        }

        @Override
        public String toString() {
            String prefix = suggested ? "Suggested · " : "";
            return supply != null
                ? prefix + supply.getItemName() + " (" + supply.getQuantity() + " " + supply.getUnit() + ")"
                : prefix + equipment.getDisplayName() + " [equipment]";
        }
    }
}
