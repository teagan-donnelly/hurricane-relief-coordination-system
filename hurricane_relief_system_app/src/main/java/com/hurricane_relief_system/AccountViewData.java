package com.hurricane_relief_system;

import com.model.AidRequester;
import com.model.Coordinator;
import com.model.CoordinatorRole;
import com.model.Credential;
import com.model.Location;
import com.model.User;
import com.model.Volunteer;
import com.model.VolunteerManager;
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
    private final String roleName;
    private final boolean requester;
    private final boolean volunteer;
    private final boolean coordinator;
    private final boolean reviewer;
    private final String approvalStatus;
    private final String availability;
    private final String travelDistance;
    private final String skills;
    private final String credentials;
    private final String supplies;
    private final String volunteerHours;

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

        requester = user instanceof AidRequester;
        volunteer = user instanceof Volunteer;
        coordinator = user instanceof Coordinator;
        CoordinatorRole role = coordinator ? ((Coordinator) user).getRole() : null;
        reviewer = role == CoordinatorRole.AID || role == CoordinatorRole.VOLUNTEER;
        roleName = roleName(user, role);

        // The volunteer manager has the newest approval and credential status.
        Volunteer live = null;
        if (volunteer) {
            live = (Volunteer) user;
            for (Volunteer saved : VolunteerManager.getInstance().getVolunteers()) {
                if (saved.getUserId().equals(user.getUserId())) {
                    live = saved;
                }
            }
        }
        if (live != null) {
            approvalStatus = live.isVerified() ? "Approved" : "Pending coordinator review";
            availability = live.isAvailability() ? "Available" : "Not available";
            travelDistance = live.getTravelDistance() > 0
                    ? String.format("%.0f miles", live.getTravelDistance()) : "No limit";
            skills = join(live.getSkills());
            ArrayList<String> credentialText = new ArrayList<>();
            if (live.getCredentials() != null) {
                for (Credential credential : live.getCredentials()) {
                    if (credential != null && credential.getType() != null) {
                        credentialText.add(words(credential.getType().name()) + " (" + credential.getStatus() + ")");
                    }
                }
            }
            credentials = join(credentialText);
            supplies = join(live.getSupplies());
            volunteerHours = String.format("%.1f hours", live.getVolunteerHours());
        } else {
            approvalStatus = null;
            availability = null;
            travelDistance = null;
            skills = null;
            credentials = null;
            supplies = null;
            volunteerHours = null;
        }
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
    /** @return the account type shown under the user's name, like "Volunteer" */
    public String roleName() { return roleName; }
    /** @return true for aid requester accounts */
    public boolean isRequester() { return requester; }
    /** @return true for volunteer accounts */
    public boolean isVolunteer() { return volunteer; }
    /** @return true for coordinator accounts */
    public boolean isCoordinator() { return coordinator; }
    /** @return true for aid and volunteer coordinators, who review volunteers */
    public boolean canReviewVolunteers() { return reviewer; }
    public String approvalStatus() { return approvalStatus; }
    public String availability() { return availability; }
    public String travelDistance() { return travelDistance; }
    public String skills() { return skills; }
    public String credentials() { return credentials; }
    public String supplies() { return supplies; }
    public String volunteerHours() { return volunteerHours; }

    private static String roleName(User user, CoordinatorRole role) {
        if (user instanceof Volunteer) return "Volunteer";
        if (role == CoordinatorRole.AID) return "Aid Coordinator";
        if (role == CoordinatorRole.VOLUNTEER) return "Volunteer Coordinator";
        if (role == CoordinatorRole.SHELTER) return "Shelter Coordinator";
        if (user instanceof Coordinator) return "Coordinator";
        return "Aid Requester";
    }

    private static String join(List<String> values) {
        if (values == null || values.isEmpty()) return null;
        return String.join(", ", values);
    }

    private static String words(String enumName) {
        String[] parts = enumName.toLowerCase().split("_");
        StringBuilder text = new StringBuilder();
        for (String part : parts) {
            if (text.length() > 0) text.append(' ');
            text.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return text.toString();
    }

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
