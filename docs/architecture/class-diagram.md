# Class Diagram — Core Domain

```mermaid
classDiagram
    class SessionRegistry {
        -ConcurrentHashMap~String, ClassroomSession~ sessions
        -Clock clock
        -Duration ttl
        +createSession(ExperimentSpec spec, Long seed) ClassroomSession
        +findActiveSession(String code) Optional~ClassroomSession~
        +evictExpired() int
    }

    class ClassroomSession {
        -String code
        -Instant createdAt
        -Instant lastActivityAt
        -ExperimentEngine engine
        -Object lock
        +submitTrial(TrialInput input) SessionSnapshot
        +snapshot() SessionSnapshot
        +exportSummaryCsv() String
    }

    class ExperimentEngine {
        <<interface>>
        +experimentId() String
        +applyTrial(TrialInput input) void
        +computeMetrics() ExperimentMetrics
        +toCsvRows() List~String~
    }

    class CoinFlipEngine {
        -double trueHeadsProbability
        -long trials
        -long heads
        -RandomGenerator rng
        +experimentId() String
        +applyTrial(TrialInput input) void
        +computeMetrics() ExperimentMetrics
        +toCsvRows() List~String~
    }

    class MontyHallEngine {
        -long stayTrials
        -long stayWins
        -long switchTrials
        -long switchWins
        -RandomGenerator rng
        +experimentId() String
        +applyTrial(TrialInput input) void
        +computeMetrics() ExperimentMetrics
        +toCsvRows() List~String~
    }

    class BirthdayParadoxEngine {
        -Set~String~ observedMonthDays
        -long submissions
        -long collisionsDetected
        +experimentId() String
        +applyTrial(TrialInput input) void
        +computeMetrics() ExperimentMetrics
        +toCsvRows() List~String~
    }

    class ConfigurableUrnEngine {
        -List~String~ outcomes
        -Map~String, Long~ counts
        -long totalDraws
        +experimentId() String
        +applyTrial(TrialInput input) void
        +computeMetrics() ExperimentMetrics
        +toCsvRows() List~String~
    }

    SessionRegistry "1" --> "*" ClassroomSession : manages
    ClassroomSession "1" --> "1" ExperimentEngine : delegates state
    ExperimentEngine <|.. CoinFlipEngine
    ExperimentEngine <|.. MontyHallEngine
    ExperimentEngine <|.. BirthdayParadoxEngine
    ExperimentEngine <|.. ConfigurableUrnEngine
```