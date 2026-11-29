package com.tejas.ithelpdeskagent.service;

import com.tejas.ithelpdeskagent.dto.FaqItem;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class FaqIngestionService implements ApplicationRunner {

    private final FaqLoader faqLoader;
    private final FaqDocumentMapper faqDocumentMapper;
    private final VectorStore vectorStore;

    public FaqIngestionService(
            FaqLoader faqLoader,
            FaqDocumentMapper faqDocumentMapper,
            VectorStore vectorStore
    ) {
        this.faqLoader = faqLoader;
        this.faqDocumentMapper = faqDocumentMapper;
        this.vectorStore = vectorStore;
    }

    @Override
    public void run(ApplicationArguments args) {

        List<FaqItem> faqs = faqLoader.loadFaqs();

        List<Document> documents =
                faqDocumentMapper.toDocuments(faqs);

        vectorStore.add(documents);

        System.out.println("Successfully ingested "
                + documents.size() + " FAQs.");
    }
}