package com.example.ollma.service;

import com.example.ollma.dto.ChatRequest;
import com.example.ollma.dto.ChatResponse;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.messages.Message;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OllamaChatServiceTests {

    @Test
    void clearContextInvalidatesCachedReplies() throws IOException {
        ChatModel chatModel = mock(ChatModel.class);
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(chatResponse("first"))
                .thenReturn(chatResponse("second"));
        OllamaChatService service = service(chatModel);

        service.chat(new ChatRequest("Hello"), null);
        service.chat(new ChatRequest("clear context"), null);
        ChatResponse result = service.chat(new ChatRequest("Hello"), null);

        assertEquals("second", result.reply());
        verify(chatModel, times(2)).call(any(Prompt.class));
    }

    @Test
    void failedCallsDoNotPopulateCacheOrHistory() throws IOException {
        ChatModel chatModel = mock(ChatModel.class);
        when(chatModel.call(any(Prompt.class)))
                .thenThrow(new IllegalStateException("Ollama unavailable"))
                .thenReturn(chatResponse("Recovered"));
        OllamaChatService service = service(chatModel);

        try {
            service.chat(new ChatRequest("Hello"), null);
        } catch (RuntimeException ignored) {
        }
        ChatResponse result = service.chat(new ChatRequest("Hello"), null);

        assertEquals("Recovered", result.reply());
        verify(chatModel, times(2)).call(any(Prompt.class));
    }

    @Test
    void usersHaveSeparateHistoriesAndResponseCacheEntries() throws IOException {
        ChatModel chatModel = mock(ChatModel.class);
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(chatResponse("Alice answer"))
                .thenReturn(chatResponse("Bob answer"))
                .thenReturn(chatResponse("Bob follow-up"));
        OllamaChatService service = service(chatModel);

        service.chat("alice", new ChatRequest("private note"), null);
        ChatResponse bobFirstReply = service.chat("bob", new ChatRequest("private note"), null);
        service.chat("bob", new ChatRequest("continue"), null);
        var invocations = mockingDetails(chatModel).getInvocations();
        List<Prompt> prompts = invocations.stream()
                .map(invocation -> (Prompt) invocation.getArgument(0))
                .toList();
        List<Message> bobFirstPrompt = prompts.get(1).getInstructions();

        assertEquals("Bob answer", bobFirstReply.reply());
        assertFalse(bobFirstPrompt.stream().anyMatch(message -> message.getText().contains("Alice answer")));
        assertFalse(bobFirstPrompt.stream().anyMatch(message -> message.getText().contains("private note")
                && message.getMessageType().name().equals("ASSISTANT")));
        verify(chatModel, times(3)).call(any(Prompt.class));
    }

    private static OllamaChatService service(ChatModel chatModel) {
        return new OllamaChatService(
                chatModel, "llama3.2:1b", "llava:7b", "30m", 500, 1800);
    }

    private static org.springframework.ai.chat.model.ChatResponse chatResponse(String text) {
        var generation = new org.springframework.ai.chat.model.Generation(
                new AssistantMessage(text));
        return org.springframework.ai.chat.model.ChatResponse.builder()
                .generations(java.util.List.of(generation))
                .build();
    }
}
