package com.tejas.ithelpdeskagent.mapper;

import com.tejas.ithelpdeskagent.dto.AdminResolutionSuggestionResponse;
import com.tejas.ithelpdeskagent.entity.AdminResolutionSuggestion;

import java.util.List;

public class AdminResolutionSuggestionMapper {

    private AdminResolutionSuggestionMapper() {
    }

    public static AdminResolutionSuggestionResponse toResponse(
            AdminResolutionSuggestion suggestion
    ) {
        List<String> sourceTicketReferences = suggestion.getSourceTickets()
                .stream()
                .map(ticket -> ticket.getReferenceNumber())
                .toList();

        return new AdminResolutionSuggestionResponse(
                suggestion.getId(),
                suggestion.getTicket().getReferenceNumber(),
                suggestion.getSuggestionText(),
                suggestion.getReviewedText(),
                suggestion.getStatus(),
                suggestion.getReviewedBy() != null
                        ? suggestion.getReviewedBy().getEmail()
                        : null,
                suggestion.getGeneratedAt(),
                suggestion.getReviewedAt(),
                sourceTicketReferences
        );
    }
}