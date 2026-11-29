
package com.tejas.ithelpdeskagent.controller;

import com.tejas.ithelpdeskagent.service.FaqSearchService;
import com.tejas.ithelpdeskagent.service.FaqRagService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.ai.document.Document;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

@RestController
@RequestMapping("/api/faqs")
@SecurityRequirement(name = "bearerAuth")
@Tag(
        name = "FAQ Knowledge Base",
        description = "Semantic FAQ search and AI-powered answers using Retrieval-Augmented Generation"
)
public class FaqSearchController {

    private final FaqSearchService faqSearchService;
    private final FaqRagService faqRagService;

    public FaqSearchController(
            FaqSearchService faqSearchService,
            FaqRagService faqRagService
    ) {
        this.faqSearchService = faqSearchService;
        this.faqRagService = faqRagService;
    }

    @GetMapping("/search")
    @Operation(
            summary = "Search the FAQ knowledge base",
            description = """
                    Performs semantic similarity search against indexed FAQ documents.
                    Returns the most relevant documents based on the supplied question.
                    """
    )
    public List<Document> search(
            @RequestParam
            @io.swagger.v3.oas.annotations.Parameter(
                    description = "Question or IT-related query to search for",
                    example = "How do I connect to company WiFi?",
                    required = true
            )
            String question
    ) {
        return faqSearchService.search(question);
    }

    @GetMapping("/ask")
    @Operation(
            summary = "Ask the AI FAQ assistant",
            description = """
                    Retrieves relevant FAQ documents and generates an answer grounded
                    in the retrieved knowledge base. If no relevant FAQ is found,
                    the configured fallback workflow is triggered.
                    """
    )
    public String ask(
            @RequestParam
            @io.swagger.v3.oas.annotations.Parameter(
                    description = "IT-related question to answer using the knowledge base",
                    example = "What should I do if my laptop WiFi keeps disconnecting?",
                    required = true
            )
            String question
    ) {
        return faqRagService.answer(question);
    }
}
