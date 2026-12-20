---
name: decision-adr
description: Document every meaningful implementation decision in a separate Architecture Decision Record before or while changing code.
---

# Implementation Decision Records

## Mission

Create a separate Markdown Architecture Decision Record (ADR) for every meaningful decision made while coding or changing repository files.

Document the decision, its context, evaluated alternatives, rejected approaches and their reasons, the selected approach and its rationale, consequences, validation, and links to changed files.

Do not use one ADR to hide multiple unrelated decisions. Create one ADR per independent decision.

## When an ADR is required

Create an ADR for decisions involving:

- Architecture or subsystem boundaries
- Libraries or framework features
- APIs, data formats, state, or persistence
- Algorithms and control flow
- Error handling and fallback behavior
- Security, privacy, attachment, or data-validation behavior
- Performance or concurrency tradeoffs
- Frontend behavior and user experience
- Test strategy or testability
- Configuration, deployment, or environment behavior
- Any implementation approach with a reasonable alternative

A routine mechanical edit, formatting-only change, typo, or direct implementation of an already-approved ADR does not require a new ADR.

## ADR location and naming

Store ADRs in `docs/decisions/`.

Use sequential, zero-padded numeric filenames:

```text
docs/decisions/ADR-NNNN-kebab-case-title.md
```

Find the highest existing ADR number and add 1. Use the next number without overwriting prior records.

## Required workflow

1. Before implementation, identify each meaningful decision and search for existing ADRs that constrain it.
2. Add or update the ADR while making the code change.
3. Record the status as `Proposed` before implementation when the decision is not already approved, or `Accepted` for an approved implementation.
4. Use the full record template below.
5. Link the ADR from source comments only when the link adds essential traceability; do not duplicate the record in comments.
6. Before completion, verify every meaningful code decision has a matching ADR and no ADR claims unimplemented work.
7. If implementation reveals a better decision, update the ADR or mark the previous record `Superseded` and create a new ADR rather than rewriting history.

## Required record template

```markdown
# ADR-NNNN: <Decision title>

- Status: Proposed | Accepted | Deprecated | Superseded
- Date: YYYY-MM-DD
- Scope: <files, subsystem, or feature affected>
- Supersedes: <ADR-NNNN or none>
- Superseded by: <ADR-NNNN or none>

## Context

Describe the problem, constraints, evidence, current behavior, and the requirements that shaped the decision.

## Decision

State the selected approach clearly. Include enough detail to distinguish it from the alternatives.

## Alternatives considered

### 1. <Alternative name>

- Summary:
- Advantages:
- Disadvantages:
- Why not selected:

### 2. <Alternative name>

- Summary:
- Advantages:
- Disadvantages:
- Why not selected:

Add alternatives that were genuinely considered; do not invent options for the record.

## Rationale

Explain why this particular approach was selected for this repository and these constraints.

Use concrete evidence such as existing project conventions, tests, performance requirements, security risks, framework behavior, maintainability, or compatibility.

## Consequences

### Positive

- <benefit>

### Negative or risk

- <cost, limitation, or residual risk>

### Follow-up

- <required future work or none>

## Implementation

- Changed files:
  - `<path>` - <change>
- Tests or validation:
  - `<command or test>` - <result>

## Decision evidence

- <source file, log, test, repository convention, or external documentation>
```

## Writing rules

- State facts that can be checked and distinguish them from assumptions.
- Explain all meaningful rejected approaches; do not summarize alternatives as "too complex" or "not ideal" without specifics.
- Record why the selected approach fits the repository better than each serious alternative.
- Include tradeoffs and residual risks rather than presenting the choice as universally correct.
- Use concise prose and repository-relative file paths.
- Update or supersede older decisions when behavior changes rather than leaving conflicting records.
- Never alter an existing ADR solely to erase a historical decision; preserve the rationale and mark supersession when necessary.
