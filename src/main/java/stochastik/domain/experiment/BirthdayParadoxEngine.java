package stochastik.domain.experiment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class BirthdayParadoxEngine implements ExperimentEngine {

    public static final String ID = "birthday-paradox";
    private static final int DAYS_IN_YEAR = 365;

    private final Set<String> observedMonthDays = new LinkedHashSet<>();
    private final Set<String> matchingDates = new LinkedHashSet<>();
    private long submissions;
    private long collisionsDetected;

    @Override
    public String experimentId() {
        return ID;
    }

    @Override
    public void applyTrial(TrialInput input) {
        if (!(input instanceof BirthdayInput birthday)) {
            throw new IllegalArgumentException("Expected BirthdayInput, got: " + input);
        }
        String key = birthday.toMonthDayKey();
        submissions++;
        if (!observedMonthDays.add(key)) {
            collisionsDetected++;
            matchingDates.add(key);
        }
    }

    @Override
    public BirthdayParadoxMetrics computeMetrics() {
        return new BirthdayParadoxMetrics(
                submissions,
                observedMonthDays.size(),
                collisionsDetected,
                collisionsDetected > 0,
                theoreticalProbability(submissions),
                List.copyOf(matchingDates)
        );
    }

    @Override
    public List<String> toCsvRows() {
        BirthdayParadoxMetrics m = computeMetrics();
        String matchesJoined = m.matchingDates().isEmpty() ? "none" : String.join(";", m.matchingDates());
        return List.of(
                "experiment,submissions,unique_birthdays,collisions_detected,theoretical_collision_prob,matching_dates",
                String.format(Locale.ROOT, "%s,%d,%d,%d,%.6f,%s",
                        ID, m.submissions(), m.uniqueBirthdays(), m.collisionsDetected(),
                        m.theoreticalCollisionProbability(), matchesJoined)
        );
    }

    static double theoreticalProbability(long n) {
        if (n <= 1) {
            return 0.0;
        }
        if (n > DAYS_IN_YEAR) {
            return 1.0;
        }
        double noCollisionProb = 1.0;
        for (int k = 0; k < n; k++) {
            noCollisionProb *= (double) (DAYS_IN_YEAR - k) / DAYS_IN_YEAR;
        }
        return 1.0 - noCollisionProb;
    }
}