package stochastik.domain.session;

import stochastik.domain.experiment.ExperimentMetrics;

import java.time.Instant;

public record SessionSnapshot(
        String code,
        String experimentId,
        Instant createdAt,
        Instant lastActivityAt,
        ExperimentMetrics metrics
) {
}