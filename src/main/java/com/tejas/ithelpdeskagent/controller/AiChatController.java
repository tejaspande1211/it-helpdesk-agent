
package com.tejas.ithelpdeskagent.controller;

import com.tejas.ithelpdeskagent.service.AiChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

@RestController
@RequestMapping("/api/ai")
@SecurityRequirement(name = "bearerAuth")
@Tag(
        name = "AI Chat",
        description = "AI-powered IT helpdesk assistant"
)
public class AiChatController {

    private final AiChatService aiChatService;

    public AiChatController(AiChatService aiChatService) {
        this.aiChatService = aiChatService;
    }

    @PostMapping("/chat")
    @Operation(
            summary = "Chat with the AI helpdesk assistant",
            description = """
                    Sends a message to the AI assistant.
                    The assistant can answer IT questions using the knowledge base,
                    retrieve ticket status, create support tickets, and process access requests.
                    """
    )
    @ApiResponse(
            responseCode = "200",
            description = "AI assistant successfully processed the message"
    )
    @ApiResponse(
            responseCode = "400",
            description = "Invalid request body"
    )
    @ApiResponse(
            responseCode = "401",
            description = "Authentication required"
    )
    public String chat(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Message sent to the AI assistant",
                    required = true,
                    content = @Content(
                            schema = @Schema(implementation = ChatRequest.class)
                    )
            )
            @RequestBody ChatRequest request) {

        return aiChatService.chat(request.message());
    }

    public record ChatRequest(
            @Schema(
                    description = "User's message or IT support query",
                    example = "My laptop keeps disconnecting from WiFi"
            )
            String message
    ) {}
}
