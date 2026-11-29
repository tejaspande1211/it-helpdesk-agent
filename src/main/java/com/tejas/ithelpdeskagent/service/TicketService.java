
package com.tejas.ithelpdeskagent.service;

import com.tejas.ithelpdeskagent.entity.Ticket;
import com.tejas.ithelpdeskagent.entity.TicketEvent;
import com.tejas.ithelpdeskagent.entity.User;
import com.tejas.ithelpdeskagent.enums.TicketStatus;
import com.tejas.ithelpdeskagent.exception.InvalidTicketStatusException;
import com.tejas.ithelpdeskagent.exception.TicketNotFoundException;
import com.tejas.ithelpdeskagent.repository.TicketEventRepository;
import com.tejas.ithelpdeskagent.repository.TicketRepository;
import com.tejas.ithelpdeskagent.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.tejas.ithelpdeskagent.enums.Role;
import java.util.List;
import java.util.UUID;
import com.tejas.ithelpdeskagent.enums.TicketCategory;


@Service
public class TicketService {

    private final TicketRepository ticketRepository;
    private final TicketEventRepository ticketEventRepository;
    private final UserRepository userRepository;
    private final TicketVectorService ticketVectorService;

    public TicketService(
            TicketRepository ticketRepository,
            TicketEventRepository ticketEventRepository,
            UserRepository userRepository,
            TicketVectorService ticketVectorService
    ) {
        this.ticketRepository = ticketRepository;
        this.ticketEventRepository = ticketEventRepository;
        this.userRepository = userRepository;
        this.ticketVectorService = ticketVectorService;
    }


    @Transactional
    public Ticket createTicket(
            String title,
            String description,
            String userEmail
    ) {
        return createTicketInternal(
                title,
                description,
                userEmail,
                TicketCategory.IT_ISSUE
        );
    }

    @Transactional
    public Ticket createTicket(
            String title,
            String description,
            String userEmail,
            TicketCategory category
    ) {
        return createTicketInternal(
                title,
                description,
                userEmail,
                category
        );
    }

    private Ticket createTicketInternal(
            String title,
            String description,
            String userEmail,
            TicketCategory category
    ) {
        if (category == null) {
            throw new IllegalArgumentException(
                    "Ticket category is required"
            );
        }

        User user = getAuthenticatedUser(userEmail);

        String referenceNumber = "TKT-" +
                UUID.randomUUID().toString()
                        .substring(0, 8).toUpperCase();

        Ticket ticket = new Ticket(
                referenceNumber,
                title,
                description,
                TicketStatus.RAISED,
                category,
                user
        );

        Ticket savedTicket = ticketRepository.save(ticket);

        TicketEvent initialEvent = new TicketEvent(
                savedTicket,
                null,
                TicketStatus.RAISED
        );

        ticketEventRepository.save(initialEvent);
        ticketVectorService.saveTicket(savedTicket);

        return savedTicket;
    }


    @Transactional(readOnly = true)
    public Ticket getTicketByReferenceNumber(
            String referenceNumber,
            String userEmail
    ) {
        return ticketRepository
                .findByReferenceNumberAndCreatedBy_EmailIgnoreCase(
                        referenceNumber,
                        userEmail
                )
                .orElseThrow(() -> new TicketNotFoundException(
                        "Ticket not found with reference number: " + referenceNumber
                ));
    }


    @Transactional
    public Ticket updateTicketStatus(
            String referenceNumber,
            TicketStatus newStatus
    ) {
        Ticket ticket = ticketRepository.findByReferenceNumber(referenceNumber)
                .orElseThrow(() -> new TicketNotFoundException(
                        "Ticket not found with reference number: " + referenceNumber
                ));

        TicketStatus currentStatus = ticket.getStatus();

        // 1. Validate the status transition first
        boolean isValid = switch (currentStatus) {
            case RAISED -> newStatus == TicketStatus.ASSIGNED;
            case ASSIGNED -> newStatus == TicketStatus.IN_PROGRESS;
            case IN_PROGRESS -> newStatus == TicketStatus.RESOLVED;
            case RESOLVED -> newStatus == TicketStatus.CLOSED;
            case CLOSED -> false;
        };

        if (!isValid) {
            throw new InvalidTicketStatusException(
                    "Invalid status transition from "
                            + currentStatus + " to " + newStatus
            );
        }

        // 2. Validate resolution notes
        if (newStatus == TicketStatus.RESOLVED
                && (ticket.getResolutionNotes() == null
                || ticket.getResolutionNotes().isBlank())) {

            throw new InvalidTicketStatusException(
                    "Resolution notes must be added before resolving a ticket"
            );
        }

        // 3. Record status history
        TicketEvent event = new TicketEvent(
                ticket,
                currentStatus,
                newStatus
        );

        ticketEventRepository.save(event);

        // 4. Update ticket status
        ticket.setStatus(newStatus);

        return ticket;
    }


