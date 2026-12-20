# Architecture Decision Records

This directory records significant implementation decisions for the Ollama chat application.

| ADR | Decision |
|---|---|
| [ADR-0001](ADR-0001-spring-boot-web-application.md) | Use Spring Boot with a static browser UI |
| [ADR-0002](ADR-0002-in-memory-conversation-state.md) | Keep conversation state in memory |
| [ADR-0003](ADR-0003-model-selection-for-image-context.md) | Select the vision model while image context is active |
| [ADR-0004](ADR-0004-multipart-image-attachment-validation.md) | Validate chat and transform images at the HTTP boundary |
| [ADR-0005](ADR-0005-comfyui-workflow-execution.md) | Execute bundled ComfyUI workflows with polling |
| [ADR-0006](ADR-0006-chat-controller-and-multipart-contract.md) | Preserve JSON chat and add multipart attachment support |
| [ADR-0007](ADR-0007-static-ui-mode-and-theme-state.md) | Use static UI modes and local theme state |
| [ADR-0008](ADR-0008-startup-ollama-probe.md) | Probe Ollama tags during startup |
| [ADR-0009](ADR-0009-test-strategy-for-image-workflows.md) | Test image validation and ComfyUI integration |
| [ADR-0010](ADR-0010-jdk-bounded-response-cache.md) | Use a JDK bounded exact-response cache |
| [ADR-0011](ADR-0011-local-user-authentication-with-jwt.md) | Use local JSON accounts and stateless JWT authentication |
