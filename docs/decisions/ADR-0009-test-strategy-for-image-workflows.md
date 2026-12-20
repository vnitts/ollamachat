# ADR-0009: Test Image Validation and ComfyUI Workflow Integration

- Status: Accepted
- Date: 2026-12-20
- Scope: Image attachment and ComfyUI image-generation tests
- Supersedes: none
- Superseded by: none

## Context

The image features are new, introduce binary input, external HTTP calls, workflow JSON mutation, and result polling. Unit tests should protect MIME validation, size limits, workflow configuration, upload behavior, and the response contract.

The repository previously had no test suite directory.

## Decision

Add JUnit tests under `src/test/java` and use a local `HttpServer` stub to exercise the ComfyUI HTTP contract.

Use `MockMultipartFile` for attachment behavior and `spring-boot-starter-test` for JUnit and Spring test utilities.

## Alternatives considered

### 1. Require manual testing only

- Summary: Exercise Ollama and ComfyUI from the running UI.
- Advantages: No test infrastructure or stubs.
- Disadvantages: No repeatable regression protection and difficult binary/error coverage.
- Why not selected: Validation and external workflow contracts benefit from automation.

### 2. Mock `RestClient` in unit tests

- Summary: Replace HTTP calls with framework mocks.
- Advantages: Fast and isolates service logic.
- Disadvantages: Does not verify request routing, multipart encoding, or HTTP response parsing.
- Why not selected: A local HTTP server provides higher-fidelity protocol verification with no external ComfyUI dependency.

### 3. Test against a real ComfyUI installation

- Summary: Run integration tests on a configured local instance.
- Advantages: Verifies real node compatibility and generated output.
- Disadvantages: Requires models, checkpoints, GPU resources, and external process state.
- Why not selected: It is suitable for manual environment verification but not the default repeatable suite.

## Rationale

A local stub is deterministic and verifies all outbound ComfyUI endpoints used by the service. It also keeps tests independent of a checkpoint or GPU.

Mock multipart files test the attachment API at the service boundary without full servlet overhead.

## Consequences

### Positive

- 6 repeatable tests cover image validation and ComfyUI HTTP behavior.
- Tests do not require Ollama or ComfyUI to be running.
- Workflow mutation and upload output are visible in assertions.

### Negative or risk

- Stub behavior cannot detect incompatibilities with real ComfyUI versions or checkpoint nodes.
- No tests currently cover Ollama chat state or controller content-type dispatch.
- The existing suite does not test frontend interactions or startup behavior.

### Follow-up

- Add Ollama chat service tests with a mocked `ChatModel`.
- Add controller tests for JSON and multipart chat and image endpoints.
- Add one manual or environment-specific ComfyUI integration test.

## Implementation

- Changed files:
  - `pom.xml` - Adds `spring-boot-starter-test`.
  - `src/test/java/com/example/ollma/service/ImageAttachmentValidatorTests.java` - Tests accepted and rejected attachments.
  - `src/test/java/com/example/ollma/service/ComfyUiImageGenerationServiceTests.java` - Runs a local ComfyUI HTTP stub.

## Decision evidence

- Maven reports 6 tests, 0 failures, 0 errors.
- The command used for validation is `mvn test`.
