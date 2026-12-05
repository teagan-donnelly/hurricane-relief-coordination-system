package com.model;

import static org.junit.Assert.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.UUID;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * AI-assisted regression tests for the volunteer screens' assignment operations.
 *
 * | Test area | Reasoning |
 * | Matching | Show suitable nearby requests and explain qualification limits. |
 * | Acceptance | Keep approval, availability, and one-assignment restrictions. |
 * | Saving | Reload assignments and restore state when a write fails. |
 * | Progress | Only the assigned volunteer can advance the next valid step. |
 * | Release | Return an unstarted trip to the open list without abandoning an arrival. |
 */
public class VolunteerWorkflowTest {
    private RequestManager requests;
    private VolunteerManager volunteers;
    private ArrayList<HelpRequest> oldRequests;
    private ArrayList<Volunteer> oldVolunteers;
    private Path requestFile;
    private Path volunteerFile;
    private byte[] requestBytes;
    private byte[] volunteerBytes;
    private Volunteer volunteer;
    private User requester;
    private HelpRequest request;

    /** Saves the test fixtures and makes one nearby, approved transport request. */
    @Before
    public void setUp() throws Exception {
        requestFile = Path.of(getClass().getResource(AppConstants.REQUEST_JUNIT).toURI());
        volunteerFile = Path.of(getClass().getResource(AppConstants.VOLUNTEER_JUNIT).toURI());
        requestBytes = Files.readAllBytes(requestFile);
        volunteerBytes = Files.readAllBytes(volunteerFile);
        requests = RequestManager.getInstance();
        volunteers = VolunteerManager.getInstance();
        oldRequests = new ArrayList<HelpRequest>(requests.getRequests());
        oldVolunteers = new ArrayList<Volunteer>(volunteers.getVolunteers());
        requests.getRequests().clear();
        volunteers.getVolunteers().clear();
        requester = DataLoader.getRequesters().get(0);
        ArrayList<String> skills = new ArrayList<String>();
        skills.add("Transportation");
        volunteer = new Volunteer("Rosa", "Test", UUID.randomUUID(), "rosa@example.com", "843-555-0100",
                location(32.78), LocalDate.of(1990, 1, 1), "workflow-test", "test-password",
                NotificationType.APP_PUSH, new ArrayList<String>(), true, 25, skills,
                new ArrayList<Credential>(), new ArrayList<String>(), true, false, 0);
        volunteers.getVolunteers().add(volunteer);
        request = makeRequest(32.79);
        requests.getRequests().add(request);
    }

    /** Restores both saved test files and singleton lists. */
    @After
    public void tearDown() throws Exception {
        Files.write(requestFile, requestBytes);
        Files.write(volunteerFile, volunteerBytes);
        requests.getRequests().clear();
        requests.getRequests().addAll(oldRequests);
        volunteers.getVolunteers().clear();
        volunteers.getVolunteers().addAll(oldVolunteers);
    }

    private Location location(double latitude) {
        return new Location(latitude, -79.94, "123 Test Street", 0, "Charleston", "SC", "29401");
    }

    private HelpRequest makeRequest(double latitude) {
        return new HelpRequest(UUID.randomUUID(), RequestType.QUICK, requester, "Transport needed",
                AssistanceType.TRANSPORT, Urgency.MODERATE_PRIORITY, RequestStatus.APPROVED,
                location(latitude), null);
    }

    /** A transportation volunteer should see a nearby transportation request. */
    @Test
    public void matchingTransportRequestIsRecommended() {
        assertTrue(volunteers.getRecommendedRequests(volunteer).contains(request));
    }

    /** A volunteer's travel radius must exclude distant requests. */
    @Test
    public void requestOutsideTravelRadiusIsNotRecommended() {
        request.updateRequest("Too far", AssistanceType.TRANSPORT, location(35), null);
        assertFalse(volunteers.getRecommendedRequests(volunteer).contains(request));
    }

    /** Nearby matching requests are ranked by location before urgency. */
    @Test
    public void nearestMatchingRequestAppearsFirst() {
        HelpRequest farther = makeRequest(32.90);
        farther.setUrgency(Urgency.URGENT_PRIORITY);
        requests.getRequests().add(0, farther);
        assertSame(request, volunteers.getRecommendedRequests(volunteer).get(0));
    }

    /** Medical assistance needs a valid medical credential, not transportation skill. */
    @Test
    public void medicalRequestRequiresValidMedicalCredential() {
        request.updateRequest("Medical help", AssistanceType.MEDICAL, request.getLocation(), null);
        assertFalse(volunteers.getRecommendedRequests(volunteer).contains(request));
        volunteer.getCredentials().add(new Credential(CredentialType.EMT, "Valid"));
        assertTrue(volunteers.getRecommendedRequests(volunteer).contains(request));
    }

    /** An expired credential must not qualify a responder for medical work. */
    @Test
    public void expiredCredentialDoesNotQualifyVolunteer() {
        request.updateRequest("Medical help", AssistanceType.MEDICAL, request.getLocation(), null);
        volunteer.getCredentials().add(new Credential(CredentialType.EMT, "Expired"));
        assertFalse(volunteers.getRecommendedRequests(volunteer).contains(request));
    }

    /** Missing coordinates cannot be reported as a nearby match. */
    @Test
    public void missingLocationIsNotRecommended() {
        request.updateRequest("Unknown location", AssistanceType.TRANSPORT, null, null);
        assertFalse(volunteers.getRecommendedRequests(volunteer).contains(request));
    }

