# ADR-0006: Preserve Multipart Chat Requests and Add JSON Compatibility

- Status: Accepted
- Date: 2026-12-20
- Scope: `POST /api/chat`
- Supersedes: none
- Superseded by: none

## Context

The original chat API used JSON. The browser now supports optional image attachments, but multipart form data is the existing browser mechanism for sending binary files.

The API should retain JSON chat support for clients that do not attach images while supporting one optional multipart file.

## Decision

Expose two `POST /api/chat` mappings:

- JSON requests use `ChatRequest` and call the service without an attachment.
- Multipart requests use `message` and optional `file` form fields and call the service with an attachment.

Keep chat responses as `ChatResponse` with a `reply` field.

## Alternatives considered

### 1. Replace JSON chat with multipart only

- Summary: Send every chat request as multipart form data.
- Advantages: One controller contract and one service path.
- Disadvantages: Breaks JSON API clients and makes simple text calls more cumbersome.
- Why not selected: JSON compatibility is valuable and no existing client requires multipart for text-only chat.

### 2. Base64-encode attachments into JSON

- Summary: Expand `ChatRequest` with a base64 image and MIME type.
- Advantages: One content type and payload format.
- Disadvantages: Increases payload size, requires browser and server encoding, and complicates 10 MB limits.
- Why not selected: Multipart is designed for binary data and is already supported by Spring.

### 3. Move attachments to a separate upload endpoint

- Summary: Upload first, receive an asset ID, then reference it from JSON chat.
- Advantages: Clean separation and reusable attachments.
- Disadvantages: Requires upload lifecycle, storage, cleanup, and multi-request coordination.
- Why not selected: A chat attachment is one-shot and persistence is not currently required.

## Rationale

Two content-type mappings preserve the original JSON contract while enabling browser image uploads without adding storage or encoding.

Both paths converge on `OllamaChatService.chat`, ensuring clear-context and model-selection behavior is shared.

## Consequences

### Positive

- Existing JSON clients remain compatible.
- Browser image chat uses a straightforward form request.
- One service owns chat behavior for both contracts.

### Negative or risk

- Java controller overload requires content-type dispatch and documentation for clients.
- Multipart request size and file handling rely on Spring configuration.
- A malformed or missing `message` parameter can differ from JSON validation behavior.

### Follow-up

- Add controller tests for both content types and `ChatResponse.reply` serialization.
- Validate multipart request size independently from uploaded file size.

## Implementation

- Changed files:
  - `src/main/java/com/example/ollma/controller/ChatController.java` - Defines JSON and multipart mappings.
  - `src/main/java/com/example/ollma/dto/ChatRequest.java` - Defines JSON input.
  - `src/main/java/com/example/ollma/dto/ChatResponse.java` - Defines response output.
  - `src/main/java/com/example/ollma/service/OllamaChatService.java` - Executes both request variants.
  - `src/main/resources/static/chat.js` - Sends text and attachment requests as multipart.

## Decision evidence

- JSON and multipart mappings use distinct `consumes` values in `ChatController`.
- Both mappings return `ChatResponse.reply`.
