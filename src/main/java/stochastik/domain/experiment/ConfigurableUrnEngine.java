package stochastik.domain.experiment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.random.RandomGenerator;

public class ConfigurableUrnEngine implements ExperimentEngine {

    public static final String ID = "configurable-urn";

    private final List<String> initialItems;
    private final List<String> currentPool;
    private final boolean withReplacement;
    private final RandomGenerator rng;
    private final Map<String, Long> counts = new LinkedHashMap<>();
    private final Map<String, Double> initialTheoreticalProbs = new LinkedHashMap<>();
    private long totalDraws;

    public ConfigurableUrnEngine(List<String> items, boolean withReplacement, RandomGenerator rng) {
        Objects.requireNonNull(items, "items must not be null");
        if (items.isEmpty()) {
            throw new IllegalArgumentException("items must not be empty");
        }
        this.rng = Objects.requireNonNull(rng, "rng must not be null");
        this.withReplacement = withReplacement;

        List<String> sanitized = new ArrayList<>(items.size());
        Map<String, Long> initialFreq = new LinkedHashMap<>();
        for (String item : items) {
            if (item == null || item.isBlank()) {
                throw new IllegalArgumentException("item labels must not be blank");
            }
            String label = item.trim();
            sanitized.add(label);
            counts.putIfAbsent(label, 0L);
            initialFreq.merge(label, 1L, Long::sum);
        }

        this.initialItems = List.copyOf(sanitized);
        this.currentPool = new ArrayList<>(sanitized);

        for (var entry : initialFreq.entrySet()) {
            initialTheoreticalProbs.put(entry.getKey(), (double) entry.getValue() / initialItems.size());
        }
    }

    @Override
    public String experimentId() {
        return ID;
    }

    @Override
    public void applyTrial(TrialInput input) {
        if (!(input instanceof UrnInput(int draws))) {
            throw new IllegalArgumentException("Expected UrnInput, got: " + input);
        }
        if (!withReplacement && draws > currentPool.size()) {
            throw new IllegalStateException(
                    "Not enough items remaining in urn (" + currentPool.size() + " left, requested " + draws + ")"
            );
        }

        for (int i = 0; i < draws; i++) {
            int idx = rng.nextInt(currentPool.size());
            String drawn = withReplacement ? currentPool.get(idx) : currentPool.remove(idx);
            counts.merge(drawn, 1L, Long::sum);
            totalDraws++;
        }
    }

    @Override
    public UrnMetrics computeMetrics() {
        Map<String, Double> empirical = new LinkedHashMap<>();
        for (String label : counts.keySet()) {
            long c = counts.get(label);
            empirical.put(label, totalDraws == 0 ? 0.0 : (double) c / totalDraws);
        }

        return new UrnMetrics(
                totalDraws,
                withReplacement,
                currentPool.size(),
                Collections.unmodifiableMap(new LinkedHashMap<>(counts)),
                Collections.unmodifiableMap(empirical),
                Collections.unmodifiableMap(new LinkedHashMap<>(initialTheoreticalProbs))
        );
    }

    @Override
    public List<String> toCsvRows() {
        UrnMetrics m = computeMetrics();
        List<String> rows = new ArrayList<>();
        rows.add("experiment,outcome,draws,empirical_rate,initial_theoretical_prob,with_replacement");
        for (String label : counts.keySet()) {
            rows.add(String.format(Locale.ROOT, "%s,%s,%d,%.6f,%.6f,%b",
                    ID,
                    label,
                    m.counts().get(label),
                    m.empiricalRates().get(label),
                    m.initialTheoreticalProbabilities().get(label),
                    withReplacement));
        }
        return List.copyOf(rows);
    }
}