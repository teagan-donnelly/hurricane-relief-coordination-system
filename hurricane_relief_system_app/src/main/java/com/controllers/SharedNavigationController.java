package com.controllers;

import com.hurricane_relief_system.App;
import com.model.CommunicationManager;
import com.model.HurricaneReliefApplication;
import java.io.IOException;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;

/** Shared site navigation bar used by each screen. */
public class SharedNavigationController {
    @FXML private GridPane navBar;
    @FXML private HBox brand;
    @FXML private HBox navLinks;
    @FXML private ImageView brandLogo;
    @FXML private Label brandTitle;
    @FXML private Label brandSubtitle;
    @FXML private Button accountButton;
    @FXML private Button requestsButton;
    @FXML private Button inboxButton;

    @FXML
    private void initialize() {
        App.configureAccountButton(accountButton);
        configureRequestsButton();
        refreshInbox();
        navBar.widthProperty().addListener((observable, oldWidth, width) -> layoutFor(width.doubleValue()));
        layoutFor(1440);
    }

    /**
     * Updates the unread count whenever an alert or message changes.
     */
    public void refreshInbox() {
        com.model.User user = HurricaneReliefApplication.getInstance().getCurrentUser();
        boolean signedIn = user != null;
        inboxButton.setVisible(signedIn);
        inboxButton.setManaged(signedIn);
        if (signedIn) {
            int unread = CommunicationManager.getInstance().getUnreadCount(user);
            inboxButton.setText("Inbox (" + unread + ")");
            inboxButton.setAccessibleText("Inbox, " + unread + " unread notifications");
        } else {
            inboxButton.setText("Inbox");
            inboxButton.setAccessibleText("Inbox");
        }
        if (navBar.getWidth() > 0) layoutFor(navBar.getWidth());
    }

    /** Retains the volunteer route while adding the coordinator workspace. */
    private void configureRequestsButton() {
        com.model.User user = HurricaneReliefApplication.getInstance().getCurrentUser();
        if (user instanceof com.model.Coordinator) {
            requestsButton.setText("Dashboard");
            requestsButton.setUserData("coordinator-dashboard");
        } else {
            requestsButton.setText(user instanceof com.model.Volunteer ? "Dashboard" : "My Requests");
            // App.showMyRequests already redirects volunteers to their dashboard.
            requestsButton.setUserData("my-requests");
        }
    }

    public void setActivePage(String page) {
        boolean showPageLinks = !"login".equals(page) && !"signup".equals(page);
        navLinks.setVisible(showPageLinks);
        navLinks.setManaged(showPageLinks);

        for (Node node : navLinks.getChildren()) {
            node.getStyleClass().remove("nav-link-active");
            if (page.equals(node.getUserData())) {
                node.getStyleClass().add("nav-link-active");
            }
        }
    }

    private void layoutFor(double width) {
        if (width <= 0) return;

        boolean compact = width < (inboxButton.isManaged() ? 1280 : 1100);
        if (compact) {
            navBar.setPadding(new Insets(16, 24, 0, 24));
            navBar.setVgap(12);
            navBar.setPrefHeight(112);
            GridPane.setColumnIndex(brand, 0);
            GridPane.setRowIndex(brand, 0);
            GridPane.setColumnIndex(navLinks, 0);
            GridPane.setColumnSpan(navLinks, 2);
            GridPane.setRowIndex(navLinks, 1);
            GridPane.setColumnIndex(accountButton, 1);
            GridPane.setRowIndex(accountButton, 0);
            brandLogo.setFitWidth(38);
            brandLogo.setFitHeight(28);
            brandTitle.setStyle("-fx-font-size: 14px;");
            brandSubtitle.setStyle("-fx-font-size: 10px;");
        } else {
            navBar.setPadding(new Insets(0, 64, 0, 64));
            navBar.setVgap(0);
            navBar.setPrefHeight(80);
            GridPane.setColumnIndex(brand, 0);
            GridPane.setRowIndex(brand, 0);
            GridPane.setColumnIndex(navLinks, 1);
            GridPane.setColumnSpan(navLinks, 1);
            GridPane.setRowIndex(navLinks, 0);
            GridPane.setColumnIndex(accountButton, 2);
            GridPane.setRowIndex(accountButton, 0);
            brandLogo.setFitWidth(48);
            brandLogo.setFitHeight(34);
            brandTitle.setStyle("-fx-font-size: 18px;");
            brandSubtitle.setStyle("-fx-font-size: 12px;");
        }

        navBar.setMinHeight(Region.USE_PREF_SIZE);
        navBar.setMaxHeight(Region.USE_PREF_SIZE);
        navBar.getColumnConstraints().clear();
        double[] widths = compact ? new double[] {68, 32}
                : inboxButton.isManaged() ? new double[] {26, 54, 20} : new double[] {32, 36, 32};
        for (double columnWidth : widths) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(columnWidth);
            navBar.getColumnConstraints().add(column);
        }

        double spacing = compact ? 14 : inboxButton.isManaged() ? 24 : 32;
        String buttonStyle = compact ? "-fx-min-height: 44px; -fx-pref-height: 44px; -fx-font-size: 14px;" : "";
        if (width < 420) {
            spacing = 10;
            buttonStyle += " -fx-font-size: 12px;";
        }
        navLinks.setSpacing(spacing);
        for (Node node : navLinks.getChildren()) {
            node.setStyle(buttonStyle);
        }

        double accountWidth = compact && !accountButton.getStyleClass().contains("account-button-signed-in")
                ? 94 : 148;
        accountButton.setMinWidth(accountWidth);
        accountButton.setPrefWidth(accountWidth);
        accountButton.setStyle(compact
                ? "-fx-min-width: " + accountWidth + "px; -fx-pref-width: " + accountWidth
                        + "px; -fx-padding: 10px; -fx-font-size: 12px;"
                : "");
    }

    @FXML
    private void navigate(ActionEvent event) {
        String destination = String.valueOf(((Node) event.getSource()).getUserData());
        try {
            switch (destination) {
                case "coordinator-dashboard":
                    CoordinatorNavigation.show(navBar.getScene());
                    break;
                case "home":
                    App.setRoot("home");
                    break;
                case "request-help":
                    App.setRoot("relief-request");
                    break;
                case "my-requests":
                    App.showMyRequests();
                    break;
                case "notifications":
                    App.showNotifications(null);
                    break;
                case "resources":
                    App.showResources();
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
                    Alert information = new Alert(Alert.AlertType.INFORMATION);
                    information.setHeaderText(destination.replace('-', ' '));
                    information.setContentText("This information will be available soon.");
                    information.showAndWait();
                    break;
            }
        } catch (IOException exception) {
            Alert error = new Alert(Alert.AlertType.ERROR,
                    "Could not open " + destination.replace('-', ' ') + ".\n" + exception.getMessage());
            error.setHeaderText("Navigation error");
            error.showAndWait();
        }
    }
}
