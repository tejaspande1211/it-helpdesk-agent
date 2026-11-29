
package com.tejas.ithelpdeskagent.entity;

import com.tejas.ithelpdeskagent.enums.TicketEventType;
import com.tejas.ithelpdeskagent.enums.TicketStatus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "ticket_events")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TicketEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false)
    private Ticket ticket;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", length = 30)
    private TicketEventType eventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status")
    private TicketStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status")
    private TicketStatus newStatus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "previous_assignee_id")
    private User previousAssignee;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "new_assignee_id")
    private User newAssignee;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private LocalDateTime changedAt;

    // Status transition event
    public TicketEvent(
            Ticket ticket,
            TicketStatus previousStatus,
            TicketStatus newStatus
    ) {
        this.ticket = ticket;
        this.eventType = TicketEventType.STATUS_CHANGE;
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
    }

    // Assignment or reassignment event
    public TicketEvent(
            Ticket ticket,
            User previousAssignee,
            User newAssignee
    ) {
        this.ticket = ticket;
        this.eventType = TicketEventType.ASSIGNMENT;
        this.previousAssignee = previousAssignee;
        this.newAssignee = newAssignee;
    }

    @PrePersist
    protected void onCreate() {
        this.changedAt = LocalDateTime.now();
    }
}
