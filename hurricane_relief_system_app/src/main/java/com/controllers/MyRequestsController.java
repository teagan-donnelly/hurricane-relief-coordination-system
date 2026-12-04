package com.controllers;

import java.io.IOException;
import java.util.List;
import com.hurricane_relief_system.App;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

public class MyRequestsController {
    @FXML private VBox activeRequests, requestHistory;
    @FXML private SharedNavigationController navigationController;
    private RequestScreens screens;

    public void configure(RequestScreens screens, List<RequestViewData> requests) {
        this.screens = screens;
        navigationController.setActivePage("my-requests");
        activeRequests.getChildren().clear();
        requestHistory.getChildren().clear();
        for (RequestViewData request : requests) {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/com/hurricane_relief_system/request-card.fxml")
            );
            try {
                Node row = loader.load();
                RequestCardController card = loader.getController();
                card.configure(request, () -> screens.showDetails(request));
                (request.status().isHistory() ? requestHistory : activeRequests).getChildren().add(row);
            } catch (IOException ex) {
                throw new IllegalStateException("Could not load request card", ex);
            }
        }
        if (activeRequests.getChildren().isEmpty()) activeRequests.getChildren().add(new Label("You have no active requests."));
        if (requestHistory.getChildren().isEmpty()) requestHistory.getChildren().add(new Label("No previous requests."));
    }
    @FXML private void createRequest() throws IOException { App.openRequestForm(null); }
    @FXML private void navigate(ActionEvent event) {
        screens.navigate(String.valueOf(((Node) event.getSource()).getUserData()));
    }
}
