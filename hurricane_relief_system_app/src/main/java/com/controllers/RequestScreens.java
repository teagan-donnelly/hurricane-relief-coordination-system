package com.controllers;

import com.hurricane_relief_system.App;
import com.model.RequestManager;
import javafx.scene.control.Alert;
import java.io.IOException;

public final class RequestScreens {
    public void navigate(String destination) {
        try {
            switch (destination) {
                case "home":
                    App.setRoot("home");
                    break;
                case "request-help":
                    App.setRoot("relief-request");
                    break;
                case "resources":
                    App.showResources();
                    break;
                case "my-requests":
                    App.showMyRequests();
                    break;
                case "account":
                    App.showMyAccount();
                    break;
                case "login":
                    App.setRoot("login");
                    break;
                default:
                    showInformation(destination.replace('-', ' '), "This information will be available soon.");
            }
        } catch (IOException exception) {
            showError("Could not open " + destination.replace('-', ' ') + ".", exception);
        }
    }

    public void showDetails(RequestViewData request) {
        App.showRequestDetails(request.modelRequest());
    }

    public void showMyRequests() {
        navigate("my-requests");
    }

    public void edit(RequestViewData request) {
        try {
            App.openRequestForm(request.modelRequest().getRequestID());
        } catch (IOException exception) {
            showError("Could not open the edit request form.", exception);
        }
    }

    public void cancel(RequestViewData request) {
        request.modelRequest().cancelRequest();
        if (!RequestManager.getInstance().saveRequests()) {
            showInformation("Request not saved", "The request was cancelled in this session, but could not be saved.");
            return;
        }
        showMyRequests();
    }

    private static void showInformation(String heading, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message);
        alert.setHeaderText(heading);
        alert.showAndWait();
    }

    private static void showError(String message, Exception exception) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message + "\n" + exception.getMessage());
        alert.setHeaderText("Navigation error");
        alert.showAndWait();
    }
}
