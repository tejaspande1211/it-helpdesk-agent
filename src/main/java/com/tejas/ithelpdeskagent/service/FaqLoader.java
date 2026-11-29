package com.tejas.ithelpdeskagent.service;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import com.tejas.ithelpdeskagent.dto.FaqItem;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;


import java.io.IOException;
import java.util.List;

@Service
public class FaqLoader {

    private final ObjectMapper objectMapper;

    public FaqLoader(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public List<FaqItem> loadFaqs() {

        try {
            ClassPathResource resource =
                    new ClassPathResource("knowledge-base/faqs.json");

            return objectMapper.readValue(
                    resource.getInputStream(),
                    new TypeReference<List<FaqItem>>() {}
            );

        } catch (IOException e) {
            throw new RuntimeException("Failed to load FAQ file", e);
        }
    }
}