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
            if (volunteer.isAvailability() && !volunteer.isDispatched()) {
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
                System.out.println(ShelterManager.viewShelter(id));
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
        // Requests submitted since the app started may not be in the file yet.
        HelpRequest submitted = requestManager.getRequest(requestID);
        if (submitted != null) {
            return submitted.getRequestStatus();
        }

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

    /**
     * Saves changes to a user's account in the file for that account type and keeps
     * the other copies of the account held in memory up to date.
     * @param user the changed user
     * @return true if the account was saved, false otherwise
     */
    public boolean saveUserChanges(User user) {
        if (user == null || user.getUserId() == null) {
            return false;
        }
        accountManager.updateUser(user);
        return persistUser(syncAccountCopies(user));
    }

    /**
     * Updates and saves the details a user can edit from My Account.
     * If saving fails, the account keeps its previous details.
     * @param user the user to update
     * @param firstName the new first name
     * @param lastName the new last name
     * @param email the new email address
     * @param phone the new phone number
     * @param location the new location, or null if no address was given
     * @param notificationPreference how the user wants to be notified
     * @param emergencyContacts the user's emergency contacts
     * @return true if the changes were saved, false otherwise
     */
    public boolean updateProfile(User user, String firstName, String lastName, String email, String phone,
            Location location, NotificationType notificationPreference, ArrayList<String> emergencyContacts) {
        if (user == null) {
            return false;
        }
        String oldFirstName = user.getFirstName();
        String oldLastName = user.getLastName();
        String oldEmail = user.getEmail();
        String oldPhone = user.getPhone();
        Location oldLocation = user.getLocation();
        NotificationType oldPreference = user.getNotificationPreference();
        ArrayList<String> oldContacts = user.getEmergencyContacts() == null
                ? new ArrayList<String>()
                : new ArrayList<String>(user.getEmergencyContacts());

        user.updateProfile(firstName, lastName, email, phone, location, notificationPreference, emergencyContacts);
        if (saveUserChanges(user)) {
            return true;
        }
        user.updateProfile(oldFirstName, oldLastName, oldEmail, oldPhone, oldLocation, oldPreference, oldContacts);
        syncAccountCopies(user);
        return false;
    }

    /**
     * Changes and saves a user's password. If saving fails, the old password stays in place.
     * @param user the user changing their password
     * @param currentPassword the password the user has now
     * @param newPassword the password to use from now on
     * @return true if the new password was saved, false if the current password
     *         is wrong or saving failed
     */
    public boolean changePassword(User user, String currentPassword, String newPassword) {
        if (user == null || !user.changePassword(currentPassword, newPassword)) {
            return false;
        }
        if (saveUserChanges(user)) {
            return true;
        }
        user.changePassword(newPassword, currentPassword);
        syncAccountCopies(user);
        return false;
    }

    /**
     * Checks whether a user still has requests that are not completed, canceled, or denied.
     * @param user the user to check
     * @return true if at least one of the user's requests is still open
     */
    public boolean hasOpenRequests(User user) {
        if (user == null || user.getUserId() == null) {
            return false;
        }
        for (HelpRequest request : requestManager.getRequests()) {
            if (request.getUser() != null && user.getUserId().equals(request.getUser().getUserId())
                    && !volunteerManager.isClosed(request)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Turns the signed-in aid requester into a volunteer that keeps the same ID, sign-in,
     * and contact details. The volunteer starts unverified, so a coordinator must approve
     * the account before it can accept requests.
     * @param requester the signed-in aid requester
     * @param skills the volunteer's skills
     * @param travelDistance how many miles the volunteer is willing to travel
     * @param supplies supplies or vehicles the volunteer can bring
     * @param availability true if the volunteer is available now
     * @return the new volunteer, or null if the account could not be saved and nothing changed
     * @throws IllegalStateException if the requester cannot become a volunteer right now
     */
    public Volunteer becomeVolunteer(AidRequester requester, ArrayList<String> skills, double travelDistance,
            ArrayList<String> supplies, boolean availability) {
        if (requester == null || accountManager.getCurrentUser() != requester) {
            throw new IllegalStateException("Sign in to your account again before registering as a volunteer.");
        }
        if (hasOpenRequests(requester)) {
            throw new IllegalStateException("You still have open help requests. Wait until they are completed, "
                    + "or cancel them from My Requests, before registering as a volunteer.");
        }
        if (requester.getLocation() == null) {
            throw new IllegalStateException("Add your home address with Edit Profile first. "
                    + "Volunteers are matched to nearby requests by distance.");
        }
        if (!Double.isFinite(travelDistance) || travelDistance <= 0) {
            throw new IllegalArgumentException("Enter how many miles you are willing to travel.");
        }

        Volunteer volunteer = new Volunteer(requester.getFirstName(), requester.getLastName(),
                requester.getUserId(), requester.getEmail(), requester.getPhone(), requester.getLocation(),
                requester.getBirthDate(), requester.getUserName(), requester.getPassword(),
                requester.getNotificationPreference(), copyList(requester.getEmergencyContacts()),
                availability, travelDistance, copyList(skills), new ArrayList<Credential>(),
                copyList(supplies), false, false, 0);

        if (!DataWriter.saveVolunteer(volunteer)) {
            return null;
        }
        if (!DataWriter.removeRequester(requester.getUserId())) {
            if (!DataWriter.removeVolunteer(volunteer.getUserId())) {
                throw new IllegalStateException("Saving failed and the new volunteer record could not be undone. "
                        + "Restart the app and check your account before trying again.");
            }
            return null;
        }
        accountManager.updateUser(volunteer);
        VolunteerManager.addVolunteer(volunteer);
        return volunteer;
    }

    /** Title of the inbox alert coordinators receive for a coordinator application. */
    private static final String COORDINATOR_APPLICATION_TITLE = "Coordinator application";

    /**
     * Checks whether a user has already sent an application for a coordinator role.
     * @param applicant the user applying
     * @param role the coordinator role applied for
     * @return true if the coordinators already received this application
     */
    public boolean hasCoordinatorApplication(User applicant, CoordinatorRole role) {
        if (applicant == null || applicant.getUserId() == null || role == null) {
            return false;
        }
        CommunicationManager communications = CommunicationManager.getInstance();
        for (Coordinator coordinator : DataLoader.getCoordinators()) {
            for (Notification notification : communications.getNotifications(coordinator)) {
                String message = notification.getMessage();
                if (COORDINATOR_APPLICATION_TITLE.equals(notification.getTitle()) && message != null
                        && message.contains(applicationAccountLine(applicant))
                        && message.contains(applicationRoleLine(role))) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Sends a coordinator application to the inbox of every coordinator account.
     * @param applicant the signed-in user applying
     * @param role the coordinator role applied for
     * @param reason why the user wants the role
     * @return true if the application was saved, false if it could not be saved
     * @throws IllegalStateException if the user cannot apply or already applied for this role
     * @throws IllegalArgumentException if the role or reason is missing
     */
    public boolean applyForCoordinator(User applicant, CoordinatorRole role, String reason) {
        if (applicant == null || applicant.getUserId() == null
                || applicant instanceof Coordinator || applicant instanceof GuestUser) {
            throw new IllegalStateException("Only requester and volunteer accounts can apply to be a coordinator.");
        }
        if (role == null) {
            throw new IllegalArgumentException("Choose the coordinator role you are applying for.");
        }
        if (reason == null || reason.trim().isEmpty()) {
            throw new IllegalArgumentException("Tell the coordinators why you want this role.");
        }
        if (hasCoordinatorApplication(applicant, role)) {
            throw new IllegalStateException("You already applied for this role. A coordinator will review it.");
        }
        ArrayList<User> coordinators = new ArrayList<User>(DataLoader.getCoordinators());
        if (coordinators.isEmpty()) {
            throw new IllegalStateException("No coordinators are available to review applications right now.");
        }
        String text = applicant.getFirstName() + " " + applicant.getLastName()
                + " (username " + applicant.getUserName() + ") applied to become a coordinator.\n"
                + applicationRoleLine(role) + "\n"
                + applicationAccountLine(applicant) + "\n"
                + "Email: " + providedText(applicant.getEmail())
                + " | Phone: " + providedText(applicant.getPhone()) + "\n"
                + "Reason: " + reason.trim();
        return CommunicationManager.getInstance().notifyUsers(coordinators, COORDINATOR_APPLICATION_TITLE, text);
    }

    private String applicationRoleLine(CoordinatorRole role) {
        return "Requested role: " + role.name();
    }

    private String applicationAccountLine(User applicant) {
        return "Account ID: " + applicant.getUserId();
    }

    /**
     * Copies a user's details into the other in-memory copies of the same account.
     * Volunteers are also held by the volunteer manager, which tracks their assignments,
     * so that copy is the one written to the file.
     * @param user the copy holding the latest details
     * @return the copy of the account that should be saved
     */
    private User syncAccountCopies(User user) {
        User record = user;
        if (user instanceof Volunteer) {
            for (Volunteer volunteer : volunteerManager.getVolunteers()) {
                if (volunteer != user && user.getUserId().equals(volunteer.getUserId())) {
                    volunteer.copyAccountDetails(user);
                    record = volunteer;
                }
            }
        }
        for (HelpRequest request : requestManager.getRequests()) {
            User owner = request.getUser();
            if (owner != null && owner != user && !(owner instanceof GuestUser)
                    && user.getUserId().equals(owner.getUserId())) {
                owner.copyAccountDetails(user);
            }
        }
        return record;
    }

    /**
     * Writes a user to the JSON file for that account type.
     * @param user the user to save
     * @return true if the user was saved, false otherwise
     */
    private boolean persistUser(User user) {
        if (user instanceof Volunteer) {
            return DataWriter.saveVolunteer((Volunteer) user);
        }
        if (user instanceof AidRequester) {
            return DataWriter.saveRequester((AidRequester) user);
        }
        if (user instanceof Coordinator) {
            return DataWriter.saveCoordinator((Coordinator) user);
        }
        return false;
    }

    private static String providedText(String value) {
        return value == null || value.trim().isEmpty() ? "Not provided" : value.trim();
    }

    private static ArrayList<String> copyList(ArrayList<String> values) {
        return values == null ? new ArrayList<String>() : new ArrayList<String>(values);
    }

}
