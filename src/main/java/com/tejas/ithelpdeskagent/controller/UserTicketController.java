
package com.tejas.ithelpdeskagent.controller;

import com.tejas.ithelpdeskagent.dto.TicketResponse;
import com.tejas.ithelpdeskagent.entity.Ticket;
import com.tejas.ithelpdeskagent.mapper.TicketMapper;
import com.tejas.ithelpdeskagent.service.TicketService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/user/tickets")
@SecurityRequirement(name = "bearerAuth")
@Tag(
        name = "User - Tickets",
        description = "Operations for viewing tickets belonging to the authenticated user"
)
public class UserTicketController {

    private final TicketService ticketService;
    private final TicketMapper ticketMapper;

    public UserTicketController(
            TicketService ticketService,
            TicketMapper ticketMapper) {
        this.ticketService = ticketService;
        this.ticketMapper = ticketMapper;
    }

    @GetMapping
    @Operation(
            summary = "Get my tickets",
            description = """
                    Retrieves all tickets created by the authenticated user.
                    The user's identity is extracted from the JWT token.
                    """
    )
    public ResponseEntity<List<TicketResponse>> getMyTickets(
            @AuthenticationPrincipal Jwt jwt) {

        List<Ticket> tickets =
                ticketService.getMyTickets(jwt.getSubject());

        return ResponseEntity.ok(
                tickets.stream()
                        .map(ticketMapper::toResponse)
                        .toList()
        );
    }
}
