
package com.tejas.ithelpdeskagent.controller;

import com.tejas.ithelpdeskagent.dto.*;
import com.tejas.ithelpdeskagent.entity.Ticket;
import com.tejas.ithelpdeskagent.entity.TicketEvent;
import com.tejas.ithelpdeskagent.enums.TicketStatus;
import com.tejas.ithelpdeskagent.mapper.TicketMapper;
import com.tejas.ithelpdeskagent.service.AdminResolutionSuggestionGenerator;
import com.tejas.ithelpdeskagent.service.AdminResolutionSuggestionService;
import com.tejas.ithelpdeskagent.service.TicketService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/tickets")
@PreAuthorize("hasRole('ADMIN')")
@SecurityRequirement(name = "bearerAuth")
@Tag(
        name = "Admin - Ticket Management",
        description = "Admin operations for managing tickets, assignments, resolution notes, and AI resolution suggestions"
)
public class AdminTicketController {

    private final TicketService ticketService;
    private final TicketMapper ticketMapper;
    private final AdminResolutionSuggestionGenerator suggestionGenerator;
    private final AdminResolutionSuggestionService suggestionService;

    public AdminTicketController(
            TicketService ticketService,
            TicketMapper ticketMapper,
            AdminResolutionSuggestionGenerator suggestionGenerator,
            AdminResolutionSuggestionService suggestionService
    ) {
        this.ticketService = ticketService;
        this.ticketMapper = ticketMapper;
        this.suggestionGenerator = suggestionGenerator;
        this.suggestionService = suggestionService;
    }

    @GetMapping
    @Operation(
            summary = "Get all tickets",
            description = "Retrieves all tickets. Optionally filter tickets by their current status."
    )
    public ResponseEntity<List<TicketResponse>> getTickets(
            @RequestParam(required = false) TicketStatus status
    ) {
        List<Ticket> tickets = (status == null)
                ? ticketService.getAllTickets()
                : ticketService.getTicketsByStatus(status);

        return ResponseEntity.ok(
                tickets.stream()
                        .map(ticketMapper::toResponse)
                        .toList()
        );
    }

    @GetMapping("/{referenceNumber}")
    @Operation(
            summary = "Get ticket details",
            description = "Retrieves complete details of a ticket using its reference number."
    )
    public ResponseEntity<TicketResponse> getTicket(
            @PathVariable String referenceNumber
    ) {
        Ticket ticket = ticketService.getTicketForAdmin(referenceNumber);
        return ResponseEntity.ok(ticketMapper.toResponse(ticket));
    }

    @PatchMapping("/{referenceNumber}/assignment")
    @Operation(
            summary = "Assign a ticket",
            description = "Assigns a ticket to an administrator using the administrator's email address."
    )
    public ResponseEntity<TicketResponse> assignTicket(
            @PathVariable String referenceNumber,
            @Valid @RequestBody AssignTicketRequest request
    ) {
        Ticket ticket = ticketService.assignTicket(
                referenceNumber,
                request.adminEmail()
        );

        return ResponseEntity.ok(ticketMapper.toResponse(ticket));
    }

    @PatchMapping("/{referenceNumber}/resolution-notes")
    @Operation(
            summary = "Add resolution notes",
            description = "Adds or updates the resolution notes for a ticket."
    )
    public ResponseEntity<TicketResponse> addResolutionNotes(
            @PathVariable String referenceNumber,
            @Valid @RequestBody ResolutionNotesRequest request
    ) {
        Ticket ticket = ticketService.addResolutionNotes(
                referenceNumber,
                request.notes()
        );

        return ResponseEntity.ok(ticketMapper.toResponse(ticket));
    }

    @PatchMapping("/{referenceNumber}/status")
    @Operation(
            summary = "Update ticket status",
            description = "Changes the ticket status according to the permitted ticket lifecycle transitions."
    )
    public ResponseEntity<TicketResponse> updateStatus(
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
            description = "Retrieves the audit history of status changes and ticket assignments."
    )
    public ResponseEntity<List<TicketEventResponse>> getTicketHistory(
            @PathVariable String referenceNumber
    ) {
        List<TicketEvent> events =
                ticketService.getAdminTicketHistory(referenceNumber);

        return ResponseEntity.ok(
                ticketMapper.toEventResponseList(events)
        );
    }

    @PostMapping("/{referenceNumber}/resolution-suggestion")
    @Operation(
            summary = "Generate AI resolution suggestion",
            description = "Uses AI and similar resolved tickets to generate a resolution suggestion for an active ticket."
    )
    public ResponseEntity<String> generateResolutionSuggestion(
            @PathVariable String referenceNumber
    ) {
        String suggestion =
                suggestionGenerator.generateSuggestion(referenceNumber);

        return ResponseEntity.ok(suggestion);
    }

    @GetMapping("/{referenceNumber}/resolution-suggestions")
    @Operation(
            summary = "Get resolution suggestions",
            description = "Retrieves all AI-generated resolution suggestions associated with a ticket, including their review status."
    )
    public ResponseEntity<List<AdminResolutionSuggestionResponse>>
    getResolutionSuggestions(
            @PathVariable String referenceNumber
    ) {
        return ResponseEntity.ok(
                suggestionService.getSuggestionsForTicket(referenceNumber)
        );
    }

    @PatchMapping(
            "/{referenceNumber}/resolution-suggestions/{suggestionId}/approve"
    )
    @Operation(
            summary = "Approve resolution suggestion",
            description = "Approves a pending AI-generated resolution suggestion without modifying the ticket's resolution notes."
    )
    public ResponseEntity<AdminResolutionSuggestionResponse> approveSuggestion(
            @PathVariable String referenceNumber,
            @PathVariable Long suggestionId
    ) {
        return ResponseEntity.ok(
                suggestionService.approveSuggestion(
                        referenceNumber,
                        suggestionId
                )
        );
    }

    @PatchMapping(
            "/{referenceNumber}/resolution-suggestions/{suggestionId}/edit"
    )
    @Operation(
            summary = "Edit and approve resolution suggestion",
            description = "Allows an administrator to edit an AI-generated suggestion and approve the edited version."
    )
    public ResponseEntity<AdminResolutionSuggestionResponse> editSuggestion(
            @PathVariable String referenceNumber,
            @PathVariable Long suggestionId,
            @Valid @RequestBody EditResolutionSuggestionRequest request
    ) {
        return ResponseEntity.ok(
                suggestionService.editAndApproveSuggestion(
                        referenceNumber,
                        suggestionId,
                        request.editedText()
                )
        );
    }

    @PatchMapping(
            "/{referenceNumber}/resolution-suggestions/{suggestionId}/reject"
    )
    @Operation(
            summary = "Reject resolution suggestion",
            description = "Rejects a pending AI-generated resolution suggestion."
    )
    public ResponseEntity<AdminResolutionSuggestionResponse> rejectSuggestion(
            @PathVariable String referenceNumber,
            @PathVariable Long suggestionId
    ) {
        return ResponseEntity.ok(
                suggestionService.rejectSuggestion(
                        referenceNumber,
                        suggestionId
                )
        );
    }
}
