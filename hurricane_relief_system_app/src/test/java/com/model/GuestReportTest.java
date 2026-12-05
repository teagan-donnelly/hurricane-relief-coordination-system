package com.model;

import static org.junit.Assert.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.UUID;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * Regression tests for guest reports and the existing registered report format. AI assisted.
 */
public class GuestReportTest {

    private Path requestFile;
    private byte[] originalRequests;
    private Location location;
    private RequestManager manager;
    private ArrayList<HelpRequest> originalLiveRequests;

    /**
     * Backs up the test data and starts with an empty request list.
     * @throws Exception if the test data cannot be read
     */
    @Before
    public void setUp() throws Exception {
        requestFile = Path.of(getClass().getResource(AppConstants.REQUEST_JUNIT).toURI());
        originalRequests = Files.readAllBytes(requestFile);
        Files.writeString(requestFile, "[]");
        manager = RequestManager.getInstance();
        originalLiveRequests = new ArrayList<HelpRequest>(manager.getRequests());
        manager.getRequests().clear();
        location = new Location(32.7765, -79.9311, "Geographic coordinates", 0, "", "", "");
    }

    /**
     * Restores the saved test data and the original request list.
     * @throws Exception if the test data cannot be restored
     */
    @After
    public void tearDown() throws Exception {
        if (originalRequests != null) {
            Files.write(requestFile, originalRequests);
        }
        if (originalLiveRequests != null) {
            manager.getRequests().clear();
            manager.getRequests().addAll(originalLiveRequests);
        }
    }

    /**
     * A minimal medical report must reload without a registered user or household fields.
     */
    @Test
    public void quickGuestReportReloadsWithoutAnAccount() {
        GuestUser guest = new GuestUser("Guest", "", "");
        HelpRequest request = quickRequest(guest);
        assertTrue(DataWriter.saveRequest(request));

        HelpRequest loaded = DataLoader.getRequests().get(0);
        assertEquals(request.getRequestID(), loaded.getRequestID());
        assertEquals(RequestType.QUICK, loaded.getRequestType());
        assertTrue(loaded.getUser() instanceof GuestUser);
        assertEquals(guest.getUserId(), loaded.getUser().getUserId());
        assertEquals(32.7765, loaded.getLocation().getLatitude(), 0.00001);
        assertNull(loaded.getUser().getUserName());
        assertNull(loaded.getUser().getPassword());
    }

    /**
     * Optional contact information belongs to the report and must survive a restart.
     */
    @Test
    public void savingGuestContactDoesNotCreateRegisteredUser() {
        ArrayList<User> before = DataLoader.getAllUsers();
        GuestUser guest = new GuestUser("Taylor Carter", "taylor@example.com", "843-555-0147");
        assertTrue(DataWriter.saveRequest(quickRequest(guest)));

        User loaded = DataLoader.getRequests().get(0).getUser();
        assertEquals("Taylor Carter", loaded.getFirstName());
        assertEquals("taylor@example.com", loaded.getEmail());
        assertEquals("843-555-0147", loaded.getPhone());
        assertEquals(before.size(), DataLoader.getAllUsers().size());
        assertNull(DataLoader.getUserbyID(guest.getUserId()));
    }

    /**
     * A guest hazard needs its category, severity, and original observation time after reload.
     */
    @Test
    public void guestHazardKeepsCategorySeverityAndTime() {
        LocalDateTime time = LocalDateTime.of(2026, 12, 4, 12, 30);
        InfrustructureRequest report = new InfrustructureRequest(UUID.randomUUID(), RequestType.INFRASTRUCTURE,
                new GuestUser("Guest", "", ""), "", AssistanceType.PROPERTY_DAMAGE,
                Urgency.HIGH_PRIORITY, RequestStatus.PENDING_REVIEW, location, null, HazardType.FALLEN_TREE, time);
        assertTrue(DataWriter.saveRequest(report));

        InfrustructureRequest loaded = (InfrustructureRequest) DataLoader.getRequests().get(0);
        assertEquals(HazardType.FALLEN_TREE, loaded.getHazardType());
        assertEquals(time, loaded.getReportTime());
        assertEquals(Urgency.HIGH_PRIORITY, loaded.getUrgency());
        assertEquals("", loaded.getComment());
        assertNull(loaded.getPhoto());
    }