    /** Pending review must not be bypassed by the volunteer screen. */
    @Test(expected = IllegalStateException.class)
    public void pendingRequestCannotBeAccepted() {
        request.setRequestStatus(RequestStatus.PENDING_REVIEW);
        volunteers.acceptRequest(volunteer, request);
    }

    /** A request already claimed by someone else cannot be reassigned by acceptance. */
    @Test(expected = IllegalStateException.class)
    public void anotherVolunteersRequestCannotBeAccepted() {
        request.setAssignedVolunteerID(UUID.randomUUID());
        volunteers.acceptRequest(volunteer, request);
    }

    /** Being unavailable must block acceptance without changing the request. */
    @Test
    public void unavailableVolunteerCannotAccept() {
        volunteer.setAvailibility(false);
        assertFalse(volunteers.getAcceptanceProblem(volunteer, request).isEmpty());
        assertNull(request.getAssignedVolunteerID());
    }

    /** A volunteer cannot take a second request even if their stored busy flag is stale. */
    @Test(expected = IllegalStateException.class)
    public void existingActiveAssignmentBlocksSecondRequest() {
        HelpRequest current = makeRequest(32.80);
        current.setAssignedVolunteerID(volunteer.getUserId());
        current.setRequestStatus(RequestStatus.ASSIGNED);
        requests.getRequests().add(current);
        volunteers.acceptRequest(volunteer, request);
    }

    /** Acceptance must survive reloading the request JSON file. */
    @Test
    public void acceptedAssignmentIsSaved() {
        assertTrue(volunteers.acceptRequest(volunteer, request));
        HelpRequest saved = null;
        for (HelpRequest candidate : DataLoader.getRequests()) {
            if (request.getRequestID().equals(candidate.getRequestID())) {
                saved = candidate;
            }
        }
        assertNotNull(saved);
        assertEquals(volunteer.getUserId(), saved.getAssignedVolunteerID());
        assertEquals(RequestStatus.ASSIGNED, saved.getRequestStatus());
    }

    /** A failed request write cannot leave a phantom assignment in memory. */
    @Test
    public void failedRequestSaveLeavesRequestUnassigned() throws Exception {
        Files.writeString(requestFile, "invalid JSON");
        assertFalse(volunteers.acceptRequest(volunteer, request));
        assertNull(request.getAssignedVolunteerID());
        assertEquals(RequestStatus.APPROVED, request.getRequestStatus());
        assertFalse(volunteer.isDispatched());
    }

    /** A failed volunteer write must restore the request saved in the first step. */
    @Test
    public void failedVolunteerSaveRestoresRequest() throws Exception {
        Files.writeString(volunteerFile, "invalid JSON");
        assertFalse(volunteers.acceptRequest(volunteer, request));
        Files.write(volunteerFile, volunteerBytes);
        assertNull(request.getAssignedVolunteerID());
        for (HelpRequest saved : DataLoader.getRequests()) {
            if (saved.getRequestID().equals(request.getRequestID())) {
                assertNull(saved.getAssignedVolunteerID());
                assertEquals(RequestStatus.APPROVED, saved.getRequestStatus());
            }
        }
    }

    /** Status changes follow travel, arrival, and assistance order. */
    @Test
    public void assignedVolunteerCanRecordTripProgress() {
        assertTrue(volunteers.acceptRequest(volunteer, request));
        assertTrue(volunteers.updateAssignment(volunteer, request, RequestStatus.EN_ROUTE));
        assertTrue(volunteers.updateAssignment(volunteer, request, RequestStatus.ARRIVED));
        assertTrue(volunteers.updateAssignment(volunteer, request, RequestStatus.IN_PROGRESS));
        assertEquals(RequestStatus.IN_PROGRESS, request.getRequestStatus());
    }

    /** The screen cannot skip arrival or set completion directly. */
    @Test(expected = IllegalStateException.class)
    public void assignmentCannotSkipTravelSteps() {
        assertTrue(volunteers.acceptRequest(volunteer, request));
        volunteers.updateAssignment(volunteer, request, RequestStatus.IN_PROGRESS);
    }

    /** Another volunteer must not update an assignment that belongs to someone else. */
    @Test(expected = IllegalStateException.class)
    public void unassignedVolunteerCannotUpdateProgress() {
        request.setAssignedVolunteerID(UUID.randomUUID());
        request.setRequestStatus(RequestStatus.ASSIGNED);
        volunteers.updateAssignment(volunteer, request, RequestStatus.EN_ROUTE);
    }

    /** Releasing before arrival should allow another volunteer to respond. */
    @Test
    public void releasedAssignmentReturnsToOpenRequests() {
        assertTrue(volunteers.acceptRequest(volunteer, request));
        assertTrue(volunteers.releaseAssignment(volunteer, request));
        assertTrue(volunteers.getOpenRequests().contains(request));
        assertFalse(volunteer.isDispatched());
    }

    /** A volunteer who has arrived should ask for help instead of silently withdrawing. */
    @Test(expected = IllegalStateException.class)
    public void arrivedAssignmentCannotBeReleased() {
        assertTrue(volunteers.acceptRequest(volunteer, request));
        assertTrue(volunteers.updateAssignment(volunteer, request, RequestStatus.EN_ROUTE));
        assertTrue(volunteers.updateAssignment(volunteer, request, RequestStatus.ARRIVED));
        volunteers.releaseAssignment(volunteer, request);
    }

    /** Canceling the request must free the volunteer for another assignment. */
    @Test
    public void canceledRequestClearsBusyFlag() {
        assertTrue(volunteers.acceptRequest(volunteer, request));
        request.cancelRequest();
        assertTrue(volunteers.refreshDispatchStatus(volunteer));
        assertFalse(volunteer.isDispatched());
    }
}
