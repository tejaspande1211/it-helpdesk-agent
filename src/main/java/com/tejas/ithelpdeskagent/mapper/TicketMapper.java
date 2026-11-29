package com.tejas.ithelpdeskagent.mapper;

import com.tejas.ithelpdeskagent.entity.Ticket;
import com.tejas.ithelpdeskagent.entity.TicketEvent;
import com.tejas.ithelpdeskagent.dto.TicketResponse;
import com.tejas.ithelpdeskagent.dto.TicketEventResponse;
import org.springframework.stereotype.Component;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class TicketMapper {

    public TicketResponse toResponse(Ticket ticket) {
        if (ticket == null) return null;

        return TicketResponse.builder()
                .referenceNumber(ticket.getReferenceNumber())
                .title(ticket.getTitle())
                .description(ticket.getDescription())
                .status(ticket.getStatus())
                .createdAt(ticket.getCreatedAt())
                .updatedAt(ticket.getUpdatedAt())
                .assignedToEmail(
                        ticket.getAssignedTo() != null
                                ? ticket.getAssignedTo().getEmail()
                                : null
                )
                .resolutionNotes(ticket.getResolutionNotes())
                .build();
    }


    public TicketEventResponse toEventResponse(TicketEvent event) {
        if (event == null) {
            return null;
        }

        return TicketEventResponse.builder()
                .eventType(event.getEventType())
                .previousStatus(event.getPreviousStatus())
                .newStatus(event.getNewStatus())
                .previousAssigneeEmail(
                        event.getPreviousAssignee() != null
                                ? event.getPreviousAssignee().getEmail()
                                : null
                )
                .newAssigneeEmail(
                        event.getNewAssignee() != null
                                ? event.getNewAssignee().getEmail()
                                : null
                )
                .changedAt(event.getChangedAt())
                .build();
    }


    public List<TicketEventResponse> toEventResponseList(List<TicketEvent> events) {
        if (events == null) return null;
        return events.stream().map(this::toEventResponse).toList();
    }
}
