package stochastik.domain.session;

import stochastik.domain.experiment.BirthdayParadoxEngine;
import stochastik.domain.experiment.CoinFlipEngine;
import stochastik.domain.experiment.ConfigurableUrnEngine;
import stochastik.domain.experiment.MontyHallEngine;

import java.util.List;
import java.util.Objects;

public record ExperimentSpec(
        String experimentId,
        double parameter,
        List<String> items,
        boolean withReplacement
) {
    public ExperimentSpec {
        Objects.requireNonNull(experimentId, "experimentId must not be null");
        items = (items == null) ? List.of() : List.copyOf(items);
    }

    public static ExperimentSpec fairCoin() {
        return new ExperimentSpec(CoinFlipEngine.ID, 0.5, List.of(), true);
    }

    public static ExperimentSpec biasedCoin(double headsProbability) {
        return new ExperimentSpec(CoinFlipEngine.ID, headsProbability, List.of(), true);
    }

    public static ExperimentSpec montyHall() {
        return new ExperimentSpec(MontyHallEngine.ID, 0.0, List.of(), true);
    }

    public static ExperimentSpec birthdayParadox() {
        return new ExperimentSpec(BirthdayParadoxEngine.ID, 0.0, List.of(), true);
    }

    public static ExperimentSpec urn(List<String> items, boolean withReplacement) {
        return new ExperimentSpec(ConfigurableUrnEngine.ID, 0.0, items, withReplacement);
    }

    public static ExperimentSpec standardDie() {
        return urn(List.of("1", "2", "3", "4", "5", "6"), true);
    }
}