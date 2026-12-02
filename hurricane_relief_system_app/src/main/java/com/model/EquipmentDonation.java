package com.model;

import java.time.LocalDate;
import java.util.UUID;

/**
 * A piece of donated or loaned equipment (chainsaw, generator, pump, ...),
 * including its condition and fuel requirements.
 */
public class EquipmentDonation {
    /** Equipment types offered when registering equipment. */
    public static final String[] TYPES = {
        "Chainsaw", "Generator", "Water pump", "Pressure washer", "Tarp / roofing kit",
        "Ladder", "Boat", "Dehumidifier", "Other"
    };
    /** Fuel types offered when registering equipment. */
    public static final String[] FUEL_TYPES = {"Gasoline", "Diesel", "Propane", "Electric", "Battery", "None"};

    /** Whether the equipment was given outright or must be returned. */
    public enum Ownership {
        DONATED("Donated"), LOANED("Loaned");
        private final String label;
        Ownership(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    /** Operational condition of the equipment. */
    public enum Condition {
        READY("Ready to use"), NEEDS_MAINTENANCE("Needs maintenance"), OUT_OF_SERVICE("Out of service");
        private final String label;
        Condition(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    /** Where the equipment is right now. */
    public enum Status {
        AVAILABLE("Available"), DEPLOYED("Deployed"), MAINTENANCE("In maintenance");
        private final String label;
        Status(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    private final UUID id;
    private final String equipmentType;
    private final String description;
    private final Ownership ownership;
    private final String ownerName;
    private final String ownerContact;
    private final LocalDate returnBy;
    private Condition condition;
    private final String fuelType;
    private final double fuelGallonsPerDay;
    private String maintenanceNotes;
    private final UUID siteId;
    private Status status;
    private UUID assignedRequestId;

    /**
     * Creates an equipment record.
     * @param id unique id
     * @param equipmentType one of {@link #TYPES}
     * @param description make/model or other details
     * @param ownership donated or loaned
     * @param ownerName donor or lender name
     * @param ownerContact donor or lender phone/email
     * @param returnBy date a loaned item must be returned, or null
     * @param condition operational condition
     * @param fuelType one of {@link #FUEL_TYPES}
     * @param fuelGallonsPerDay estimated fuel use per day of operation
     * @param maintenanceNotes maintenance needs
     * @param siteId staging site holding the equipment
     * @param status current status
     * @param assignedRequestId help request the equipment is deployed to, or null
     */
    public EquipmentDonation(UUID id, String equipmentType, String description, Ownership ownership,
            String ownerName, String ownerContact, LocalDate returnBy, Condition condition,
            String fuelType, double fuelGallonsPerDay, String maintenanceNotes, UUID siteId,
            Status status, UUID assignedRequestId) {
        this.id = id == null ? UUID.randomUUID() : id;
        this.equipmentType = equipmentType;
        this.description = description;
        this.ownership = ownership == null ? Ownership.DONATED : ownership;
        this.ownerName = ownerName;
        this.ownerContact = ownerContact;
        this.returnBy = returnBy;
        this.condition = condition == null ? Condition.READY : condition;
        this.fuelType = fuelType;
        this.fuelGallonsPerDay = Math.max(0, fuelGallonsPerDay);
        this.maintenanceNotes = maintenanceNotes;
        this.siteId = siteId;
        this.status = status == null ? Status.AVAILABLE : status;
        this.assignedRequestId = assignedRequestId;
    }

    /** @return true if the equipment is at its site and safe to send out */
    public boolean canDeploy() {
        return status == Status.AVAILABLE && condition == Condition.READY;
    }

    /**
     * Sends the equipment to a help request.
     * @param requestId the request receiving the equipment
     */
    public void deploy(UUID requestId) {
        if (!canDeploy()) {
            throw new IllegalStateException(getDisplayName() + " is not available to deploy.");
        }
        status = Status.DEPLOYED;
        assignedRequestId = requestId;
    }

    /** Returns deployed or repaired equipment to its staging site. */
    public void returnToSite() {
        status = condition == Condition.READY ? Status.AVAILABLE : Status.MAINTENANCE;
        assignedRequestId = null;
    }

    /**
     * Records a change in operational condition.
     * @param condition new condition
     * @param notes maintenance notes (may be null to keep the current notes)
     */
    public void updateCondition(Condition condition, String notes) {
        this.condition = condition;
        if (notes != null) maintenanceNotes = notes;
        if (status != Status.DEPLOYED) {
            status = condition == Condition.READY ? Status.AVAILABLE : Status.MAINTENANCE;
        }
    }

    /** @return type plus description, e.g. "Generator (Honda EU2200i)" */
    public String getDisplayName() {
        return description == null || description.isBlank()
            ? equipmentType
            : equipmentType + " (" + description + ")";
    }

    /** @return fuel summary such as "Gasoline · 1.5 gal/day" */
    public String getFuelSummary() {
        if (fuelType == null || fuelType.isBlank() || fuelType.equals("None")) return "No fuel needed";
        if (fuelGallonsPerDay <= 0) return fuelType;
        return String.format("%s · %.1f gal/day", fuelType, fuelGallonsPerDay);
    }

    public UUID getId() { return id; }
    public String getEquipmentType() { return equipmentType; }
    public String getDescription() { return description; }
    public Ownership getOwnership() { return ownership; }
    public String getOwnerName() { return ownerName; }
    public String getOwnerContact() { return ownerContact; }
    public LocalDate getReturnBy() { return returnBy; }
    public Condition getCondition() { return condition; }
    public String getFuelType() { return fuelType; }
    public double getFuelGallonsPerDay() { return fuelGallonsPerDay; }
    public String getMaintenanceNotes() { return maintenanceNotes; }
    public UUID getSiteId() { return siteId; }
    public Status getStatus() { return status; }
    public UUID getAssignedRequestId() { return assignedRequestId; }
}