    /**
     * Saving extra information with the same report ID must replace that record, not append one.
     */
    @Test
    public void savingFollowUpKeepsOneRecordAndAssignments() {
        HelpRequest request = quickRequest(new GuestUser("Guest", "", ""));
        UUID volunteer = UUID.randomUUID();
        UUID shelter = UUID.randomUUID();
        request.setAssignedVolunteerID(volunteer);
        request.setSelectedShelterID(shelter);
        assertTrue(DataWriter.saveRequest(request));
        request.updateRequest("Use the side gate", AssistanceType.MEDICAL, location, "gate.png");
        assertTrue(DataWriter.saveRequest(request));

        ArrayList<HelpRequest> loaded = DataLoader.getRequests();
        assertEquals(1, loaded.size());
        assertEquals("Use the side gate", loaded.get(0).getComment());
        assertEquals(volunteer, loaded.get(0).getAssignedVolunteerID());
        assertEquals(shelter, loaded.get(0).getSelectedShelterID());
        assertEquals("gate.png", loaded.get(0).getPhoto());
    }

    /**
     * Separate guests at the same location must remain separate reporters.
     */
    @Test
    public void separateGuestsKeepSeparateIdentities() {
        HelpRequest first = quickRequest(new GuestUser("Guest", "", ""));
        HelpRequest second = quickRequest(new GuestUser("Guest", "", ""));
        assertTrue(DataWriter.saveRequest(first));
        assertTrue(DataWriter.saveRequest(second));
        ArrayList<HelpRequest> loaded = DataLoader.getRequests();
        assertEquals(2, loaded.size());
        assertNotEquals(loaded.get(0).getUser().getUserId(), loaded.get(1).getUser().getUserId());
    }

    /**
     * Reports without the new guest field must still resolve their registered owner.
     */
    @Test
    public void registeredReportStillLoadsRegisteredOwner() {
        User user = DataLoader.getRequesters().get(0);
        HelpRequest request = quickRequest(user);
        assertTrue(DataWriter.saveRequest(request));
        HelpRequest loaded = DataLoader.getRequests().get(0);
        assertFalse(loaded.getUser() instanceof GuestUser);
        assertEquals(user.getUserId(), loaded.getUser().getUserId());
    }

    /**
     * Repeated registered submissions should merge into the original active report.
     */
    @Test
    public void registeredDuplicateSavesTheExistingReport() {
        User user = DataLoader.getRequesters().get(0);
        PersonalRequest original = personalRequest(user, "Need transport", Urgency.MODERATE_PRIORITY);
        original.addHouseholdMember("Taylor Carter");
        original.addPet("Buddy");
        UUID volunteer = UUID.randomUUID();
        original.setAssignedVolunteerID(volunteer);
        assertSame(original, manager.submitRequest(original, true));

        PersonalRequest duplicate = personalRequest(user, "Medication needed too", Urgency.URGENT_PRIORITY);
        assertSame(original, manager.submitRequest(duplicate, true));
        assertEquals(1, manager.getRequests().size());
        ArrayList<HelpRequest> loaded = DataLoader.getRequests();
        assertEquals(1, loaded.size());
        PersonalRequest saved = (PersonalRequest) loaded.get(0);
        assertEquals(original.getRequestID(), saved.getRequestID());
        assertTrue(saved.getComment().contains("Need transport"));
        assertTrue(saved.getComment().contains("Medication needed too"));
        assertEquals(Urgency.URGENT_PRIORITY, saved.getUrgency());
        assertEquals(volunteer, saved.getAssignedVolunteerID());
        assertEquals("Taylor Carter", saved.getHouseholdMembers().get(0));
        assertEquals("Buddy", saved.getPetNames().get(0));
    }

