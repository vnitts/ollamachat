package com.example.ollma.service;

import com.example.ollma.dto.ImageGenerationResponse;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

@Service
public class ComfyUiImageGenerationService {

    private static final String ART_DIRECTION =
            "Whimsical hand-painted fantasy animation, soft watercolor textures, lush natural scenery, "
                    + "warm gentle lighting. ";
    private static final String NEGATIVE_PROMPT =
            "blurry, distorted, low quality, text, watermark, malformed anatomy";
    private static final long POLL_INTERVAL_MILLIS = 500;

    private final RestClient comfyUi;
    private final ObjectMapper objectMapper;
    private final String checkpoint;
    private final long timeoutMillis;

    public ComfyUiImageGenerationService(
            ObjectMapper objectMapper,
            @Value("${app.image-generation.comfyui-url:http://localhost:8188}") String comfyUiUrl,
            @Value("${app.image-generation.checkpoint:}") String checkpoint,
            @Value("${app.image-generation.timeout-seconds:180}") long timeoutSeconds) {
        if (timeoutSeconds < 1) {
            throw new IllegalArgumentException("Image generation timeout must be at least one second.");
        }
        this.comfyUi = RestClient.builder().baseUrl(comfyUiUrl).build();
        this.objectMapper = objectMapper;
        this.checkpoint = checkpoint;
        this.timeoutMillis = timeoutSeconds * 1000;
    }

