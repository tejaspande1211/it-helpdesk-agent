package com.tejas.ithelpdeskagent.dto;

import com.tejas.ithelpdeskagent.enums.ResolutionSuggestionStatus;

import java.time.LocalDateTime;
import java.util.List;

public record AdminResolutionSuggestionResponse(
        Long id,
        String ticketReference,
        String suggestionText,
        String reviewedText,
        ResolutionSuggestionStatus status,
        String reviewedByEmail,
        LocalDateTime generatedAt,
        LocalDateTime reviewedAt,
        List<String> sourceTicketReferences
) {
}