package stochastik.domain.experiment;

public record UrnInput(int draws) implements TrialInput {

    public static final int MAX_DRAWS_PER_TRIAL = 100;

    public UrnInput {
        if (draws < 1 || draws > MAX_DRAWS_PER_TRIAL) {
            throw new IllegalArgumentException(
                    "draws must be between 1 and " + MAX_DRAWS_PER_TRIAL
            );
        }
    }
}