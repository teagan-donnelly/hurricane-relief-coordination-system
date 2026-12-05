package com.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The main application class for managing hurricane relief operations.
 * @author APR
 */
public class HurricaneReliefApplication {

    private static HurricaneReliefApplication instance;

    private RequestManager requestManager;
    private VolunteerManager volunteerManager;
    private ShelterManager shelterManager;
    private AccountManager accountManager;

    /**
     * Private constructor to enforce singleton pattern.
     * Initializes the managers for requests, volunteers, shelters, and accounts.
     */

    private HurricaneReliefApplication() {
        requestManager = RequestManager.getInstance();
        volunteerManager = VolunteerManager.getInstance();
        shelterManager = new ShelterManager();
        accountManager = new AccountManager(DataLoader.getAllUsers());
    }

    /**
     * Returns the singleton instance of the HurricaneReliefApplication.
     * @return the singleton instance of the HurricaneReliefApplication
     */

    public static HurricaneReliefApplication getInstance() {
        return instance != null ? instance : (instance = new HurricaneReliefApplication());
    }

    /**
     * Submits a help request to the system.
     * @param requestID the unique identifier for the help request
     * @param requestType the type of the help request
     * @param user the user who submitted the request
     * @param comment a comment describing the help needed
     * @param assistanceType the type of assistance required
     * @param urgency the urgency level of the request
     * @param requestStatus the current status of the request
     * @param location the location where help is needed
     * @param photo an optional photo related to the request
     */

    public void submitHelpRequest(UUID requestID, RequestType requestType, User user, String comment,
        AssistanceType assistanceType, Urgency urgency, RequestStatus requestStatus,
        Location location, String photo) {

        HelpRequest helpRequest = new HelpRequest(requestID, requestType, user, comment,
            assistanceType, urgency, requestStatus, location, photo);
        requestManager.addRequest(helpRequest);

    }

    /**
     * Finds and returns a list of available volunteers in the system.
     * @return a list of available volunteers
     */

    public List<Volunteer> findAvailableVolunteers() {
        ArrayList<Volunteer> volunteers = DataLoader.getVolunteers();
        ArrayList<Volunteer> availableVolunteers = new ArrayList<>();
        for (Volunteer volunteer : volunteers) {
            if (volunteer.isAvailability()) {
                availableVolunteers.add(volunteer);
            }
        }
        return availableVolunteers;
    }

    /**
     * Finds and returns a list of available shelters in the system.
     * @return a list of available shelters
     */

    public List<Shelter> findShelters() {
        ArrayList<Shelter> shelters = DataLoader.getShelters();
        ArrayList<Shelter> availableShelters = new ArrayList<>();
        for (Shelter shelter : shelters) {
            if (shelter.getStatus() == ShelterStatus.OPEN) {
                availableShelters.add(shelter);
            }
        }
        return availableShelters;
    }

    /** Adds and saves a new aid requester account. */
    public boolean registerRequester(AidRequester requester) {
        if (requester == null || requester.getUserName() == null || requester.getUserName().trim().isEmpty()) {
            return false;
        }
        for (User user : accountManager.getUsers()) {
            if (requester.getUserName().equalsIgnoreCase(user.getUserName())) {
                return false;
            }
        }

        accountManager.addUser(requester);
        if (DataWriter.saveRequester(requester)) {
            return true;
        }
        accountManager.deleteUser(requester);
        return false;
    }

    /**
     * Saves changes to an existing account. The updated user keeps the same ID.
     * This is also used when an account changes type, like an aid requester
     * registering as a volunteer, so the old record is removed from its file.
     * @param updated the account with the new information
     * @return true if the account was saved, false otherwise
     */
    public boolean updateAccount(User updated) {
        if (updated == null || updated.getUserId() == null) {
            return false;
        }
        User old = null;
        for (User user : accountManager.getUsers()) {
            if (user.getUserId().equals(updated.getUserId())) {
                old = user;
            }
        }
        if (old == null) {
            return false;
        }
        for (User user : accountManager.getUsers()) {
            if (user != old && user.getUserName() != null
                    && user.getUserName().equalsIgnoreCase(updated.getUserName())) {
                return false;
            }
        }

        boolean saved;
        if (updated instanceof Volunteer) {
            saved = DataWriter.saveVolunteer((Volunteer) updated);
        } else if (updated instanceof Coordinator) {
            saved = DataWriter.saveCoordinator((Coordinator) updated);
        } else if (updated instanceof AidRequester) {
            saved = DataWriter.saveRequester((AidRequester) updated);
        } else {
            return false;
        }
        if (!saved) {
            return false;
        }
        if (old.getClass() != updated.getClass()) {
            removeSavedAccount(old);
        }

        accountManager.updateUser(updated);
        // The volunteer manager keeps its own list, so swap the volunteer there too.
        ArrayList<Volunteer> volunteers = VolunteerManager.getInstance().getVolunteers();
        for (int i = volunteers.size() - 1; i >= 0; i--) {
            if (volunteers.get(i).getUserId().equals(updated.getUserId())) {
                volunteers.remove(i);
            }
        }
        if (updated instanceof Volunteer) {
            VolunteerManager.addVolunteer((Volunteer) updated);
        }
        return true;
    }

    /**
     * Removes an account from the JSON file for its old account type.
     * @param old the account to remove
     */
    private void removeSavedAccount(User old) {
        String file = AppConstants.REQUESTER_JSON;
        if (old instanceof Volunteer) {
            file = AppConstants.VOLUNTEER_JSON;
        } else if (old instanceof Coordinator) {
            file = AppConstants.COORDINATOR_JSON;
        }
        DataWriter.removeRecord(file, AppConstants.USER_ID, old.getUserId().toString());
    }

