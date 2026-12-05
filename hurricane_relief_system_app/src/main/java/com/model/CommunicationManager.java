package com.model;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.UUID;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;

/**
 * Saves in-app notifications and conversations between request participants.
 * Messages and their alerts are written together so a failed save can be retried.
 */
public class CommunicationManager {
    private static CommunicationManager instance;
    private ArrayList<Notification> notifications = new ArrayList<Notification>();
    private ArrayList<RequestMessage> messages = new ArrayList<RequestMessage>();
    private Path file;
    private boolean loadFailed;

    /**
     * Loads the working file. Tests can use a temporary file instead.
     * @param file JSON file containing messages and notifications
     */
    public CommunicationManager(Path file) {
        this.file = file;
        load();
    }

    /**
     * Gets the shared manager for the running application.
     */
    public static CommunicationManager getInstance() {
        if (instance == null) {
            Path file = Path.of("hurricane_relief_system_app/src/main/resources/"
                    + "com/hurricane_relief_system/json/communications.json");
            if (AppConstants.isJUnitTest()) {
                file = Path.of("target/test-communications.json");
            }
            instance = new CommunicationManager(file);
        }
        return instance;
    }

    /**
     * Checks whether the user belongs to the request's conversation.
     */
    public boolean canViewRequest(User user, HelpRequest request) {
        if (user == null || user.getUserId() == null || request == null) {
            return false;
        }
        if (user instanceof Coordinator) {
            return true;
        }
        if (request.getUser() != null
                && user.getUserId().equals(request.getUser().getUserId())) {
            return true;
        }
        return user instanceof Volunteer
                && user.getUserId().equals(request.getAssignedVolunteerID());
    }

    /**
     * Gets only this user's alerts, with the newest first.
     */
    public ArrayList<Notification> getNotifications(User user) {
        ArrayList<Notification> result = new ArrayList<Notification>();
        if (user != null) {
            for (int i = notifications.size() - 1; i >= 0; i--) {
                Notification notification = notifications.get(i);
                if (notification.getRecipientID().equals(user.getUserId())) {
                    result.add(notification);
                }
            }
        }
        return result;
    }

    /**
     * Counts the signed-in user's unread alerts.
     */
    public int getUnreadCount(User user) {
        int count = 0;
        for (Notification notification : getNotifications(user)) {
            if (!notification.isRead()) {
                count++;
            }
        }
        return count;
    }

    /**
     * Marks one of the user's own alerts as read.
     */
    public boolean markRead(User user, Notification notification) {
        if (user == null || notification == null || !notifications.contains(notification)
                || !user.getUserId().equals(notification.getRecipientID())) {
            throw new IllegalArgumentException("This notification belongs to another user.");
        }
        boolean wasRead = notification.isRead();
        notification.setRead(true);
        if (!save()) {
            notification.setRead(wasRead);
            return false;
        }
        return true;
    }

    /**
     * Reads the request conversation after checking the user's permission.
     */
    public ArrayList<RequestMessage> getMessages(User user, HelpRequest request) {
        requireParticipant(user, request);
        ArrayList<RequestMessage> result = new ArrayList<RequestMessage>();
        for (RequestMessage message : messages) {
            if (request.getRequestID().equals(message.getRequestID())) {
                result.add(message);
            }
        }
        return result;
    }

    /**
     * Saves a message and notifies the other participants and coordinators.
     */
    public boolean sendMessage(User sender, HelpRequest request, String text) {
        requireParticipant(sender, request);
        text = checkedText(text);
        RequestMessage message = new RequestMessage(UUID.randomUUID(), request.getRequestID(),
                sender.getUserId(), sender.getFirstName() + " " + sender.getLastName(),
                text, LocalDateTime.now());
        int originalCount = notifications.size();
        messages.add(message);
        addRequestAlerts(request, sender, "New request message", message.getSenderName()
                + ": " + text, "message:" + message.getId());
        if (!save()) {
            messages.remove(message);
            removeNewAlerts(originalCount);
            return false;
        }
        return true;
    }

