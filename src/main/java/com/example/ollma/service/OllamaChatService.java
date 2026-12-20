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
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class OllamaChatService {

    private static final Logger log = LoggerFactory.getLogger(OllamaChatService.class);

    private final ChatModel chatModel;
    private final String model;
    private final String visionModel;
    private final String keepAlive;
    private final int cacheMaximumSize;
    private final long cacheTtlNanos;
    private final Map<String, CacheEntry> responseCache =
            new LinkedHashMap<>(16, 0.75f, true);

    private final Map<String, ConversationContext> conversations = new HashMap<>();

    public OllamaChatService(ChatModel chatModel,
                             @Value("${app.ollama.model:llama3.2:1b}") String model,
                             @Value("${app.ollama.vision-model:llava:7b}") String visionModel,
                             @Value("${app.ollama.keep-alive:30m}") String keepAlive,
                             @Value("${app.ollama.chat-cache.maximum-size:500}") int cacheMaximumSize,
                             @Value("${app.ollama.chat-cache.ttl-seconds:1800}") long cacheTtlSeconds) {
        log.info("Entering OllamaChatService constructor");
        if (cacheMaximumSize < 1) {
            throw new IllegalArgumentException("Chat response cache maximum size must be at least one.");
        }
        if (cacheTtlSeconds < 1) {
            throw new IllegalArgumentException("Chat response cache TTL must be at least one second.");
        }
        this.chatModel = chatModel;
        this.model = model;
        this.visionModel = visionModel;
        this.keepAlive = keepAlive;
        this.cacheMaximumSize = cacheMaximumSize;
        this.cacheTtlNanos = cacheTtlSeconds * 1_000_000_000L;
        log.info("Exiting OllamaChatService constructor");
    }

    public ChatResponse chat(ChatRequest req) throws IOException {
        return chat("legacy", req, null);
    }

    public ChatResponse chat(String username, ChatRequest req) throws IOException {
        return chat(username, req, null);
    }

    public synchronized ChatResponse chat(ChatRequest req, MultipartFile attachment) throws IOException {
        return chat("legacy", req, attachment);
    }

    public synchronized ChatResponse chat(String username, ChatRequest req, MultipartFile attachment) throws IOException {
        log.info("Entering OllamaChatService.chat with request={}", req);

        String messageContent = req.message();

        if (messageContent== null || messageContent.trim().isEmpty()) {
            log.warn("Received empty message in OllamaChatService.chat");
            return new ChatResponse("I'm sorry, but I didn't receive a valid message.");
        } else if (messageContent.trim().length() > 1000) {
            log.warn("Received message that exceeds maximum length in OllamaChatService.chat");
            return new ChatResponse("I'm sorry, but your message is too long.");
        } else if (messageContent.equalsIgnoreCase("clear context")) {
            conversation(username).clear(systemMessage());
            return new ChatResponse("Context cleared.");
        }

        ConversationContext conversation = conversation(username);
        boolean includesImage = attachment != null && !attachment.isEmpty();
        PreparedPrompt prepared = preparePrompt(messageContent, attachment);
        UserMessage userMessage = prepared.userMessage();
        String selectedModel = includesImage || conversation.hasImageContext ? visionModel : model;
        log.info("Ollama model selected=[{}]", selectedModel);
        String activeImageHash = includesImage ? prepared.imageHash() :
                (conversation.hasImageContext ? conversation.imageContextHash : "");
        List<Message> promptMessages = new ArrayList<>(conversation.messages);
        promptMessages.add(userMessage);
        String cacheKey = createCacheKey(username, conversation.generation, selectedModel, promptMessages, activeImageHash);
        ChatResponse cached = getCachedResponse(cacheKey);
        if (cached != null) {
            conversation.messages.add(userMessage);
            conversation.messages.add(new AssistantMessage(cached.reply()));
            if (includesImage) {
                conversation.hasImageContext = true;
                conversation.imageContextHash = prepared.imageHash();
            }
            log.info("Returning cached Ollama response");
            return cached;
        }

        var prompt = new Prompt(promptMessages,
                OllamaChatOptions.builder()
                        .model(selectedModel)
                        .keepAlive(keepAlive)
                        .build());
        var response = chatModel.call(prompt);
        var generation = response.getResult();
        String result = generation != null ? generation.getOutput().getText() : "";
        conversation.messages.add(userMessage);
        conversation.messages.add(new AssistantMessage(result.trim()));
        ChatResponse chatResponse = new ChatResponse(result.trim());
        if (!result.trim().isEmpty()) {
            putCachedResponse(cacheKey, chatResponse);
        }
        if (includesImage) {
            conversation.hasImageContext = true;
            conversation.imageContextHash = prepared.imageHash();
        }
        log.info("Exiting OllamaChatService.chat with response={}", chatResponse);
        return chatResponse;
    }

    private PreparedPrompt preparePrompt(String text, MultipartFile attachment) throws IOException {
        if (attachment == null || attachment.isEmpty()) {
            return new PreparedPrompt(new UserMessage(text), "");
        }

        ImageAttachmentValidator.ValidatedImage image = ImageAttachmentValidator.validate(attachment);
        var resource = new ByteArrayResource(image.bytes());
        var media = new Media(MimeTypeUtils.parseMimeType(image.contentType()), resource);
        return new PreparedPrompt(
                UserMessage.builder().text(text).media(media).build(),
                sha256(image.bytes()));
    }

    private SystemMessage systemMessage() {
        return new SystemMessage("You are a helpful story teller assistant.");
    }

    private ConversationContext conversation(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("An authenticated username is required for chat.");
        }
        return conversations.computeIfAbsent(username, ignored -> new ConversationContext(systemMessage()));
    }

    private String createCacheKey(
            String username, long generation, String selectedModel, List<Message> promptMessages, String imageHash) {
        StringBuilder key = new StringBuilder();
        key.append(username).append('|')
                .append(selectedModel).append('|')
                .append(generation).append('|')
                .append(imageHash).append('|');
        for (Message message : promptMessages) {
            key.append(message.getMessageType()).append(':')
                    .append(message.getText()).append('\n');
        }
        return sha256(key.toString().getBytes(StandardCharsets.UTF_8));
    }

    private ChatResponse getCachedResponse(String cacheKey) {
        synchronized (responseCache) {
            CacheEntry entry = responseCache.get(cacheKey);
            if (entry == null) {
                return null;
            }
            if (entry.expiresAtNanos() <= System.nanoTime()) {
                responseCache.remove(cacheKey);
                return null;
            }
            return entry.response();
        }
    }

    private void putCachedResponse(String cacheKey, ChatResponse response) {
        synchronized (responseCache) {
            long now = System.nanoTime();
            responseCache.entrySet().removeIf(entry ->
                    entry.getValue().expiresAtNanos() <= now);
            responseCache.put(cacheKey,
                    new CacheEntry(response, now + cacheTtlNanos));
            while (responseCache.size() > cacheMaximumSize) {
                var oldest = responseCache.entrySet().iterator();
                if (!oldest.hasNext()) {
                    break;
                }
                oldest.next();
                oldest.remove();
            }
        }
    }

    private static String sha256(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
    }

    private record PreparedPrompt(UserMessage userMessage, String imageHash) {}
    private record CacheEntry(ChatResponse response, long expiresAtNanos) {}

    private static final class ConversationContext {
        private final List<Message> messages = new ArrayList<>();
        private boolean hasImageContext;
        private String imageContextHash = "";
        private long generation;

        private ConversationContext(SystemMessage systemMessage) {
            messages.add(systemMessage);
        }

        private void clear(SystemMessage systemMessage) {
            messages.clear();
            messages.add(systemMessage);
            hasImageContext = false;
            imageContextHash = "";
            generation++;
        }
    }
}
