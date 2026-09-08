package com.example.ollma;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class ChatApplication {
    private static final Logger log = LoggerFactory.getLogger(ChatApplication.class);

    public static void main(String[] args) {
        log.info("Entering ChatApplication.main");
        SpringApplication.run(ChatApplication.class, args);
        log.info("Exiting ChatApplication.main");
    }
}
