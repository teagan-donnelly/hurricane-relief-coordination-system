package com.hurricane_relief_system;

import com.model.Location;
import com.model.User;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Read-only account details prepared for the My Account screen. */
public final class AccountViewData {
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

        private static EmergencyContact from(String value) {
            int separator = value.indexOf(':');
            String name = separator < 0 ? "" : value.substring(0, separator).trim();
            String details = separator < 0 ? value.trim() : value.substring(separator + 1).trim();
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
