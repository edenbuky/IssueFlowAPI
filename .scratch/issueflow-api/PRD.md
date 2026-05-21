# IssueFlow API — Implementation PRD

**Status:** ready-for-agent

## Goal

Implement the full IssueFlow ticket-management REST API per `README.md`, with all design decisions captured in `CONTEXT.md`.

## Stack

Java 21, Spring Boot 3.4.2, Spring Data JPA, PostgreSQL (H2 for tests), JWT (jjwt 0.12.x), Apache Commons CSV.

## Approach

Tracer-bullet vertical slices — each issue delivers a complete end-to-end path (entity → service → controller → tests).

## Source material

- API contract: `README.md`
- Domain glossary & decisions: `CONTEXT.md`
- Requirements: `TDP_issueflow_requirements.pdf`