    public ImageGenerationResponse generate(String prompt, String mode, MultipartFile attachment) throws IOException {
        String cleanedPrompt = prompt == null ? "" : prompt.trim();
        if (cleanedPrompt.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a description for the image.");
        }
        if (cleanedPrompt.length() > 1000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Description must be 1000 characters or fewer.");
        }

        boolean transform = "transform".equalsIgnoreCase(mode);
        if (!transform && !"generate".equalsIgnoreCase(mode)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mode must be 'generate' or 'transform'.");
        }
        if (transform && (attachment == null || attachment.isEmpty())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an image to transform.");
        }
        if (!transform && attachment != null && !attachment.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Remove the image or select transform mode.");
        }
        if (checkpoint.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Set app.image-generation.checkpoint to a ComfyUI checkpoint.");
        }

        try {
            JsonNode workflow = loadWorkflow(transform);
            configureWorkflow(workflow, cleanedPrompt, transform);
            if (transform) {
                ImageAttachmentValidator.ValidatedImage image = ImageAttachmentValidator.validate(attachment);
                String imageName = uploadImage(image);
                input(workflow, "10").put("image", imageName);
            }
            String promptId = queueWorkflow(workflow);
            ComfyImage generatedImage = waitForImage(promptId);
            byte[] imageBytes = downloadImage(generatedImage);
            return new ImageGenerationResponse(
                    generatedImage.fileName(), MediaType.IMAGE_PNG_VALUE, Base64.getEncoder().encodeToString(imageBytes));
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "ComfyUI is unavailable. Check that the local server is running.", exception);
        } catch (RestClientException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY, "ComfyUI could not complete the image request.", exception);
        }
    }

    private JsonNode loadWorkflow(boolean transform) throws IOException {
        String path = transform ? "workflows/image-to-image.json" : "workflows/text-to-image.json";
        try (InputStream input = new ClassPathResource(path).getInputStream()) {
            JsonNode workflow = objectMapper.readTree(input);
            if (!workflow.isObject()) {
                throw new IllegalStateException("Bundled ComfyUI workflow must be a JSON object.");
            }
            return workflow;
        }
    }

    private void configureWorkflow(JsonNode workflow, String prompt, boolean transform) {
        input(workflow, "4").put("ckpt_name", checkpoint);
        input(workflow, "6").put("text", ART_DIRECTION + prompt);
        input(workflow, "7").put("text", NEGATIVE_PROMPT);
        input(workflow, "5").put("seed", UUID.randomUUID().getMostSignificantBits() & Long.MAX_VALUE);
        if (transform) {
            input(workflow, "5").put("denoise", 0.65);
        }
    }

    private ObjectNode input(JsonNode workflow, String nodeId) {
        JsonNode node = workflow.path(nodeId);
        if (!node.isObject() || !node.path("inputs").isObject()) {
            throw new IllegalStateException("Bundled ComfyUI workflow is missing node " + nodeId + ".");
        }
        return (ObjectNode) node.path("inputs");
    }

    private String uploadImage(ImageAttachmentValidator.ValidatedImage image) {
        String extension = switch (image.contentType()) {
            case "image/png" -> ".png";
            case "image/jpeg" -> ".jpg";
            case "image/webp" -> ".webp";
            default -> throw new IllegalStateException("Validated image has an unsupported content type.");
        };
        String fileName = "ollama-upload-" + UUID.randomUUID() + extension;
        ByteArrayResource resource = new ByteArrayResource(image.bytes()) {
            @Override
            public String getFilename() {
                return fileName;
            }
        };
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("image", resource);
        body.add("overwrite", "true");

        JsonNode result = comfyUi.post()
                .uri("/upload/image")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(body)
                .retrieve()
                .body(JsonNode.class);
        if (result == null || result.path("name").asText().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "ComfyUI did not accept the uploaded image.");
        }

        String subfolder = result.path("subfolder").asText("");
        return subfolder.isBlank() ? result.path("name").asText() : subfolder + "/" + result.path("name").asText();
    }

    private String queueWorkflow(JsonNode workflow) {
        JsonNode result = comfyUi.post()
                .uri("/prompt")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("prompt", workflow, "client_id", UUID.randomUUID().toString()))
                .retrieve()
                .body(JsonNode.class);
        String promptId = result == null ? "" : result.path("prompt_id").asText();
        if (promptId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "ComfyUI did not return a job identifier.");
        }
        return promptId;
    }

    private ComfyImage waitForImage(String promptId) {
        long deadline = System.nanoTime() + timeoutMillis * 1_000_000;
        while (System.nanoTime() < deadline) {
            JsonNode history = comfyUi.get()
                    .uri("/history/{promptId}", promptId)
                    .retrieve()
                    .body(JsonNode.class);
            JsonNode entry = history == null ? null : history.get(promptId);
            if (entry != null) {
                JsonNode status = entry.path("status");
                if ("error".equalsIgnoreCase(status.path("status_str").asText())) {
                    throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "ComfyUI reported an image-generation error.");
                }
                ComfyImage image = findImage(entry.path("outputs"));
                if (image != null) {
                    return image;
                }
                if (status.path("completed").asBoolean()) {
                    throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "ComfyUI completed without producing an image.");
                }
            }

            try {
                Thread.sleep(POLL_INTERVAL_MILLIS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE, "Image generation was interrupted.", exception);
            }
        }
        throw new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT, "Image generation timed out.");
    }

    private ComfyImage findImage(JsonNode outputs) {
        for (JsonNode node : outputs) {
            JsonNode images = node.path("images");
            if (images.isArray() && !images.isEmpty()) {
                JsonNode image = images.get(0);
                return new ComfyImage(
                        image.path("filename").asText(),
                        image.path("subfolder").asText(""),
                        image.path("type").asText("output"));
            }
        }
        return null;
    }

    private byte[] downloadImage(ComfyImage image) {
        byte[] bytes = comfyUi.get()
                .uri(uriBuilder -> uriBuilder.path("/view")
                        .queryParam("filename", image.fileName())
                        .queryParam("subfolder", image.subfolder())
                        .queryParam("type", image.type())
                        .build())
                .retrieve()
                .body(byte[].class);
        if (bytes == null || bytes.length == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "ComfyUI returned an empty image.");
        }
        return bytes;
    }

    private record ComfyImage(String fileName, String subfolder, String type) {}
}
