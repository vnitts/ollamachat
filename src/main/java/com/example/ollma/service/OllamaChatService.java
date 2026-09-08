package com.example.ollma.service;

import com.example.ollma.dto.ChatRequest;
import com.example.ollma.dto.ChatResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class OllamaChatService {

    private static final Logger log = LoggerFactory.getLogger(OllamaChatService.class);

    private final ChatModel chatModel;
    private final String model;

    public OllamaChatService(ChatModel chatModel,
                             @Value("${app.ollama.model}") String model) {
        log.info("Entering OllamaChatService constructor");
        this.chatModel = chatModel;
        this.model = model;
        log.info("Exiting OllamaChatService constructor");
    }

    public ChatResponse chat(ChatRequest req) {
        log.info("Entering OllamaChatService.chat with request={}", req);
        var prompt = new Prompt(req.message(), OllamaChatOptions.builder().model(model).build());
        var response = chatModel.call(prompt);
        var generation = response.getResult();
        String result = generation != null ? generation.getOutput().getText() : "";
        ChatResponse chatResponse = new ChatResponse(result.trim());
        log.info("Exiting OllamaChatService.chat with response={}", chatResponse);
        return chatResponse;
    }
}
