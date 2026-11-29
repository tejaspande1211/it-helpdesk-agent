
package com.tejas.ithelpdeskagent.repository;

import com.tejas.ithelpdeskagent.entity.Ticket;
import com.tejas.ithelpdeskagent.enums.TicketCategory;
import com.tejas.ithelpdeskagent.enums.TicketStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    @EntityGraph(attributePaths = {"createdBy", "assignedTo"})
    Optional<Ticket> findByReferenceNumber(String referenceNumber);

    @EntityGraph(attributePaths = {"createdBy", "assignedTo"})
    Optional<Ticket> findByReferenceNumberAndCreatedBy_EmailIgnoreCase(
            String referenceNumber,
            String email
    );

    @EntityGraph(attributePaths = {"createdBy", "assignedTo"})
    List<Ticket> findAllByCreatedBy_EmailIgnoreCaseOrderByCreatedAtDesc(
            String email
    );

    @EntityGraph(attributePaths = {"createdBy", "assignedTo"})
    List<Ticket> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"createdBy", "assignedTo"})
    List<Ticket> findAllByStatusOrderByCreatedAtDesc(TicketStatus status);

    Optional<Ticket> findByReferenceNumberAndAssignedTo_EmailIgnoreCase(
            String referenceNumber,
            String email
    );

    List<Ticket> findAllByCreatedBy_EmailIgnoreCaseAndStatusInOrderByCreatedAtDesc(
            String email,
            List<TicketStatus> statuses
    );

    List<Ticket> findAllByReferenceNumberInAndStatusAndCategoryOrderByUpdatedAtDesc(
            List<String> referenceNumbers,
            TicketStatus status,
            TicketCategory category
    );
}
