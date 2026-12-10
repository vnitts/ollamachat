package com.example.ollma.service;

import com.example.ollma.dto.ChatRequest;
import com.example.ollma.dto.ChatResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class OllamaChatService {

    private static final Logger log = LoggerFactory.getLogger(OllamaChatService.class);

    private final ChatModel chatModel;
    private final String model;

    private List<Message> messages;

    public OllamaChatService(ChatModel chatModel,
                             @Value("${app.ollama.model}") String model) {
        log.info("Entering OllamaChatService constructor");
        this.chatModel = chatModel;
        this.model = model;
        messages = new ArrayList<>();
        messages.add(new SystemMessage("You are a helpful story teller assistant."));
        log.info("Exiting OllamaChatService constructor");
    }

    public ChatResponse chat(ChatRequest req) {
        log.info("Entering OllamaChatService.chat with request={}", req);

        String messageContent = req.message();

        if (messageContent== null || messageContent.trim().isEmpty()) {
            log.warn("Received empty message in OllamaChatService.chat");
            return new ChatResponse("I'm sorry, but I didn't receive a valid message.");
        } else if (messageContent.trim().length() > 1000) {
            log.warn("Received message that exceeds maximum length in OllamaChatService.chat");
            return new ChatResponse("I'm sorry, but your message is too long.");
        } else if (messageContent.equalsIgnoreCase("clear context")) {
            messages.clear();
            messages.add(new SystemMessage("You are a helpful story teller."));
            return new ChatResponse("Context cleared.");
        }

        messages.add(new UserMessage(req.message()));
        var prompt = new Prompt(messages, OllamaChatOptions.builder().model(model).build());
        var response = chatModel.call(prompt);
        var generation = response.getResult();
        String result = generation != null ? generation.getOutput().getText() : "";
        messages.add(new AssistantMessage(result.trim()));
        ChatResponse chatResponse = new ChatResponse(result.trim());
        log.info("Exiting OllamaChatService.chat with response={}", chatResponse);
        return chatResponse;
    }
}