    @Transactional(readOnly = true)
    public List<TicketEvent> getTicketHistory(
            String referenceNumber,
            String userEmail
    ) {
        Ticket ticket = getTicketByReferenceNumber(
                referenceNumber,
                userEmail
        );

        return ticketEventRepository
                .findByTicketOrderByChangedAtAsc(ticket);
    }

    private User getAuthenticatedUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new IllegalStateException(
                        "Authenticated user no longer exists"
                ));
    }
    @Transactional(readOnly = true)
    public List<Ticket> getMyTickets(String userEmail) {
        return ticketRepository
                .findAllByCreatedBy_EmailIgnoreCaseOrderByCreatedAtDesc(userEmail);
    }
    @Transactional(readOnly = true)
    public List<Ticket> getAllTickets() {
        return ticketRepository.findAllByOrderByCreatedAtDesc();
    }
    @Transactional(readOnly = true)
    public List<Ticket> getTicketsByStatus(TicketStatus status) {
        return ticketRepository.findAllByStatusOrderByCreatedAtDesc(status);
    }

    @Transactional(readOnly = true)
    public Ticket getTicketForAdmin(String referenceNumber) {
        return ticketRepository.findByReferenceNumber(referenceNumber)
                .orElseThrow(() -> new TicketNotFoundException(
                        "Ticket not found: " + referenceNumber
                ));
    }

    @Transactional(readOnly = true)
    public List<TicketEvent> getAdminTicketHistory(String referenceNumber) {
        Ticket ticket = getTicketForAdmin(referenceNumber);

        return ticketEventRepository.findByTicketOrderByChangedAtAsc(ticket);
    }


    @Transactional
    public Ticket assignTicket(String referenceNumber, String adminEmail) {

        Ticket ticket = getTicketForAdmin(referenceNumber);
        User admin = getAuthenticatedUser(adminEmail);

        if (admin.getRole() != Role.ADMIN) {
            throw new IllegalArgumentException(
                    "Only admins can be assigned tickets"
            );
        }

        if (ticket.getStatus() != TicketStatus.RAISED
                && ticket.getStatus() != TicketStatus.ASSIGNED) {
            throw new InvalidTicketStatusException(
                    "Cannot assign ticket in status: " + ticket.getStatus()
            );
        }

        User previousAssignee = ticket.getAssignedTo();

        if (previousAssignee != null
                && previousAssignee.getId().equals(admin.getId())) {
            throw new IllegalArgumentException(
                    "Ticket is already assigned to this admin"
            );
        }

        // First assignment also transitions RAISED -> ASSIGNED
        if (ticket.getStatus() == TicketStatus.RAISED) {
            ticketEventRepository.save(new TicketEvent(
                    ticket,
                    TicketStatus.RAISED,
                    TicketStatus.ASSIGNED
            ));

            ticket.setStatus(TicketStatus.ASSIGNED);
        }

        // Record assignment or reassignment
        ticketEventRepository.save(new TicketEvent(
                ticket,
                previousAssignee,
                admin
        ));

        ticket.setAssignedTo(admin);

        return ticket;
    }

    @Transactional
    public Ticket addResolutionNotes(String referenceNumber, String notes) {
        Ticket ticket = getTicketForAdmin(referenceNumber);

        if (ticket.getStatus() != TicketStatus.IN_PROGRESS) {
            throw new InvalidTicketStatusException(
                    "Resolution notes can only be added to IN_PROGRESS tickets"
            );
        }

        if (notes == null || notes.isBlank()) {
            throw new IllegalArgumentException("Resolution notes cannot be empty");
        }

        ticket.setResolutionNotes(notes.trim());

        return ticket;
    }
}
