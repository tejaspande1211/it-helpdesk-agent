
package com.tejas.ithelpdeskagent.dto;

import com.tejas.ithelpdeskagent.enums.TicketEventType;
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
public class TicketEventResponse {

    private TicketEventType eventType;

    private TicketStatus previousStatus;
    private TicketStatus newStatus;

    private String previousAssigneeEmail;
    private String newAssigneeEmail;

    private LocalDateTime changedAt;
}
