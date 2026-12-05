package com.controllers;

import com.model.AidRequester;
import com.model.Coordinator;
import com.model.Location;
import com.model.User;
import com.model.Volunteer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Read-only account details prepared for the My Account screen. */
public final class AccountViewData {

    /** Kinds of accounts that change which My Account actions are offered. */
    public enum AccountType {
        AID_REQUESTER("Aid Requester"),
        VOLUNTEER("Volunteer"),
        COORDINATOR("Coordinator"),
        OTHER("Account");

        private final String label;

        AccountType(String label) {
            this.label = label;
        }

        /**
         * Gets the name shown to the user for this kind of account.
         * @return the display name
         */
        public String label() {
            return label;
        }
    }

    private final String firstName;
    private final String lastName;
    private final LocalDate birthDate;
    private final String phone;
    private final String email;
    private final String streetAddress;
    private final String apartment;
    private final String city;
    private final String state;
    private final String zipCode;
    private final String username;
    private final String notificationPreference;
    private final String userId;
    private final AccountType accountType;
    private final List<EmergencyContact> emergencyContacts;

    private AccountViewData(User user) {
        firstName = user.getFirstName();
        lastName = user.getLastName();
        birthDate = user.getBirthDate();
        phone = user.getPhone();
        email = user.getEmail();
        username = user.getUserName();
        notificationPreference = user.getNotificationPreference() == null
                ? null
                : user.getNotificationPreference().name().replace('_', ' ');
        userId = user.getUserId() == null ? null : user.getUserId().toString();
        if (user instanceof AidRequester) {
            accountType = AccountType.AID_REQUESTER;
        } else if (user instanceof Volunteer) {
            accountType = AccountType.VOLUNTEER;
        } else if (user instanceof Coordinator) {
            accountType = AccountType.COORDINATOR;
        } else {
            accountType = AccountType.OTHER;
        }

        Location location = user.getLocation();
        streetAddress = location == null ? null : location.getStreetAddress();
        apartment = location == null || location.getApartmentNum() <= 0
                ? null
                : String.valueOf(location.getApartmentNum());
        city = location == null ? null : location.getCity();
        state = location == null ? null : location.getState();
        zipCode = location == null ? null : location.getZipcode();

        ArrayList<EmergencyContact> contacts = new ArrayList<>();
        if (user.getEmergencyContacts() != null) {
            for (String contact : user.getEmergencyContacts()) {
                if (contact != null && !contact.trim().isEmpty()) {
                    contacts.add(EmergencyContact.from(contact));
                }
            }
        }
        emergencyContacts = Collections.unmodifiableList(contacts);
    }

    /**
     * Prepares a user's details for display.
     * @param user the account to show
     * @return the account details
     */
    public static AccountViewData from(User user) {
        if (user == null) {
            throw new IllegalArgumentException("An account is required.");
        }
        return new AccountViewData(user);
    }

    public String firstName() { return firstName; }
    public String lastName() { return lastName; }
    public LocalDate birthDate() { return birthDate; }
    public String phone() { return phone; }
    public String email() { return email; }
    public String streetAddress() { return streetAddress; }
    public String apartment() { return apartment; }
    public String city() { return city; }
    public String state() { return state; }
    public String zipCode() { return zipCode; }
    public String username() { return username; }
    public String notificationPreference() { return notificationPreference; }
    public String userId() { return userId; }
    public AccountType accountType() { return accountType; }
    public List<EmergencyContact> emergencyContacts() { return emergencyContacts; }

    /** A contact name and its available contact details. */
    public static final class EmergencyContact {
        private final String name;
        private final String phone;
        private final String email;

        private EmergencyContact(String name, String phone, String email) {
            this.name = name;
            this.phone = phone;
            this.email = email;
        }

        /**
         * Reads a saved contact written as "Name: phone (email)" by sign-up,
         * or as "Name - phone" in older saved accounts.
         */
        private static EmergencyContact from(String value) {
            int separator = value.indexOf(':');
            int separatorLength = 1;
            if (separator < 0) {
                separator = value.indexOf(" - ");
                separatorLength = 3;
            }
            String name = separator < 0 ? "" : value.substring(0, separator).trim();
            String details = separator < 0 ? value.trim() : value.substring(separator + separatorLength).trim();
            String email = "";
            int emailStart = details.lastIndexOf('(');
            if (emailStart >= 0 && details.endsWith(")")) {
                email = details.substring(emailStart + 1, details.length() - 1).trim();
                details = details.substring(0, emailStart).trim();
            }
            return new EmergencyContact(name, details, email);
        }

        public String name() { return name; }
        public String phone() { return phone; }
        public String email() { return email; }
    }
}
