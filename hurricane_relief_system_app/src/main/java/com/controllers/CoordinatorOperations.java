package com.controllers;

import com.model.*;

import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** Role-checked coordinator operations, independent of JavaFX for testing. */
public final class CoordinatorOperations {
    public interface Persistence {
        boolean request(HelpRequest value);
        boolean volunteer(Volunteer value);
        boolean shelter(Shelter value);
    }
    private final Supplier<User> session;
    private final List<Volunteer> volunteers;
    private final List<HelpRequest> requests;
    private final List<Shelter> shelters;
    private final Persistence persistence;

    public CoordinatorOperations(Supplier<User> session, List<Volunteer> volunteers,
            List<HelpRequest> requests, List<Shelter> shelters, Persistence persistence) {
        this.session = Objects.requireNonNull(session);
        this.volunteers = Objects.requireNonNull(volunteers);
        this.requests = Objects.requireNonNull(requests);
        this.shelters = Objects.requireNonNull(shelters);
        this.persistence = Objects.requireNonNull(persistence);
    }

    public static CoordinatorOperations live() {
        return new CoordinatorOperations(
            () -> HurricaneReliefApplication.getInstance().getCurrentUser(),
            VolunteerManager.getInstance().getVolunteers(),
            RequestManager.getInstance().getRequests(), DataLoader.getShelters(),
            new Persistence() {
                public boolean request(HelpRequest r) { return DataWriter.saveRequest(r); }
                public boolean volunteer(Volunteer v) { return DataWriter.saveVolunteer(v); }
                public boolean shelter(Shelter s) { return DataWriter.saveShelter(s); }
            });
    }

    public Coordinator require(CoordinatorRole role) {
        User user = session.get();
        if (!(user instanceof Coordinator) || ((Coordinator) user).getRole() != role)
            throw new SecurityException("Sign in as a " + role.name().toLowerCase(Locale.US) + " coordinator.");
        return (Coordinator) user;
    }
    public List<Volunteer> volunteers() {
        require(CoordinatorRole.VOLUNTEER);
        return new ArrayList<>(volunteers);
    }
    public List<HelpRequest> requests() {
        require(CoordinatorRole.VOLUNTEER);
        return requests.stream().filter(r -> !closed(r))
            .sorted(Comparator.comparingInt((HelpRequest r) -> r.getUrgency() == null ? -1 : r.getUrgency().ordinal())
                .reversed().thenComparing(r -> r.getRequestID().toString()))
            .collect(Collectors.toList());
    }
    public static boolean closed(HelpRequest r) {
        return r.getRequestStatus() == RequestStatus.COMPLETED
            || r.getRequestStatus() == RequestStatus.DENIED || r.getRequestStatus() == RequestStatus.CANCELED;
    }
    public static boolean pending(HelpRequest r) {
        return r.getRequestStatus() == RequestStatus.PENDING_REVIEW
            || r.getRequestStatus() == RequestStatus.APPROVED
            || r.getRequestStatus() == RequestStatus.AWAITING_ASSIGNMENT;
    }
    public static boolean activeVolunteer(Volunteer v) {
        return v.isAvailability() || v.isDispatched();
    }

