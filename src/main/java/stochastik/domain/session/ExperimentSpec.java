package stochastik.domain.session;

public record ExperimentSpec(
        String experimentId,
        double parameter
) {
    public static ExperimentSpec fairCoin() {
        return new ExperimentSpec("coin-flip", 0.5);
    }

    public static ExperimentSpec biasedCoin(double headsProbability) {
        return new ExperimentSpec("coin-flip", headsProbability);
    }
}