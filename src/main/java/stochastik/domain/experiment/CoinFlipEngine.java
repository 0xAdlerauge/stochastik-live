package stochastik.domain.experiment;

import java.util.List;
import java.util.Objects;
import java.util.random.RandomGenerator;

public class CoinFlipEngine implements ExperimentEngine {

    public static final String ID = "coin-flip";
    private static final double Z_95 = 1.96;

    private final double trueHeadsProbability;
    private final RandomGenerator rng;
    private long trials;
    private long heads;

    public CoinFlipEngine(double trueHeadsProbability, RandomGenerator rng) {
        if (Double.isNaN(trueHeadsProbability) || trueHeadsProbability < 0.0 || trueHeadsProbability > 1.0) {
            throw new IllegalArgumentException("trueHeadsProbability must be in [0.0, 1.0]");
        }
        this.trueHeadsProbability = trueHeadsProbability;
        this.rng = Objects.requireNonNull(rng, "rng must not be null");
    }

    @Override
    public String experimentId() {
        return ID;
    }

    @Override
    public void applyTrial(TrialInput input) {
        if (!(input instanceof CoinFlipInput(int flips))) {
            throw new IllegalArgumentException("Expected CoinFlipInput, got: " + input);
        }
        for (int i = 0; i < flips; i++) {
            trials++;
            if (rng.nextDouble() < trueHeadsProbability) {
                heads++;
            }
        }
    }

    @Override
    public CoinFlipMetrics computeMetrics() {
        long tails = trials - heads;
        if (trials == 0) {
            return new CoinFlipMetrics(0, 0, 0, 0.0, trueHeadsProbability, 0.0, 0.0);
        }

        double pHat = (double) heads / trials;
        double standardError = Math.sqrt((pHat * (1.0 - pHat)) / trials);
        double margin = Z_95 * standardError;

        double lower = Math.max(0.0, pHat - margin);
        double upper = Math.min(1.0, pHat + margin);

        return new CoinFlipMetrics(
                trials,
                heads,
                tails,
                pHat,
                trueHeadsProbability,
                lower,
                upper
        );
    }

    @Override
    public List<String> toCsvRows() {
        CoinFlipMetrics m = computeMetrics();
        return List.of(
                "experiment,trials,heads,tails,empirical_rate,theoretical_prob,ci95_lower,ci95_upper",
                String.format(java.util.Locale.ROOT, "%s,%d,%d,%d,%.6f,%.6f,%.6f,%.6f",
                        ID, m.trials(), m.heads(), m.tails(),
                        m.empiricalHeadsRate(), m.theoreticalHeadsProbability(),
                        m.ci95Lower(), m.ci95Upper())
        );
    }
}