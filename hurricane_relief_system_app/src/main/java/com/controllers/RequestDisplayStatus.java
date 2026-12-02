package com.hurricane_relief_system;

import com.model.RequestStatus;
import javafx.scene.control.Label;

public enum RequestDisplayStatus {
    SUBMITTED("Submitted", "badge-blue"),
    ASSIGNED("Assigned", "badge-amber"),
    IN_PROGRESS("In Progress", "badge-amber"),
    NEAR_COMPLETION("Near Completion", "badge-green"),
    COMPLETED("Completed", "badge-green"),
    CANCELLED("Cancelled", "badge-gray"),
    DENIED("Denied", "badge-gray");

    private final String label;
    private final String badgeStyle;

    RequestDisplayStatus(String label, String badgeStyle) {
        this.label = label;
        this.badgeStyle = badgeStyle;
    }

    public String label() {
        return label;
    }

    public boolean isHistory() {
        return this == COMPLETED || this == CANCELLED || this == DENIED;
    }

    public int timelineIndex() {
        switch (this) {
            case ASSIGNED:
                return 1;
            case IN_PROGRESS:
                return 2;
            case NEAR_COMPLETION:
                return 3;
            case COMPLETED:
                return 4;
            default:
                return 0;
        }
    }

    public void applyTo(Label badge) {
        badge.setText(label);
        badge.getStyleClass().removeAll("badge-blue", "badge-amber", "badge-green", "badge-gray");
        badge.getStyleClass().add(badgeStyle);
    }

    public static RequestDisplayStatus from(RequestStatus status) {
        switch (status) {
            case ASSIGNED:
            case EN_ROUTE:
            case ARRIVED:
                return ASSIGNED;
            case IN_PROGRESS:
                return IN_PROGRESS;
            case COMPLETED:
                return COMPLETED;
            case CANCELED:
                return CANCELLED;
            case DENIED:
                return DENIED;
            case PENDING_REVIEW:
            case APPROVED:
            case AWAITING_ASSIGNMENT:
            default:
                return SUBMITTED;
        }
    }
}
