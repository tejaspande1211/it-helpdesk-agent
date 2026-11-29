package com.tejas.ithelpdeskagent.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record AssignTicketRequest(
        @NotBlank @Email String adminEmail
) {}