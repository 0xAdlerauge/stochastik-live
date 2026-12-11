package stochastik.domain.experiment;

public record CoinFlipInput(int flips) implements TrialInput {

    public static final int MAX_FLIPS_PER_TRIAL = 100;

    public CoinFlipInput {
        if (flips < 1 || flips > MAX_FLIPS_PER_TRIAL) {
            throw new IllegalArgumentException(
                    "flips must be between 1 and " + MAX_FLIPS_PER_TRIAL
            );
        }
    }
}