package com.model;

import java.util.ArrayList;

/**
 * @author Nicolas Gauvin
 * Manages the collection of volunteers in the hurricane relief system.
 */
public class VolunteerManager {
    private static VolunteerManager instance;
    private ArrayList<Volunteer> volunteers;

    /**
     * Private constructor that loads the volunteers from the json file.
     */
    private VolunteerManager() {
        volunteers = new ArrayList<>();
        ArrayList<Volunteer> users = DataLoader.getVolunteers();

        for (Volunteer user : users) {
            volunteers.add(user);
        }
    }

    /**
     * Gets the shared VolunteerManager, creating it on first use.
     * @return the single VolunteerManager instance
     */
    public static VolunteerManager getInstance() {
        if (instance == null) {
            instance = new VolunteerManager();
        }
        return instance;
    }

    /**
     * Adds a volunteer to the manager.
     * @param volunteer Volunteer to add
     */
    public static void addVolunteer(Volunteer volunteer) {
        if (volunteer != null && !getInstance().volunteers.contains(volunteer)) {
            getInstance().volunteers.add(volunteer);
        }
    }

    /**
     * Removes a volunteer from the manager.
     * @param volunteer Volunteer to remove
     */
    public static void removeVolunteer(Volunteer volunteer) {
        if (volunteer != null) {
            getInstance().volunteers.remove(volunteer);
        }
    }

    /**
     * Assigns a volunteer to a help request.
     * @param volunteer Volunteer to assign
     * @param request Help request to assign them to
     */
    public static void assignVolunteer(Volunteer volunteer, HelpRequest request) {
        if (volunteer == null || request == null) {
            System.out.println("Volunteer and request cannot be null.");
            return;
        }

        if (!volunteer.isAvailability() || volunteer.isDispatched()) {
            System.out.println("Volunteer is not available for this request.");
            return;
        }

        if (request.getRequestStatus() == RequestStatus.CANCELED ||
            request.getRequestStatus() == RequestStatus.COMPLETED) {
            System.out.println("Cannot assign a volunteer to a canceled or completed request.");
            return;
        }

        volunteer.setDispatched(true);
        request.setRequestStatus(RequestStatus.ASSIGNED);
        request.setAssignedVolunteerID(volunteer.getUserId());
        System.out.println("Volunteer " + volunteer.getFirstName() + " was assigned to the request.");
    }

    /**
     * Gets the list of volunteers.
     * @return ArrayList of volunteers
     */
    public ArrayList<Volunteer> getVolunteers() {
        return volunteers;
    }

    /**
     * Finds the volunteer's current request. Closed requests stay in their history.
     */
    public HelpRequest getCurrentAssignment(Volunteer volunteer) {
        if (volunteer == null) {
            return null;
        }
        for (HelpRequest request : RequestManager.getInstance().getRequests()) {
            if (volunteer.getUserId().equals(request.getAssignedVolunteerID()) && !isClosed(request)) {
                return request;
            }
        }
        return null;
    }

    /**
     * Finds requests that a coordinator has made ready for volunteers.
     */
    public ArrayList<HelpRequest> getOpenRequests() {
        ArrayList<HelpRequest> result = new ArrayList<HelpRequest>();
        for (HelpRequest request : RequestManager.getInstance().getRequests()) {
            if (request.getAssignedVolunteerID() == null
                    && (request.getRequestStatus() == RequestStatus.APPROVED
                    || request.getRequestStatus() == RequestStatus.AWAITING_ASSIGNMENT)) {
                result.add(request);
            }
        }
        return result;
    }

    /**
     * Finds suitable requests and puts the closest ones first.
     */
    public ArrayList<HelpRequest> getRecommendedRequests(Volunteer volunteer) {
        ArrayList<HelpRequest> result = new ArrayList<HelpRequest>();
        for (HelpRequest request : getOpenRequests()) {
            if (getQualificationProblem(volunteer, request).isEmpty()) {
                result.add(request);
            }
        }
        for (int i = 0; i < result.size() - 1; i++) {
            for (int j = 0; j < result.size() - 1 - i; j++) {
                HelpRequest first = result.get(j);
                HelpRequest second = result.get(j + 1);
                double firstDistance = getDistanceMiles(volunteer.getLocation(), first.getLocation());
                double secondDistance = getDistanceMiles(volunteer.getLocation(), second.getLocation());
                if (firstDistance > secondDistance || (firstDistance == secondDistance
                        && urgencyRank(first) < urgencyRank(second))) {
                    result.set(j, second);
                    result.set(j + 1, first);
                }
            }
        }
        return result;
    }

