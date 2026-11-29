
package com.tejas.ithelpdeskagent.service;

import com.tejas.ithelpdeskagent.entity.Ticket;
import org.springframework.ai.document.Document;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import java.util.Optional;
import java.util.List;

@Service
public class FaqRagService {

    private final FaqSearchService faqSearchService;
    private final ChatClient chatClient;
    private final TicketService ticketService;
    private final TicketDuplicateService ticketDuplicateService;

    public FaqRagService(
            FaqSearchService faqSearchService,
            ChatClient chatClient,
            TicketService ticketService,
            TicketDuplicateService ticketDuplicateService
    ) {
        this.faqSearchService = faqSearchService;
        this.chatClient = chatClient;
        this.ticketService = ticketService;
        this.ticketDuplicateService = ticketDuplicateService;
    }

    public String answer(String question) {

        List<Document> documents =
                faqSearchService.search(question);

        List<Document> relevantDocuments = documents.stream()
                .filter(doc -> doc.getScore() != null)
                .filter(doc -> doc.getScore() >= 0.80)
                .toList();

        // No relevant FAQ found.
        if (relevantDocuments.isEmpty()) {
            return createFallbackTicket(question);
        }

        String context = relevantDocuments.stream()
                .map(Document::getText)
                .reduce("", (a, b) -> a + "\n\n" + b);

        return chatClient.prompt()
                .system("""
                You are an IT Helpdesk Assistant.
                Answer using only the provided FAQ context.
                If the answer is unavailable, say so.
                Do not invent troubleshooting steps.
                """)
                .user("""
                FAQ Context:
                %s

                User Question:
                %s
                """.formatted(context, question))
                .call()
                .content();
    }

    private String createFallbackTicket(String question) {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()
                || authentication.getName() == null) {
            throw new IllegalStateException(
                    "Authenticated user not found"
            );
        }

        String userEmail = authentication.getName();

        Optional<Ticket> duplicate =
                ticketDuplicateService.findDuplicate(question, userEmail);

        if (duplicate.isPresent()) {
            Ticket existingTicket = duplicate.get();

            return "A similar open support ticket already exists: "
                    + existingTicket.getReferenceNumber()
                    + " (Status: " + existingTicket.getStatus() + "). "
                    + "No new ticket was created.";
        }

        Ticket ticket = ticketService.createTicket(
                "IT Helpdesk: " + question,
                "No relevant FAQ was found for this issue.\nUser question: "
                        + question,
                userEmail
        );

        return "I couldn't find a sufficiently relevant FAQ. "
                + "A support ticket has been created: "
                + ticket.getReferenceNumber();
    }
}
