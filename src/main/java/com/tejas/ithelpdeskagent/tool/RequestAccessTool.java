
package com.tejas.ithelpdeskagent.tool;

import com.tejas.ithelpdeskagent.entity.Ticket;
import com.tejas.ithelpdeskagent.enums.TicketCategory;
import com.tejas.ithelpdeskagent.service.TicketService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class RequestAccessTool {

    private final TicketService ticketService;

    public RequestAccessTool(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @Tool(description = """
            Submit an IT access request for an application or system.
            Requires the application name and business reason.
            Use this only when the user explicitly requests access.
            """)
    public String requestAccess(String applicationName, String reason) {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null) {
            return "Unable to identify the authenticated user.";
        }

        if (applicationName == null || applicationName.isBlank()
                || reason == null || reason.isBlank()) {
            return "Application name and access reason are required.";
        }

        Ticket ticket = ticketService.createTicket(
                "Access Request: " + applicationName.trim(),
                "Application: " + applicationName.trim()
                        + "\nReason: " + reason.trim(),
                authentication.getName(),
                TicketCategory.ACCESS_REQUEST
        );

        return "Access request submitted successfully. Reference: "
                + ticket.getReferenceNumber()
                + ", Status: " + ticket.getStatus();
    }
}
