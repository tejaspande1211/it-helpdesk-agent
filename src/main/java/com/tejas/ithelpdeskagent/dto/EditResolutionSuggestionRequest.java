
package com.tejas.ithelpdeskagent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EditResolutionSuggestionRequest(

        @NotBlank(message = "Edited suggestion text cannot be blank")
        @Size(
                max = 5000,
                message = "Edited suggestion text cannot exceed 5000 characters"
        )
        String editedText

) {}
