package com.hurricane_relief_system;

import com.controllers.CoordinatorNavigation;
import com.controllers.EditAccountController;
import com.controllers.MapController;
import com.controllers.MyRequestsController;
import com.controllers.RequestDetailsController;
import com.controllers.RequestFormController;
import com.controllers.RequestScreens;
import com.controllers.RequestViewData;
import com.controllers.ResourcesController;
import com.controllers.ShelterSearchController;
import com.controllers.VolunteerAssignmentController;
import com.controllers.NotificationsController;
import com.location.Address;
import com.model.Coordinator;
import com.model.HurricaneReliefApplication;
import com.model.HelpRequest;
import com.model.RequestManager;
import com.model.User;
import com.model.Volunteer;
import com.model.VolunteerManager;
import com.model.CommunicationManager;
import javafx.application.Application;
import javafx.application.HostServices;
import javafx.application.Platform;
import javafx.animation.PauseTransition;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Screen;
import javafx.util.Duration;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * JavaFX App
 */
public class App extends Application {

    private static Scene scene;
    private static HostServices hostServices;
    private PauseTransition splashDelay;

    /**
     * Starts the JavaFX app and shows the primary screen.
     * @param stage Main window of the app
     * @throws IOException if the fxml file cannot be loaded
     */
    @Override
    public void start(Stage stage) throws IOException {
        hostServices = getHostServices();

        stage.getIcons().add(new Image(
            App.class.getResource(
                "/com/hurricane_relief_system/images/resources/logo-wave.png"
            ).toExternalForm()
        ));

        if (getParameters().getRaw().contains("--map-demo")) {
            showMapDemo(stage);
            return;
        }

        var bounds = Screen.getPrimary().getVisualBounds();
        // Leave room for window decorations and keep larger screens useful for
        // the login layout, while capping the window to the usable desktop.
        double windowWidth = Math.min(1440, Math.max(320, bounds.getWidth() - 32));
        double windowHeight = Math.min(900, Math.max(240, bounds.getHeight() - 72));
        scene = new Scene(loadFXML("splash"), windowWidth, windowHeight);
        stage.setScene(scene);
        stage.setMaxWidth(bounds.getWidth());
        stage.setMaxHeight(bounds.getHeight());
        stage.setX(bounds.getMinX() + Math.max(0, (bounds.getWidth() - windowWidth) / 2));
        stage.setY(bounds.getMinY() + Math.max(0, (bounds.getHeight() - windowHeight) / 2));
        stage.show();

        splashDelay = new PauseTransition(Duration.seconds(5));
        splashDelay.setOnFinished(event -> {
            try {
                setRoot("login");
            } catch (IOException e){
                e.printStackTrace();
            }
        });

        // Start the timer after JavaFX has had a pulse to render the splash.
        Platform.runLater(() -> splashDelay.play());
    }

    /**
     * Changes the screen that is currently being shown.
     * @param fxml Name of the fxml file to show
     * @throws IOException if the fxml file cannot be loaded
     */
    public static void setRoot(String fxml) throws IOException {
        scene.setRoot(loadFXML(fxml));
    }

    /** Opens the personal request form, using the saved request when an ID is supplied. */
    public static void openRequestForm(UUID requestID) throws IOException {
        if (HurricaneReliefApplication.getInstance().getCurrentUser() == null) {
            setRoot("login");
            return;
        }
        FXMLLoader loader = new FXMLLoader(App.class.getResource("request_form.fxml"));
        Parent root = loader.load();
        RequestFormController controller = loader.getController();
        controller.loadRequest(requestID);
        scene.setRoot(root);
    }

    /** Updates the navigation account button to reflect the current sign-in state. */
    public static void configureAccountButton(Button button) {
        boolean signedIn = HurricaneReliefApplication.getInstance().getCurrentUser() != null;
        button.setText(signedIn ? "My Account" : "Log In");
        button.getStyleClass().remove("account-button-signed-in");
        if (signedIn) {
            button.getStyleClass().add("account-button-signed-in");
        }
        button.setPrefWidth(148);
        button.setMinWidth(signedIn ? 148 : Region.USE_PREF_SIZE);
        button.setGraphicTextGap(signedIn ? 6 : 8);
        if (button.getGraphic() instanceof ImageView) {
            ImageView icon = (ImageView) button.getGraphic();
            icon.setFitWidth(signedIn ? 14 : 20);
            icon.setFitHeight(signedIn ? 14 : 20);
        }
    }

