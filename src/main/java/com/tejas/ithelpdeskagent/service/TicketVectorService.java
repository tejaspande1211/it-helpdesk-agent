package com.tejas.ithelpdeskagent.service;

import com.tejas.ithelpdeskagent.entity.Ticket;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.stereotype.Service;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;

@Service
public class TicketVectorService {

    private final PgVectorStore ticketVectorStore;

    public TicketVectorService(
            @Qualifier("ticketVectorStore") PgVectorStore ticketVectorStore
    ) {
        this.ticketVectorStore = ticketVectorStore;
    }

    public void saveTicket(Ticket ticket) {

        String content = """
                Title: %s
                Description: %s
                """.formatted(
                ticket.getTitle(),
                ticket.getDescription()
        );

        String documentId = UUID.nameUUIDFromBytes(
                ticket.getReferenceNumber().getBytes(StandardCharsets.UTF_8)
        ).toString();

        Document document = new Document(
                documentId,
                content,
                Map.of(
                        "ticketReference", ticket.getReferenceNumber(),
                        "createdByEmail", ticket.getCreatedBy().getEmail()
                )
        );

        ticketVectorStore.add(List.of(document));
    }

    public List<Document> findSimilarTickets(String question, String userEmail) {

        FilterExpressionBuilder builder = new FilterExpressionBuilder();

        SearchRequest request = SearchRequest.builder()
                .query(question)
                .topK(10)
                .filterExpression(
                        builder.eq("createdByEmail", userEmail).build()
                )
                .build();

        return ticketVectorStore.similaritySearch(request);
    }
    public List<Document> findSimilarResolvedTickets(String question) {

        SearchRequest request = SearchRequest.builder()
                .query(question)
                .topK(20)
                .build();

        return ticketVectorStore.similaritySearch(request);
    }
}