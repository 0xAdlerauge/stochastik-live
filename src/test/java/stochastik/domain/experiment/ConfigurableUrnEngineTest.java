package stochastik.domain.experiment;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.random.RandomGeneratorFactory;

import static org.junit.jupiter.api.Assertions.*;

class ConfigurableUrnEngineTest {

    @Test
    void drawsWithReplacementConvergeToInitialDistribution() {
        var rng = RandomGeneratorFactory.of("L64X128MixRandom").create(77L);
        // 3 RED, 1 BLUE -> 75% RED, 25% BLUE
        var engine = new ConfigurableUrnEngine(List.of("RED", "RED", "RED", "BLUE"), true, rng);

        for (int i = 0; i < 100; i++) {
            engine.applyTrial(new UrnInput(100)); // 10,000 draws
        }

        UrnMetrics m = engine.computeMetrics();
        assertEquals(10_000, m.totalDraws());
        assertEquals(4, m.remainingItems());
        assertEquals(0.75, m.empiricalRates().get("RED"), 0.02);
        assertEquals(0.25, m.empiricalRates().get("BLUE"), 0.02);
    }

    @Test
    void drawsWithoutReplacementExhaustUrnExactly() {
        var rng = RandomGeneratorFactory.of("L64X128MixRandom").create(12L);
        var engine = new ConfigurableUrnEngine(List.of("A", "B", "C"), false, rng);

        engine.applyTrial(new UrnInput(2));
        assertEquals(1, engine.computeMetrics().remainingItems());

        engine.applyTrial(new UrnInput(1));
        UrnMetrics m = engine.computeMetrics();
        assertEquals(0, m.remainingItems());
        assertEquals(3, m.totalDraws());
        assertEquals(1L, m.counts().get("A"));
        assertEquals(1L, m.counts().get("B"));
        assertEquals(1L, m.counts().get("C"));

        // Urn is now empty -> next draw fails cleanly
        assertThrows(IllegalStateException.class, () -> engine.applyTrial(new UrnInput(1)));
    }
}