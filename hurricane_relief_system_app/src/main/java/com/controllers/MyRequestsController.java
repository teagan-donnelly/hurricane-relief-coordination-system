<<<<<<< HEAD
package com.controllers;

import java.io.IOException;

import com.hurricane_relief_system.App;
import com.model.AssistanceType;
import com.model.HelpRequest;
import com.model.HurricaneReliefApplication;
import com.model.Location;
import com.model.PersonalRequest;
import com.model.RequestManager;
import com.model.RequestStatus;
import com.model.RequestType;
import com.model.User;

import javafx.fxml.FXML;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;

/**
 * Controller for the My Requests screen.
 */
public class MyRequestsController {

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
    private Pane photoPane;

    @FXML
    private ImageView headerPhoto;

    @FXML
    private Region photoTint;

    @FXML
    private Region photoFade;

    @FXML
    private VBox mainContent;

    @FXML
    private Button createButton;

    @FXML
    private VBox activeRequests;

    @FXML
    private VBox requestHistory;

    @FXML
    private Label activeEmpty;

    @FXML
    private Label historyEmpty;

    @FXML
    private GridPane footer;

    @FXML
    private VBox footerText;

    @FXML
    private HBox footerLinks;

    /**
     * Loads the current user's requests and adjusts the screen when resized.
     */
    @FXML
    private void initialize() {
        scroll.viewportBoundsProperty().addListener((observable, oldBounds, newBounds) -> {
            pageContent.setMinHeight(newBounds.getHeight());
            layoutFor(newBounds.getWidth());
        });

        loadRequests();
        layoutFor(1440);
    }

    /**
     * Displays only requests submitted by the signed-in user.
     */
    private void loadRequests() {
        activeRequests.getChildren().clear();
        requestHistory.getChildren().clear();
        activeEmpty.setText("You have no active requests.");
        historyEmpty.setText("You have no previous requests.");

        try {
            User user = HurricaneReliefApplication.getInstance().getCurrentUser();

            if (user == null) {
                accountButton.setText("Log In");
                createButton.setText("Sign In");
                activeEmpty.setText("Sign in to view your relief requests.");
                historyEmpty.setText("Your request history will appear here after you sign in.");
            } else {
                accountButton.setText("My Account");
                createButton.setText("Create New Request");

                for (HelpRequest request : RequestManager.getInstance().getRequests()) {
                    if (request == null || request.getUser() == null
                            || !user.getUserId().equals(request.getUser().getUserId())) {
                        continue;
                    }

                    GridPane row = buildRequestRow(request);
                    RequestStatus status = request.getRequestStatus();

                    if (status == RequestStatus.COMPLETED || status == RequestStatus.CANCELED
                            || status == RequestStatus.DENIED) {
                        requestHistory.getChildren().add(row);
                    } else {
                        activeRequests.getChildren().add(row);
                    }
                }
            }
        } catch (RuntimeException e) {
            activeRequests.getChildren().clear();
            requestHistory.getChildren().clear();
            activeEmpty.setText("Your requests could not be loaded. Select My Requests to try again.");
            historyEmpty.setText("Your request history is currently unavailable.");
            e.printStackTrace();
        }

        setEmptyState(activeEmpty, activeRequests);
        setEmptyState(historyEmpty, requestHistory);
    }

    /**
     * Shows an empty message when a request list has no rows.
     */
    private void setEmptyState(Label message, VBox requests) {
        boolean empty = requests.getChildren().isEmpty();
        message.setVisible(empty);
        message.setManaged(empty);
        requests.setVisible(!empty);
        requests.setManaged(!empty);
    }

