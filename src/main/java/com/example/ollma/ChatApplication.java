package com.example.ollma;

import java.net.URI;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.web.client.RestClient;

@SpringBootApplication
public class ChatApplication {
    private static final Logger log = LoggerFactory.getLogger(ChatApplication.class);

    public static void main(String[] args) {
        log.info("Entering ChatApplication.main");
        SpringApplication.run(ChatApplication.class, args);
        log.info("Exiting ChatApplication.main");
    }

    @Bean
    CommandLineRunner checkOllamaTags(
            @Value("${app.ollama.url:http://localhost:11434}") String ollamaUrl) {
        return args -> {
            URI tagsUri = URI.create(ollamaUrl).resolve("/api/tags");
            String tags = RestClient.create()
                    .get()
                    .uri(tagsUri)
                    .retrieve()
                    .body(String.class);

            log.info("Ollama tags from app: {}", tags);
        };
    }
}
