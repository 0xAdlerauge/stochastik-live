package stochastik.domain.experiment;

import java.util.Objects;

public record MontyHallInput(Strategy strategy, int rounds) implements TrialInput {

    public enum Strategy {
        STAY,
        SWITCH
    }

    public static final int MAX_ROUNDS_PER_TRIAL = 100;

    public MontyHallInput {
        Objects.requireNonNull(strategy, "strategy must not be null");
        if (rounds < 1 || rounds > MAX_ROUNDS_PER_TRIAL) {
            throw new IllegalArgumentException(
                    "rounds must be between 1 and " + MAX_ROUNDS_PER_TRIAL
            );
        }
    }
}