    /**
     * Creates a row with the request information, status, and details button.
     */
    private GridPane buildRequestRow(HelpRequest request) {
        Label number = new Label(getRequestNumber(request));
        number.getStyleClass().add("request-id");
        number.setWrapText(true);

        Label type = new Label(getAssistanceName(request.getAssistanceType()));
        type.getStyleClass().add("h3");
        type.setWrapText(true);

        String category = "Personal request";
        if (request.getRequestType() == RequestType.INFRASTRUCTURE) {
            category = "Infrastructure report";
        }
        Label requestType = new Label(category);
        requestType.getStyleClass().addAll("body-small", "muted");

        VBox summary = new VBox(4, number, type, requestType);
        summary.getStyleClass().add("request-summary");
        summary.setMinWidth(0);

        Circle dot = new Circle(4);
        dot.getStyleClass().add("request-dot");
        Label status = new Label(getStatusName(request.getRequestStatus()));
        HBox badge = new HBox(dot, status);
        badge.getStyleClass().addAll("request-badge", getStatusStyle(request.getRequestStatus()));
        badge.setMaxWidth(Region.USE_PREF_SIZE);

        Label description = new Label(getStatusDescription(request.getRequestStatus()));
        description.getStyleClass().add("body");
        description.setWrapText(true);
        VBox progress = new VBox(10, badge, description);
        progress.setMinWidth(0);

        ImageView chevron = new ImageView(new Image(
                App.class.getResource("images/resources/chevron-right@2x.png").toExternalForm()
        ));
        chevron.setFitWidth(20);
        chevron.setFitHeight(20);

        Button details = new Button("View Details", chevron);
        details.setContentDisplay(ContentDisplay.RIGHT);
        details.setGraphicTextGap(12);
        details.setMnemonicParsing(false);
        details.getStyleClass().add("request-details-button");
        details.setAccessibleText("View details for " + getRequestNumber(request));
        details.setOnAction(event -> {
            showRequestDetails(request);
        });

        GridPane row = new GridPane();
        row.getStyleClass().add("request-row");
        row.setMinWidth(0);
        row.add(summary, 0, 0);
        row.add(progress, 1, 0);
        row.add(details, 2, 0);
        return row;
    }

    /**
     * Adjusts the navigation, page margins, and request rows for the window width.
     */
    private void layoutFor(double width) {
        if (width <= 0) {
            return;
        }

        double padding = 120;
        double edgePadding = 64;

        if (width < 1200) {
            padding = 64;
        }
        if (width < 900) {
            padding = 32;
            edgePadding = 32;
        }
        if (width < 600) {
            padding = 24;
            edgePadding = 24;
        }

        setLayoutClass("requests-compact", width < 1100);
        setLayoutClass("requests-stacked", width < 900);
        setLayoutClass("requests-mobile", width < 600);
        mainContent.setPadding(new Insets(48, padding, 80, padding));
        double headerPadding = 32;
        if (width < 600) {
            headerPadding = 24;
        }
        headerText.setPadding(new Insets(headerPadding, padding, headerPadding, padding));
        footer.setPadding(new Insets(28, edgePadding, 28, edgePadding));
        brandName.setVisible(width >= 600);
        brandName.setManaged(width >= 600);

        navBar.getColumnConstraints().clear();
        if (width < 1100) {
            navBar.getColumnConstraints().addAll(
                    new ColumnConstraints(), new ColumnConstraints()
            );
            navBar.getColumnConstraints().get(0).setHgrow(Priority.ALWAYS);
            GridPane.setColumnIndex(navLinks, 0);
            GridPane.setColumnSpan(navLinks, 2);
            GridPane.setRowIndex(navLinks, 1);
            GridPane.setColumnIndex(accountButton, 1);
            navLinks.setSpacing(20);
        } else {
            for (double share : new double[]{32, 36, 32}) {
                ColumnConstraints column = new ColumnConstraints();
                column.setPercentWidth(share);
                navBar.getColumnConstraints().add(column);
            }
            GridPane.setColumnIndex(navLinks, 1);
            GridPane.setColumnSpan(navLinks, 1);
            GridPane.setRowIndex(navLinks, 0);
            GridPane.setColumnIndex(accountButton, 2);
            navLinks.setSpacing(40);
        }

        if (width < 600) {
            navLinks.setSpacing(12);
            GridPane.setColumnIndex(createButton, 0);
            GridPane.setRowIndex(createButton, 1);
            GridPane.setHalignment(createButton, HPos.LEFT);
            GridPane.setColumnIndex(footerLinks, 0);
            GridPane.setRowIndex(footerLinks, 1);
            GridPane.setColumnSpan(footerLinks, 2);
            GridPane.setColumnSpan(footerText, 2);
            footerLinks.setAlignment(Pos.CENTER_LEFT);
        } else {
            GridPane.setColumnIndex(createButton, 1);
            GridPane.setRowIndex(createButton, 0);
            GridPane.setHalignment(createButton, HPos.RIGHT);
            GridPane.setColumnIndex(footerLinks, 1);
            GridPane.setRowIndex(footerLinks, 0);
            GridPane.setColumnSpan(footerLinks, 1);
            GridPane.setColumnSpan(footerText, 1);
            footerLinks.setAlignment(Pos.CENTER_RIGHT);
        }

        layoutPhoto(width);
        layoutRows(activeRequests, width);
        layoutRows(requestHistory, width);
    }

