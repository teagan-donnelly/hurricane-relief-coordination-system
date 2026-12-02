package com.hurricane_relief_system;

import com.model.HelpRequest;
import com.model.InfrustructureRequest;
import com.model.Location;
import com.model.PersonalRequest;
import com.model.DataLoader;
import com.model.Shelter;
import com.model.Volunteer;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

public final class RequestViewData {
    private final HelpRequest request;
    private final RequestDisplayStatus status;
    private final LocalDateTime submittedAt;

    private RequestViewData(HelpRequest request) {
        this.request = request;
        this.status = RequestDisplayStatus.from(request.getRequestStatus());
        this.submittedAt = request instanceof InfrustructureRequest
                ? ((InfrustructureRequest) request).getReportTime()
                : null;
    }

    public static RequestViewData from(HelpRequest request) {
        return new RequestViewData(request);
    }

    public String id() {
        String id = request.getRequestID().toString();
        return id.substring(0, Math.min(8, id.length())).toUpperCase();
    }

    public String assistanceType() {
        return format(request.getAssistanceType() == null ? null : request.getAssistanceType().name());
    }

    public LocalDateTime submittedAt() {
        return submittedAt;
    }

    public RequestDisplayStatus status() {
        return status;
    }

    public String summary() {
        return request.getComment();
    }

    public String description() {
        return request.getComment();
    }

    public String address() {
        Location location = request.getLocation();
        if (location == null) return null;
        StringBuilder address = new StringBuilder();
        append(address, location.getStreetAddress());
        if (location.getApartmentNum() > 0) append(address, "Unit " + location.getApartmentNum());
        append(address, location.getCity());
        append(address, location.getState());
        append(address, location.getZipcode());
        return address.toString();
    }

    public String accessInstructions() {
        return request instanceof PersonalRequest
                ? ((PersonalRequest) request).getAccessInstructions()
                : null;
    }

    public int totalPeople() {
        return request instanceof PersonalRequest
                ? ((PersonalRequest) request).getHouseholdSize()
                : 0;
    }

    public String householdMembers() {
        return request instanceof PersonalRequest
                ? String.join(", ", ((PersonalRequest) request).getHouseholdMembers())
                : null;
    }

    public String medicalNeeds() {
        return request instanceof PersonalRequest
                ? ((PersonalRequest) request).getMedicalNote()
                : null;
    }

    public String pets() {
        if (!(request instanceof PersonalRequest)) return null;
        PersonalRequest personal = (PersonalRequest) request;
        if (!personal.getPetNames().isEmpty()) return String.join(", ", personal.getPetNames());
        return personal.getPets() == 0 ? null : String.valueOf(personal.getPets());
    }

    public VolunteerInfo volunteer() {
        UUID volunteerId = request.getAssignedVolunteerID();
        if (volunteerId == null) return null;
        return DataLoader.getVolunteers().stream()
                .filter(volunteer -> volunteerId.equals(volunteer.getUserId()))
                .findFirst()
                .map(volunteer -> new VolunteerInfo(
                        volunteer.getFirstName() + " " + volunteer.getLastName(),
                        volunteer.getPhone(), volunteer.getEmail()))
                .orElse(new VolunteerInfo("Volunteer details unavailable", null, null));
    }

    public ShelterInfo shelter() {
        UUID shelterId = request.getSelectedShelterID();
        if (shelterId == null) return null;
        return DataLoader.getShelters().stream()
                .filter(shelter -> shelterId.equals(shelter.getId()))
                .findFirst()
                .map(shelter -> new ShelterInfo(shelter.getName(), formatAddress(shelter.getLocation())))
                .orElse(new ShelterInfo("Shelter details unavailable", null));
    }

    public Map<RequestDisplayStatus, LocalDateTime> milestones() {
        Map<RequestDisplayStatus, LocalDateTime> milestones = new EnumMap<>(RequestDisplayStatus.class);
        if (submittedAt != null) milestones.put(RequestDisplayStatus.SUBMITTED, submittedAt);
        return Collections.unmodifiableMap(milestones);
    }

    public HelpRequest modelRequest() {
        return request;
    }

    private static String format(String value) {
        if (value == null || value.isEmpty()) return "Not specified";
        return java.util.Arrays.stream(value.toLowerCase().split("_"))
                .map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1))
                .collect(Collectors.joining(" "));
    }

    private static void append(StringBuilder target, String value) {
        if (value != null && !value.isBlank()) {
            if (target.length() > 0) target.append(", ");
            target.append(value);
        }
    }

    private static String formatAddress(Location location) {
        if (location == null) return null;
        StringBuilder address = new StringBuilder();
        append(address, location.getStreetAddress());
        append(address, location.getCity());
        append(address, location.getState());
        append(address, location.getZipcode());
        return address.toString();
    }

    public static final class VolunteerInfo {
        private final String name;
        private final String phone;
        private final String email;

        public VolunteerInfo(String name, String phone, String email) {
            this.name = name;
            this.phone = phone;
            this.email = email;
        }

        public String name() { return name; }
        public String phone() { return phone; }
        public String email() { return email; }
    }

    public static final class ShelterInfo {
        private final String name;
        private final String address;

        public ShelterInfo(String name, String address) {
            this.name = name;
            this.address = address;
        }

        public String name() { return name; }
        public String address() { return address; }
    }
}
