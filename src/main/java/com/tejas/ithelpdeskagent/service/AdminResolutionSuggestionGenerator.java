
package com.tejas.ithelpdeskagent.service;

import com.tejas.ithelpdeskagent.entity.AdminResolutionSuggestion;
import com.tejas.ithelpdeskagent.entity.Ticket;
import com.tejas.ithelpdeskagent.exception.TicketNotFoundException;
import com.tejas.ithelpdeskagent.repository.AdminResolutionSuggestionRepository;
import com.tejas.ithelpdeskagent.repository.TicketRepository;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AdminResolutionSuggestionGenerator {

    private final ChatClient chatClient;
    private final AdminResolutionSuggestionService suggestionService;
    private final TicketRepository ticketRepository;
    private final AdminResolutionSuggestionRepository suggestionRepository;

    public AdminResolutionSuggestionGenerator(
            ChatClient chatClient,
            AdminResolutionSuggestionService suggestionService,
            TicketRepository ticketRepository,
            AdminResolutionSuggestionRepository suggestionRepository
    ) {
        this.chatClient = chatClient;
        this.suggestionService = suggestionService;
        this.ticketRepository = ticketRepository;
        this.suggestionRepository = suggestionRepository;
    }

    public String generateSuggestion(String referenceNumber) {

        // 1. Retrieve the current ticket.
        Ticket currentTicket = ticketRepository
                .findByReferenceNumber(referenceNumber)
                .orElseThrow(() -> new TicketNotFoundException(
                        "Ticket not found: " + referenceNumber
                ));

        // 2. Retrieve similar resolved tickets.
        List<Ticket> similarTickets =
                suggestionService.findSimilarResolvedTickets(referenceNumber);

        if (similarTickets.isEmpty()) {
            return "No similar resolved tickets were found. "
                    + "A resolution suggestion cannot be generated.";
        }

        // 3. Build historical evidence.
        String context = similarTickets.stream()
                .map(ticket -> """
                        Historical issue: %s
                        Historical description: %s
                        Actual resolution performed: %s
                        """.formatted(
                        ticket.getTitle(),
                        ticket.getDescription(),
                        ticket.getResolutionNotes()
                ))
                .reduce("", (a, b) -> a + "\n" + b);

        // 4. Generate a grounded suggestion.
        String generatedSuggestion = chatClient.prompt()
                .system("""
        You are an IT support assistant helping an IT admin.

        Draft a resolution suggestion using the current ticket
        and historical resolved tickets.

        STRICT RULES:

        1. Do not call two issues identical merely because they
           are semantically similar.

        2. Describe historical tickets as similar cases, not
           identical cases, unless their actual descriptions
           are exactly the same.

        3. Use historical resolution notes as evidence of
           previously performed actions.

        4. Never claim that an action has been performed on
           the current ticket.

        5. Separate verified historical actions from additional
           diagnostic recommendations.

        6. Do not invent technical details or claim that
           unverified actions were successful.

        7. Never declare the current ticket resolved or closed.

        8. Only an authorized admin can decide whether the
           issue is resolved and update the ticket status.

        9. If historical evidence is insufficient, clearly
           communicate the limitation.

        RESPONSE FORMAT:

        - Current issue understanding
        - Relevant historical evidence
        - Suggested troubleshooting steps
        - Additional diagnostic recommendations
        - When to escalate

        This is a recommendation for admin review only.
        """)
                .user("""
                        CURRENT TICKET

                        Reference: %s
                        Title: %s
                        Description: %s

                        HISTORICAL RESOLVED TICKETS

                        %s

                        Draft a resolution suggestion for the current ticket.
                        Focus on the actual reported problem.
                        """.formatted(
                        currentTicket.getReferenceNumber(),
                        currentTicket.getTitle(),
                        currentTicket.getDescription(),
                        context
                ))
                .call()
                .content();

        if (generatedSuggestion == null || generatedSuggestion.isBlank()) {
            throw new IllegalStateException(
                    "AI generated an empty resolution suggestion"
            );
        }

        // 5. Persist the suggestion as PENDING for admin review.
        AdminResolutionSuggestion suggestion =
                new AdminResolutionSuggestion(
                        currentTicket,
                        generatedSuggestion,
                        similarTickets
                );

        suggestionRepository.save(suggestion);

        return generatedSuggestion;
    }
}
