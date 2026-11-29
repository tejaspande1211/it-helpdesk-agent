
package com.tejas.ithelpdeskagent.tool;

import com.tejas.ithelpdeskagent.entity.Ticket;
import com.tejas.ithelpdeskagent.service.TicketDuplicateService;
import com.tejas.ithelpdeskagent.service.TicketService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class CreateTicketTool {

    private final TicketService ticketService;
    private final TicketDuplicateService ticketDuplicateService;

    public CreateTicketTool(
            TicketService ticketService,
            TicketDuplicateService ticketDuplicateService
    ) {
        this.ticketService = ticketService;
        this.ticketDuplicateService = ticketDuplicateService;
    }

    @Tool(description = """
            Create an IT support ticket.
            Requires a concise title and detailed description.
            Use when the user explicitly asks to report or raise an IT issue.
            """)
    public String createTicket(String title, String description) {

        // 1. Get the currently authenticated user
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null) {
            return "Unable to identify the authenticated user.";
        }

        String userEmail = authentication.getName();

        // 2. Validate the ticket details
        if (title == null || title.isBlank()
                || description == null || description.isBlank()) {
            return "Ticket title and description are required.";
        }

        // 3. Check whether a similar open ticket already exists
        Optional<Ticket> duplicate =
                ticketDuplicateService.findDuplicate(
                        title + "\n" + description,
                        userEmail
                );

        if (duplicate.isPresent()) {
            Ticket existingTicket = duplicate.get();

            return "A similar open ticket already exists: "
                    + existingTicket.getReferenceNumber()
                    + " (Status: " + existingTicket.getStatus() + "). "
                    + "No new ticket was created.";
        }

        // 4. Create a new ticket
        Ticket ticket = ticketService.createTicket(
                title.trim(),
                description.trim(),
                userEmail
        );

        // 5. Return the result to the AI assistant
        return "Support ticket created successfully. Reference: "
                + ticket.getReferenceNumber()
                + ", Status: " + ticket.getStatus();
    }
}
