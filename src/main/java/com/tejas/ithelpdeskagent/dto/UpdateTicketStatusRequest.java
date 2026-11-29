
package com.tejas.ithelpdeskagent.dto;

import com.tejas.ithelpdeskagent.enums.TicketStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateTicketStatusRequest(
        @NotNull TicketStatus status
) {}
