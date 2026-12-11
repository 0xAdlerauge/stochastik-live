package stochastik.domain.experiment;

public record MontyHallMetrics(
        long totalTrials,
        long stayTrials,
        long stayWins,
        double stayWinRate,
        long switchTrials,
        long switchWins,
        double switchWinRate
) implements ExperimentMetrics {
}