    /** Opens the signed-in user's request list, or the login screen if nobody is signed in. */
    public static void showMyRequests() throws IOException {
        User currentUser = HurricaneReliefApplication.getInstance().getCurrentUser();
        if (currentUser == null) {
            setRoot("login");
            return;
        }
        if (currentUser instanceof Volunteer) {
            showVolunteerDashboard();
            return;
        }

        FXMLLoader loader = new FXMLLoader(App.class.getResource("my-requests.fxml"));
        Parent requestsScreen = loader.load();
        List<RequestViewData> requests = RequestManager.getInstance().getRequests().stream()
                .filter(request -> request.getUser() != null
                        && currentUser.getUserId().equals(request.getUser().getUserId()))
                .map(RequestViewData::from)
                .collect(Collectors.toList());
        MyRequestsController controller = loader.getController();
        controller.configure(new RequestScreens(), requests);
        scene.setRoot(requestsScreen);
    }

    /** Opens the signed-in user's account page. */
    public static void showMyAccount() throws IOException {
        User currentUser = HurricaneReliefApplication.getInstance().getCurrentUser();
        if (currentUser == null) {
            setRoot("login");
            return;
        }

        FXMLLoader loader = new FXMLLoader(App.class.getResource("my-account.fxml"));
        Parent accountScreen = loader.load();
        MyAccountController controller = loader.getController();
        try {
            controller.setAccountData(AccountViewData.from(currentUser));
        } catch (RuntimeException exception) {
            // Show the problem instead of the button silently doing nothing.
            showNavigationError("Could not load your account details.", exception);
            return;
        }
        controller.setEditProfileHandler(data -> showEditAccount(false));
        controller.setChangePasswordHandler(() -> showEditAccount(true));
        controller.setVolunteerRegistrationHandler(data -> showAccountScreen("volunteer-registration"));
        controller.setCoordinatorRegistrationHandler(data -> showAccountScreen("coordinator-application"));
        controller.setSignOutHandler(() -> {
            HurricaneReliefApplication.getInstance().logout();
            try {
                setRoot("login");
            } catch (IOException exception) {
                Alert alert = new Alert(Alert.AlertType.ERROR,
                        "Could not return to sign in.\n" + exception.getMessage());
                alert.setHeaderText("Navigation error");
                alert.showAndWait();
            }
        });
        scene.setRoot(accountScreen);
    }

    /**
     * Opens the Edit Profile screen for the signed-in user.
     * @param passwordOnly true to jump to the Change Password section
     */
    public static void showEditAccount(boolean passwordOnly) {
        try {
            if (HurricaneReliefApplication.getInstance().getCurrentUser() == null) {
                setRoot("login");
                return;
            }
            FXMLLoader loader = new FXMLLoader(App.class.getResource("edit-account.fxml"));
            Parent root = loader.load();
            if (passwordOnly) {
                EditAccountController controller = loader.getController();
                controller.focusPassword();
            }
            scene.setRoot(root);
        } catch (IOException exception) {
            showNavigationError("Could not open Edit Profile.", exception);
        }
    }

    /**
     * Opens one of the account screens, like volunteer registration, for the signed-in user.
     * @param fxml the screen to open
     */
    public static void showAccountScreen(String fxml) {
        try {
            if (HurricaneReliefApplication.getInstance().getCurrentUser() == null) {
                setRoot("login");
                return;
            }
            setRoot(fxml);
        } catch (IOException exception) {
            showNavigationError("Could not open " + fxml.replace('-', ' ') + ".", exception);
        }
    }