    /**
     * Notifies request participants when an assignment or request changes.
     */
    public boolean notifyRequest(HelpRequest request, String title, String text) {
        int originalCount = notifications.size();
        addRequestAlerts(request, null, title, text, UUID.randomUUID().toString());
        if (!save()) {
            removeNewAlerts(originalCount);
            return false;
        }
        return true;
    }

    /**
     * Sends a volunteer's safety report or request for help to the conversation.
     */
    public boolean requestHelp(User sender, HelpRequest request, String text) {
        if (!(sender instanceof Volunteer) || !canViewRequest(sender, request)
                || !sender.getUserId().equals(request.getAssignedVolunteerID())) {
            throw new IllegalStateException("Only the assigned volunteer can request help here.");
        }
        return sendMessage(sender, request, "SAFETY / ADDITIONAL HELP: " + checkedText(text));
    }

    /**
     * Saves safety alerts for the supplied users. It does not send email or SMS.
     */
    public boolean notifyUsers(ArrayList<User> users, String title, String text) {
        text = checkedText(text);
        int originalCount = notifications.size();
        String key = UUID.randomUUID().toString();
        for (User user : users) {
            addAlert(user, null, title, text, key);
        }
        if (!save()) {
            removeNewAlerts(originalCount);
            return false;
        }
        return true;
    }

    /**
     * Adds one nearby-request alert per request, including after an app restart.
     */
    public boolean notifyNearbyRequests(Volunteer volunteer) {
        int originalCount = notifications.size();
        VolunteerManager manager = VolunteerManager.getInstance();
        if (volunteer.isAvailability() && volunteer.isVerified()
                && manager.getCurrentAssignment(volunteer) == null) {
            for (HelpRequest request : manager.getRecommendedRequests(volunteer)) {
                addAlert(volunteer, request.getRequestID(), "Nearby request available",
                        manager.getMatchReason(volunteer, request), "open:" + request.getRequestID());
            }
        }
        if (originalCount == notifications.size()) {
            return !loadFailed;
        }
        if (!save()) {
            removeNewAlerts(originalCount);
            return false;
        }
        return true;
    }

    /**
     * Reports unreadable storage instead of replacing it with an empty inbox.
     */
    public boolean hasLoadError() {
        return loadFailed;
    }

    private void requireParticipant(User user, HelpRequest request) {
        if (!canViewRequest(user, request)) {
            throw new IllegalStateException("You do not have permission to read this conversation.");
        }
    }

