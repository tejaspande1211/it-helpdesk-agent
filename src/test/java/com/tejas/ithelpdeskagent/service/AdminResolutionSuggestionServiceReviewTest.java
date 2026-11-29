
package com.tejas.ithelpdeskagent.service;

import com.tejas.ithelpdeskagent.dto.AdminResolutionSuggestionResponse;
import com.tejas.ithelpdeskagent.entity.AdminResolutionSuggestion;
import com.tejas.ithelpdeskagent.entity.Ticket;
import com.tejas.ithelpdeskagent.entity.User;
import com.tejas.ithelpdeskagent.enums.ResolutionSuggestionStatus;
import com.tejas.ithelpdeskagent.enums.Role;
import com.tejas.ithelpdeskagent.exception.AuthenticatedUserNotFoundException;
import com.tejas.ithelpdeskagent.exception.SuggestionAlreadyReviewedException;
import com.tejas.ithelpdeskagent.exception.TicketNotFoundException;
import com.tejas.ithelpdeskagent.repository.AdminResolutionSuggestionRepository;
import com.tejas.ithelpdeskagent.repository.TicketRepository;
import com.tejas.ithelpdeskagent.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminResolutionSuggestionServiceReviewTest {

    private TicketRepository ticketRepository;
    private TicketVectorService ticketVectorService;
    private AdminResolutionSuggestionRepository suggestionRepository;
    private UserRepository userRepository;

    private AdminResolutionSuggestionService suggestionService;

    private Ticket ticket;
    private AdminResolutionSuggestion suggestion;
    private User admin;

    @BeforeEach
    void setUp() {
        ticketRepository = mock(TicketRepository.class);
        ticketVectorService = mock(TicketVectorService.class);
        suggestionRepository = mock(AdminResolutionSuggestionRepository.class);
        userRepository = mock(UserRepository.class);

        suggestionService = new AdminResolutionSuggestionService(
                ticketRepository,
                ticketVectorService,
                suggestionRepository,
                userRepository
        );

        ticket = mock(Ticket.class);
        when(ticket.getReferenceNumber()).thenReturn("TKT-CURRENT");

        suggestion = new AdminResolutionSuggestion(
                ticket,
                "Restart the laptop and update the WiFi driver.",
                List.of()
        );

        admin = new User(
                "Admin",
                "admin@example.com",
                "password-hash",
                Role.ADMIN
        );

        when(suggestionRepository.findByIdAndTicket_ReferenceNumber(
                1L, "TKT-CURRENT"
        )).thenReturn(Optional.of(suggestion));

        when(userRepository.findByEmailIgnoreCase("admin@example.com"))
                .thenReturn(Optional.of(admin));

        authenticateAdmin();
    }

    private void authenticateAdmin() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "admin@example.com",
                        "password",
                        List.of()
                )
        );
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldApproveSuggestion() {
        AdminResolutionSuggestionResponse response =
                suggestionService.approveSuggestion("TKT-CURRENT", 1L);

        assertEquals(ResolutionSuggestionStatus.APPROVED, response.status());
        assertEquals("admin@example.com", response.reviewedByEmail());
        assertNotNull(response.reviewedAt());
        assertNull(response.reviewedText());

        verify(userRepository).findByEmailIgnoreCase("admin@example.com");
        verify(suggestionRepository)
                .findByIdAndTicket_ReferenceNumber(1L, "TKT-CURRENT");
    }

    @Test
    void shouldEditAndApproveSuggestion() {
        AdminResolutionSuggestionResponse response =
                suggestionService.editAndApproveSuggestion(
                        "TKT-CURRENT",
                        1L,
                        "  Restart the laptop and reinstall the WiFi driver.  "
                );

        assertEquals(ResolutionSuggestionStatus.EDITED, response.status());

        assertEquals(
                "Restart the laptop and reinstall the WiFi driver.",
                response.reviewedText()
        );

        assertEquals(
                "Restart the laptop and update the WiFi driver.",
                response.suggestionText()
        );

        assertEquals("admin@example.com", response.reviewedByEmail());
        assertNotNull(response.reviewedAt());
    }

    @Test
    void shouldRejectSuggestion() {
        AdminResolutionSuggestionResponse response =
                suggestionService.rejectSuggestion("TKT-CURRENT", 1L);

        assertEquals(ResolutionSuggestionStatus.REJECTED, response.status());
        assertEquals("admin@example.com", response.reviewedByEmail());
        assertNotNull(response.reviewedAt());

        verify(userRepository).findByEmailIgnoreCase("admin@example.com");
    }

    @Test
    void shouldNotAllowReviewingSuggestionTwice() {
        suggestionService.approveSuggestion("TKT-CURRENT", 1L);

        assertThrows(
                SuggestionAlreadyReviewedException.class,
                () -> suggestionService.rejectSuggestion("TKT-CURRENT", 1L)
        );

        assertEquals(
                ResolutionSuggestionStatus.APPROVED,
                suggestion.getStatus()
        );
    }

    @Test
    void shouldThrowExceptionWhenSuggestionDoesNotExist() {
        when(suggestionRepository.findByIdAndTicket_ReferenceNumber(
                99L, "TKT-CURRENT"
        )).thenReturn(Optional.empty());

        assertThrows(
                TicketNotFoundException.class,
                () -> suggestionService.approveSuggestion("TKT-CURRENT", 99L)
        );

        verifyNoInteractions(userRepository);
    }

    @Test
    void shouldThrowExceptionWhenAuthenticationIsMissing() {
        SecurityContextHolder.clearContext();

        assertThrows(
                AuthenticatedUserNotFoundException.class,
                () -> suggestionService.approveSuggestion("TKT-CURRENT", 1L)
        );

        verifyNoInteractions(userRepository);

        assertEquals(
                ResolutionSuggestionStatus.PENDING,
                suggestion.getStatus()
        );
    }

    @Test
    void shouldThrowExceptionWhenAuthenticationIsNotAuthenticated() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "admin@example.com",
                        null
                )
        );

        assertThrows(
                AuthenticatedUserNotFoundException.class,
                () -> suggestionService.approveSuggestion("TKT-CURRENT", 1L)
        );

        verifyNoInteractions(userRepository);
    }

    @Test
    void shouldThrowExceptionWhenAuthenticatedUserDoesNotExist() {
        when(userRepository.findByEmailIgnoreCase("admin@example.com"))
                .thenReturn(Optional.empty());

        assertThrows(
                AuthenticatedUserNotFoundException.class,
                () -> suggestionService.approveSuggestion("TKT-CURRENT", 1L)
        );

        assertEquals(
                ResolutionSuggestionStatus.PENDING,
                suggestion.getStatus()
        );
    }

    @Test
    void shouldRejectBlankEditedText() {
        assertThrows(
                IllegalArgumentException.class,
                () -> suggestionService.editAndApproveSuggestion(
                        "TKT-CURRENT",
                        1L,
                        "   "
                )
        );

        assertEquals(
                ResolutionSuggestionStatus.PENDING,
                suggestion.getStatus()
        );
    }
}
