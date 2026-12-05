package com.controllers;

import com.hurricane_relief_system.App;
import com.model.CommunicationManager;
import com.model.Coordinator;
import com.model.DataLoader;
import com.model.HelpRequest;
import com.model.HurricaneReliefApplication;
import com.model.Notification;
import com.model.RequestManager;
import com.model.RequestMessage;
import com.model.User;
import com.model.Volunteer;
import java.time.format.DateTimeFormatter;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.geometry.Pos;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/**
 * Shows saved alerts and conversations for the signed-in user.
 */
public class NotificationsController {
    @FXML
    private SharedNavigationController navigationController;
    @FXML
    private Label feedback;
    @FXML
    private ScrollPane pageScroll;
    @FXML
    private Label participantNote;
    @FXML
    private VBox notifications;
    @FXML
    private VBox messageHistory;
    @FXML
    private VBox safetyPanel;
    @FXML
    private ComboBox<HelpRequest> requestChoice;
    @FXML
    private TextArea messageText;
    @FXML
    private TextArea safetyText;
    @FXML
    private Button sendButton;
    @FXML
    private TabPane inboxTabs;
    @FXML
    private Tab messagesTab;
    @FXML
    private Tab notificationsTab;

    private CommunicationManager manager = CommunicationManager.getInstance();
    private User user;
    private DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern("MMM d, uuuu h:mm a");

    /**
     * Loads only conversations that this account is allowed to read.
     */
    @FXML
    private void initialize() {
        user = HurricaneReliefApplication.getInstance().getCurrentUser();
        navigationController.setActivePage("notifications");
        feedback.managedProperty().bind(feedback.textProperty().isNotEmpty());
        feedback.visibleProperty().bind(feedback.managedProperty());
        requestChoice.setConverter(new StringConverter<HelpRequest>() {
            @Override
            public String toString(HelpRequest request) {
                if (request == null) {
                    return "Choose a request";
                }
                RequestViewData data = RequestViewData.from(request);
                return data.id() + " - " + data.assistanceType();
            }
            @Override
            public HelpRequest fromString(String text) {
                return null;
            }
        });
        requestChoice.valueProperty().addListener((observable, oldValue, newValue) -> showConversation());
        for (HelpRequest request : RequestManager.getInstance().getRequests()) {
            if (manager.canViewRequest(user, request)) {
                requestChoice.getItems().add(request);
            }
        }
        safetyPanel.setVisible(user instanceof Coordinator);
        safetyPanel.setManaged(safetyPanel.isVisible());
        refresh();
    }

    /**
     * Opens a specific request conversation when reached from its details.
     */
    public void configure(HelpRequest request) {
        if (request != null && manager.canViewRequest(user, request)) {
            requestChoice.setValue(request);
            inboxTabs.getSelectionModel().select(messagesTab);
        }
    }

    /**
     * Refreshes alerts and messages without clearing unsent text.
     */
    @FXML
    private void refresh() {
        notifications.getChildren().clear();
        for (Notification notification : manager.getNotifications(user)) {
            addNotification(notification);
        }
        if (notifications.getChildren().isEmpty()) {
            notifications.getChildren().add(empty("No notifications yet. Assignment updates and safety alerts appear here."));
        }
        int unread = manager.getUnreadCount(user);
        notificationsTab.setText(unread == 0 ? "Notifications" : "Notifications (" + unread + " unread)");
        if (manager.hasLoadError()) {
            showFeedback("The communications file could not be read. Its contents were preserved. "
                    + "Restore the file and restart the app before sending messages.");
        }
        showConversation();
        navigationController.refreshInbox();
    }