    /**
     * Shows an error when a screen can't be opened.
     * @param message what could not be opened
     * @param exception the problem that happened
     */
    private static void showNavigationError(String message, Exception exception) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message + "\n" + exception.getMessage());
        if (scene != null && scene.getWindow() != null) {
            alert.initOwner(scene.getWindow());
        }
        alert.setHeaderText("Navigation error");
        alert.showAndWait();
    }

    /** Opens details for a request from the signed-in user's request list. */
    public static void showRequestDetails(HelpRequest helpRequest) {
        try {
            User currentUser = HurricaneReliefApplication.getInstance().getCurrentUser();
            if (currentUser == null) {
                setRoot("login");
                return;
            }
            if (currentUser instanceof Volunteer && helpRequest != null
                    && (currentUser.getUserId().equals(helpRequest.getAssignedVolunteerID())
                    || helpRequest.getUser() == null
                    || !currentUser.getUserId().equals(helpRequest.getUser().getUserId()))) {
                showVolunteerAssignment(helpRequest);
                return;
            }
            if (helpRequest == null || helpRequest.getUser() == null
                    || !currentUser.getUserId().equals(helpRequest.getUser().getUserId())) {
                showMyRequests();
                return;
            }
            FXMLLoader loader = new FXMLLoader(App.class.getResource("request-details.fxml"));
            Parent detailsScreen = loader.load();
            RequestDetailsController controller = loader.getController();
            controller.configure(new RequestScreens(), RequestViewData.from(helpRequest));
            scene.setRoot(detailsScreen);
        } catch (IOException exception) {
            Alert alert = new Alert(Alert.AlertType.ERROR,
                    "Could not load request details.\n" + exception.getMessage());
            alert.setHeaderText("Navigation error");
            alert.showAndWait();
        }
    }

    /**
     * Opens the volunteer dashboard after volunteer login.
     */
    public static void showSignedInHome() throws IOException {
        if (getCurrentVolunteer() != null) {
            showVolunteerDashboard();
        } else if (HurricaneReliefApplication.getInstance().getCurrentUser() instanceof Coordinator) {
            // Each coordinator role starts on its own dashboard.
            CoordinatorNavigation.show(scene);
        } else {
            setRoot("home");
        }
    }

    /**
     * Gets the manager's volunteer record for the signed-in account.
     */
    public static Volunteer getCurrentVolunteer() {
        User user = HurricaneReliefApplication.getInstance().getCurrentUser();
        if (user instanceof Volunteer) {
            for (Volunteer volunteer : VolunteerManager.getInstance().getVolunteers()) {
                if (user.getUserId().equals(volunteer.getUserId())) {
                    return volunteer;
                }
            }
        }
        return null;
    }

    /**
     * Opens the dashboard only for a signed-in volunteer.
     */
    public static void showVolunteerDashboard() throws IOException {
        if (getCurrentVolunteer() == null) {
            setRoot("login");
            return;
        }
        setRoot("volunteer-dashboard");
    }

    /**
     * Shows an open request preview or the volunteer's own saved assignment.
     */
    public static void showVolunteerAssignment(HelpRequest request) {
        try {
            Volunteer volunteer = getCurrentVolunteer();
            if (volunteer == null) {
                setRoot("login");
                return;
            }
            boolean open = VolunteerManager.getInstance().getOpenRequests().contains(request);
            if (request == null || !RequestManager.getInstance().getRequests().contains(request)
                    || (!open && !volunteer.getUserId().equals(request.getAssignedVolunteerID()))) {
                showVolunteerDashboard();
                return;
            }
            FXMLLoader loader = new FXMLLoader(App.class.getResource("volunteer-assignment.fxml"));
            Parent root = loader.load();
            VolunteerAssignmentController controller = loader.getController();
            controller.configure(request);
            scene.setRoot(root);
        } catch (IOException exception) {
            Alert alert = new Alert(Alert.AlertType.ERROR, "Could not open the assignment.\n" + exception.getMessage());
            alert.setHeaderText("Navigation error");
            alert.showAndWait();
        }
    }

    /**
     * Opens the signed-in user's inbox or an authorized request conversation.
     */
    public static void showNotifications(HelpRequest request) throws IOException {
        User user = HurricaneReliefApplication.getInstance().getCurrentUser();
        if (user == null) {
            setRoot("login");
            return;
        }
        if (request != null && !CommunicationManager.getInstance().canViewRequest(user, request)) {
            throw new IOException("You do not have permission to open this conversation.");
        }
        FXMLLoader loader = new FXMLLoader(App.class.getResource("notifications.fxml"));
        Parent root = loader.load();
        NotificationsController controller = loader.getController();
        controller.configure(request);
        scene.setRoot(root);
    }

    /**
     * Shows the Shelter Search / Selection screen.
     * @param helpRequest request to pick a shelter for, or null to just browse shelters
     */
    public static void showShelterSearch(HelpRequest helpRequest) {
        try {
            FXMLLoader loader = new FXMLLoader(App.class.getResource("shelter-search.fxml"));
            Parent shelterScreen = loader.load();
            ShelterSearchController controller = loader.getController();
            controller.configure(helpRequest);
            scene.setRoot(shelterScreen);
        } catch (IOException exception) {
            Alert alert = new Alert(Alert.AlertType.ERROR,
                    "Could not load shelter search.\n" + exception.getMessage());
            alert.setHeaderText("Navigation error");
            alert.showAndWait();
        }
    }

    /** Holds the off-screen Resources screen while it loads; see showResources. */
    private static Parent pendingResourcesScreen;

    /** Shows the splash while the Resources screen and its shelter map initialize. */
    public static void showResources() throws IOException {
        setRoot("splash");
        Parent loadingScreen = scene.getRoot();
        FXMLLoader loader = new FXMLLoader(App.class.getResource("resources.fxml"));
        Parent resourcesScreen = loader.load();
        ResourcesController controller = loader.getController();
        // Nothing on screen references the Resources screen until its map is ready, so keep a
        // strong reference here. Otherwise the screen and its WebView can be garbage collected
        // mid-load, the ready callback never fires, and the user is stuck on the splash.
        pendingResourcesScreen = resourcesScreen;

        Runnable reveal = () -> {
            if (pendingResourcesScreen == resourcesScreen) {
                pendingResourcesScreen = null;
            }
            // Leave the user's current screen alone if they navigated elsewhere
            // while the map was loading.
            if (scene.getRoot() == loadingScreen) {
                scene.setRoot(resourcesScreen);
            }
        };
        // Never trap the user on the splash if the map is slow or offline; the map keeps
        // loading in place after the screen is shown.
        PauseTransition fallback = new PauseTransition(Duration.seconds(10));
        fallback.setOnFinished(event -> reveal.run());
        fallback.play();
        controller.whenShelterMapReady(() -> Platform.runLater(() -> {
            fallback.stop();
            reveal.run();
        }));
    }

    /** Opens a resource link in the user's default browser. */
    public static void openWebPage(String url) {
        if (hostServices != null) {
            hostServices.showDocument(url);
        }
    }

    /** Opens the requested shelter route in an app-owned map and directions window. */
    public static void showShelterDirections(
            Address startingAddress,
            Address destination
    ) {
        try {
            FXMLLoader loader = new FXMLLoader(App.class.getResource("map_view.fxml"));
            Parent root = loader.load();

            Stage directionsStage = new Stage();
            directionsStage.setTitle("Shelter directions");
            if (scene != null && scene.getWindow() != null) {
                directionsStage.initOwner(scene.getWindow());
                directionsStage.initModality(Modality.WINDOW_MODAL);
            }
            directionsStage.setScene(new Scene(root, 1100, 700));
            directionsStage.show();

            MapController controller = loader.getController();
            controller.showRouteOnMap(startingAddress, destination);
        } catch (IOException exception) {
            Alert alert = new Alert(Alert.AlertType.ERROR,
                    "Could not open shelter directions.\n" + exception.getMessage());
            alert.setHeaderText("Directions unavailable");
            alert.showAndWait();
        }
    }

    /** Loads a screen from the existing FXML resources. */
    private static Parent loadFXML(String fxml) throws IOException {
        return new FXMLLoader(App.class.getResource(fxml + ".fxml")).load();
    }

    /** Preserves the map demonstration as an optional launch mode. */
    private void showMapDemo(Stage stage) throws IOException {
        FXMLLoader loader = new FXMLLoader(App.class.getResource("map_view.fxml"));
        Parent root = loader.load();
        Address userAddress = new Address("1 Vendue Range", "Charleston", "SC", "29401");
        Address shelterAddress = new Address("2950 Carner Avenue", "North Charleston", "SC", "29405");
        scene = new Scene(root, 900, 650);
        stage.setScene(scene);
        stage.setTitle("Hurricane Relief Map");
        stage.show();
         MapController controller = loader.getController();
        controller.showRouteOnMap(userAddress, shelterAddress);
    }

    /** Launches JavaFX. */
    public static void main(String[] args) {
        launch(args);
    }
}
