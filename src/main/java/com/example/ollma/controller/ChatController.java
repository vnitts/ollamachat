package com.example.ollma.controller;

import com.example.ollma.dto.ChatRequest;
import com.example.ollma.dto.ChatResponse;
import com.example.ollma.service.OllamaChatService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final OllamaChatService service;

    public ChatController(OllamaChatService service) {
        log.info("Entering ChatController constructor");
        this.service = service;
        log.info("Exiting ChatController constructor");
    }

    @GetMapping("/health")
    public ResponseEntity<String> health() {
        log.info("Entering ChatController.health");
        ResponseEntity<String> response = ResponseEntity.ok("OK");
        log.info("Exiting ChatController.health with response={}", response);
        return response;
    }

    @PostMapping(path = "/chat", consumes = "application/json", produces = "application/json")
    public ResponseEntity<ChatResponse> chat(@RequestBody ChatRequest req) {
        log.info("Entering ChatController.chat with request={}", req);
        ChatResponse response = service.chat(req);
        ResponseEntity<ChatResponse> responseEntity = ResponseEntity.ok(response);
        log.info("Exiting ChatController.chat with response={}", responseEntity);
        return responseEntity;
    }
}