    /**
     * A failed duplicate save must leave the current report unchanged and allow retry.
     */
    @Test
    public void failedDuplicateSaveKeepsExistingReportUnchanged() throws Exception {
        User user = DataLoader.getRequesters().get(0);
        PersonalRequest original = personalRequest(user, "Original details", Urgency.MODERATE_PRIORITY);
        assertSame(original, manager.submitRequest(original, true));
        PersonalRequest duplicate = personalRequest(user, "New details", Urgency.URGENT_PRIORITY);
        Path backup = requestFile.resolveSibling("guest-report-save-backup.json");
        Files.move(requestFile, backup);
        Files.createDirectory(requestFile);
        try {
            assertNull(manager.submitRequest(duplicate, true));
            assertEquals("Original details", original.getComment());
            assertEquals(Urgency.MODERATE_PRIORITY, original.getUrgency());
            assertEquals(1, manager.getRequests().size());
        } finally {
            Files.delete(requestFile);
            Files.move(backup, requestFile);
        }
        assertSame(original, manager.submitRequest(duplicate, true));
        assertEquals(1, DataLoader.getRequests().size());
    }

    /**
     * Quick reports may describe separate incidents at the same location.
     */
    @Test
    public void quickSubmissionsKeepSeparateReportIDs() {
        User user = DataLoader.getRequesters().get(0);
        HelpRequest first = quickRequest(user);
        HelpRequest second = quickRequest(user);
        assertSame(first, manager.submitRequest(first, false));
        assertSame(second, manager.submitRequest(second, false));
        assertEquals(2, DataLoader.getRequests().size());
    }

    /**
     * Merging a hazard keeps its original category and observation time.
     */
    @Test
    public void registeredHazardDuplicateKeepsOriginalHazardDetails() {
        User user = DataLoader.getRequesters().get(0);
        LocalDateTime time = LocalDateTime.of(2026, 12, 4, 12, 30);
        InfrustructureRequest original = new InfrustructureRequest(UUID.randomUUID(), RequestType.INFRASTRUCTURE,
                user, "Tree blocking road", AssistanceType.PROPERTY_DAMAGE, Urgency.MODERATE_PRIORITY,
                RequestStatus.PENDING_REVIEW, location, "tree.png", HazardType.FALLEN_TREE, time);
        assertSame(original, manager.submitRequest(original, true));
        InfrustructureRequest duplicate = new InfrustructureRequest(UUID.randomUUID(), RequestType.INFRASTRUCTURE,
                user, "Power lines affected", AssistanceType.PROPERTY_DAMAGE, Urgency.URGENT_PRIORITY,
                RequestStatus.PENDING_REVIEW, location, null, HazardType.ELECTRICAL_HAZARD, time.plusMinutes(5));
        assertSame(original, manager.submitRequest(duplicate, true));
        InfrustructureRequest loaded = (InfrustructureRequest) DataLoader.getRequests().get(0);
        assertEquals(1, DataLoader.getRequests().size());
        assertEquals(HazardType.FALLEN_TREE, loaded.getHazardType());
        assertEquals(time, loaded.getReportTime());
        assertEquals("tree.png", loaded.getPhoto());
        assertEquals(Urgency.URGENT_PRIORITY, loaded.getUrgency());
    }

    /**
     * Makes a personal request for the duplicate submission tests.
     * @param user the user submitting the request
     * @param comment the request description
     * @param urgency the request's priority
     * @return a personal request for three people
     */
    private PersonalRequest personalRequest(User user, String comment, Urgency urgency) {
        return new PersonalRequest(UUID.randomUUID(), RequestType.PERSONAL, user, comment, AssistanceType.TRANSPORT,
                urgency, RequestStatus.PENDING_REVIEW, location, null, 3, "Side gate", 1, 1);
    }

    /**
     * Makes a quick medical request with no optional details.
     * @param user the user submitting the request
     * @return an urgent medical request
     */
    private HelpRequest quickRequest(User user) {
        return new HelpRequest(UUID.randomUUID(), RequestType.QUICK, user, "", AssistanceType.MEDICAL,
                Urgency.URGENT_PRIORITY, RequestStatus.PENDING_REVIEW, location, null);
    }
}
