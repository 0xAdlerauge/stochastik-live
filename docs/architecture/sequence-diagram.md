# Sequence Diagram — Live Trial Submission

```mermaid
sequenceDiagram
    actor Student as Student (Mobile)
    participant WS as WebSocket Handler
    participant Reg as SessionRegistry
    participant Sess as ClassroomSession
    participant Eng as ExperimentEngine
    actor Board as Classroom Screen

    Student->>WS: Submit trial (roomCode, TrialInput)
    WS->>Reg: findActiveSession(roomCode)

    alt Session found and active
        Reg-->>WS: ClassroomSession
        WS->>Sess: submitTrial(TrialInput)
        activate Sess
        Note over Sess: Acquires lock, updates lastActivityAt
        Sess->>Eng: applyTrial(TrialInput)
        Eng-->>Sess: updated state
        Sess->>Eng: computeMetrics()
        Eng-->>Sess: ExperimentMetrics
        Sess-->>WS: SessionSnapshot
        deactivate Sess
        WS-->>Board: Broadcast SessionSnapshot
        WS-->>Student: Trial acknowledged
    else Session not found or expired
        Reg-->>WS: Optional.empty()
        WS-->>Student: Error: session not found
    end
```