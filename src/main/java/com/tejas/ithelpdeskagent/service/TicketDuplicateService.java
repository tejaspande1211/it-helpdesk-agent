
package com.tejas.ithelpdeskagent.service;

import com.tejas.ithelpdeskagent.entity.Ticket;
import com.tejas.ithelpdeskagent.enums.TicketStatus;
import com.tejas.ithelpdeskagent.repository.TicketRepository;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class TicketDuplicateService {

    private static final double DUPLICATE_THRESHOLD = 0.80;

    private final TicketVectorService ticketVectorService;
    private final TicketRepository ticketRepository;

    public TicketDuplicateService(
            TicketVectorService ticketVectorService,
            TicketRepository ticketRepository
    ) {
        this.ticketVectorService = ticketVectorService;
        this.ticketRepository = ticketRepository;
    }

    public Optional<Ticket> findDuplicate(
            String question,
            String userEmail
    ) {

        List<Document> similarDocuments =
                ticketVectorService.findSimilarTickets(
                        question,
                        userEmail
                );

        Set<String> openTicketReferences =
                ticketRepository
                        .findAllByCreatedBy_EmailIgnoreCaseAndStatusInOrderByCreatedAtDesc(
                                userEmail,
                                List.of(
                                        TicketStatus.RAISED,
                                        TicketStatus.ASSIGNED,
                                        TicketStatus.IN_PROGRESS
                                )
                        )
                        .stream()
                        .map(Ticket::getReferenceNumber)
                        .collect(Collectors.toSet());

        for (Document document : similarDocuments) {

            Double score = document.getScore();

            if (score == null || score < DUPLICATE_THRESHOLD) {
                continue;
            }

            Object reference = document.getMetadata()
                    .get("ticketReference");

            if (reference == null) {
                continue;
            }

            String referenceNumber = reference.toString();

            if (openTicketReferences.contains(referenceNumber)) {

                return ticketRepository
                        .findByReferenceNumberAndCreatedBy_EmailIgnoreCase(
                                referenceNumber,
                                userEmail
                        );
            }
        }

        return Optional.empty();
    }
}
