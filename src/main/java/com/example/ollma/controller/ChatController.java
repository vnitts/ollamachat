package com.example.ollma.controller;

import com.example.ollma.dto.ChatRequest;
import com.example.ollma.dto.ChatResponse;
import com.example.ollma.dto.ImageGenerationResponse;
import com.example.ollma.service.ComfyUiImageGenerationService;
import com.example.ollma.service.OllamaChatService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/api")
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final OllamaChatService service;
    private final ComfyUiImageGenerationService imageGenerationService;

    public ChatController(OllamaChatService service, ComfyUiImageGenerationService imageGenerationService) {
        log.info("Entering ChatController constructor");
        this.service = service;
        this.imageGenerationService = imageGenerationService;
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
    public ResponseEntity<ChatResponse> chat(
            @RequestBody ChatRequest req,
            @AuthenticationPrincipal Jwt jwt) throws IOException {
        log.info("Entering ChatController.chat with request={}", req);
        ChatResponse response = service.chat(jwt.getSubject(), req);
        ResponseEntity<ChatResponse> responseEntity = ResponseEntity.ok(response);
        log.info("Exiting ChatController.chat with response={}", responseEntity);
        return responseEntity;
    }

    @PostMapping(path = "/chat", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ChatResponse> chatWithAttachment(
            @RequestParam("message") String message,
            @RequestParam(value = "file", required = false) MultipartFile file,
            @AuthenticationPrincipal Jwt jwt) throws IOException {
        ChatResponse response = service.chat(jwt.getSubject(), new ChatRequest(message), file);
        return ResponseEntity.ok(response);
    }

    @PostMapping(path = "/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ImageGenerationResponse> generateImage(
            @RequestParam("prompt") String prompt,
            @RequestParam("mode") String mode,
            @RequestParam(value = "file", required = false) MultipartFile file) throws IOException {
        return ResponseEntity.ok(imageGenerationService.generate(prompt, mode, file));
    }
}
