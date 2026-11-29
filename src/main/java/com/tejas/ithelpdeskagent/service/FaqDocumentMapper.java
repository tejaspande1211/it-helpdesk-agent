package com.tejas.ithelpdeskagent.service;

import com.tejas.ithelpdeskagent.dto.FaqItem;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class FaqDocumentMapper {

    public List<Document> toDocuments(List<FaqItem> faqs) {

        return faqs.stream()
                .map(faq -> new Document(
                        UUID.nameUUIDFromBytes(
                                faq.id().getBytes(StandardCharsets.UTF_8)
                        ).toString(),
                        "Question: " + faq.question()
                                + "\nAnswer: " + faq.answer(),
                        Map.of(
                                "faqId", faq.id(),
                                "category", faq.category()
                        )
                ))
                .toList();
    }
}