    /**
     * Applies a responsive style only while its window size is active.
     */
    private void setLayoutClass(String style, boolean active) {
        root.getStyleClass().remove(style);
        if (active) {
            root.getStyleClass().add(style);
        }
    }

    /**
     * Fits the header photograph without stretching it.
     */
    private void layoutPhoto(double width) {
        boolean showPhoto = width >= 900;
        photoPane.setVisible(showPhoto);
        photoPane.setManaged(showPhoto);

        if (!showPhoto) {
            return;
        }

        double photoWidth = Math.min(620, width * 0.45);
        Image image = headerPhoto.getImage();
        double cropHeight = image.getWidth() * 180 / photoWidth;
        double cropWidth = image.getWidth();

        if (cropHeight > image.getHeight()) {
            cropHeight = image.getHeight();
            cropWidth = cropHeight * photoWidth / 180;
        }

        headerPhoto.setViewport(new Rectangle2D(
                (image.getWidth() - cropWidth) / 2,
                image.getHeight() - cropHeight,
                cropWidth, cropHeight
        ));
        headerPhoto.setFitWidth(photoWidth);
        headerPhoto.setFitHeight(180);
        photoPane.setMaxWidth(photoWidth);
        photoPane.setPrefWidth(photoWidth);
        photoTint.setPrefWidth(photoWidth);
        photoFade.setPrefWidth(Math.min(240, photoWidth));
    }

    /**
     * Stacks each request's information and controls on smaller windows.
     */
    private void layoutRows(VBox requests, double width) {
        for (Node node : requests.getChildren()) {
            GridPane row = (GridPane) node;
            row.getColumnConstraints().clear();

            if (width < 900) {
                ColumnConstraints column = new ColumnConstraints();
                column.setPercentWidth(100);
                row.getColumnConstraints().add(column);

                for (int i = 0; i < row.getChildren().size(); i++) {
                    GridPane.setColumnIndex(row.getChildren().get(i), 0);
                    GridPane.setRowIndex(row.getChildren().get(i), i);
                }
            } else {
                double summaryWidth = 292;
                if (width < 1200) {
                    summaryWidth = 244;
                }
                ColumnConstraints progress = new ColumnConstraints(0, 100, Double.MAX_VALUE);
                progress.setHgrow(Priority.ALWAYS);
                row.getColumnConstraints().addAll(
                        new ColumnConstraints(summaryWidth), progress, new ColumnConstraints(170)
                );

                for (int i = 0; i < row.getChildren().size(); i++) {
                    GridPane.setColumnIndex(row.getChildren().get(i), i);
                    GridPane.setRowIndex(row.getChildren().get(i), 0);
                }
            }
        }
    }

    /**
     * Uses a short display ID while keeping the full ID in the request details.
     */
    private String getRequestNumber(HelpRequest request) {
        return "REQ-" + request.getRequestID().toString().substring(0, 8).toUpperCase();
    }

