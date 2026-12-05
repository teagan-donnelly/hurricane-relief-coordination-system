package com.model;

import java.util.ArrayList;
import java.util.UUID;

/**
 * Stores contact information for a report made without a registered account.
 */
public class GuestUser extends User {

    /**
     * Makes a new guest contact with a random ID.
     * @param name the guest's name
     * @param email the guest's optional email address
     * @param phone the guest's optional phone number
     */
    public GuestUser(String name, String email, String phone) {
        this(UUID.randomUUID(), name, email, phone);
    }

    /**
     * Makes a guest contact from a saved report.
     * @param userID the saved guest ID
     * @param name the guest's name
     * @param email the guest's optional email address
     * @param phone the guest's optional phone number
     */
    public GuestUser(UUID userID, String name, String email, String phone) {
        super(name, "", userID, email, phone, null, null, null, null,
                null, new ArrayList<String>());
    }
}
