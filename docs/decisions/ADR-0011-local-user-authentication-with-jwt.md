# ADR-0011: Use Local JSON Accounts and Stateless JWT Authentication

- Status: Accepted
- Date: 2026-12-21
- Scope: Local account creation, API authentication, and chat ownership
- Supersedes: none
- Superseded by: none

## Context

The application is intended for local use by a small number of people. Chat endpoints were previously public, and conversation history was shared by the single application service instance.

The application needs account creation and sign-in without adding a database server or requiring an external identity provider. Authenticated users must not share conversation context.

## Decision

Provide self-registration and username/password sign-in. Validate usernames and passwords at the service boundary and store passwords as BCrypt hashes in a local JSON file at `data/users.json`. Allow `APP_AUTH_USERS_FILE` to override the path. Write updates through a temporary file and atomic replacement where supported.

Issue stateless, one-hour HS256 JWTs. Require `APP_AUTH_JWT_SECRET` to contain at least 32 UTF-8 bytes. The browser stores the access token in `localStorage` and sends it as a bearer token on protected API requests.

Allow public access to static assets, `GET /api/health`, registration, and login. Require a valid bearer token for other `/api/**` endpoints. Use the token subject as the owner key for in-memory chat and image context.

## Alternatives considered

### 1. Server-side HTTP sessions

- Summary: Store authenticated sessions in the application and use a session cookie.
- Advantages: Tokens are not exposed to page JavaScript and can be invalidated server-side.
- Disadvantages: Requires session state and CSRF protection; it is less aligned with the selected bearer-token API contract.
- Why not selected: Stateless JWT authentication keeps the small local service simple and avoids server-side authentication sessions.

### 2. A relational database or external identity provider

- Summary: Store accounts in a database or delegate authentication to a hosted provider.
- Advantages: Stronger concurrent-write behavior, account administration, and mature recovery workflows.
- Disadvantages: Adds infrastructure or an external dependency that is unnecessary for a few local users.
- Why not selected: A local JSON file is sufficient for the intended single-instance, small-user environment.

### 3. Shared chat history

- Summary: Keep one conversation context for all authenticated users.
- Advantages: Requires no change to the existing state model.
- Disadvantages: Exposes one user's prompts and image context to other users.
- Why not selected: Conversation and image context are keyed by authenticated username.

## Consequences

### Positive

- Local users can register and sign in without a separate database service.
- Passwords are stored as BCrypt hashes rather than plaintext.
- Protected API requests identify users through a signed bearer token.
- Conversation and image context are isolated between usernames.

### Negative or risk

- The JSON store is intended for a single local application instance; it is not a multi-instance database.
- Chat history remains in memory and is lost when the application restarts.
- JWTs cannot be individually revoked before expiry; rotating the signing secret invalidates all existing tokens.
- Browser `localStorage` is accessible to same-origin JavaScript, so this app is intended for trusted local use and must not host untrusted content on the same origin.
- Self-registration has no email verification, password reset, roles, or administrative approval.

## Implementation

- Changed files:
  - `src/main/java/com/example/ollma/auth/` - User persistence, credential validation, and token issuance.
  - `src/main/java/com/example/ollma/config/` - Stateless JWT security and signing-key configuration.
  - `src/main/java/com/example/ollma/controller/ChatController.java` and `src/main/java/com/example/ollma/service/OllamaChatService.java` - Associate in-memory chat context with the authenticated username.
  - `src/main/resources/static/` - Registration, sign-in, token handling, and logout UI.
  - `docs/AUTHENTICATION.md` - Local configuration and usage instructions.

## Decision evidence

- The application is a local, single-instance Spring Boot service with an existing static browser UI.
- The expected user count is small, so a JSON file avoids introducing a database service.
- BCrypt password hashes and a minimum-length signing secret avoid storing reusable plaintext credentials or using a weak JWT key.
