
package com.tejas.ithelpdeskagent.service;

import com.tejas.ithelpdeskagent.dto.AdminResolutionSuggestionResponse;
import com.tejas.ithelpdeskagent.entity.AdminResolutionSuggestion;
import com.tejas.ithelpdeskagent.entity.Ticket;
import com.tejas.ithelpdeskagent.entity.User;
import com.tejas.ithelpdeskagent.enums.TicketCategory;
import com.tejas.ithelpdeskagent.enums.TicketStatus;
import com.tejas.ithelpdeskagent.exception.AuthenticatedUserNotFoundException;
import com.tejas.ithelpdeskagent.exception.InvalidTicketStatusException;
import com.tejas.ithelpdeskagent.exception.SuggestionAlreadyReviewedException;
import com.tejas.ithelpdeskagent.exception.TicketNotFoundException;
import com.tejas.ithelpdeskagent.mapper.AdminResolutionSuggestionMapper;
import com.tejas.ithelpdeskagent.repository.AdminResolutionSuggestionRepository;
import com.tejas.ithelpdeskagent.repository.TicketRepository;
import com.tejas.ithelpdeskagent.repository.UserRepository;

import org.springframework.ai.document.Document;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AdminResolutionSuggestionService {

    private static final double SIMILARITY_THRESHOLD = 0.70;

    private final TicketRepository ticketRepository;
    private final TicketVectorService ticketVectorService;
    private final AdminResolutionSuggestionRepository suggestionRepository;
    private final UserRepository userRepository;

    public AdminResolutionSuggestionService(
            TicketRepository ticketRepository,
            TicketVectorService ticketVectorService,
            AdminResolutionSuggestionRepository suggestionRepository,
            UserRepository userRepository
    ) {
        this.ticketRepository = ticketRepository;
        this.ticketVectorService = ticketVectorService;
        this.suggestionRepository = suggestionRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<AdminResolutionSuggestionResponse> getSuggestionsForTicket(
            String referenceNumber
    ) {
        ticketRepository.findByReferenceNumber(referenceNumber)
                .orElseThrow(() -> new TicketNotFoundException(
                        "Ticket not found: " + referenceNumber
                ));

        return suggestionRepository
                .findAllByTicket_ReferenceNumberOrderByGeneratedAtDesc(
                        referenceNumber
                )
                .stream()
                .map(AdminResolutionSuggestionMapper::toResponse)
                .toList();
    }

    @Transactional
    public AdminResolutionSuggestionResponse approveSuggestion(
            String referenceNumber,
            Long suggestionId
    ) {
        AdminResolutionSuggestion suggestion =
                getSuggestion(referenceNumber, suggestionId);

        User reviewer = getAuthenticatedAdmin();

        try {
            suggestion.approve(reviewer);
        } catch (IllegalStateException exception) {
            throw new SuggestionAlreadyReviewedException(
                    exception.getMessage()
            );
        }

        return AdminResolutionSuggestionMapper.toResponse(suggestion);
    }

    @Transactional
    public AdminResolutionSuggestionResponse editAndApproveSuggestion(
            String referenceNumber,
            Long suggestionId,
            String editedText
    ) {
        AdminResolutionSuggestion suggestion =
                getSuggestion(referenceNumber, suggestionId);

        User reviewer = getAuthenticatedAdmin();

        try {
            suggestion.editAndApprove(reviewer, editedText);
        } catch (IllegalStateException exception) {
            throw new SuggestionAlreadyReviewedException(
                    exception.getMessage()
            );
        }

        return AdminResolutionSuggestionMapper.toResponse(suggestion);
    }

    @Transactional
    public AdminResolutionSuggestionResponse rejectSuggestion(
            String referenceNumber,
            Long suggestionId
    ) {
        AdminResolutionSuggestion suggestion =
                getSuggestion(referenceNumber, suggestionId);

        User reviewer = getAuthenticatedAdmin();

        try {
            suggestion.reject(reviewer);
        } catch (IllegalStateException exception) {
            throw new SuggestionAlreadyReviewedException(
                    exception.getMessage()
            );
        }

        return AdminResolutionSuggestionMapper.toResponse(suggestion);
    }

    private AdminResolutionSuggestion getSuggestion(
            String referenceNumber,
            Long suggestionId
    ) {
        return suggestionRepository
                .findByIdAndTicket_ReferenceNumber(
                        suggestionId,
                        referenceNumber
                )
                .orElseThrow(() -> new TicketNotFoundException(
                        "Resolution suggestion not found: " + suggestionId
                ));
    }

    private User getAuthenticatedAdmin() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null
                || authentication.getName().isBlank()) {
            throw new AuthenticatedUserNotFoundException(
                    "Authenticated admin could not be identified"
            );
        }

        String email = authentication.getName();

        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new AuthenticatedUserNotFoundException(
                        "Authenticated user not found: " + email
                ));
    }

    @Transactional(readOnly = true)
    public List<Ticket> findSimilarResolvedTickets(String referenceNumber) {

        Ticket currentTicket = ticketRepository
                .findByReferenceNumber(referenceNumber)
                .orElseThrow(() -> new TicketNotFoundException(
                        "Ticket not found: " + referenceNumber
                ));

        if (currentTicket.getStatus() != TicketStatus.IN_PROGRESS) {
            throw new InvalidTicketStatusException(
                    "Resolution suggestions are available only for IN_PROGRESS tickets"
            );
        }

        if (currentTicket.getCategory() != TicketCategory.IT_ISSUE) {
            throw new IllegalArgumentException(
                    "Resolution suggestions are available only for IT issues"
            );
        }

        String query = """
                Title: %s
                Description: %s
                """.formatted(
                currentTicket.getTitle(),
                currentTicket.getDescription()
        );

        List<Document> similarDocuments =
                ticketVectorService.findSimilarResolvedTickets(query);

        List<String> references = similarDocuments.stream()
                .filter(document -> document.getScore() != null)
                .filter(document ->
                        document.getScore() >= SIMILARITY_THRESHOLD)
                .map(document ->
                        document.getMetadata().get("ticketReference"))
                .filter(reference -> reference != null)
                .map(Object::toString)
                .filter(reference ->
                        !reference.equals(referenceNumber))
                .distinct()
                .toList();

        if (references.isEmpty()) {
            return List.of();
        }

        List<Ticket> resolvedTickets =
                ticketRepository
                        .findAllByReferenceNumberInAndStatusAndCategoryOrderByUpdatedAtDesc(
                                references,
                                TicketStatus.RESOLVED,
                                TicketCategory.IT_ISSUE
                        );

        resolvedTickets = resolvedTickets.stream()
                .filter(ticket ->
                        ticket.getResolutionNotes() != null)
                .filter(ticket ->
                        !ticket.getResolutionNotes().isBlank())
                .toList();

        Map<String, Ticket> ticketsByReference =
                resolvedTickets.stream()
                        .collect(Collectors.toMap(
                                Ticket::getReferenceNumber,
                                ticket -> ticket
                        ));

        return references.stream()
                .map(ticketsByReference::get)
                .filter(ticket -> ticket != null)
                .toList();
    }
}
