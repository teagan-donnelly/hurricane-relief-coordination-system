module com.hurricane_relief_system {
    requires transitive javafx.controls;
    requires transitive javafx.graphics;
    requires javafx.fxml;
    requires javafx.web;
    requires json.simple;
    requires junit;
    requires com.google.gson;

    requires java.net.http;
    requires com.fasterxml.jackson.databind;

    opens com.controllers to javafx.fxml;
    opens com.hurricane_relief_system to javafx.fxml;
    exports com.hurricane_relief_system;

    opens com.model to javafx.fxml;
    exports com.model;
    exports com.location;
}
