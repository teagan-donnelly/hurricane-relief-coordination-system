package com.model;

import java.time.LocalDate;
import java.util.UUID;

/**
 * A stock of donated material supplies (food, water, clothing, ...) held at a
 * staging site.
 */
public class SupplyDonation {
    /** Categories offered when registering a supply donation. */
    public static final String[] CATEGORIES = {
        "Food", "Water", "Clothing", "Hygiene", "Medical supplies", "Baby supplies",
        "Pet supplies", "Bedding", "Cleaning supplies", "Other"
    };
    /** Common units offered when registering a supply donation. */
    public static final String[] UNITS = {"items", "cases", "boxes", "bags", "gallons", "pallets"};

    private final UUID id;
    private final String itemName;
    private final String category;
    private int quantity;
    private final String unit;
    private final UUID siteId;
    private String donorName;
    private String donorContact;
    private LocalDate receivedDate;
    private LocalDate expirationDate;
    private final int lowStockThreshold;

    /**
     * Creates a supply record.
     * @param id unique id
     * @param itemName what the item is, e.g. "Bottled water (24 pack)"
     * @param category one of {@link #CATEGORIES}
     * @param quantity how many units are in stock
     * @param unit unit of measure, e.g. "cases"
     * @param siteId staging site holding the stock
     * @param donorName most recent donor
     * @param donorContact donor phone or email
     * @param receivedDate date most recently received
     * @param expirationDate expiration date, or null if it does not expire
     * @param lowStockThreshold quantity at or below which stock is "low"
     */
    public SupplyDonation(UUID id, String itemName, String category, int quantity, String unit,
            UUID siteId, String donorName, String donorContact, LocalDate receivedDate,
            LocalDate expirationDate, int lowStockThreshold) {
        if (quantity < 0) throw new IllegalArgumentException("Quantity cannot be negative.");
        this.id = id == null ? UUID.randomUUID() : id;
        this.itemName = itemName;
        this.category = category;
        this.quantity = quantity;
        this.unit = unit;
        this.siteId = siteId;
        this.donorName = donorName;
        this.donorContact = donorContact;
        this.receivedDate = receivedDate;
        this.expirationDate = expirationDate;
        this.lowStockThreshold = Math.max(0, lowStockThreshold);
    }

    /**
     * Adds newly donated units to this stock.
     * @param amount units received
     * @param donor donor name
     * @param contact donor contact
     * @param expires expiration of the new units, or null
     */
    public void receive(int amount, String donor, String contact, LocalDate expires) {
        if (amount <= 0) throw new IllegalArgumentException("Quantity must be at least 1.");
        quantity += amount;
        donorName = donor;
        donorContact = contact;
        receivedDate = LocalDate.now();
        // Keep the soonest expiration so volunteers hand those out first.
        if (expires != null && (expirationDate == null || expires.isBefore(expirationDate))) {
            expirationDate = expires;
        }
    }

    /**
     * Removes units that are being distributed.
     * @param amount units to remove
     */
    public void remove(int amount) {
        if (amount <= 0) throw new IllegalArgumentException("Quantity must be at least 1.");
        if (amount > quantity) {
            throw new IllegalArgumentException("Only " + quantity + " " + unit + " in stock.");
        }
        quantity -= amount;
    }

    /** @return true when stock is at or below the low-stock threshold */
    public boolean isLowStock() {
        return quantity <= lowStockThreshold;
    }

    /** @return "Out of stock", "Low stock" or "In stock" */
    public String getStockStatus() {
        if (quantity == 0) return "Out of stock";
        return isLowStock() ? "Low stock" : "In stock";
    }

    public UUID getId() { return id; }
    public String getItemName() { return itemName; }
    public String getCategory() { return category; }
    public int getQuantity() { return quantity; }
    public String getUnit() { return unit; }
    public UUID getSiteId() { return siteId; }
    public String getDonorName() { return donorName; }
    public String getDonorContact() { return donorContact; }
    public LocalDate getReceivedDate() { return receivedDate; }
    public LocalDate getExpirationDate() { return expirationDate; }
    public int getLowStockThreshold() { return lowStockThreshold; }
}
