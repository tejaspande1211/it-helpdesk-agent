
package com.tejas.ithelpdeskagent.service;

import com.tejas.ithelpdeskagent.entity.Ticket;
import com.tejas.ithelpdeskagent.entity.TicketEvent;
import com.tejas.ithelpdeskagent.entity.User;
import com.tejas.ithelpdeskagent.enums.Role;
import com.tejas.ithelpdeskagent.enums.TicketStatus;
import com.tejas.ithelpdeskagent.exception.InvalidTicketStatusException;
import com.tejas.ithelpdeskagent.repository.TicketEventRepository;
import com.tejas.ithelpdeskagent.repository.TicketRepository;
import com.tejas.ithelpdeskagent.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@Import(TicketService.class)
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class TicketServiceIntegrationTest {

    private static final String TEST_EMAIL = "test@example.com";

    @Autowired
    private TicketService ticketService;

    @MockitoBean
    private TicketVectorService ticketVectorService;

    @Autowired
    private TicketRepository ticketRepository;

    @Autowired
    private TicketEventRepository ticketEventRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;


    private User createTestUser() {
        return userRepository.save(
                new User(
                        "Test User",
                        TEST_EMAIL,
                        "hashed-password",
                        Role.USER
                )
        );
    }

    @Test
    @DisplayName("Create ticket persists Ticket and initial TicketEvent in PostgreSQL")
    void createTicket_ShouldPersistTicketAndInitialEvent() {

        User user = createTestUser();

        Ticket created = ticketService.createTicket(
                "VPN Connection Error",
                "Unable to connect to corporate VPN.",
                user.getEmail()
        );

        entityManager.flush();
        entityManager.clear();

        Optional<Ticket> foundTicket =
                ticketRepository.findByReferenceNumber(
                        created.getReferenceNumber()
                );

        assertTrue(foundTicket.isPresent());

        Ticket persistedTicket = foundTicket.get();

        assertEquals("VPN Connection Error", persistedTicket.getTitle());
        assertEquals(TicketStatus.RAISED, persistedTicket.getStatus());
        assertNotNull(persistedTicket.getCreatedAt());
        assertNotNull(persistedTicket.getReferenceNumber());

        List<TicketEvent> events =
                ticketEventRepository.findByTicketOrderByChangedAtAsc(
                        persistedTicket
                );

        assertEquals(1, events.size());

        assertNull(events.get(0).getPreviousStatus());
        assertEquals(TicketStatus.RAISED, events.get(0).getNewStatus());
        assertNotNull(events.get(0).getChangedAt());
    }

    @Test
    @DisplayName("Valid status update persists through JPA dirty checking and records event")
    void updateTicketStatus_ValidTransition_ShouldUpdateDatabaseAndLogEvent() {

        User user = createTestUser();

        Ticket created = ticketService.createTicket(
                "Monitor Flickering",
                "Secondary display goes black intermittently.",
                user.getEmail()
        );

        String refNum = created.getReferenceNumber();

        ticketService.updateTicketStatus(
                refNum,
                TicketStatus.ASSIGNED
        );

        entityManager.flush();
        entityManager.clear();

        Ticket reloadedTicket =
                ticketRepository.findByReferenceNumber(refNum)
                        .orElseThrow();

        assertEquals(TicketStatus.ASSIGNED, reloadedTicket.getStatus());

        assertNotNull(reloadedTicket.getUpdatedAt());

        assertFalse(
                reloadedTicket.getUpdatedAt()
                        .isBefore(reloadedTicket.getCreatedAt())
        );

        List<TicketEvent> events =
                ticketEventRepository.findByTicketOrderByChangedAtAsc(
                        reloadedTicket
                );

        assertEquals(2, events.size());

        assertEquals(
                TicketStatus.RAISED,
                events.get(1).getPreviousStatus()
        );

        assertEquals(
                TicketStatus.ASSIGNED,
                events.get(1).getNewStatus()
        );
    }

    @Test
    @DisplayName("Full lifecycle transitions retrieve history in chronological order")
    void getTicketHistory_MultipleTransitions_ShouldReturnChronologicalOrder() {

        User user = createTestUser();

        Ticket created = ticketService.createTicket(
                "Software Installation",
                "Need IntelliJ IDEA Ultimate license.",
                user.getEmail()
        );

        String refNum = created.getReferenceNumber();

        ticketService.updateTicketStatus(refNum, TicketStatus.ASSIGNED);
        ticketService.updateTicketStatus(refNum, TicketStatus.IN_PROGRESS);

        ticketService.addResolutionNotes(
                refNum,
                "Software installed and license activated successfully."
        );

        ticketService.updateTicketStatus(refNum, TicketStatus.RESOLVED);
        ticketService.updateTicketStatus(refNum, TicketStatus.CLOSED);

        entityManager.flush();
        entityManager.clear();

        List<TicketEvent> history =
                ticketService.getTicketHistory(refNum, user.getEmail());

        assertEquals(5, history.size());

        assertNull(history.get(0).getPreviousStatus());
        assertEquals(
                TicketStatus.RAISED,
                history.get(0).getNewStatus()
        );

        assertEquals(
                TicketStatus.RAISED,
                history.get(1).getPreviousStatus()
        );
        assertEquals(
                TicketStatus.ASSIGNED,
                history.get(1).getNewStatus()
        );

        assertEquals(
                TicketStatus.ASSIGNED,
                history.get(2).getPreviousStatus()
        );
        assertEquals(
                TicketStatus.IN_PROGRESS,
                history.get(2).getNewStatus()
        );

        assertEquals(
                TicketStatus.IN_PROGRESS,
                history.get(3).getPreviousStatus()
        );
        assertEquals(
                TicketStatus.RESOLVED,
                history.get(3).getNewStatus()
        );

        assertEquals(
                TicketStatus.RESOLVED,
                history.get(4).getPreviousStatus()
        );
        assertEquals(
                TicketStatus.CLOSED,
                history.get(4).getNewStatus()
        );

        for (int i = 1; i < history.size(); i++) {
            assertFalse(
                    history.get(i).getChangedAt()
                            .isBefore(history.get(i - 1).getChangedAt()),
                    "Ticket events must be in chronological order"
            );
        }
    }

    @Test
    @DisplayName("Invalid transition must not modify Ticket or create history event")
    void updateTicketStatus_InvalidTransition_ShouldNotModifyDatabase() {

        User user = createTestUser();

        Ticket created = ticketService.createTicket(
                "Printer Not Working",
                "Printer is not responding.",
                user.getEmail()
        );

        String refNum = created.getReferenceNumber();

        assertThrows(
                InvalidTicketStatusException.class,
                () -> ticketService.updateTicketStatus(
                        refNum,
                        TicketStatus.RESOLVED
                )
        );

        entityManager.flush();
        entityManager.clear();

        Ticket unchangedTicket =
                ticketRepository.findByReferenceNumber(refNum)
                        .orElseThrow();

        assertEquals(
                TicketStatus.RAISED,
                unchangedTicket.getStatus()
        );

        List<TicketEvent> events =
                ticketEventRepository.findByTicketOrderByChangedAtAsc(
                        unchangedTicket
                );

        assertEquals(1, events.size());
        assertEquals(
                TicketStatus.RAISED,
                events.get(0).getNewStatus()
        );
    }
}