    private void addNotification(Notification notification) {
        Label title = wrapped(notification.getTitle());
        title.getStyleClass().add("work-title");
        Label date = new Label(notification.getCreatedAt().format(dateFormat));
        date.getStyleClass().add("work-meta");
        Label state = new Label(notification.isRead() ? "Read" : "Unread");
        state.getStyleClass().addAll("work-badge", notification.isRead() ? "work-badge-gray" : "work-badge-blue");
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        HBox header = new HBox(12, title, space, state);
        header.setAlignment(Pos.CENTER_LEFT);
        FlowPane actions = new FlowPane(12, 10);
        if (!notification.isRead()) {
            Button markRead = new Button("Mark Read");
            markRead.getStyleClass().add("work-outline");
            markRead.setOnAction(event -> {
                if (!manager.markRead(user, notification)) {
                    showFeedback("The read status could not be saved. Please try again.");
                }
                refresh();
            });
            actions.getChildren().add(markRead);
        }
        HelpRequest request = findRequest(notification);
        if (request != null) {
            Button open = new Button("Open Request");
            if (manager.canViewRequest(user, request)) {
                open.setText("Open Conversation");
            } else {
                open.setText("View Available Request");
            }
            open.getStyleClass().add("work-outline");
            open.setOnAction(event -> {
                if (!manager.markRead(user, notification)) {
                    showFeedback("The notification could not be marked read.");
                    return;
                }
                if (manager.canViewRequest(user, request)) {
                    requestChoice.setValue(request);
                    inboxTabs.getSelectionModel().select(messagesTab);
                    refresh();
                } else if (user instanceof Volunteer) {
                    App.showVolunteerAssignment(request);
                }
            });
            actions.getChildren().add(open);
        }
        VBox row = new VBox(10, header, date, wrapped(notification.getMessage()));
        if (!actions.getChildren().isEmpty()) {
            row.getChildren().add(actions);
        }
        row.getStyleClass().add("work-card");
        if (!notification.isRead()) {
            row.getStyleClass().add("work-card-unread");
        }
        notifications.getChildren().add(row);
    }

    private HelpRequest findRequest(Notification notification) {
        for (HelpRequest request : RequestManager.getInstance().getRequests()) {
            if (request.getRequestID().equals(notification.getRequestID())) {
                return request;
            }
        }
        return null;
    }

    private void showConversation() {
        messageHistory.getChildren().clear();
        HelpRequest request = requestChoice.getValue();
        boolean allowed = manager.canViewRequest(user, request);
        sendButton.setDisable(!allowed || manager.hasLoadError());
        messageText.setDisable(!allowed || manager.hasLoadError());
        if (!allowed) {
            participantNote.setText("Choose one of your requests. Conversations are shared with its requester, "
                    + "assigned volunteer, and coordinators.");
            return;
        }
        participantNote.setText("Request " + RequestViewData.from(request).id()
                + " | Shared with the requester, assigned volunteer, and coordinators. "
                + "In a life-threatening emergency, call 911.");
        for (RequestMessage message : manager.getMessages(user, request)) {
            boolean mine = user.getUserId().equals(message.getSenderID());
            Label sender = wrapped(mine ? "You" : message.getSenderName());
            sender.getStyleClass().add("label-text");
            Label date = new Label(message.getCreatedAt().format(dateFormat));
            date.getStyleClass().add("work-meta");
            VBox row = new VBox(6, sender, date, wrapped(message.getText()));
            row.getStyleClass().add("work-card");
            if (mine) {
                row.getStyleClass().add("work-message-own");
            }
            messageHistory.getChildren().add(row);
        }
        if (messageHistory.getChildren().isEmpty()) {
            messageHistory.getChildren().add(empty("No messages yet. Add pickup instructions, an update, or a question."));
        }
    }

    /**
     * Saves the message before clearing the text field.
     */
    @FXML
    private void sendMessage() {
        try {
            if (!manager.sendMessage(user, requestChoice.getValue(), messageText.getText())) {
                showFeedback("The message was not saved. Your text is still here so you can retry.");
                return;
            }
            messageText.clear();
            showFeedback("Message saved. The other participants were notified in the app.");
            refresh();
        } catch (IllegalStateException | IllegalArgumentException exception) {
            showFeedback(exception.getMessage());
        }
    }

    /**
     * Allows coordinators to send an in-app safety advisory to registered users.
     */
    @FXML
    private void sendSafetyAlert() {
        if (!(user instanceof Coordinator)) {
            showFeedback("Only coordinators can broadcast a safety alert.");
            return;
        }
        try {
            if (!manager.notifyUsers(DataLoader.getAllUsers(), "Safety alert", safetyText.getText())) {
                showFeedback("The safety alert was not saved. Please try again.");
                return;
            }
            safetyText.clear();
            showFeedback("Safety alert saved to registered users' in-app inboxes.");
            refresh();
        } catch (IllegalArgumentException exception) {
            showFeedback(exception.getMessage());
        }
    }

    /** Brings save confirmations and retry instructions into view. */
    private void showFeedback(String message) {
        feedback.setText(message);
        pageScroll.setVvalue(0);
        feedback.requestFocus();
    }

    /** Makes the gray "nothing here yet" box used when a list is empty. */
    private Label empty(String text) {
        Label label = wrapped(text);
        label.getStyleClass().add("work-empty");
        return label;
    }

    private Label wrapped(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setMaxWidth(Double.MAX_VALUE);
        return label;
    }
}
