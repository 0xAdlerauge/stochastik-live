# ADR-001: Ephemeral in-memory sessions (no user accounts)

Status: Accepted  
Date: 2026-12-02

## Context
In a classroom, asking 25–30 students to create accounts or log in just to run a 10-minute probability experiment kills the flow of the lesson. It also introduces unnecessary personal data storage.

## Decision
- Sessions live only in memory and expire automatically after a period of inactivity (TTL).
- Students join with a short room code or a direct link (e.g. from Moodle). No names, emails, or accounts.
- For the Birthday Paradox experiment, we only ask for month and day (`MM-DD`), never the year or any identifier.
- CSV/JSON exports only include aggregated room stats.

## Trade-offs
If the server restarts or the session expires, the data is gone—which is fine for a classroom demo, since teachers can export the summary before closing. Not having accounts avoids storing student profiles, though whoever hosts the app still needs to be mindful of standard server/proxy access logs (like IPs).