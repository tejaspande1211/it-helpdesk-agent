
package com.tejas.ithelpdeskagent.repository;

import com.tejas.ithelpdeskagent.entity.AdminResolutionSuggestion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AdminResolutionSuggestionRepository
        extends JpaRepository<AdminResolutionSuggestion, Long> {

    List<AdminResolutionSuggestion> findAllByTicket_ReferenceNumberOrderByGeneratedAtDesc(
            String referenceNumber
    );

    Optional<AdminResolutionSuggestion> findByIdAndTicket_ReferenceNumber(
            Long id,
            String referenceNumber
    );
}
