package com.aikg.controller;

import com.aikg.service.ai.ChatService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST API for AI Chat.
 * Per spec Section 17.4: Users can ask questions about the project.
 */
@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping
    public ResponseEntity<ChatService.ChatResponse> chat(@RequestBody Map<String, String> body) {
        String question = body.get("question");
        String projectId = body.get("projectId");

        if (question == null || question.isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        if (projectId == null || projectId.isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        ChatService.ChatResponse response = chatService.ask(question, projectId);
        return ResponseEntity.ok(response);
    }
}
