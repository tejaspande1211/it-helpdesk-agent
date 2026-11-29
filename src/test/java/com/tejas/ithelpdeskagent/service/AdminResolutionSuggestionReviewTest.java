
package com.tejas.ithelpdeskagent.service;

import com.tejas.ithelpdeskagent.entity.AdminResolutionSuggestion;
import com.tejas.ithelpdeskagent.entity.Ticket;
import com.tejas.ithelpdeskagent.entity.User;
import com.tejas.ithelpdeskagent.enums.ResolutionSuggestionStatus;
import com.tejas.ithelpdeskagent.enums.Role;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminResolutionSuggestionReviewTest {

    private Ticket createTicket() {
        Ticket ticket = mock(Ticket.class);
        when(ticket.getReferenceNumber()).thenReturn("TKT-TEST");
        return ticket;
    }

    private User createAdmin() {
        return new User(
                "Admin",
                "admin@example.com",
                "password-hash",
                Role.ADMIN
        );
    }

    private AdminResolutionSuggestion createSuggestion() {
        return new AdminResolutionSuggestion(
                createTicket(),
                "Restart the laptop and update the driver.",
                List.of()
        );
    }

    @Test
    void shouldApprovePendingSuggestion() {
        AdminResolutionSuggestion suggestion = createSuggestion();
        User admin = createAdmin();

        suggestion.approve(admin);

        assertEquals(ResolutionSuggestionStatus.APPROVED, suggestion.getStatus());
        assertSame(admin, suggestion.getReviewedBy());
        assertNotNull(suggestion.getReviewedAt());
        assertNull(suggestion.getReviewedText());
        assertEquals(
                "Restart the laptop and update the driver.",
                suggestion.getSuggestionText()
        );
    }

    @Test
    void shouldEditAndApprovePendingSuggestion() {
        AdminResolutionSuggestion suggestion = createSuggestion();
        User admin = createAdmin();

        suggestion.editAndApprove(
                admin,
                "  Restart the laptop and reinstall the driver.  "
        );

        assertEquals(ResolutionSuggestionStatus.EDITED, suggestion.getStatus());
        assertSame(admin, suggestion.getReviewedBy());
        assertNotNull(suggestion.getReviewedAt());
        assertEquals(
                "Restart the laptop and reinstall the driver.",
                suggestion.getReviewedText()
        );
        assertEquals(
                "Restart the laptop and update the driver.",
                suggestion.getSuggestionText()
        );
    }

    @Test
    void shouldRejectPendingSuggestion() {
        AdminResolutionSuggestion suggestion = createSuggestion();
        User admin = createAdmin();

        suggestion.reject(admin);

        assertEquals(ResolutionSuggestionStatus.REJECTED, suggestion.getStatus());
        assertSame(admin, suggestion.getReviewedBy());
        assertNotNull(suggestion.getReviewedAt());
    }

    @Test
    void shouldNotAllowReviewingSuggestionTwice() {
        AdminResolutionSuggestion suggestion = createSuggestion();
        User admin = createAdmin();

        suggestion.approve(admin);

        assertThrows(
                IllegalStateException.class,
                () -> suggestion.reject(admin)
        );

        assertEquals(ResolutionSuggestionStatus.APPROVED, suggestion.getStatus());
    }

    @Test
    void shouldRejectBlankEditedText() {
        AdminResolutionSuggestion suggestion = createSuggestion();
        User admin = createAdmin();

        assertThrows(
                IllegalArgumentException.class,
                () -> suggestion.editAndApprove(admin, "   ")
        );

        assertEquals(ResolutionSuggestionStatus.PENDING, suggestion.getStatus());
        assertNull(suggestion.getReviewedBy());
        assertNull(suggestion.getReviewedAt());
    }

    @Test
    void shouldRejectEditedTextExceeding5000Characters() {
        AdminResolutionSuggestion suggestion = createSuggestion();
        User admin = createAdmin();

        String oversizedText = "a".repeat(5001);

        assertThrows(
                IllegalArgumentException.class,
                () -> suggestion.editAndApprove(admin, oversizedText)
        );

        assertEquals(ResolutionSuggestionStatus.PENDING, suggestion.getStatus());
    }

    @Test
    void shouldRejectNullReviewer() {
        AdminResolutionSuggestion suggestion = createSuggestion();

        assertThrows(
                IllegalArgumentException.class,
                () -> suggestion.approve(null)
        );

        assertEquals(ResolutionSuggestionStatus.PENDING, suggestion.getStatus());
    }
}
