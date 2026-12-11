package stochastik.domain.experiment;

import java.util.Map;

public record UrnMetrics(
        long totalDraws,
        boolean withReplacement,
        int remainingItems,
        Map<String, Long> counts,
        Map<String, Double> empiricalRates,
        Map<String, Double> initialTheoreticalProbabilities
) implements ExperimentMetrics {
}