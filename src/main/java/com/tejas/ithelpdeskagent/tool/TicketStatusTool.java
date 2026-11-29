
package com.tejas.ithelpdeskagent.tool;

import com.tejas.ithelpdeskagent.entity.Ticket;
import com.tejas.ithelpdeskagent.service.TicketService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class TicketStatusTool {

    private final TicketService ticketService;

    public TicketStatusTool(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @Tool(description = """
            Get the status of a support ticket using its reference number.
            Use this when the user asks about their ticket status.
            The ticket must belong to the authenticated user.
            """)
    public String getTicketStatus(String referenceNumber) {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null) {
            return "Unable to identify the authenticated user.";
        }

        String userEmail = authentication.getName();

        Ticket ticket = ticketService.getTicketByReferenceNumber(
                referenceNumber,
                userEmail
        );

        return """
                Ticket Reference: %s
                Title: %s
                Status: %s
                """.formatted(
                ticket.getReferenceNumber(),
                ticket.getTitle(),
                ticket.getStatus()
        );
    }
}
