package com.tejas.ithelpdeskagent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResolutionNotesRequest(
        @NotBlank
        @Size(max = 3000)
        String notes
) {}