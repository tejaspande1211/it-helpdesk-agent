
package com.tejas.ithelpdeskagent.controller;

import com.tejas.ithelpdeskagent.dto.*;
import com.tejas.ithelpdeskagent.entity.Ticket;
import com.tejas.ithelpdeskagent.entity.TicketEvent;
import com.tejas.ithelpdeskagent.mapper.TicketMapper;
import com.tejas.ithelpdeskagent.service.TicketService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.List;

@RestController
@RequestMapping("/api/tickets")
@SecurityRequirement(name = "bearerAuth")
@Tag(
        name = "Ticket Management",
        description = "Create, retrieve, update, and track IT support tickets"
)
public class TicketController {

    private final TicketService ticketService;
    private final TicketMapper ticketMapper;

    public TicketController(
            TicketService ticketService,
            TicketMapper ticketMapper
    ) {
        this.ticketService = ticketService;
        this.ticketMapper = ticketMapper;
    }

    @PostMapping
    @Operation(
            summary = "Create a support ticket",
            description = """
                    Creates a new IT support ticket for the authenticated user.
                    The creator's identity is extracted from the JWT token.
                    """
    )
    public ResponseEntity<TicketResponse> createTicket(
            @Valid @RequestBody CreateTicketRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        Ticket ticket = ticketService.createTicket(
                request.getTitle(),
                request.getDescription(),
                jwt.getSubject()
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ticketMapper.toResponse(ticket));
    }

    @GetMapping("/{referenceNumber}")
    @Operation(
            summary = "Get ticket details",
            description = """
                    Retrieves a ticket using its reference number.
                    Users can only retrieve tickets belonging to their account.
                    """
    )
    public ResponseEntity<TicketResponse> getTicketByReferenceNumber(
            @PathVariable String referenceNumber,
            @AuthenticationPrincipal Jwt jwt
    ) {
        Ticket ticket = ticketService.getTicketByReferenceNumber(
                referenceNumber,
                jwt.getSubject()
        );

        return ResponseEntity.ok(ticketMapper.toResponse(ticket));
    }

    @PatchMapping("/{referenceNumber}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Update ticket status",
            description = """
                    Allows an administrator to update the status of a ticket
                    according to the permitted ticket lifecycle transitions.
                    """
    )
    public ResponseEntity<TicketResponse> updateTicketStatus(
            @PathVariable String referenceNumber,
            @Valid @RequestBody UpdateTicketStatusRequest request
    ) {
        Ticket ticket = ticketService.updateTicketStatus(
                referenceNumber,
                request.status()
        );

        return ResponseEntity.ok(ticketMapper.toResponse(ticket));
    }

    @GetMapping("/{referenceNumber}/history")
    @Operation(
            summary = "Get ticket history",
            description = """
                    Retrieves the status and assignment history of a ticket.
                    Only the ticket owner can access this history through this endpoint.
                    """
    )
    public ResponseEntity<List<TicketEventResponse>> getTicketHistory(
            @PathVariable String referenceNumber,
            @AuthenticationPrincipal Jwt jwt
    ) {
        List<TicketEvent> history = ticketService.getTicketHistory(
                referenceNumber,
                jwt.getSubject()
        );

        return ResponseEntity.ok(
                ticketMapper.toEventResponseList(history)
        );
    }
}