    /**
     * Displays assistance types as readable names.
     */
    private String getAssistanceName(AssistanceType type) {
        if (type == null) {
            return "Relief Assistance";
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

    /**
     * Displays the saved status without enum underscores.
     */
    private String getStatusName(RequestStatus status) {
        if (status == null) {
            return "Pending Review";
        }
        switch (status) {
            case PENDING_REVIEW:
                return "Pending Review";
            case APPROVED:
                return "Approved";
            case AWAITING_ASSIGNMENT:
                return "Awaiting Assignment";
            case ASSIGNED:
                return "Assigned";
            case EN_ROUTE:
                return "En Route";
            case ARRIVED:
                return "Arrived";
            case IN_PROGRESS:
                return "In Progress";
            case COMPLETED:
                return "Completed";
            case DENIED:
                return "Denied";
            case CANCELED:
                return "Canceled";
            default:
                return "Pending Review";
        }
    }

    /**
     * Chooses the status badge color used by the design.
     */
    private String getStatusStyle(RequestStatus status) {
        if (status == RequestStatus.COMPLETED) {
            return "status-green";
        }
        if (status == RequestStatus.IN_PROGRESS || status == RequestStatus.EN_ROUTE
                || status == RequestStatus.ARRIVED) {
            return "status-blue";
        }
        if (status == RequestStatus.CANCELED || status == RequestStatus.DENIED) {
            return "status-gray";
        }
        return "status-amber";
    }

    /**
     * Explains the current status without inventing a contact time or arrival estimate.
     */
    private String getStatusDescription(RequestStatus status) {
        if (status == null) {
            return "Your request is waiting to be reviewed.";
        }
        switch (status) {
            case APPROVED:
                return "Your request has been approved.";
            case AWAITING_ASSIGNMENT:
                return "Your request is waiting for an available volunteer.";
            case ASSIGNED:
                return "A volunteer has been assigned to your request.";
            case EN_ROUTE:
                return "Your assigned volunteer is on the way.";
            case ARRIVED:
                return "Your assigned volunteer has arrived.";
            case IN_PROGRESS:
                return "A volunteer is helping with your request.";
            case COMPLETED:
                return "Assistance has been provided.";
            case DENIED:
                return "This request was not approved.";
            case CANCELED:
                return "This request has been canceled.";
            default:
                return "Your request is waiting to be reviewed.";
        }
    }

    /**
     * Opens a read-only summary until the separate request-details screen is added.
     */
    private void showRequestDetails(HelpRequest request) {
        User user = HurricaneReliefApplication.getInstance().getCurrentUser();
        if (user == null || request.getUser() == null
                || !user.getUserId().equals(request.getUser().getUserId())) {
            return;
        }

        String text = "Request ID: " + request.getRequestID()
                + "\nStatus: " + getStatusName(request.getRequestStatus())
                + "\nAssistance: " + getAssistanceName(request.getAssistanceType());

        Location location = request.getLocation();
        if (location != null) {
            text += "\n\nLocation: " + location.getStreetAddress()
                    + ", " + location.getCity() + ", " + location.getState()
                    + " " + location.getZipcode();
        }
        if (request.getComment() != null && !request.getComment().isBlank()) {
            text += "\n\nDescription:\n" + request.getComment();
        }
        if (request instanceof PersonalRequest) {
            PersonalRequest personal = (PersonalRequest) request;
            text += "\n\nPeople needing assistance: " + personal.getHouseholdSize()
                    + "\nPets: " + personal.getPets();
            for (String member : personal.getHouseholdMembers()) {
                text += "\n" + member;
            }
            for (String pet : personal.getPetNames()) {
                text += "\n" + pet;
            }
            if (personal.getMedicalNote() != null && !personal.getMedicalNote().isBlank()) {
                text += "\n\nMedical needs:\n" + personal.getMedicalNote();
            }
            if (personal.getAccessInstructions() != null && !personal.getAccessInstructions().isBlank()) {
                text += "\n\nAccess instructions:\n" + personal.getAccessInstructions();
            }
        }

        TextArea information = new TextArea(text);
        information.setEditable(false);
        information.setWrapText(true);
        information.setPrefRowCount(15);
        information.setAccessibleText("Request information");
        information.getStyleClass().add("request-information");
        information.setMinWidth(0);

        Alert dialog = new Alert(Alert.AlertType.INFORMATION);
        styleDialog(dialog);
        dialog.setTitle("Request Details");
        dialog.setHeaderText(getRequestNumber(request));
        dialog.getDialogPane().setContent(information);
        dialog.showAndWait();
    }

    /**
     * Uses the existing fonts and colors for the account and request dialogs.
     */
    private void styleDialog(Alert dialog) {
        dialog.initOwner(scroll.getScene().getWindow());
        dialog.getDialogPane().getStylesheets().addAll(
                App.class.getResource("resources.css").toExternalForm(),
                App.class.getResource("my_requests.css").toExternalForm()
        );
        dialog.getDialogPane().getStyleClass().add("resources-page");
        dialog.getDialogPane().setPrefWidth(Math.min(620, scroll.getScene().getWidth() - 32));
    }

    /**
     * Reloads the current user's requests when My Requests is selected.
     */
    @FXML
    private void refreshRequests() {
        loadRequests();
        layoutFor(scroll.getViewportBounds().getWidth());
    }

    /**
     * Explains that the request form is not available yet.
     * @throws IOException if the sign-in screen cannot be loaded
     */
    @FXML
    private void createRequest() throws IOException {
        if (HurricaneReliefApplication.getInstance().getCurrentUser() == null) {
            App.setRoot("login");
            return;
        }

        Alert dialog = new Alert(Alert.AlertType.INFORMATION);
        styleDialog(dialog);
        dialog.setTitle("Create a Relief Request");
        dialog.setHeaderText("The request form is not available yet.");
        dialog.setContentText("You can view your existing requests on this page.");
        dialog.showAndWait();
    }

    /**
     * Shows the current account and provides a way to sign out.
     * @throws IOException if the home or sign-in screen cannot be loaded
     */
    @FXML
    private void showAccount() throws IOException {
        HurricaneReliefApplication application = HurricaneReliefApplication.getInstance();
        User user = application.getCurrentUser();
        if (user == null) {
            App.setRoot("login");
            return;
        }

        ButtonType signOut = new ButtonType("Sign Out", ButtonBar.ButtonData.OTHER);
        Alert dialog = new Alert(Alert.AlertType.INFORMATION, user.getEmail(), signOut, ButtonType.CLOSE);
        styleDialog(dialog);
        dialog.setTitle("My Account");
        dialog.setHeaderText(user.getFirstName() + " " + user.getLastName());

        if (dialog.showAndWait().orElse(ButtonType.CLOSE) == signOut) {
            application.logout();
            App.setRoot("home");
        }
    }

    /**
     * Switches to the homepage.
     * @throws IOException if the home screen cannot be loaded
     */
    @FXML
    private void goHome() throws IOException {
        App.setRoot("home");
    }

    /**
     * Switches to the Resources screen.
     * @throws IOException if the resources screen cannot be loaded
     */
    @FXML
    private void goResources() throws IOException {
        App.setRoot("resources");
=======
package com.hurricane_relief_system;

import java.io.IOException;
import java.util.List;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import com.controllers.SharedNavigationController;

public class MyRequestsController {
    @FXML private VBox activeRequests, requestHistory;
    @FXML private SharedNavigationController navigationController;
    private RequestScreens screens;

    public void configure(RequestScreens screens, List<RequestViewData> requests) {
        this.screens = screens;
        navigationController.setActivePage("my-requests");
        activeRequests.getChildren().clear();
        requestHistory.getChildren().clear();
        for (RequestViewData request : requests) {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("request-card.fxml"));
            try {
                Node row = loader.load();
                RequestCardController card = loader.getController();
                card.configure(request, () -> screens.showDetails(request));
                (request.status().isHistory() ? requestHistory : activeRequests).getChildren().add(row);
            } catch (IOException ex) {
                throw new IllegalStateException("Could not load request card", ex);
            }
        }
        if (activeRequests.getChildren().isEmpty()) activeRequests.getChildren().add(new Label("You have no active requests."));
        if (requestHistory.getChildren().isEmpty()) requestHistory.getChildren().add(new Label("No previous requests."));
    }
    @FXML private void createRequest() { screens.navigate("request-help"); }
    @FXML private void navigate(ActionEvent event) {
        screens.navigate(String.valueOf(((Node) event.getSource()).getUserData()));
>>>>>>> Aden-workspace
    }
}
