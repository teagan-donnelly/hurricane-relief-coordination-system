package com.model;

import static org.junit.Assert.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.UUID;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * AI-assisted tests for saved alerts and request conversations.
 *
 * | Test area | Reasoning |
 * | Permission | Request conversations must stay within their participants. |
 * | Reload | Messages, alerts, and read status must survive restarting. |
 * | Validation | Empty or oversized messages should leave the conversation unchanged. |
 * | Storage failure | Failed writes must preserve unsent text and existing files. |
 */
public class CommunicationManagerTest {
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();
    private CommunicationManager manager;
    private Path file;
    private User requester;
    private Volunteer volunteer;
    private HelpRequest request;

    /** Creates a temporary inbox and a request with an assigned volunteer. */
    @Before
    public void setUp() {
        file = folder.getRoot().toPath().resolve("communications.json");
        manager = new CommunicationManager(file);
        requester = createRequester("Test");
        volunteer = new Volunteer(true, new ArrayList<String>(), new ArrayList<Credential>());
        request = new HelpRequest(UUID.randomUUID(), RequestType.QUICK, requester, "Help needed",
                AssistanceType.TRANSPORT, Urgency.HIGH_PRIORITY, RequestStatus.ASSIGNED, null, null);
        request.setAssignedVolunteerID(volunteer.getUserId());
    }

    private AidRequester createRequester(String firstName) {
        return new AidRequester(firstName, "Requester", UUID.randomUUID(), "requester@example.com", "555-0100",
                null, null, firstName + "requester", "password", NotificationType.APP_PUSH,
                new ArrayList<String>(), 1, AssistanceType.TRANSPORT, new ArrayList<String>());
    }

    /** The owner can read and send messages about their request. */
    @Test
    public void requesterCanOpenOwnConversation() {
        assertTrue(manager.canViewRequest(requester, request));
    }

    /** Only the assigned volunteer has access to household messages. */
    @Test
    public void unassignedVolunteerCannotReadConversation() {
        Volunteer other = new Volunteer(true, new ArrayList<String>(), new ArrayList<Credential>());
        assertFalse(manager.canViewRequest(other, request));
    }

    /** An unrelated requester cannot read another household's messages. */
    @Test(expected = IllegalStateException.class)
    public void unrelatedRequesterCannotReadMessages() {
        User other = createRequester("Other");
        manager.getMessages(other, request);
    }

    /** Saved message content must reload with the same sender and request. */
    @Test
    public void messageSurvivesRestart() {
        assertTrue(manager.sendMessage(volunteer, request, "  I am on my way.  "));
        CommunicationManager reloaded = new CommunicationManager(file);
        assertEquals("I am on my way.", reloaded.getMessages(requester, request).get(0).getText());
        assertEquals(volunteer.getUserId(), reloaded.getMessages(requester, request).get(0).getSenderID());
    }

    /** Sending a message should alert the other participant, not its sender. */
    @Test
    public void requesterGetsNewMessageNotification() {
        assertTrue(manager.sendMessage(volunteer, request, "I am on my way."));
        assertEquals(1, manager.getUnreadCount(requester));
        assertEquals(0, manager.getUnreadCount(volunteer));
    }

    /** Read status must stay saved after the inbox is reopened. */
    @Test
    public void readStatusSurvivesRestart() {
        assertTrue(manager.sendMessage(volunteer, request, "An update"));
        assertTrue(manager.markRead(requester, manager.getNotifications(requester).get(0)));
        assertEquals(0, new CommunicationManager(file).getUnreadCount(requester));
    }

    /** One account cannot mark another account's alert read. */
    @Test(expected = IllegalArgumentException.class)
    public void anotherUserCannotMarkNotificationRead() {
        assertTrue(manager.sendMessage(volunteer, request, "An update"));
        manager.markRead(volunteer, manager.getNotifications(requester).get(0));
    }

    /** Blank messages should be rejected instead of creating empty conversation rows. */
    @Test(expected = IllegalArgumentException.class)
    public void blankMessageIsRejected() {
        manager.sendMessage(requester, request, "   ");
    }

    /** A message longer than the displayed limit must be rejected. */
    @Test(expected = IllegalArgumentException.class)
    public void oversizedMessageIsRejected() {
        manager.sendMessage(requester, request, "a".repeat(2001));
    }

    /** The safety request must be visible in the same request conversation. */
    @Test
    public void assignedVolunteerCanAskForAdditionalHelp() {
        assertTrue(manager.requestHelp(volunteer, request, "Floodwater blocks the pickup road."));
        assertTrue(manager.getMessages(requester, request).get(0).getText().contains("SAFETY / ADDITIONAL HELP"));
    }

    /** A requester cannot impersonate the responding volunteer's safety action. */
    @Test(expected = IllegalStateException.class)
    public void requesterCannotUseVolunteerHelpAction() {
        manager.requestHelp(requester, request, "Help");
    }

    /** A corrupt existing inbox must never be silently overwritten. */
    @Test
    public void unreadableInboxIsPreserved() throws Exception {
        Files.writeString(file, "invalid JSON");
        CommunicationManager broken = new CommunicationManager(file);
        assertTrue(broken.hasLoadError());
        assertFalse(broken.sendMessage(requester, request, "Keep my unsent message"));
        assertEquals("invalid JSON", Files.readString(file));
        assertTrue(broken.getMessages(requester, request).isEmpty());
    }

    /** A file path that is actually a directory must leave no phantom message in memory. */
    @Test
    public void failedWriteDoesNotKeepUnsentMessage() throws Exception {
        Path blocked = folder.getRoot().toPath().resolve("blocked.json");
        CommunicationManager broken = new CommunicationManager(blocked);
        Files.createDirectory(blocked);
        Files.writeString(blocked.resolve("keep.txt"), "keep");
        assertFalse(broken.sendMessage(requester, request, "An unsent update"));
        assertTrue(broken.getMessages(requester, request).isEmpty());
        assertEquals(0, broken.getUnreadCount(requester));
    }
}