    private HelpRequest request(UUID id) {
        return requests.stream().filter(r -> r.getRequestID().equals(id)).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("The request is no longer available. Refresh the dashboard."));
    }
    private boolean busy(Volunteer v) {
        return v.isDispatched() || requests.stream().anyMatch(r -> !closed(r)
            && v.getUserId().equals(r.getAssignedVolunteerID()));
    }
    private boolean eligible(Coordinator actor, Volunteer v, HelpRequest r) {
        return v.isAvailability() && v.isVerified() && !busy(v)
            && qualified(v, r.getAssistanceType());
    }

    public static final class Candidate {
        private final Volunteer volunteer;
        private final double miles;
        private Candidate(Volunteer volunteer, double miles) { this.volunteer = volunteer; this.miles = miles; }
        public Volunteer volunteer() { return volunteer; }
        public double miles() { return miles; }
        public String distance() {
            return Double.isFinite(miles) ? String.format(Locale.US, "%.1f mi estimated", miles) : "Distance unavailable";
        }
    }
    /** Required qualifications first; equally qualified responders sort by estimated distance. */
    public List<Candidate> candidates(UUID requestId) {
        Coordinator actor = require(CoordinatorRole.VOLUNTEER);
        HelpRequest r = request(requestId);
        if (!pending(r) || r.getAssignedVolunteerID() != null) return List.of();
        return volunteers.stream().filter(v -> eligible(actor, v, r))
            .map(v -> new Candidate(v, estimatedMiles(v.getLocation(), r.getLocation())))
            .sorted(Comparator.comparingDouble(Candidate::miles)
                .thenComparing(c -> c.volunteer().getUserId().toString())).collect(Collectors.toList());
    }
    public void assign(UUID requestId, UUID volunteerId) {
        Coordinator actor = require(CoordinatorRole.VOLUNTEER);
        HelpRequest r = request(requestId);
        Volunteer v = volunteers.stream().filter(item -> item.getUserId().equals(volunteerId)).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("The volunteer is no longer available."));
        if (!pending(r) || r.getAssignedVolunteerID() != null || !eligible(actor, v, r))
            throw new IllegalStateException("The request or volunteer changed. Refresh before assigning.");
        RequestStatus oldStatus = r.getRequestStatus();
        UUID oldVolunteer = r.getAssignedVolunteerID();
        boolean oldDispatched = v.isDispatched();
        VolunteerManager.assignVolunteer(v, r);
        if (!v.getUserId().equals(r.getAssignedVolunteerID()) || !v.isDispatched())
            throw new IllegalStateException("The volunteer could not be assigned.");
        boolean volunteerSaved = persistence.volunteer(v);
        boolean requestSaved = volunteerSaved && persistence.request(r);
        if (!requestSaved) {
            r.setRequestStatus(oldStatus);
            r.setAssignedVolunteerID(oldVolunteer);
            v.setDispatched(oldDispatched);
            boolean restored = persistence.volunteer(v);
            // A failed file write may have partially written the request file.
            if (volunteerSaved) restored = persistence.request(r) && restored;
            throw new IllegalStateException(restored
                ? "The assignment could not be saved. No assignment was applied."
                : "Saving failed and disk recovery was incomplete. Check the data files before retrying.");
        }
    }

    public List<Shelter> shelters() {
        Coordinator actor = require(CoordinatorRole.SHELTER);
        return shelters.stream().filter(s -> s.isManagedBy(actor)).collect(Collectors.toList());
    }
    private Shelter ownedShelter(UUID id) {
        Coordinator actor = require(CoordinatorRole.SHELTER);
        Shelter s = shelters.stream().filter(item -> item.getId().equals(id)).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Shelter not found."));
        if (!s.isManagedBy(actor)) throw new SecurityException("This shelter is managed by another coordinator.");
        return s;
    }
    public List<PersonalRequest> incoming(UUID shelterId) {
        ownedShelter(shelterId);
        return requests.stream().filter(r -> r instanceof PersonalRequest && !closed(r)
            && shelterId.equals(r.getSelectedShelterID())).map(r -> (PersonalRequest) r)
            .collect(Collectors.toList());
    }
    public boolean checkedIn(UUID shelterId, PersonalRequest r) {
        Shelter s = ownedShelter(shelterId);
        // Support old files written before check-in IDs were recorded.
        return !r.getHouseholdMembers().isEmpty() && s.getOccupants().containsAll(r.getHouseholdMembers());
    }
    public void updateShelter(UUID id, int capacity, int occupancy,
            int petCapacity, int petOccupancy, boolean petFriendly, boolean power,
            boolean medical, ShelterStatus status, List<String> accessibility) {
        Shelter s = ownedShelter(id);
        if (status == null) throw new IllegalArgumentException("Choose a shelter status.");
        if (capacity < 1 || occupancy < 0 || occupancy > capacity
                || petCapacity < 0 || petOccupancy < 0 || petOccupancy > petCapacity)
            throw new IllegalArgumentException("Capacity must cover occupancy. Counts cannot be negative.");
        if (occupancy < s.getOccupants().size() || petOccupancy < s.getPets().size())
            throw new IllegalArgumentException("Occupancy cannot be less than the recorded occupants or pets.");
        if (!petFriendly && petOccupancy > 0)
            throw new IllegalArgumentException("A shelter with checked-in pets must remain pet friendly.");
        ShelterSnapshot before = new ShelterSnapshot(s);
        s.setCapacity(capacity); s.setCurrentoccupancy(occupancy);
        s.setPetSpace(petCapacity, petOccupancy); s.setPetFriendly(petFriendly);
        s.setPower(power); s.setMedicalStaff(medical);
        s.setStatus(status == ShelterStatus.OPEN && occupancy == capacity ? ShelterStatus.FULL : status);
        s.getAccessibilityInfo().clear();
        if (accessibility != null) s.getAccessibilityInfo().addAll(accessibility);
        if (!persistence.shelter(s)) {
            before.restore(s);
            boolean restored = persistence.shelter(s);
            throw new IllegalStateException(restored ? "Shelter changes could not be saved."
                : "Saving failed and disk recovery was incomplete. Check the shelter data before retrying.");
        }
    }
    public void checkIn(UUID shelterId, UUID requestId) {
        Shelter s = ownedShelter(shelterId);
        HelpRequest value = request(requestId);
        if (!(value instanceof PersonalRequest) || closed(value) || !shelterId.equals(value.getSelectedShelterID()))
            throw new IllegalStateException("This household is not assigned to this shelter.");
        PersonalRequest r = (PersonalRequest) value;
        if (checkedIn(shelterId, r)) throw new IllegalStateException("This household is already checked in.");
        if (r.getHouseholdSize() < 1 || r.getPets() < 0
                || r.getHouseholdMembers().size() != r.getHouseholdSize()
                || r.getHouseholdMembers().stream().anyMatch(n -> n == null || n.isBlank()))
            throw new IllegalStateException("Enter a name for every household member in the request before check-in.");
        ShelterSnapshot before = new ShelterSnapshot(s);
        if (!s.checkIn(r)) throw new IllegalStateException("Check-in could not be completed. Check shelter status, capacity, and pet space.");
        if (!persistence.shelter(s)) {
            before.restore(s);
            boolean restored = persistence.shelter(s);
            throw new IllegalStateException(restored ? "Check-in could not be saved."
                : "Saving failed and disk recovery was incomplete. Check the shelter data before retrying.");
        }
    }
    private static final class ShelterSnapshot {
        final int capacity, occupancy, petCapacity, petOccupancy;
        final boolean petFriendly, power, medical;
        final ShelterStatus status;
        final ArrayList<String> occupants, pets, accessibility;
        ShelterSnapshot(Shelter s) {
            capacity=s.getCapacity(); occupancy=s.getCurrentOccupancy();
            petCapacity=s.getPetCapacity(); petOccupancy=s.getCurrentPetOccupancy();
            petFriendly=s.isPetFriendly(); power=s.hasPower(); medical=s.hasMedicalStaff(); status=s.getStatus();
            occupants=new ArrayList<>(s.getOccupants()); pets=new ArrayList<>(s.getPets());
            accessibility=new ArrayList<>(s.getAccessibilityInfo());
        }
        void restore(Shelter s) {
            s.setCapacity(capacity); s.setCurrentoccupancy(occupancy);
            s.setPetSpace(petCapacity,petOccupancy); s.setPetFriendly(petFriendly);
            s.setPower(power); s.setMedicalStaff(medical); s.setStatus(status);
            s.setOccupants(occupants); s.setPets(pets);
            s.getAccessibilityInfo().clear(); s.getAccessibilityInfo().addAll(accessibility);
        }
    }
    /** Mirrors Coordinator's existing qualification rules without changing that model. */
    public static boolean qualified(Volunteer v, AssistanceType type) {
        if (v == null || type == null) return false;
        switch (type) {
            case MEDICAL: case CHILD_INJURY:
                return credential(v, CredentialType.EMT, CredentialType.PARAMEDIC, CredentialType.NURSE, CredentialType.DOCTOR);
            case RESCUE: case FLOOD:
                return credential(v, CredentialType.SEARCH_AND_RESCUE, CredentialType.FIREFIGHTER);
            case FOOD_SUPPLY: return skill(v, "Food Distribution");
            case SHELTER: return skill(v, "Shelter Assistance");
            case PROPERTY_DAMAGE: return skill(v, "Construction") || skill(v, "Debris Removal");
            case TRANSPORT: return skill(v, "Transportation");
            case MEDICAL_SUPPLIES: return skill(v, "Medical Supply Delivery");
            case PET_INJURY: return skill(v, "Animal Care");
            default: return false;
        }
    }
    private static boolean credential(Volunteer v, CredentialType... types) {
        return v.getCredentials() != null && v.getCredentials().stream().anyMatch(c -> c != null
            && Arrays.asList(types).contains(c.getType()) && "Valid".equalsIgnoreCase(c.getStatus()));
    }
    private static boolean skill(Volunteer v, String skill) {
        return v.getSkills() != null && v.getSkills().stream().anyMatch(s -> s != null && skill.equalsIgnoreCase(s.trim()));
    }
    /** Haversine miles, never driving distance. Missing/invalid coordinates sort last. */
    static double estimatedMiles(Location a, Location b) {
        if (!validCoordinates(a) || !validCoordinates(b)) return Double.POSITIVE_INFINITY;
        double lat = Math.toRadians(b.getLatitude()-a.getLatitude());
        double lon = Math.toRadians(b.getLongitude()-a.getLongitude());
        double h = Math.pow(Math.sin(lat/2),2) + Math.cos(Math.toRadians(a.getLatitude()))
            * Math.cos(Math.toRadians(b.getLatitude())) * Math.pow(Math.sin(lon/2),2);
        return 3958.7613 * 2 * Math.asin(Math.sqrt(Math.max(0, Math.min(1,h))));
    }
    private static boolean validCoordinates(Location l) {
        return l != null && Double.isFinite(l.getLatitude()) && Double.isFinite(l.getLongitude())
            && Math.abs(l.getLatitude()) <= 90 && Math.abs(l.getLongitude()) <= 180
            && !(l.getLatitude() == 0 && l.getLongitude() == 0);
    }
}
