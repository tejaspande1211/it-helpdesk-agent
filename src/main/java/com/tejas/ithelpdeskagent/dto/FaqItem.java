package com.tejas.ithelpdeskagent.dto;

public record FaqItem(
        String id,
        String category,
        String question,
        String answer
) {
}