    private String checkedText(String text) {
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("Enter a message before sending.");
        }
        if (text.trim().length() > 2000) {
            throw new IllegalArgumentException("Keep the message to 2,000 characters or fewer.");
        }
        return text.trim();
    }

    private void addRequestAlerts(HelpRequest request, User sender, String title, String text, String key) {
        ArrayList<User> recipients = new ArrayList<User>();
        recipients.addAll(DataLoader.getCoordinators());
        if (request.getUser() != null) {
            recipients.add(request.getUser());
        }
        for (Volunteer volunteer : VolunteerManager.getInstance().getVolunteers()) {
            if (volunteer.getUserId().equals(request.getAssignedVolunteerID())) {
                recipients.add(volunteer);
            }
        }
        for (User recipient : recipients) {
            if (sender == null || !recipient.getUserId().equals(sender.getUserId())) {
                addAlert(recipient, request.getRequestID(), title, text, key);
            }
        }
    }

    private void addAlert(User recipient, UUID requestID, String title, String text, String key) {
        if (recipient == null || recipient instanceof GuestUser || recipient.getUserId() == null) {
            return;
        }
        for (Notification notification : notifications) {
            if (recipient.getUserId().equals(notification.getRecipientID())
                    && key.equals(notification.getEventKey())) {
                return;
            }
        }
        notifications.add(new Notification(UUID.randomUUID(), recipient.getUserId(), requestID,
                title, text, key, LocalDateTime.now(), false));
    }

    private void removeNewAlerts(int originalCount) {
        while (notifications.size() > originalCount) {
            notifications.remove(notifications.size() - 1);
        }
    }

    /**
     * Replaces the file only after the complete JSON document has been written.
     */
    @SuppressWarnings("unchecked")
    private boolean save() {
        if (loadFailed) {
            return false;
        }
        Path temporary = null;
        try {
            JSONObject root = new JSONObject();
            JSONArray savedNotifications = new JSONArray();
            JSONArray savedMessages = new JSONArray();
            for (Notification notification : notifications) {
                JSONObject saved = new JSONObject();
                saved.put("id", notification.getId().toString());
                saved.put("recipientID", notification.getRecipientID().toString());
                saved.put("requestID", idText(notification.getRequestID()));
                saved.put("title", notification.getTitle());
                saved.put("message", notification.getMessage());
                saved.put("eventKey", notification.getEventKey());
                saved.put("createdAt", notification.getCreatedAt().toString());
                saved.put("read", notification.isRead());
                savedNotifications.add(saved);
            }
            for (RequestMessage message : messages) {
                JSONObject saved = new JSONObject();
                saved.put("id", message.getId().toString());
                saved.put("requestID", message.getRequestID().toString());
                saved.put("senderID", message.getSenderID().toString());
                saved.put("senderName", message.getSenderName());
                saved.put("text", message.getText());
                saved.put("createdAt", message.getCreatedAt().toString());
                savedMessages.add(saved);
            }
            root.put("notifications", savedNotifications);
            root.put("messages", savedMessages);
            Path parent = file.toAbsolutePath().getParent();
            Files.createDirectories(parent);
            temporary = Files.createTempFile(parent, "communications-", ".tmp");
            Files.writeString(temporary, root.toJSONString(), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, file.toAbsolutePath(), StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
                Files.move(temporary, file.toAbsolutePath(), StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException exception) {
            System.out.println("Could not save communications: " + exception.getMessage());
            return false;
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException exception) {
                    System.out.println("Could not remove the temporary communications file.");
                }
            }
        }
    }

    private String idText(UUID id) {
        if (id == null) {
            return null;
        }
        return id.toString();
    }

    private UUID readID(JSONObject saved, String field) {
        String value = (String) saved.get(field);
        if (value == null) {
            return null;
        }
        return UUID.fromString(value);
    }

    private void load() {
        if (!Files.exists(file)) {
            return;
        }
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JSONObject root = (JSONObject) new JSONParser().parse(reader);
            ArrayList<Notification> loadedNotifications = new ArrayList<Notification>();
            ArrayList<RequestMessage> loadedMessages = new ArrayList<RequestMessage>();
            for (Object item : (JSONArray) root.get("notifications")) {
                JSONObject saved = (JSONObject) item;
                loadedNotifications.add(new Notification(readID(saved, "id"), readID(saved, "recipientID"),
                        readID(saved, "requestID"), (String) saved.get("title"), (String) saved.get("message"),
                        (String) saved.get("eventKey"), LocalDateTime.parse((String) saved.get("createdAt")),
                        Boolean.TRUE.equals(saved.get("read"))));
            }
            for (Object item : (JSONArray) root.get("messages")) {
                JSONObject saved = (JSONObject) item;
                loadedMessages.add(new RequestMessage(readID(saved, "id"), readID(saved, "requestID"),
                        readID(saved, "senderID"), (String) saved.get("senderName"), (String) saved.get("text"),
                        LocalDateTime.parse((String) saved.get("createdAt"))));
            }
            notifications = loadedNotifications;
            messages = loadedMessages;
        } catch (Exception exception) {
            loadFailed = true;
            System.out.println("Could not load communications: " + exception.getMessage());
        }
    }
}
