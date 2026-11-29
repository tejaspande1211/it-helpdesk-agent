
package com.tejas.ithelpdeskagent.service;

import com.tejas.ithelpdeskagent.entity.Ticket;
import com.tejas.ithelpdeskagent.entity.TicketEvent;
import com.tejas.ithelpdeskagent.entity.User;
import com.tejas.ithelpdeskagent.enums.Role;
import com.tejas.ithelpdeskagent.enums.TicketStatus;
import com.tejas.ithelpdeskagent.exception.InvalidTicketStatusException;
import com.tejas.ithelpdeskagent.exception.TicketNotFoundException;
import com.tejas.ithelpdeskagent.repository.TicketEventRepository;
import com.tejas.ithelpdeskagent.repository.TicketRepository;
import com.tejas.ithelpdeskagent.repository.UserRepository;
import com.tejas.ithelpdeskagent.enums.TicketCategory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TicketServiceTest {

    private final String userEmail = "test@example.com";

    private final User testUser =
            new User("Test User", userEmail, "hashed-password", Role.USER);

    @Mock
    private UserRepository userRepository;

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private TicketEventRepository ticketEventRepository;

    @Mock
    private TicketVectorService ticketVectorService;

    @InjectMocks
    private TicketService ticketService;

    private void mockAuthenticatedUser() {
        when(userRepository.findByEmailIgnoreCase(userEmail))
                .thenReturn(Optional.of(testUser));
    }

    private Ticket createTestTicket(String refNum, TicketStatus status) {
        return new Ticket(
                refNum,
                "Fix Printer",
                "Jammed",
                status,
                TicketCategory.IT_ISSUE,
                testUser
        );
    }

    @Test
    @DisplayName("Should successfully create a ticket with RAISED status and log initial event")
    void createTicket_ShouldSucceed() {
        String title = "Internet Down";
        String description =
                "Wi-Fi is not connecting in the main conference room.";

        mockAuthenticatedUser();

        when(ticketRepository.save(any(Ticket.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Ticket savedTicket =
                ticketService.createTicket(title, description, userEmail);

        assertNotNull(savedTicket);
        assertEquals(TicketStatus.RAISED, savedTicket.getStatus());
        assertEquals(title, savedTicket.getTitle());
        assertEquals(description, savedTicket.getDescription());
        assertTrue(savedTicket.getReferenceNumber().startsWith("TKT-"));
        assertEquals(testUser, savedTicket.getCreatedBy());

        verify(ticketRepository, times(1)).save(any(Ticket.class));

        ArgumentCaptor<TicketEvent> eventCaptor =
                ArgumentCaptor.forClass(TicketEvent.class);

        verify(ticketEventRepository, times(1)).save(eventCaptor.capture());

        TicketEvent capturedEvent = eventCaptor.getValue();

        assertNull(capturedEvent.getPreviousStatus());
        assertEquals(TicketStatus.RAISED, capturedEvent.getNewStatus());
        assertEquals(savedTicket, capturedEvent.getTicket());
    }
    @DisplayName("Should progress ticket status across all valid workflow transitions")
    @ParameterizedTest
    @CsvSource({
            "RAISED, ASSIGNED",
            "ASSIGNED, IN_PROGRESS",
            "IN_PROGRESS, RESOLVED",
            "RESOLVED, CLOSED"
    })
    void updateTicketStatus_AllValidTransitions_ShouldSucceed(
            TicketStatus initialStatus,
            TicketStatus targetStatus
    ) {
        String refNum = "TKT-12345678";
        Ticket ticket = createTestTicket(refNum, initialStatus);

        // Resolving a ticket requires resolution notes.
        if (targetStatus == TicketStatus.RESOLVED) {
            ticket.setResolutionNotes("Issue fixed successfully");
        }

        when(ticketRepository.findByReferenceNumber(refNum))
                .thenReturn(Optional.of(ticket));

        Ticket updatedTicket =
                ticketService.updateTicketStatus(refNum, targetStatus);

        assertEquals(targetStatus, updatedTicket.getStatus());

        ArgumentCaptor<TicketEvent> eventCaptor =
                ArgumentCaptor.forClass(TicketEvent.class);

        verify(ticketEventRepository, times(1)).save(eventCaptor.capture());

        TicketEvent capturedEvent = eventCaptor.getValue();

        assertEquals(initialStatus, capturedEvent.getPreviousStatus());
        assertEquals(targetStatus, capturedEvent.getNewStatus());
    }
    @ParameterizedTest(name = "Invalid transition: {0} -> {1}")
    @CsvSource({
            "RAISED, IN_PROGRESS",
            "RAISED, RESOLVED",
            "RAISED, CLOSED",
            "ASSIGNED, RESOLVED",
            "ASSIGNED, CLOSED",
            "IN_PROGRESS, CLOSED",
            "ASSIGNED, RAISED",
            "IN_PROGRESS, ASSIGNED",
            "RESOLVED, IN_PROGRESS",
            "CLOSED, RESOLVED",
            "RAISED, RAISED",
            "IN_PROGRESS, IN_PROGRESS",
            "CLOSED, RAISED",
            "CLOSED, ASSIGNED"
    })
    @DisplayName("Should reject illegal, backward, self, and terminal status transitions")
    void updateTicketStatus_InvalidTransitions_ShouldThrowException(
            TicketStatus initialStatus,
            TicketStatus invalidTarget
    ) {
        String refNum = "TKT-12345678";
        Ticket ticket = createTestTicket(refNum, initialStatus);

        when(ticketRepository.findByReferenceNumber(refNum))
                .thenReturn(Optional.of(ticket));

        InvalidTicketStatusException exception = assertThrows(
                InvalidTicketStatusException.class,
                () -> ticketService.updateTicketStatus(refNum, invalidTarget)
        );

        assertTrue(exception.getMessage().contains(initialStatus.name()));
        assertTrue(exception.getMessage().contains(invalidTarget.name()));

        verify(ticketRepository, never()).save(any(Ticket.class));
        verify(ticketEventRepository, never()).save(any(TicketEvent.class));
    }

    @Test
    @DisplayName("Should reject transition when target status is null")
    void updateTicketStatus_NullTargetStatus_ShouldThrowException() {
        String refNum = "TKT-12345678";
        Ticket ticket = createTestTicket(refNum, TicketStatus.RAISED);

        when(ticketRepository.findByReferenceNumber(refNum))
                .thenReturn(Optional.of(ticket));

        assertThrows(
                InvalidTicketStatusException.class,
                () -> ticketService.updateTicketStatus(refNum, null)
        );

        verify(ticketRepository, never()).save(any(Ticket.class));
        verify(ticketEventRepository, never()).save(any(TicketEvent.class));
    }

    @Test
    @DisplayName("Should throw TicketNotFoundException when updating a missing ticket")
    void updateTicketStatus_NotFound_ShouldThrowException() {
        String missingRefNum = "TKT-MISSING";

        when(ticketRepository.findByReferenceNumber(missingRefNum))
                .thenReturn(Optional.empty());

        assertThrows(
                TicketNotFoundException.class,
                () -> ticketService.updateTicketStatus(
                        missingRefNum,
                        TicketStatus.ASSIGNED
                )
        );

        verify(ticketEventRepository, never()).save(any(TicketEvent.class));
    }

    @Test
    @DisplayName("Should throw TicketNotFoundException when checking a missing ticket")
    void getTicketByReferenceNumber_NotFound_ShouldThrowException() {
        String missingRefNum = "TKT-MISSING";

        when(ticketRepository
                .findByReferenceNumberAndCreatedBy_EmailIgnoreCase(
                        missingRefNum,
                        userEmail
                )).thenReturn(Optional.empty());

        assertThrows(
                TicketNotFoundException.class,
                () -> ticketService.getTicketByReferenceNumber(
                        missingRefNum,
                        userEmail
                )
        );
    }

    @Test
    @DisplayName("Should throw TicketNotFoundException when retrieving history for a missing ticket")
    void getTicketHistory_NotFound_ShouldThrowException() {
        String missingRefNum = "TKT-MISSING";

        when(ticketRepository
                .findByReferenceNumberAndCreatedBy_EmailIgnoreCase(
                        missingRefNum,
                        userEmail
                )).thenReturn(Optional.empty());

        assertThrows(
                TicketNotFoundException.class,
                () -> ticketService.getTicketHistory(
                        missingRefNum,
                        userEmail
                )
        );

        verify(ticketEventRepository, never())
                .findByTicketOrderByChangedAtAsc(any(Ticket.class));
    }

    @Test
    @DisplayName("Should successfully retrieve historical logs for a ticket")
    void getTicketHistory_ShouldReturnOrderedEvents() {
        String refNum = "TKT-12345678";

        Ticket ticket = createTestTicket(refNum, TicketStatus.ASSIGNED);

        List<TicketEvent> mockEvents = List.of(
                new TicketEvent(ticket, null, TicketStatus.RAISED),
                new TicketEvent(
                        ticket,
                        TicketStatus.RAISED,
                        TicketStatus.ASSIGNED
                )
        );

        when(ticketRepository
                .findByReferenceNumberAndCreatedBy_EmailIgnoreCase(
                        refNum,
                        userEmail
                )).thenReturn(Optional.of(ticket));

        when(ticketEventRepository
                .findByTicketOrderByChangedAtAsc(ticket))
                .thenReturn(mockEvents);

        List<TicketEvent> finalHistory =
                ticketService.getTicketHistory(refNum, userEmail);

        assertNotNull(finalHistory);
        assertEquals(2, finalHistory.size());
        assertEquals(
                TicketStatus.RAISED,
                finalHistory.get(0).getNewStatus()
        );
        assertEquals(
                TicketStatus.ASSIGNED,
                finalHistory.get(1).getNewStatus()
        );

        verify(ticketEventRepository, times(1))
                .findByTicketOrderByChangedAtAsc(ticket);
    }
}
