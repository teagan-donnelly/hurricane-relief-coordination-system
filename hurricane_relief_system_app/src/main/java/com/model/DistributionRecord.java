package com.model;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Records donated supplies or equipment going out to an aid requester, so
 * deliveries can be tracked and verified.
 */
public class DistributionRecord {
    /** Delivery progress. */
    public enum Status {
        PENDING("Pending delivery"), DELIVERED("Delivered");
        private final String label;
        Status(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    private final UUID id;
    private final UUID requestId;
    private final String recipientName;
    private final UUID itemId;
    private final String itemName;
    private final int quantity;
    private final UUID siteId;
    private final LocalDateTime createdAt;
    private Status status;
    private LocalDateTime deliveredAt;
    private final String notes;
    private final boolean equipment;

    /**
     * Creates a distribution record.
     * @param id unique id
     * @param requestId help request receiving the items
     * @param recipientName requester's name at the time of distribution
     * @param itemId supply or equipment id
     * @param itemName item name at the time of distribution
     * @param quantity units sent (1 for equipment)
     * @param siteId staging site the items left from
     * @param createdAt when the distribution was recorded
     * @param status delivery status
     * @param deliveredAt when it was delivered, or null
     * @param notes delivery notes
     * @param equipment true if the item is equipment rather than supplies
     */
    public DistributionRecord(UUID id, UUID requestId, String recipientName, UUID itemId,
            String itemName, int quantity, UUID siteId, LocalDateTime createdAt, Status status,
            LocalDateTime deliveredAt, String notes, boolean equipment) {
        this.id = id == null ? UUID.randomUUID() : id;
        this.requestId = requestId;
        this.recipientName = recipientName;
        this.itemId = itemId;
        this.itemName = itemName;
        this.quantity = quantity;
        this.siteId = siteId;
        this.createdAt = createdAt == null ? LocalDateTime.now() : createdAt;
        this.status = status == null ? Status.PENDING : status;
        this.deliveredAt = deliveredAt;
        this.notes = notes;
        this.equipment = equipment;
    }

    /** Marks the items as received by the requester. */
    public void markDelivered() {
        status = Status.DELIVERED;
        deliveredAt = LocalDateTime.now();
    }

    public UUID getId() { return id; }
    public UUID getRequestId() { return requestId; }
    public String getRecipientName() { return recipientName; }
    public UUID getItemId() { return itemId; }
    public String getItemName() { return itemName; }
    public int getQuantity() { return quantity; }
    public UUID getSiteId() { return siteId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public Status getStatus() { return status; }
    public LocalDateTime getDeliveredAt() { return deliveredAt; }
    public String getNotes() { return notes; }
    public boolean isEquipment() { return equipment; }
}
