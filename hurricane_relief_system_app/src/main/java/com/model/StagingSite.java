package com.model;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A staging facility / drop-off location where the community can bring
 * donations and where donated inventory is stored.
 */
public class StagingSite {
    private final UUID id;
    private final String name;
    private final String streetAddress;
    private final String city;
    private final String state;
    private final String zipcode;
    private final String hours;
    private final String phone;
    private final List<String> accepts;
    private boolean acceptingDonations;
    private final String notes;

    /**
     * Creates a staging site.
     * @param id unique id
     * @param name display name
     * @param streetAddress street address
     * @param city city
     * @param state state abbreviation
     * @param zipcode ZIP code
     * @param hours drop-off hours shown to donors
     * @param phone contact phone number
     * @param accepts kinds of donations this site accepts
     * @param acceptingDonations true if the site is currently taking drop-offs
     * @param notes extra drop-off instructions
     */
    public StagingSite(UUID id, String name, String streetAddress, String city, String state,
            String zipcode, String hours, String phone, List<String> accepts,
            boolean acceptingDonations, String notes) {
        this.id = id == null ? UUID.randomUUID() : id;
        this.name = name;
        this.streetAddress = streetAddress;
        this.city = city;
        this.state = state;
        this.zipcode = zipcode;
        this.hours = hours;
        this.phone = phone;
        this.accepts = accepts == null ? new ArrayList<>() : new ArrayList<>(accepts);
        this.acceptingDonations = acceptingDonations;
        this.notes = notes;
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getStreetAddress() { return streetAddress; }
    public String getCity() { return city; }
    public String getState() { return state; }
    public String getZipcode() { return zipcode; }
    public String getHours() { return hours; }
    public String getPhone() { return phone; }
    public List<String> getAccepts() { return new ArrayList<>(accepts); }
    public boolean isAcceptingDonations() { return acceptingDonations; }
    public String getNotes() { return notes; }

    public void setAcceptingDonations(boolean acceptingDonations) {
        this.acceptingDonations = acceptingDonations;
    }

    /**
     * Gets the full one-line address.
     * @return address such as "12 Main St, Charleston, SC 29401"
     */
    public String getFullAddress() {
        StringBuilder text = new StringBuilder(streetAddress == null ? "" : streetAddress);
        if (city != null && !city.isBlank()) text.append(text.length() > 0 ? ", " : "").append(city);
        if (state != null && !state.isBlank()) text.append(", ").append(state);
        if (zipcode != null && !zipcode.isBlank()) text.append(' ').append(zipcode);
        return text.toString();
    }

    @Override
    public String toString() {
        return name;
    }
}
