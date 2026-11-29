
package com.tejas.ithelpdeskagent.service;

import com.tejas.ithelpdeskagent.dto.AdminResolutionSuggestionResponse;
import com.tejas.ithelpdeskagent.entity.AdminResolutionSuggestion;
import com.tejas.ithelpdeskagent.entity.Ticket;
import com.tejas.ithelpdeskagent.enums.ResolutionSuggestionStatus;
import com.tejas.ithelpdeskagent.enums.TicketCategory;
import com.tejas.ithelpdeskagent.enums.TicketStatus;
import com.tejas.ithelpdeskagent.exception.TicketNotFoundException;
import com.tejas.ithelpdeskagent.repository.AdminResolutionSuggestionRepository;
import com.tejas.ithelpdeskagent.repository.TicketRepository;
import com.tejas.ithelpdeskagent.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminResolutionSuggestionServiceTest {

    private TicketRepository ticketRepository;
    private TicketVectorService ticketVectorService;
    private AdminResolutionSuggestionRepository suggestionRepository;
    private UserRepository userRepository;
    private AdminResolutionSuggestionService suggestionService;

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
    }

    private Ticket createCurrentTicket(String reference) {
        Ticket ticket = mock(Ticket.class);

        when(ticket.getReferenceNumber()).thenReturn(reference);
        when(ticket.getTitle()).thenReturn("Laptop issue");
        when(ticket.getDescription()).thenReturn("Laptop is not starting");
        when(ticket.getStatus()).thenReturn(TicketStatus.IN_PROGRESS);
        when(ticket.getCategory()).thenReturn(TicketCategory.IT_ISSUE);

        return ticket;
    }

    private Ticket createResolvedTicket(String reference) {
        Ticket ticket = mock(Ticket.class);

        when(ticket.getReferenceNumber()).thenReturn(reference);
        when(ticket.getStatus()).thenReturn(TicketStatus.RESOLVED);
        when(ticket.getCategory()).thenReturn(TicketCategory.IT_ISSUE);
        when(ticket.getResolutionNotes()).thenReturn(
                "Restarted the laptop and reinstalled the network adapter driver."
        );

        return ticket;
    }

    private Document createDocument(String reference, double score) {
        return Document.builder()
                .id("test-" + reference)
                .text("Test ticket content")
                .metadata(Map.of("ticketReference", reference))
                .score(score)
                .build();
    }

    @Test
    void shouldReturnSimilarResolvedItTickets() {
        Ticket currentTicket = createCurrentTicket("TKT-CURRENT");
        Ticket resolvedTicket = createResolvedTicket("TKT-RESOLVED");

        when(ticketRepository.findByReferenceNumber("TKT-CURRENT"))
                .thenReturn(Optional.of(currentTicket));

        when(ticketVectorService.findSimilarResolvedTickets(anyString()))
                .thenReturn(List.of(createDocument("TKT-RESOLVED", 0.90)));

        when(ticketRepository
                .findAllByReferenceNumberInAndStatusAndCategoryOrderByUpdatedAtDesc(
                        List.of("TKT-RESOLVED"),
                        TicketStatus.RESOLVED,
                        TicketCategory.IT_ISSUE
                ))
                .thenReturn(List.of(resolvedTicket));

        List<Ticket> result =
                suggestionService.findSimilarResolvedTickets("TKT-CURRENT");

        assertEquals(1, result.size());
        assertEquals("TKT-RESOLVED", result.get(0).getReferenceNumber());

        verify(ticketRepository)
                .findAllByReferenceNumberInAndStatusAndCategoryOrderByUpdatedAtDesc(
                        List.of("TKT-RESOLVED"),
                        TicketStatus.RESOLVED,
                        TicketCategory.IT_ISSUE
                );
    }

    @Test
    void shouldExcludeCurrentTicket() {
        Ticket currentTicket = createCurrentTicket("TKT-CURRENT");

        when(ticketRepository.findByReferenceNumber("TKT-CURRENT"))
                .thenReturn(Optional.of(currentTicket));

        when(ticketVectorService.findSimilarResolvedTickets(anyString()))
                .thenReturn(List.of(createDocument("TKT-CURRENT", 0.95)));

        List<Ticket> result =
                suggestionService.findSimilarResolvedTickets("TKT-CURRENT");

        assertTrue(result.isEmpty());

        verify(ticketRepository, never())
                .findAllByReferenceNumberInAndStatusAndCategoryOrderByUpdatedAtDesc(
                        anyList(), any(), any()
                );
    }

    @Test
    void shouldReturnEmptyWhenNoSimilarTicketsExist() {
        Ticket currentTicket = createCurrentTicket("TKT-CURRENT");

        when(ticketRepository.findByReferenceNumber("TKT-CURRENT"))
                .thenReturn(Optional.of(currentTicket));

        when(ticketVectorService.findSimilarResolvedTickets(anyString()))
                .thenReturn(List.of());

        List<Ticket> result =
                suggestionService.findSimilarResolvedTickets("TKT-CURRENT");

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldIgnoreDocumentsBelowSimilarityThreshold() {
        Ticket currentTicket = createCurrentTicket("TKT-CURRENT");

        when(ticketRepository.findByReferenceNumber("TKT-CURRENT"))
                .thenReturn(Optional.of(currentTicket));

        when(ticketVectorService.findSimilarResolvedTickets(anyString()))
                .thenReturn(List.of(createDocument("TKT-LOW-SCORE", 0.60)));

        List<Ticket> result =
                suggestionService.findSimilarResolvedTickets("TKT-CURRENT");

        assertTrue(result.isEmpty());

        verify(ticketRepository, never())
                .findAllByReferenceNumberInAndStatusAndCategoryOrderByUpdatedAtDesc(
                        anyList(), any(), any()
                );
    }

    @Test
    void shouldThrowExceptionWhenCurrentTicketDoesNotExist() {
        when(ticketRepository.findByReferenceNumber("TKT-MISSING"))
                .thenReturn(Optional.empty());

        assertThrows(
                TicketNotFoundException.class,
                () -> suggestionService.findSimilarResolvedTickets("TKT-MISSING")
        );

        verifyNoInteractions(ticketVectorService);
    }

    @Test
    void shouldReturnSuggestionResponsesForExistingTicket() {
        Ticket currentTicket = createCurrentTicket("TKT-CURRENT");

        AdminResolutionSuggestion suggestion =
                mock(AdminResolutionSuggestion.class);

        when(ticketRepository.findByReferenceNumber("TKT-CURRENT"))
                .thenReturn(Optional.of(currentTicket));

        when(suggestionRepository
                .findAllByTicket_ReferenceNumberOrderByGeneratedAtDesc("TKT-CURRENT"))
                .thenReturn(List.of(suggestion));

        when(suggestion.getId()).thenReturn(1L);
        when(suggestion.getTicket()).thenReturn(currentTicket);
        when(suggestion.getSuggestionText()).thenReturn("Update WiFi driver.");
        when(suggestion.getReviewedText()).thenReturn(null);
        when(suggestion.getStatus()).thenReturn(ResolutionSuggestionStatus.PENDING);
        when(suggestion.getReviewedBy()).thenReturn(null);
        when(suggestion.getGeneratedAt()).thenReturn(LocalDateTime.now());
        when(suggestion.getReviewedAt()).thenReturn(null);

        Ticket sourceTicket = createResolvedTicket("TKT-SOURCE");

        when(suggestion.getSourceTickets())
                .thenReturn(List.of(sourceTicket));

        List<AdminResolutionSuggestionResponse> result =
                suggestionService.getSuggestionsForTicket("TKT-CURRENT");

        assertEquals(1, result.size());

        AdminResolutionSuggestionResponse response = result.get(0);

        assertEquals(1L, response.id());
        assertEquals("TKT-CURRENT", response.ticketReference());
        assertEquals("Update WiFi driver.", response.suggestionText());
        assertEquals(ResolutionSuggestionStatus.PENDING, response.status());
        assertEquals(
                List.of("TKT-SOURCE"),
                response.sourceTicketReferences()
        );

        verify(suggestionRepository)
                .findAllByTicket_ReferenceNumberOrderByGeneratedAtDesc(
                        "TKT-CURRENT"
                );
    }

    @Test
    void shouldThrowExceptionWhenTicketDoesNotExistForSuggestionRetrieval() {
        when(ticketRepository.findByReferenceNumber("TKT-MISSING"))
                .thenReturn(Optional.empty());

        assertThrows(
                TicketNotFoundException.class,
                () -> suggestionService.getSuggestionsForTicket("TKT-MISSING")
        );

        verifyNoInteractions(suggestionRepository);
    }
}
