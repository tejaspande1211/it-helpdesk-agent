
package com.tejas.ithelpdeskagent.service;

import com.tejas.ithelpdeskagent.tool.CreateTicketTool;
import com.tejas.ithelpdeskagent.tool.RequestAccessTool;
import com.tejas.ithelpdeskagent.tool.TicketStatusTool;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

@Service
public class AiChatService {

    private final ChatClient chatClient;
    private final TicketStatusTool ticketStatusTool;
    private final CreateTicketTool createTicketTool;
    private final RequestAccessTool requestAccessTool;

    public AiChatService(
            ChatClient chatClient,
            TicketStatusTool ticketStatusTool,
            CreateTicketTool createTicketTool,
            RequestAccessTool requestAccessTool
    ) {
        this.chatClient = chatClient;
        this.ticketStatusTool = ticketStatusTool;
        this.createTicketTool = createTicketTool;
        this.requestAccessTool = requestAccessTool;
    }

    public String chat(String message) {

        return chatClient.prompt()
                .system("""
                        You are an IT Helpdesk Assistant.

                        Help users with IT-related questions.

                        TOOL USAGE RULES:

                        1. When users ask about their support ticket,
                           use getTicketStatus.

                        2. When users explicitly report an IT issue
                           or request an IT support ticket,
                           use createTicket.

                        3. When users explicitly request access to an
                           application or system, use requestAccess.

                        4. For access requests, collect the application
                           name and business reason before calling the tool.
                           If either is missing, ask the user.

                        5. Do not confuse an IT issue with an access request.

                        6. Never invent ticket information.

                        7. Never claim an action succeeded unless the
                           corresponding tool confirms it.

                        8. Never claim that application access was granted.
                           Submitting an access request is not approval.
                        """)
                .user(message)
                .tools(
                        ticketStatusTool,
                        createTicketTool,
                        requestAccessTool
                )
                .call()
                .content();
    }
}
