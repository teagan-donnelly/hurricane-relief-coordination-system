package com.controllers;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;

import com.hurricane_relief_system.App;
import com.location.Address;
import com.location.Coordinates;
import com.location.MapTools;
import com.model.AidRequester;
import com.model.Coordinator;
import com.model.CoordinatorRole;
import com.model.DataLoader;
import com.model.Location;
import com.model.NotificationType;
import com.model.User;
import com.model.Volunteer;

import javafx.scene.control.Alert;

/**
 * Shared helpers for the account screens (edit profile, volunteer registration,
 * coordinator application, and volunteer approvals).
 * @author Nicolas Gauvin
 */
public final class AccountFormHelper {

    /** State choices used by the address fields. */
    public static final String[] STATES = {"AL", "AK", "AZ", "AR", "CA", "CO", "CT", "DE", "DC",
            "FL", "GA", "HI", "ID", "IL", "IN", "IA", "KS", "KY", "LA", "ME", "MD",
            "MA", "MI", "MN", "MS", "MO", "MT", "NE", "NV", "NH", "NJ", "NM", "NY",
            "NC", "ND", "OH", "OK", "OR", "PA", "RI", "SC", "SD", "TN", "TX", "UT",
            "VT", "VA", "WA", "WV", "WI", "WY"};

    /** Notification choices shown on the forms, in the same order as the enum values below. */
    public static final String[] NOTIFICATION_CHOICES = {"Email and text messages", "Email only",
            "Text messages only", "App notifications only"};
    private static final NotificationType[] NOTIFICATION_TYPES = {NotificationType.EMAIL_AND_SMS,
            NotificationType.EMAIL, NotificationType.SMS, NotificationType.APP_PUSH};

    private AccountFormHelper() {
    }

    /**
     * Changes a notification choice from a form into the enum value.
     * @param choice the text picked on the form
     * @return the notification type
     */
    public static NotificationType notificationFor(String choice) {
        for (int i = 0; i < NOTIFICATION_CHOICES.length; i++) {
            if (NOTIFICATION_CHOICES[i].equals(choice)) {
                return NOTIFICATION_TYPES[i];
            }
        }
        return NotificationType.EMAIL_AND_SMS;
    }

    /**
     * Changes a saved notification type into the text shown on the form.
     * @param type the saved notification type
     * @return the form choice
     */
    public static String choiceFor(NotificationType type) {
        for (int i = 0; i < NOTIFICATION_TYPES.length; i++) {
            if (NOTIFICATION_TYPES[i] == type) {
                return NOTIFICATION_CHOICES[i];
            }
        }
        return NOTIFICATION_CHOICES[0];
    }

    /**
     * Checks that an email address looks valid.
     * @param email the email address
     * @return true if it has a name, an @, and a domain
     */
    public static boolean isEmail(String email) {
        return email != null && email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    }

    /**
     * Checks that a phone number has at least 10 digits.
     * @param phone the phone number
     * @return true if the number is long enough
     */
    public static boolean isPhone(String phone) {
        return phone != null && phone.replaceAll("\\D", "").length() >= 10;
    }

    /**
     * Makes the emergency contact text saved on a user, like "Ana Diaz: 843-555-0100 (ana@mail.com)".
     * @param name the contact's name
     * @param phone the contact's phone
     * @param email the contact's email, or blank
     * @return a list holding the one contact
     */
    public static ArrayList<String> contactList(String name, String phone, String email) {
        ArrayList<String> contacts = new ArrayList<String>();
        String contact = name + ": " + phone;
        if (email != null && !email.isEmpty()) {
            contact += " (" + email + ")";
        }
        contacts.add(contact);
        return contacts;
    }

    /**
     * Checks whether an address is the same as a saved location.
     * @return true if every address part matches
     */
    public static boolean sameAddress(Location saved, String street, int apartment, String city,
            String state, String zip) {
        return saved != null && street.equalsIgnoreCase(text(saved.getStreetAddress()))
                && apartment == saved.getApartmentNum()
                && city.equalsIgnoreCase(text(saved.getCity()))
                && state.equalsIgnoreCase(text(saved.getState()))
                && zip.equals(text(saved.getZipcode()));
    }

    /**
     * Finds the coordinates for an address with the map service. This can be slow,
     * so screens call it from a background task.
     * @return the location with coordinates
     * @throws Exception if the address can't be found
     */
    public static Location findLocation(String street, int apartment, String city, String state, String zip)
            throws Exception {
        Coordinates coordinates = MapTools.getInstance().getCoordinates(new Address(street, city, state, zip));
        return new Location(coordinates.getLatitude(), coordinates.getLongitude(),
                street, apartment, city, state, zip);
    }

    /**
     * Makes a copy of an account with new profile details. The copy keeps the same
     * ID, username, and account type, plus the role details only that type has.
     * @return the updated account
     */
    public static User withProfile(User old, String firstName, String lastName, String email, String phone,
            Location location, LocalDate birthDate, String password, NotificationType preference,
            ArrayList<String> contacts) {
        if (old instanceof Volunteer) {
            Volunteer volunteer = (Volunteer) old;
            return new Volunteer(firstName, lastName, old.getUserId(), email, phone, location, birthDate,
                    old.getUserName(), password, preference, contacts, volunteer.isAvailability(),
                    volunteer.getTravelDistance(), volunteer.getSkills(), volunteer.getCredentials(),
                    volunteer.getSupplies(), volunteer.isVerified(), volunteer.isDispatched(),
                    volunteer.getVolunteerHours());
        }
        if (old instanceof Coordinator) {
            Coordinator coordinator = (Coordinator) old;
            return new Coordinator(coordinator.getRole(), firstName, lastName, old.getUserId(), email, phone,
                    old.getUserName(), password, location, birthDate, preference, contacts,
                    coordinator.getVolunteers());
        }
        AidRequester requester = (AidRequester) old;
        return new AidRequester(firstName, lastName, old.getUserId(), email, phone, location, birthDate,
                old.getUserName(), password, preference, contacts, requester.getHouseholdSize(),
                requester.getAssistanceType(), requester.getPastRequests());
    }

    /**
     * Gets the coordinators who review volunteers and coordinator applications.
     * @return aid and volunteer coordinators
     */
    public static ArrayList<User> reviewers() {
        ArrayList<User> reviewers = new ArrayList<User>();
        for (Coordinator coordinator : DataLoader.getCoordinators()) {
            if (coordinator.getRole() == CoordinatorRole.AID || coordinator.getRole() == CoordinatorRole.VOLUNTEER) {
                reviewers.add(coordinator);
            }
        }
        return reviewers;
    }

    /**
     * Opens My Account, showing an error if the screen can't be loaded.
     */
    public static void goToMyAccount() {
        try {
            App.showMyAccount();
        } catch (IOException exception) {
            Alert alert = new Alert(Alert.AlertType.ERROR, "Could not open My Account.\n" + exception.getMessage());
            alert.setHeaderText("Navigation error");
            alert.showAndWait();
        }
    }

    /**
     * Uses an empty string in place of a missing value.
     * @param value the value to check
     * @return the value, or an empty string
     */
    public static String text(String value) {
        if (value == null) {
            return "";
        }
        return value.trim();
    }
}
