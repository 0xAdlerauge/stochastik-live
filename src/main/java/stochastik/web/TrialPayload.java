package stochastik.web;

import stochastik.domain.experiment.BirthdayInput;
import stochastik.domain.experiment.BirthdayParadoxEngine;
import stochastik.domain.experiment.CoinFlipEngine;
import stochastik.domain.experiment.CoinFlipInput;
import stochastik.domain.experiment.ConfigurableUrnEngine;
import stochastik.domain.experiment.MontyHallEngine;
import stochastik.domain.experiment.MontyHallInput;
import stochastik.domain.experiment.TrialInput;
import stochastik.domain.experiment.UrnInput;

import java.util.Locale;

public record TrialPayload(
        Integer flips,
        String strategy,
        Integer rounds,
        Integer month,
        Integer day,
        Integer draws
) {
    public TrialInput toDomainInput(String experimentId) {
        return switch (experimentId) {
            case CoinFlipEngine.ID -> new CoinFlipInput(flips != null ? flips : 1);
            case MontyHallEngine.ID -> {
                if (strategy == null || strategy.isBlank()) {
                    throw new IllegalArgumentException("strategy is required (STAY or SWITCH)");
                }
                MontyHallInput.Strategy parsed = MontyHallInput.Strategy.valueOf(
                        strategy.trim().toUpperCase(Locale.ROOT)
                );
                yield new MontyHallInput(parsed, rounds != null ? rounds : 1);
            }
            case BirthdayParadoxEngine.ID -> {
                if (month == null || day == null) {
                    throw new IllegalArgumentException("month and day are required");
                }
                yield new BirthdayInput(month, day);
            }
            case ConfigurableUrnEngine.ID -> new UrnInput(draws != null ? draws : 1);
            default -> throw new IllegalArgumentException("Unsupported experiment: " + experimentId);
        };
    }
}