# ADR-002: Per-session locking and injectable Clock

Status: Accepted  
Date: 2026-12-02

## Context
A whole class will be submitting trials to the same room at the same time, and multiple classes might be running on the server simultaneously. We need to avoid race conditions without turning the whole server into a bottleneck.

## Decision
- Active rooms are stored in a `ConcurrentHashMap<String, ClassroomSession>`.
- Synchronization happens per `ClassroomSession` instance, so one busy classroom doesn't block another, while reads and writes inside a room stay consistent.
- Session expiration uses an injected `java.time.Clock` instead of calling `Instant.now()` directly.

## Trade-offs
Injecting `Clock` adds a tiny bit of boilerplate to constructors, but it lets us test TTL expiration deterministically in milliseconds without `Thread.sleep()`. Keeping state in memory also means this is designed for a single JVM instance; scaling across multiple nodes would require sticky sessions or an external store later.