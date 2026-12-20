package com.example.ollma.service;

import com.example.ollma.dto.ChatRequest;
import com.example.ollma.dto.ChatResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.content.Media;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeTypeUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Service
public class OllamaChatService {

    private static final Logger log = LoggerFactory.getLogger(OllamaChatService.class);

    private final ChatModel chatModel;
    private final String model;
    private final String visionModel;

    private List<Message> messages;
    private boolean hasImageContext;

    public OllamaChatService(ChatModel chatModel,
                             @Value("${app.ollama.model:llama3.2:1b}") String model,
                             @Value("${app.ollama.vision-model:llama3.2-vision:11b}") String visionModel) {
        log.info("Entering OllamaChatService constructor");
        this.chatModel = chatModel;
        this.model = model;
        this.visionModel = visionModel;
        messages = new ArrayList<>();
        messages.add(new SystemMessage("You are a helpful story teller assistant."));
        log.info("Exiting OllamaChatService constructor");
    }

    public ChatResponse chat(ChatRequest req) throws IOException {
        return chat(req, null);
    }

    public ChatResponse chat(ChatRequest req, MultipartFile attachment) throws IOException {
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
            hasImageContext = false;
            return new ChatResponse("Context cleared.");
        }

        boolean includesImage = attachment != null && !attachment.isEmpty();
        UserMessage userMessage = createUserMessage(messageContent, attachment);
        messages.add(userMessage);
        String selectedModel = includesImage || hasImageContext ? visionModel : model;
        log.info("Ollama model selected=[{}]", selectedModel);
        hasImageContext |= includesImage;
        var prompt = new Prompt(messages, OllamaChatOptions.builder().model(selectedModel).build());
        var response = chatModel.call(prompt);
        var generation = response.getResult();
        String result = generation != null ? generation.getOutput().getText() : "";
        messages.add(new AssistantMessage(result.trim()));
        ChatResponse chatResponse = new ChatResponse(result.trim());
        log.info("Exiting OllamaChatService.chat with response={}", chatResponse);
        return chatResponse;
    }

    private UserMessage createUserMessage(String text, MultipartFile attachment) throws IOException {
        if (attachment == null || attachment.isEmpty()) {
            return new UserMessage(text);
        }

        ImageAttachmentValidator.ValidatedImage image = ImageAttachmentValidator.validate(attachment);
        var resource = new ByteArrayResource(image.bytes());
        var media = new Media(MimeTypeUtils.parseMimeType(image.contentType()), resource);
        return UserMessage.builder().text(text).media(media).build();
    }

}
