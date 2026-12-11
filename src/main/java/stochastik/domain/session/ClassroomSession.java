package stochastik.domain.session;

import stochastik.domain.experiment.ExperimentEngine;
import stochastik.domain.experiment.TrialInput;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

public class ClassroomSession {

    private final String code;
    private final Instant createdAt;
    private final ExperimentEngine engine;
    private final Clock clock;
    private final Object lock = new Object();

    private Instant lastActivityAt;

    public ClassroomSession(String code, ExperimentEngine engine, Clock clock) {
        this.code = Objects.requireNonNull(code, "code must not be null");
        this.engine = Objects.requireNonNull(engine, "engine must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.createdAt = Instant.now(clock);
        this.lastActivityAt = this.createdAt;
    }

    public String code() {
        return code;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant lastActivityAt() {
        synchronized (lock) {
            return lastActivityAt;
        }
    }

    public SessionSnapshot submitTrial(TrialInput input) {
        synchronized (lock) {
            engine.applyTrial(input);
            lastActivityAt = Instant.now(clock);
            return new SessionSnapshot(
                    code,
                    engine.experimentId(),
                    createdAt,
                    lastActivityAt,
                    engine.computeMetrics()
            );
        }
    }

    public SessionSnapshot snapshot() {
        synchronized (lock) {
            return new SessionSnapshot(
                    code,
                    engine.experimentId(),
                    createdAt,
                    lastActivityAt,
                    engine.computeMetrics()
            );
        }
    }

    public String exportSummaryCsv() {
        synchronized (lock) {
            return String.join("\n", engine.toCsvRows());
        }
    }
}