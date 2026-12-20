# ADR-0004: Validate Chat and Transform Images Before Processing

- Status: Accepted
- Date: 2026-12-20
- Scope: Chat attachment and ComfyUI transform upload handling
- Supersedes: none
- Superseded by: none

## Context

Image attachments are forwarded to Ollama or uploaded to a local ComfyUI instance. Accepting arbitrary files creates mismatches in MIME handling, increases memory use, and can send unsupported content to external local services.

The application must accept PNG, JPEG, and WebP, reject files larger than 10 MB, verify the declared MIME type, and verify a matching file signature.

## Decision

Centralize image validation in `ImageAttachmentValidator`.

Reject missing or empty transform images, oversized content, unsupported declared MIME types, and mismatches between declared MIME type and file signature.

Return `413` for oversized images and `415` for unsupported or mismatched files.

## Alternatives considered

### 1. Trust the browser MIME type only

- Summary: Use the multipart `contentType` and accept it without reading bytes.
- Advantages: Minimal CPU and memory use.
- Disadvantages: Client MIME labels are not authoritative and can be mismatched or forged.
- Why not selected: It does not verify that the uploaded content is an accepted image format.

### 2. Use server-side image decoding

- Summary: Decode every image with an image library and inspect metadata.
- Advantages: Strong structural validation beyond signatures.
- Disadvantages: Requires additional libraries and handling for decompression, dimensions, malformed data, and resource limits.
- Why not selected: The project uses only Java/JDK and Spring dependencies, and the required scope is file type plus size enforcement.

### 3. Skip validation and enforce only ComfyUI/Ollama behavior

- Summary: Forward all attachments and let downstream services reject or process them.
- Advantages: Smaller application code.
- Disadvantages: Larger byte allocation and request forwarding, inconsistent API errors, and unnecessary exposure of arbitrary content.
- Why not selected: Validation at the HTTP boundary gives predictable status codes and protects downstream service behavior.

## Rationale

Combining declared MIME type checks with magic-byte checks is directly aligned with the project conventions and catches both unsupported types and common label/signature mismatches.

The 10 MB limit matches Spring multipart configuration and prevents oversized chat and transform requests.

## Consequences

### Positive

- Chat and transform paths share one validation implementation.
- Unsupported image types produce explicit HTTP statuses.
- Oversized content is rejected before Ollama or ComfyUI receives it.

### Negative or risk

- Signature checks do not validate complete file structure or decode safety.
- The validator loads the entire attachment into memory.
- A 10 MB limit is enforced but may use additional memory for multipart processing and Spring AI media.

### Follow-up

- Add image decoding validation if future transformations accept untrusted large images.
- Add tests for exact JPEG/WebP structural signatures if stronger content verification is required.

## Implementation

- Changed files:
  - `src/main/java/com/example/ollma/service/ImageAttachmentValidator.java` - Performs size and signature validation.
  - `src/main/java/com/example/ollma/service/OllamaChatService.java` - Reuses validation for chat attachments.
  - `src/main/java/com/example/ollma/service/ComfyUiImageGenerationService.java` - Reuses validation for transform attachments.
  - `src/main/resources/application.yml` - Configures 10 MB multipart limits.

## Decision evidence

- Unit tests cover accepted PNG, JPEG, and WebP signatures, mismatches, unsupported types, and oversized files.
- `mvn test` passes all 6 image and ComfyUI tests.