    /**
     * Explains the skill, credential, and travel-radius checks used in recommendations.
     */
    public String getMatchReason(Volunteer volunteer, HelpRequest request) {
        String problem = getQualificationProblem(volunteer, request);
        if (!problem.isEmpty()) {
            return problem;
        }
        String distance = String.format("%.1f miles away (straight-line estimate). ",
                getDistanceMiles(volunteer.getLocation(), request.getLocation()));
        String reason = "Your skills or valid credentials match "
                + request.getAssistanceType().name().toLowerCase().replace('_', ' ') + ".";
        if (volunteer.getTravelDistance() > 0) {
            reason += " Within your " + volunteer.getTravelDistance() + " mile travel radius.";
        }
        return distance + reason;
    }

    /**
     * Gives the reason acceptance is blocked, or an empty string when it is allowed.
     */
    public String getAcceptanceProblem(Volunteer volunteer, HelpRequest request) {
        if (volunteer == null || request == null) {
            return "A volunteer and request are required.";
        }
        if (!RequestManager.getInstance().getRequests().contains(request)) {
            return "This request is no longer available. Refresh the dashboard.";
        }
        if (request.getAssignedVolunteerID() != null) {
            return "This request already has an assigned volunteer.";
        }
        if (request.getRequestStatus() != RequestStatus.APPROVED
                && request.getRequestStatus() != RequestStatus.AWAITING_ASSIGNMENT) {
            return "A coordinator must approve this request before you can accept it.";
        }
        if (!volunteer.isAvailability()) {
            return "You are marked unavailable. Update your availability before accepting.";
        }
        if (getCurrentAssignment(volunteer) != null || volunteer.isDispatched()) {
            return "Finish or release your current assignment before accepting another.";
        }
        return getQualificationProblem(volunteer, request);
    }

    private String getQualificationProblem(Volunteer volunteer, HelpRequest request) {
        if (volunteer == null || request == null || !volunteer.isVerified()) {
            return "Volunteer approval is required before accepting requests.";
        }
        if (!Coordinator.isQualified(volunteer, request.getAssistanceType())) {
            return "Your profile needs the matching specialty or a valid professional credential.";
        }
        double miles = getDistanceMiles(volunteer.getLocation(), request.getLocation());
        if (!Double.isFinite(miles)) {
            return "Saved coordinates are needed to check the volunteer's travel radius.";
        }
        if (volunteer.getTravelDistance() > 0 && miles > volunteer.getTravelDistance()) {
            return "Outside your travel radius (straight-line distance).";
        }
        return "";
    }

    /**
     * Claims a request and saves both records, reverting a failed save.
     */
    public boolean acceptRequest(Volunteer volunteer, HelpRequest request) {
        String problem = getAcceptanceProblem(volunteer, request);
        if (!problem.isEmpty()) {
            throw new IllegalStateException(problem);
        }
        return saveAssignment(volunteer, request, RequestStatus.ASSIGNED, volunteer.getUserId(), true);
    }

    /**
     * Moves the assigned volunteer through travel, arrival, and assistance in order.
     */
    public boolean updateAssignment(Volunteer volunteer, HelpRequest request, RequestStatus next) {
        requireAssignment(volunteer, request);
        RequestStatus current = request.getRequestStatus();
        boolean valid = current == RequestStatus.ASSIGNED && next == RequestStatus.EN_ROUTE
                || current == RequestStatus.EN_ROUTE && next == RequestStatus.ARRIVED
                || current == RequestStatus.ARRIVED && next == RequestStatus.IN_PROGRESS;
        if (!valid) {
            throw new IllegalStateException("Use the next assignment step shown on the screen.");
        }
        return saveAssignment(volunteer, request, next, volunteer.getUserId(), true);
    }

