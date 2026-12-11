package stochastik.domain.experiment;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.random.RandomGenerator;

public class MontyHallEngine implements ExperimentEngine {

    public static final String ID = "monty-hall";

    private final RandomGenerator rng;
    private long stayTrials;
    private long stayWins;
    private long switchTrials;
    private long switchWins;

    public MontyHallEngine(RandomGenerator rng) {
        this.rng = Objects.requireNonNull(rng, "rng must not be null");
    }

    @Override
    public String experimentId() {
        return ID;
    }

    @Override
    public void applyTrial(TrialInput input) {
        if (!(input instanceof MontyHallInput(MontyHallInput.Strategy strategy, int rounds))) {
            throw new IllegalArgumentException("Expected MontyHallInput, got: " + input);
        }

        for (int i = 0; i < rounds; i++) {
            int prizeDoor = rng.nextInt(3);
            int initialPick = rng.nextInt(3);
            boolean pickedPrizeInitially = (initialPick == prizeDoor);

            if (strategy == MontyHallInput.Strategy.STAY) {
                stayTrials++;
                if (pickedPrizeInitially) {
                    stayWins++;
                }
            } else {
                switchTrials++;
                // Switching wins iff the initial pick did NOT have the prize
                if (!pickedPrizeInitially) {
                    switchWins++;
                }
            }
        }
    }

    @Override
    public MontyHallMetrics computeMetrics() {
        double stayRate = stayTrials == 0 ? 0.0 : (double) stayWins / stayTrials;
        double switchRate = switchTrials == 0 ? 0.0 : (double) switchWins / switchTrials;

        return new MontyHallMetrics(
                stayTrials + switchTrials,
                stayTrials,
                stayWins,
                stayRate,
                switchTrials,
                switchWins,
                switchRate
        );
    }

    @Override
    public List<String> toCsvRows() {
        MontyHallMetrics m = computeMetrics();
        return List.of(
                "experiment,strategy,trials,wins,empirical_win_rate,theoretical_win_rate",
                String.format(Locale.ROOT, "%s,STAY,%d,%d,%.6f,0.333333", ID, m.stayTrials(), m.stayWins(), m.stayWinRate()),
                String.format(Locale.ROOT, "%s,SWITCH,%d,%d,%.6f,0.666667", ID, m.switchTrials(), m.switchWins(), m.switchWinRate())
        );
    }
}