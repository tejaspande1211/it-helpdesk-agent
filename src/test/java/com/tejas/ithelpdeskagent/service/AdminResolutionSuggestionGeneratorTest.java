
package com.tejas.ithelpdeskagent.service;

import com.tejas.ithelpdeskagent.entity.AdminResolutionSuggestion;
import com.tejas.ithelpdeskagent.entity.Ticket;
import com.tejas.ithelpdeskagent.enums.ResolutionSuggestionStatus;
import com.tejas.ithelpdeskagent.repository.AdminResolutionSuggestionRepository;
import com.tejas.ithelpdeskagent.repository.TicketRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class AdminResolutionSuggestionGeneratorTest {

    private ChatClient chatClient;
    private AdminResolutionSuggestionService suggestionService;
    private TicketRepository ticketRepository;
    private AdminResolutionSuggestionRepository suggestionRepository;

    private AdminResolutionSuggestionGenerator generator;

    @BeforeEach
    void setUp() {
        chatClient = mock(ChatClient.class);
        suggestionService = mock(AdminResolutionSuggestionService.class);
        ticketRepository = mock(TicketRepository.class);
        suggestionRepository = mock(AdminResolutionSuggestionRepository.class);

        generator = new AdminResolutionSuggestionGenerator(
                chatClient,
                suggestionService,
                ticketRepository,
                suggestionRepository
        );
    }

    @Test
    void shouldReturnMessageWhenNoSimilarTicketsExist() {

        Ticket currentTicket = mock(Ticket.class);

        when(ticketRepository.findByReferenceNumber("TKT-123"))
                .thenReturn(Optional.of(currentTicket));

        when(suggestionService.findSimilarResolvedTickets("TKT-123"))
                .thenReturn(List.of());

        String result = generator.generateSuggestion("TKT-123");

        assertEquals(
                "No similar resolved tickets were found. "
                        + "A resolution suggestion cannot be generated.",
                result
        );

        verify(ticketRepository).findByReferenceNumber("TKT-123");

        verifyNoInteractions(chatClient, suggestionRepository);
    }

    @Test
    void shouldGenerateAndPersistSuggestion() {

        // Arrange
        Ticket historicalTicket = mock(Ticket.class);
        Ticket currentTicket = mock(Ticket.class);

        when(suggestionService.findSimilarResolvedTickets("TKT-123"))
                .thenReturn(List.of(historicalTicket));

        when(ticketRepository.findByReferenceNumber("TKT-123"))
                .thenReturn(Optional.of(currentTicket));

        when(historicalTicket.getTitle())
                .thenReturn("Laptop WiFi issue");

        when(historicalTicket.getDescription())
                .thenReturn("WiFi keeps disconnecting");

        when(historicalTicket.getResolutionNotes())
                .thenReturn("Updated WiFi adapter driver and restarted laptop.");

        // Mock ChatClient fluent API
        ChatClient.ChatClientRequestSpec requestSpec =
                mock(ChatClient.ChatClientRequestSpec.class);

        ChatClient.CallResponseSpec responseSpec =
                mock(ChatClient.CallResponseSpec.class);

        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.system(anyString())).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(responseSpec);

        String aiResponse = """
                1. Update the WiFi adapter driver.
                2. Restart the laptop.
                """;

        when(responseSpec.content()).thenReturn(aiResponse);

        // Act
        String result = generator.generateSuggestion("TKT-123");

        // Assert generated response
        assertEquals(aiResponse, result);

        // Capture saved entity
        var captor = org.mockito.ArgumentCaptor.forClass(
                AdminResolutionSuggestion.class
        );

        verify(suggestionRepository).save(captor.capture());

        AdminResolutionSuggestion savedSuggestion = captor.getValue();

        // Verify persistence data
        assertEquals(currentTicket, savedSuggestion.getTicket());
        assertEquals(aiResponse, savedSuggestion.getSuggestionText());
        assertEquals(
                ResolutionSuggestionStatus.PENDING,
                savedSuggestion.getStatus()
        );
        assertNotNull(savedSuggestion.getGeneratedAt());
        assertEquals(
                List.of(historicalTicket),
                savedSuggestion.getSourceTickets()
        );

        // Verify interactions
        verify(ticketRepository)
                .findByReferenceNumber("TKT-123");

        verify(suggestionRepository, times(1))
                .save(any(AdminResolutionSuggestion.class));

        verify(chatClient).prompt();
    }
}
