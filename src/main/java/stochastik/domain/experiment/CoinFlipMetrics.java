package stochastik.domain.experiment;

public record CoinFlipMetrics(
        long trials,
        long heads,
        long tails,
        double empiricalHeadsRate,
        double theoreticalHeadsProbability,
        double ci95Lower,
        double ci95Upper
) implements ExperimentMetrics {
}