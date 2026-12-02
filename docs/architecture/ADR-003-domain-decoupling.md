# ADR-003: Keep statistical logic separate from web/WebSocket code

Status: Accepted  
Date: 2026-12-02

## Context
The app has two very different parts: the probability/session logic (coin flips, Monty Hall, confidence intervals, room state) and the delivery layer (WebSockets, HTTP endpoints, UI). Mixing them makes testing painful.

## Decision
- Everything under `stochastik.domain` stays plain Java with no web, WebSocket, or JSON framework annotations.
- Engines and sessions work with simple domain objects/snapshots; the web layer just maps messages in and out.

## Trade-offs
We have to write a few small DTOs at the boundary to serialize data for the frontend. In exchange, we can run all math and concurrency tests in plain JUnit in under a second, without booting a server.