
package com.tejas.ithelpdeskagent.service;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class FaqSearchService {

    private final VectorStore vectorStore;

    public FaqSearchService(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    public List<Document> search(String question) {

        SearchRequest request = SearchRequest.builder()
                .query(question)
                .topK(3)
                .build();

        return vectorStore.similaritySearch(request);
    }
}
