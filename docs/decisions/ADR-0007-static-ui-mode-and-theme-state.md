# ADR-0007: Use Static UI Modes and Local Theme Preferences

- Status: Accepted
- Date: 2026-12-20
- Scope: Browser chat and image-generator interface
- Supersedes: none
- Superseded by: none

## Context

The application serves chat and image generation features in one browser shell. The UI needs theme switching, a clear chat action, attachment preview, response rendering, generation-result download, and protection from stale chat responses.

The project has no frontend framework or build system.

## Decision

Implement UI behavior in plain JavaScript.

Use DOM state for the active chat/image mode and submission state, `localStorage` for theme preference under `ollama-theme`, `FormData` for API calls, and `chatGeneration` for invalidating stale chat responses after clear-chat.

## Alternatives considered

### 1. Introduce a frontend framework

- Summary: Move UI to React, Vue, or another framework.
- Advantages: Component state, testing, and type-safe tooling.
- Disadvantages: Adds Node dependencies and a build/deployment pipeline for a relatively small interface.
- Why not selected: Plain DOM APIs implement the current workflows without duplicating backend complexity.

### 2. Store the theme on the server

- Summary: Return theme preference from an API or persist it per user.
- Advantages: Shared preference across devices.
- Disadvantages: Requires identity and persistence and adds network calls.
- Why not selected: Theme is a local device preference and has no server behavior.

### 3. Use DOM model state without generation invalidation

- Summary: Render every returned response in arrival order.
- Advantages: Simpler JavaScript.
- Disadvantages: A response from a submission started before clear-context can appear after the chat UI is cleared.
- Why not selected: `chatGeneration` prevents stale responses from repopulating the cleared UI.

## Rationale

Plain JavaScript fits the static Spring resource strategy and keeps interaction code close to the HTML structure.

Generation invalidation implements the intended clear-chat behavior for the browser even though server request ordering is not fully serialized.

## Consequences

### Positive

- No frontend dependency installation is required.
- Theme preference survives page reloads.
- Clear chat removes stale UI responses in the browser.

### Negative or risk

- Clear-context is not blocked until the server acknowledges the clear request.
- Concurrent submissions are coordinated only in the browser, not at the server.
- The UI assumes modern DOM APIs and browser support for `replaceChildren`, `matchMedia.addEventListener`, and optional chaining.

### Follow-up

- Disable chat submission until clear-context completes or queue clear and chat requests server-side.
- Add browser interaction tests if frontend behavior expands.

## Implementation

- Changed files:
  - `src/main/resources/static/index.html` - Adds chat/image tabs, attachment controls, and result views.
  - `src/main/resources/static/chat.js` - Implements theme, chat, clear, attachment, and image behavior.
  - `src/main/resources/static/styles.css` - Adds responsive themes and UI layout.

## Decision evidence

- Theme preference key is `ollama-theme`.
- Chat invalidation uses `chatGeneration`.
- Image requests use `FormData` with `prompt`, `mode`, and optional `file`.
