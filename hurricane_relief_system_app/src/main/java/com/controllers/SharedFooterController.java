package com.controllers;

import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Shared responsive footer used by each screen. */
public class SharedFooterController {
    @FXML private HBox footer;
    @FXML private VBox footerText;
    @FXML private Region footerSpacer;
    @FXML private HBox footerLinks;

    @FXML
    private void initialize() {
        footer.widthProperty().addListener((observable, oldWidth, width) -> layoutFor(width.doubleValue()));
        layoutFor(1440);
    }

    private void layoutFor(double width) {
        if (width <= 0) return;

        boolean narrow = width < 760;
        double sidePadding = narrow ? 24 : 64;
        footer.setPadding(new Insets(28, sidePadding, 28, sidePadding));
        footer.getChildren().remove(footerLinks);
        if (narrow) {
            if (!footerText.getChildren().contains(footerLinks)) {
                footerText.getChildren().add(footerLinks);
                VBox.setMargin(footerLinks, new Insets(20, 0, 0, 0));
            }
        } else {
            footerText.getChildren().remove(footerLinks);
            footer.getChildren().add(footerLinks);
            VBox.setMargin(footerLinks, Insets.EMPTY);
        }
        footerSpacer.setManaged(!narrow);
    }
}
