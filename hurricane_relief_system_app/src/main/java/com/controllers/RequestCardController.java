package com.hurricane_relief_system;

import java.time.format.DateTimeFormatter;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;

public class RequestCardController {
    @FXML private HBox card;
    @FXML private Label requestId, assistanceType, submittedDate, statusBadge, summary;
    private Runnable open;

    public void configure(RequestViewData request, Runnable open) {
        this.open = open;
        requestId.setText(request.id());
        assistanceType.setText(request.assistanceType());
        submittedDate.setText(request.submittedAt() == null
            ? "Submission date unavailable"
            : "Submitted " + request.submittedAt().format(DateTimeFormatter.ofPattern("MMM d, uuuu", java.util.Locale.US)));
        request.status().applyTo(statusBadge);
        summary.setText(request.summary() == null ? "" : request.summary());
        card.setOnMouseClicked(event -> {
            // The embedded button has its own keyboard and mouse action.
            Node target = event.getTarget() instanceof Node ? (Node) event.getTarget() : null;
            for (Node node = target; node != null && node != card; node = node.getParent())
                if (node instanceof ButtonBase) return;
            if (event.getButton() == MouseButton.PRIMARY) open.run();
        });
    }
    @FXML private void openDetails() { open.run(); }
}
