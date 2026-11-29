
package com.tejas.ithelpdeskagent.entity;

import com.tejas.ithelpdeskagent.enums.ResolutionSuggestionStatus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "admin_resolution_suggestions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AdminResolutionSuggestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false)
    private Ticket ticket;

    @Column(name = "suggestion_text", nullable = false, length = 5000)
    private String suggestionText;

    @Column(name = "reviewed_text", length = 5000)
    private String reviewedText;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ResolutionSuggestionStatus status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;

    @Column(name = "generated_at", nullable = false, updatable = false)
    private LocalDateTime generatedAt;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "admin_resolution_suggestion_sources",
            joinColumns = @JoinColumn(name = "suggestion_id"),
            inverseJoinColumns = @JoinColumn(name = "source_ticket_id")
    )
    private List<Ticket> sourceTickets = new ArrayList<>();

    public AdminResolutionSuggestion(
            Ticket ticket,
            String suggestionText,
            List<Ticket> sourceTickets
    ) {
        this.ticket = ticket;
        this.suggestionText = suggestionText;
        this.sourceTickets = new ArrayList<>(sourceTickets);
        this.status = ResolutionSuggestionStatus.PENDING;
        this.generatedAt = LocalDateTime.now();
    }

    public void approve(User reviewer) {
        validatePending();
        recordReview(reviewer);
        this.status = ResolutionSuggestionStatus.APPROVED;
    }

    public void editAndApprove(User reviewer, String editedText) {
        validatePending();

        if (editedText == null || editedText.isBlank()) {
            throw new IllegalArgumentException(
                    "Edited suggestion text cannot be blank"
            );
        }

        if (editedText.length() > 5000) {
            throw new IllegalArgumentException(
                    "Edited suggestion text cannot exceed 5000 characters"
            );
        }

        recordReview(reviewer);
        this.reviewedText = editedText.trim();
        this.status = ResolutionSuggestionStatus.EDITED;
    }

    public void reject(User reviewer) {
        validatePending();
        recordReview(reviewer);
        this.status = ResolutionSuggestionStatus.REJECTED;
    }

    private void validatePending() {
        if (this.status != ResolutionSuggestionStatus.PENDING) {
            throw new IllegalStateException(
                    "Suggestion has already been reviewed"
            );
        }
    }

    private void recordReview(User reviewer) {
        if (reviewer == null) {
            throw new IllegalArgumentException(
                    "Reviewer cannot be null"
            );
        }

        this.reviewedBy = reviewer;
        this.reviewedAt = LocalDateTime.now();
    }
}
