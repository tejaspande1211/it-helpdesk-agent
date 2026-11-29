package com.tejas.ithelpdeskagent.dto;

import com.tejas.ithelpdeskagent.enums.TicketStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketResponse {

    private String referenceNumber;
    private String title;
    private String description;
    private TicketStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String assignedToEmail;
    private String resolutionNotes;
}