    /**
     * Registers a new user in the system.
     * @param type the type of user to register
     * @param firstName the first name of the user
     * @param lastName the last name of the user
     * @param email the email address of the user
     * @param location the location of the user
     * @param birthDate the birth date of the user
     * @param availability the availability status of the user
     * @param travelDistance the maximum travel distance for the user
     * @param skills a list of skills possessed by the user
     * @param credentials a list of credentials for the user
     * @param supplies a list of supplies available to the user
     * @param isVerified indicates if the user is verified
     * @param isDispached indicates if the user is dispatched
     * @param volunteerHours the number of volunteer hours for the user
     * @param householdSize the size of the user's household
     * @param assistanceType the type of assistance needed by the user
     * @param pastRequests a list of past requests made by the user
     */
    public void registerUser(User type, String firstName, String lastName, String email, Location location, LocalDate birthDate,

        boolean availability, double travelDistance, ArrayList<String> skills, ArrayList<Credential> credentials,
        ArrayList<String> supplies, boolean isVerified, boolean isDispached, double volunteerHours,

        int householdSize, AssistanceType assistanceType, ArrayList<String> pastRequests) {

        accountManager.createUser(type, firstName, lastName, email, location, birthDate,
            availability, travelDistance, skills, credentials, supplies, isVerified, isDispached, volunteerHours,
            householdSize, assistanceType, pastRequests);
    }

    /**
     * Registers a new shelter if the current user is a shelter coordinator.
     * @param name the name of the shelter
     * @param id the unique identifier for the shelter
     * @param location the location of the shelter
     * @param currentOccupancy the number of people currently in the shelter
     * @param capacity the max number of people the shelter can hold
     * @param petFriendly true if the shelter allows pets
     * @param accessibilityInfo a list of accessibility info for the shelter
     * @param hasPower true if the shelter has power
     * @param status the current status of the shelter
     * @param hasMedicalStaff true if the shelter has medical staff
     * @param admin the unique identifier of the shelter admin
     */
    public void registerShelter(String name, UUID id, Location location, int currentOccupancy, int capacity,
        boolean petFriendly, ArrayList<String> accessibilityInfo, boolean hasPower, ShelterStatus status,
        boolean hasMedicalStaff, UUID admin) {

        User user = accountManager.getCurrentUser();
        if(user instanceof Coordinator) {
            Coordinator coordinator = (Coordinator) user;
            if(coordinator.getRole() == CoordinatorRole.SHELTER){
                ShelterManager.registerShelter(name, location, currentOccupancy, capacity,
                    petFriendly, accessibilityInfo, hasPower, status, hasMedicalStaff, admin);
            } else {
                System.out.println("Current user does not have access to register a shelter");
            }
        }

    }

    /**
     * Shows a shelter's info if the current user is a shelter coordinator.
     * @param id the unique identifier of the shelter
     */
    public void viewShelter(UUID id) {

        User user = accountManager.getCurrentUser();
        if(user instanceof Coordinator) {
            Coordinator coordinator = (Coordinator) user;
            if(coordinator.getRole() == CoordinatorRole.SHELTER){
                ShelterManager.viewShelter(id);
            } else {
                System.out.println("Current user does not have access to register a shelter");
            }
        }

    }

    /**
     * Edits a shelter's info if the current user is a shelter coordinator.
     * @param id the unique identifier of the shelter
     * @param currentOccupancy the change in the number of people in the shelter
     * @param petFriendly true if the shelter allows pets
     * @param currentPetOccupancy the change in the number of pets in the shelter
     * @param hasPower true if the shelter has power
     * @param status the current status of the shelter
     * @param hasMedicalStaff true if the shelter has medical staff
     */
    public void editShelter(UUID id, int currentOccupancy, boolean petFriendly, int currentPetOccupancy,
        boolean hasPower, ShelterStatus status, boolean hasMedicalStaff) {

        User user = accountManager.getCurrentUser();
        if(user instanceof Coordinator) {
            Coordinator coordinator = (Coordinator) user;
            if(coordinator.getRole() == CoordinatorRole.SHELTER){
                ShelterManager.editShelter(id, currentOccupancy, petFriendly, currentPetOccupancy,
                    hasPower, status, hasMedicalStaff);
            } else {
                System.out.println("Current user does not have access to register a shelter");
            }
        }

    }

    /**
     * Retrieves the status of a help request based on its unique identifier.
     * @param requestID the unique identifier of the help request
     * @return the status of the help request, or null if not found
     */
    public RequestStatus getRequestStatus(UUID requestID) {
        ArrayList<HelpRequest> requests = DataLoader.getRequests();

        for (HelpRequest request : requests) {
            if(request.getRequestID().equals(requestID)) return request.getRequestStatus();
        }

        System.out.println("Could not find a request matching the given ID.");
        return null;
    }

    /**
     * Attempts to log in a user with the provided credentials.
     * @param username the username of the user
     * @param password the password of the user
     * @return true if login is successful, false otherwise
     */
    public boolean login(String username, String password) {
        if (accountManager.login(username, password)) {
            System.out.println("Login successful.");
            return true;
        }
        System.out.println("Login failed. Invalid username or password.");
        return false;
    }

    /**
     * Logs out the currently logged-in user.
     */
    public void logout() {
        if (accountManager.logout()) {
            System.out.println("Logout successful.");
        } else {
            System.out.println("No user is currently logged in.");
        }
    }

    /**
     * Gets the signed-in user so screens can display that user's information.
     * @return the current user, or null if nobody is signed in
     */
    public User getCurrentUser() {
        return accountManager.getCurrentUser();
    }

}
