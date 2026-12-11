package stochastik.domain.experiment;

import java.util.List;

public record BirthdayParadoxMetrics(
        long submissions,
        int uniqueBirthdays,
        long collisionsDetected,
        boolean hasCollision,
        double theoreticalCollisionProbability,
        List<String> matchingDates
) implements ExperimentMetrics {
}