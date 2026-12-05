package com.controllers;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Account input rules shared by the sign-up form and the My Account dialogs,
 * so new and edited accounts follow the same checks and saved formats.
 */
public final class AccountValidation {

    /** Fewest characters allowed in a password. */
    public static final int MIN_PASSWORD_LENGTH = 8;

    /** Two-letter state and district codes offered in address forms. */
    public static final List<String> STATE_CODES = Collections.unmodifiableList(Arrays.asList(
            "AL", "AK", "AZ", "AR", "CA", "CO", "CT", "DE", "DC", "FL", "GA", "HI", "ID",
            "IL", "IN", "IA", "KS", "KY", "LA", "ME", "MD", "MA", "MI", "MN", "MS", "MO",
            "MT", "NE", "NV", "NH", "NJ", "NM", "NY", "NC", "ND", "OH", "OK", "OR", "PA",
            "RI", "SC", "SD", "TN", "TX", "UT", "VT", "VA", "WA", "WV", "WI", "WY"));

    private static final String EMAIL_PATTERN = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$";

    private AccountValidation() {
    }

    /**
     * Trims text, treating a missing value as empty.
     * @param text text to clean
     * @return the trimmed text, or an empty string
     */
    public static String clean(String text) {
        return text == null ? "" : text.trim();
    }

    /**
     * Checks that an email address has a name, an @ sign, and a domain.
     * @param email email address to check
     * @return true if the email address is usable
     */
    public static boolean isValidEmail(String email) {
        return email != null && email.matches(EMAIL_PATTERN);
    }

    /**
     * Checks that a phone number has at least 10 digits.
     * @param phone phone number to check
     * @return true if the phone number is usable
     */
    public static boolean isValidPhone(String phone) {
        return phone != null && phone.replaceAll("\\D", "").length() >= 10;
    }

    /**
     * Checks that a password is long enough.
     * @param password password to check
     * @return true if the password meets the minimum length
     */
    public static boolean isValidPassword(String password) {
        return password != null && password.length() >= MIN_PASSWORD_LENGTH;
    }

    /**
     * Checks for a 5-digit ZIP code.
     * @param zip ZIP code to check
     * @return true if the ZIP code is usable
     */
    public static boolean isValidZip(String zip) {
        return zip != null && zip.trim().matches("[0-9]{5}");
    }

    /**
     * Checks that an apartment number is blank or numeric, as saved addresses store it as a number.
     * @param apartment apartment number to check
     * @return true if the apartment number can be saved
     */
    public static boolean isValidApartment(String apartment) {
        String value = clean(apartment);
        return value.isEmpty() || value.matches("[0-9]{1,9}");
    }

    /**
     * Builds an emergency contact in the "Name: phone (email)" format saved by sign-up.
     * @param name contact's name
     * @param phone contact's phone number
     * @param email contact's email address, or blank if none was given
     * @return the saved form of the emergency contact
     */
    public static String formatEmergencyContact(String name, String phone, String email) {
        String contact = clean(name) + ": " + clean(phone);
        if (!clean(email).isEmpty()) {
            contact += " (" + clean(email) + ")";
        }
        return contact;
    }
}
