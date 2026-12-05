package com.model;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A message in a relief request's conversation.
 */
public class RequestMessage {
    private UUID id;
    private UUID requestID;
    private UUID senderID;
    private String senderName;
    private String text;
    private LocalDateTime createdAt;

    /**
     * Creates a message or restores one from the JSON file.
     */
    public RequestMessage(UUID id, UUID requestID, UUID senderID, String senderName,
            String text, LocalDateTime createdAt) {
        this.id = id;
        this.requestID = requestID;
        this.senderID = senderID;
        this.senderName = senderName;
        this.text = text;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getRequestID() { return requestID; }
    public UUID getSenderID() { return senderID; }
    public String getSenderName() { return senderName; }
    public String getText() { return text; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
