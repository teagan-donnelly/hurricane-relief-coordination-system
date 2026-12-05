package com.controllers;

import com.hurricane_relief_system.App;
import com.model.*;
import java.util.*;
import java.util.function.Function;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

/** Shared presentation helpers for the coordinator controllers. */
final class CoordinatorUi {
    private CoordinatorUi() {}
    static Label label(String text, String... styles) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.getStyleClass().addAll(styles);
        return label;
    }
    static String text(String value) { return value == null || value.isBlank() ? "Not provided" : value; }
    static String name(User user) {
        return user == null ? "Guest requester" : (text(user.getFirstName()) + " " + text(user.getLastName()));
    }
    static String id(HelpRequest r) { return "REQ-" + r.getRequestID().toString().substring(0,8).toUpperCase(Locale.US); }
    static String readable(Enum<?> value) {
        if (value == null) return "Not specified";
        String s = value.name().toLowerCase(Locale.US).replace('_',' ');
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
    static String address(Location l) {
        return l == null ? "Address not provided" : text(l.getStreetAddress()) + ", " + text(l.getCity())
            + ", " + text(l.getState()) + " " + text(l.getZipcode());
    }
    static <T> void column(TableView<T> table, String title, Function<T,String> getter) {
        TableColumn<T,String> column = new TableColumn<>(title);
        column.setCellValueFactory(value -> new ReadOnlyStringWrapper(getter.apply(value.getValue())));
        column.setCellFactory(c -> new TableCell<T,String>() {
            @Override protected void updateItem(String value, boolean empty) {
                super.updateItem(value,empty);
                setText(empty ? null : value);
                setTooltip(empty || value == null ? null : new Tooltip(value));
            }
        });
        table.getColumns().add(column);
    }
    static <T> void table(TableView<T> table, String empty) {
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(label(empty, "body-small", "muted"));
    }
    static <T> Dialog<T> dialog(Scene scene, String title) {
        Dialog<T> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.setHeaderText(null);
        dialog.setResizable(true);
        if (scene != null && scene.getWindow() != null) dialog.initOwner(scene.getWindow());
        dialog.getDialogPane().getStylesheets().addAll(
            App.class.getResource("resources.css").toExternalForm(),
            App.class.getResource("coordinator.css").toExternalForm());
        dialog.getDialogPane().getStyleClass().addAll("resources-page","coordinator-page","coordinator-dialog");
        dialog.getDialogPane().setPrefWidth(scene == null ? 840 : Math.max(300,Math.min(920,scene.getWidth()-40)));
        return dialog;
    }
    static VBox requestDetails(HelpRequest r) {
        VBox details = new VBox(10,
            label(id(r) + " · " + readable(r.getAssistanceType()), "h2"),
            label(readable(r.getRequestStatus()) + " · " + readable(r.getUrgency()), "body-small","muted"),
            label("Requester: " + name(r.getUser())),
            label("Location: " + address(r.getLocation())),
            label(text(r.getComment())));
        if (r instanceof PersonalRequest) {
            PersonalRequest p = (PersonalRequest) r;
            details.getChildren().addAll(
                label("Household: " + p.getHouseholdSize() + " people · " + p.getPets() + " pets"),
                label("Members: " + String.join("; ",p.getHouseholdMembers())),
                label("Access: " + text(p.getAccessInstructions())),
                label("Medical needs: " + text(p.getMedicalNote())));
        }
        details.getStyleClass().add("coordinator-detail");
        return details;
    }
    static void error(Scene scene, String message) {
        Alert a = new Alert(Alert.AlertType.ERROR, message,ButtonType.OK);
        a.setHeaderText("Could not complete the action");
        if (scene != null && scene.getWindow() != null) a.initOwner(scene.getWindow());
        a.showAndWait();
    }
    static boolean confirm(Scene scene,String message) {
        Alert a=new Alert(Alert.AlertType.CONFIRMATION,message,ButtonType.CANCEL,ButtonType.OK);
        a.setHeaderText("Confirm action");
        if(scene!=null && scene.getWindow()!=null) a.initOwner(scene.getWindow());
        return a.showAndWait().orElse(ButtonType.CANCEL)==ButtonType.OK;
    }
}
