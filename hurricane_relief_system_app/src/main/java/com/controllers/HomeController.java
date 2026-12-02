package com.controllers;

import java.io.IOException;

import com.hurricane_relief_system.App;
import com.model.HurricaneReliefApplication;

import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;

/**
 * Controller for the home screen.
 */
public class HomeController {

    @FXML
    private ScrollPane scroll;

    @FXML private SharedNavigationController navigationController;
    @FXML
    private Pane hero;

    @FXML
    private ImageView heroPhoto;

    @FXML
    private Polygon heroDivider;

    @FXML
    private VBox heroCopy;

    @FXML
    private Label heroHeading;

    @FXML
    private Label heroDescription;

    @FXML
    private HBox heroActions;

    @FXML
    private VBox mainContent;

    @FXML
    private GridPane steps;

    private final Polygon photoClip = new Polygon();

    /**
     * Runs when the screen is loaded.
     * Sets up the photo and adjusts the layout when the window is resized.
     */
    @FXML
    private void initialize() {
        navigationController.setActivePage("home");
        heroPhoto.setClip(photoClip);

        Rectangle heroClip = new Rectangle();
        heroClip.widthProperty().bind(hero.widthProperty());
        heroClip.heightProperty().bind(hero.heightProperty());
        hero.setClip(heroClip);

        scroll.viewportBoundsProperty().addListener((observable, oldBounds, newBounds) -> {
            layoutFor(newBounds.getWidth());
        });

        hero.widthProperty().addListener((observable, oldWidth, newWidth) -> {
            layoutHero(newWidth.doubleValue());
        });

        layoutFor(1440);
    }

    /**
     * Adjusts the page spacing and layout for the window width.
     */
    private void layoutFor(double width) {
        if (width <= 0) {
            return;
        }

        double sidePadding = Math.max(40, width / 12);
        double verticalPadding = 80;

        if (width < 760) {
            sidePadding = 24;
            verticalPadding = 40;
        }

        mainContent.setPadding(new Insets(
                verticalPadding, sidePadding, verticalPadding, sidePadding
        ));

        layoutSteps(width);
        layoutHero(width);
    }

    /**
     * Places the three steps in a row or stacks them on smaller windows.
     */
    private void layoutSteps(double width) {
        int columns = 3;
        if (width < 900) {
            columns = 1;
        }

        steps.getColumnConstraints().clear();

        for (int i = 0; i < columns; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(100.0 / columns);
            steps.getColumnConstraints().add(column);
        }

        for (int i = 0; i < steps.getChildren().size(); i++) {
            Node step = steps.getChildren().get(i);

            if (columns == 1) {
                GridPane.setColumnIndex(step, 0);
                GridPane.setRowIndex(step, i);
            } else {
                GridPane.setColumnIndex(step, i);
                GridPane.setRowIndex(step, 0);
            }
        }
    }

    /**
     * Sets the hero height and updates its photo and text.
     */
    private void layoutHero(double width) {
        if (width <= 0) {
            return;
        }

        double height = 480;
        if (width < 760) {
            height = 610;
        }

        hero.setMinHeight(height);
        hero.setPrefHeight(height);
        hero.setMaxHeight(height);

        layoutHeroPhoto(width, height);
        layoutHeroText(width);
    }

    /**
     * Crops the photo without stretching it and positions the green divider.
     */
    private void layoutHeroPhoto(double width, double height) {
        boolean narrow = width < 760;
        double photoX = width * 0.46;
        double photoY = 0;

        if (narrow) {
            photoX = 0;
            photoY = 360;
        }

        double photoWidth = width - photoX;
        double photoHeight = height - photoY;
        Image image = heroPhoto.getImage();
        double ratio = photoWidth / photoHeight;
        double cropWidth = image.getWidth();

        if (narrow) {
            cropWidth -= 70;
        }

        double cropHeight = cropWidth / ratio;
        if (cropHeight > image.getHeight()) {
            cropHeight = image.getHeight();
            cropWidth = cropHeight * ratio;
        }

        double cropX = (image.getWidth() - cropWidth) / 2;
        if (narrow) {
            cropX = image.getWidth() - cropWidth;
        }

        double cropY = (image.getHeight() - cropHeight) / 2;
        heroPhoto.setViewport(new Rectangle2D(cropX, cropY, cropWidth, cropHeight));
        heroPhoto.setFitWidth(photoWidth);
        heroPhoto.setFitHeight(photoHeight);
        heroPhoto.setLayoutX(photoX);
        heroPhoto.setLayoutY(photoY);

        if (narrow) {
            photoClip.getPoints().setAll(
                    0.0, 0.0,
                    photoWidth, 0.0,
                    photoWidth, photoHeight,
                    0.0, photoHeight
            );

            heroDivider.getPoints().setAll(
                    0.0, photoY,
                    width, photoY,
                    width, photoY + 6,
                    0.0, photoY + 6
            );
        } else {
            double top = width * 0.612;
            double bottom = width * 0.522;
            double dividerWidth = 18;

            photoClip.getPoints().setAll(
                    top + dividerWidth - photoX, 0.0,
                    photoWidth, 0.0,
                    photoWidth, height,
                    bottom + dividerWidth - photoX, height
            );

            heroDivider.getPoints().setAll(
                    top, 0.0,
                    top + dividerWidth, 0.0,
                    bottom + dividerWidth, height,
                    bottom, height
            );
        }
    }

    /**
     * Positions the hero text and adjusts the heading and buttons.
     */
    private void layoutHeroText(double width) {
        double copyWidth = Math.min(540, width * 0.42);
        double copyX = Math.max(40, width / 12);
        double copyY = 100;
        int headingSize = 48;

        if (width < 760) {
            copyWidth = width - 48;
            copyX = 24;
            copyY = 40;
            headingSize = 34;
        } else if (width < 1100) {
            headingSize = 40;
        }

        heroCopy.setLayoutX(copyX);
        heroCopy.setLayoutY(copyY);
        heroCopy.setPrefWidth(copyWidth);
        heroCopy.setMaxWidth(copyWidth);
        heroHeading.setMaxWidth(copyWidth);
        heroHeading.setStyle("-fx-font-size: " + headingSize + "px;");
        heroDescription.setMaxWidth(Math.min(copyWidth, 510));

        double buttonSpacing = 16;
        String buttonStyle = "";

        if (width < 1100) {
            buttonSpacing = 10;
            buttonStyle = "-fx-padding: 13px 14px; -fx-font-size: 12px;";
        }

        heroActions.setSpacing(buttonSpacing);

        for (Node node : heroActions.getChildren()) {
            node.setStyle(buttonStyle);
        }
    }

    /**
     * Switches to the home screen.
     * @throws IOException if the home screen cannot be loaded
     */
    @FXML
    private void goHome() throws IOException {
        App.setRoot("home");
    }

    /** Opens the help request form. */
    @FXML
    private void goRequestHelp() throws IOException {
        App.setRoot("relief-request");
    }

    /**
     * Opens My Requests, or sign-in if nobody is logged in.
     * @throws IOException if the requested screen cannot be loaded
     */
    @FXML
    private void goMyRequests() throws IOException {
        App.showMyRequests();
    }

    /**
     * Switches to the sign-in screen.
     * @throws IOException if the sign-in screen cannot be loaded
     */
    @FXML
    private void switchToSecondary() throws IOException {
        App.setRoot("login");
    }

    /**
     * Switches to the resources screen.
     * @throws IOException if the resources screen cannot be loaded
     */
    @FXML
    private void switchToResources() throws IOException {
        App.showResources();
    }
}