    /**
     * Releases a request before arrival so another volunteer can accept it.
     */
    public boolean releaseAssignment(Volunteer volunteer, HelpRequest request) {
        requireAssignment(volunteer, request);
        if (request.getRequestStatus() != RequestStatus.ASSIGNED
                && request.getRequestStatus() != RequestStatus.EN_ROUTE) {
            throw new IllegalStateException("After arrival, ask a coordinator for additional help.");
        }
        return saveAssignment(volunteer, request, RequestStatus.AWAITING_ASSIGNMENT, null, false);
    }

    private void requireAssignment(Volunteer volunteer, HelpRequest request) {
        if (volunteer == null || request == null || isClosed(request)
                || !RequestManager.getInstance().getRequests().contains(request)
                || !volunteer.getUserId().equals(request.getAssignedVolunteerID())) {
            throw new IllegalStateException("Only the assigned volunteer can update this active request.");
        }
    }

    private boolean saveAssignment(Volunteer volunteer, HelpRequest request, RequestStatus status,
            java.util.UUID volunteerID, boolean dispatched) {
        RequestStatus oldStatus = request.getRequestStatus();
        java.util.UUID oldID = request.getAssignedVolunteerID();
        boolean oldDispatched = volunteer.isDispatched();
        request.setRequestStatus(status);
        request.setAssignedVolunteerID(volunteerID);
        volunteer.setDispatched(dispatched);
        if (!DataWriter.saveRequest(request)) {
            request.setRequestStatus(oldStatus);
            request.setAssignedVolunteerID(oldID);
            volunteer.setDispatched(oldDispatched);
            return false;
        }
        if (!DataWriter.saveVolunteer(volunteer)) {
            request.setRequestStatus(oldStatus);
            request.setAssignedVolunteerID(oldID);
            volunteer.setDispatched(oldDispatched);
            if (!DataWriter.saveRequest(request)) {
                throw new IllegalStateException("Saving failed and the request could not be restored. "
                        + "Restart the app and check the saved assignment before trying again.");
            }
            return false;
        }
        return true;
    }

    /**
     * Keeps the busy flag consistent when a requester cancels or a coordinator closes a request.
     */
    public boolean refreshDispatchStatus(Volunteer volunteer) {
        boolean dispatched = getCurrentAssignment(volunteer) != null;
        if (volunteer.isDispatched() == dispatched) {
            return true;
        }
        volunteer.setDispatched(dispatched);
        if (!DataWriter.saveVolunteer(volunteer)) {
            volunteer.setDispatched(!dispatched);
            return false;
        }
        return true;
    }

    /**
     * Calculates miles from coordinates without describing them as driving distance.
     */
    public double getDistanceMiles(Location from, Location to) {
        if (!hasCoordinates(from) || !hasCoordinates(to)) {
            return Double.NaN;
        }
        double latitude = Math.toRadians(to.getLatitude() - from.getLatitude());
        double longitude = Math.toRadians(to.getLongitude() - from.getLongitude());
        double a = Math.sin(latitude / 2) * Math.sin(latitude / 2)
                + Math.cos(Math.toRadians(from.getLatitude())) * Math.cos(Math.toRadians(to.getLatitude()))
                * Math.sin(longitude / 2) * Math.sin(longitude / 2);
        return 3958.8 * 2 * Math.asin(Math.sqrt(Math.min(1, a)));
    }

    private boolean hasCoordinates(Location location) {
        return location != null && Double.isFinite(location.getLatitude())
                && Double.isFinite(location.getLongitude()) && Math.abs(location.getLatitude()) <= 90
                && Math.abs(location.getLongitude()) <= 180
                && (location.getLatitude() != 0 || location.getLongitude() != 0);
    }

    private int urgencyRank(HelpRequest request) {
        if (request.getUrgency() == Urgency.URGENT_PRIORITY) { return 4; }
        if (request.getUrgency() == Urgency.HIGH_PRIORITY) { return 3; }
        if (request.getUrgency() == Urgency.MODERATE_PRIORITY) { return 2; }
        return 1;
    }

    /**
     * Checks whether a request belongs in history instead of the active assignment.
     */
    public boolean isClosed(HelpRequest request) {
        return request.getRequestStatus() == RequestStatus.COMPLETED
                || request.getRequestStatus() == RequestStatus.CANCELED
                || request.getRequestStatus() == RequestStatus.DENIED;
    }
}
