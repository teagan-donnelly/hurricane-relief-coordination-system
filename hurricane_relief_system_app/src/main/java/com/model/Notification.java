package com.model;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * An in-app alert saved for one user.
 */
public class Notification {
    private UUID id;
    private UUID recipientID;
    private UUID requestID;
    private String title;
    private String message;
    private String eventKey;
    private LocalDateTime createdAt;
    private boolean read;

    /**
     * Creates an alert or restores one from the JSON file.
     */
    public Notification(UUID id, UUID recipientID, UUID requestID, String title,
            String message, String eventKey, LocalDateTime createdAt, boolean read) {
        this.id = id;
        this.recipientID = recipientID;
        this.requestID = requestID;
        this.title = title;
        this.message = message;
        this.eventKey = eventKey;
        this.createdAt = createdAt;
        this.read = read;
    }

    public UUID getId() { return id; }
    public UUID getRecipientID() { return recipientID; }
    public UUID getRequestID() { return requestID; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public String getEventKey() { return eventKey; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }
}
