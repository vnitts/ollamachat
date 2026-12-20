package com.example.ollma.service;

import com.example.ollma.dto.ImageGenerationResponse;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ComfyUiImageGenerationServiceTests {

    private static final byte[] GENERATED_PNG = new byte[]{(byte) 0x89, 0x50, 0x4e, 0x47};

    private final ObjectMapper objectMapper = JsonMapper.builder().build();
    private final AtomicReference<JsonNode> queuedWorkflow = new AtomicReference<>();
    private final AtomicReference<String> uploadRequest = new AtomicReference<>();
    private HttpServer server;
    private ComfyUiImageGenerationService service;

    @BeforeEach
    void startComfyUiStub() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/prompt", exchange -> {
            JsonNode request = objectMapper.readTree(exchange.getRequestBody().readAllBytes());
            queuedWorkflow.set(request.path("prompt"));
            respond(exchange, 200, "{\"prompt_id\":\"test-job\"}".getBytes(StandardCharsets.UTF_8),
                    "application/json");
        });
        server.createContext("/upload/image", exchange -> {
            uploadRequest.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.ISO_8859_1));
            respond(exchange, 200, "{\"name\":\"uploaded.png\",\"subfolder\":\"\",\"type\":\"input\"}"
                    .getBytes(StandardCharsets.UTF_8), "application/json");
        });
        server.createContext("/history/", exchange -> respond(exchange, 200,
                ("{\"test-job\":{\"status\":{\"status_str\":\"success\",\"completed\":true},"
                        + "\"outputs\":{\"9\":{\"images\":[{\"filename\":\"generated.png\","
                        + "\"subfolder\":\"\",\"type\":\"output\"}]}}}}").getBytes(StandardCharsets.UTF_8),
                "application/json"));
        server.createContext("/view", exchange -> respond(exchange, 200, GENERATED_PNG, "image/png"));
        server.start();
        service = new ComfyUiImageGenerationService(
                objectMapper, "http://127.0.0.1:" + server.getAddress().getPort(), "test.safetensors", 3);
    }

    @AfterEach
    void stopComfyUiStub() {
        server.stop(0);
    }

    @Test
    void generatesImageFromPromptUsingBundledWorkflow() throws IOException {
        ImageGenerationResponse response = service.generate("a tiny forest cottage", "generate", null);

        assertEquals("generated.png", response.fileName());
        assertEquals("image/png", response.mimeType());
        assertEquals(Base64.getEncoder().encodeToString(GENERATED_PNG), response.imageBase64());
        assertEquals("test.safetensors", queuedWorkflow.get().path("4").path("inputs").path("ckpt_name").asText());
        assertTrue(queuedWorkflow.get().path("6").path("inputs").path("text").asText()
                .contains("a tiny forest cottage"));
        assertEquals("8", queuedWorkflow.get().path("9").path("inputs").path("images").get(0).asText());
    }

    @Test
    void transformsAnUploadedImageThroughComfyUi() throws IOException {
        MockMultipartFile image = new MockMultipartFile(
                "file", "source.png", "image/png",
                new byte[]{(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a});

        service.generate("soft sunset", "transform", image);

        assertEquals("uploaded.png", queuedWorkflow.get().path("10").path("inputs").path("image").asText());
        assertTrue(uploadRequest.get().contains("name=\"image\""));
        assertTrue(uploadRequest.get().contains("ollama-upload-"));
        assertEquals(0.65, queuedWorkflow.get().path("5").path("inputs").path("denoise").asDouble());
    }

    @Test
    void reportsMissingCheckpointAsActionableServiceUnavailable() {
        ComfyUiImageGenerationService unconfigured = new ComfyUiImageGenerationService(
                objectMapper, "http://127.0.0.1:1", "", 3);

        ResponseStatusException exception = org.junit.jupiter.api.Assertions.assertThrows(
                ResponseStatusException.class, () -> unconfigured.generate("a forest", "generate", null));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatusCode());
        assertTrue(exception.getReason().contains("app.image-generation.checkpoint"));
    }

    private static void respond(HttpExchange exchange, int status, byte[] body, String contentType)
            throws IOException {
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream response = exchange.getResponseBody()) {
            response.write(body);
        }
    }
}
