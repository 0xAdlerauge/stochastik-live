package stochastik.domain.experiment;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.random.RandomGeneratorFactory;

import static org.junit.jupiter.api.Assertions.*;

class CoinFlipEngineTest {

    @Test
    void initialMetricsAreZeroed() {
        var engine = new CoinFlipEngine(0.5, RandomGeneratorFactory.of("L64X128MixRandom").create(42L));

        CoinFlipMetrics metrics = engine.computeMetrics();

        assertEquals(0, metrics.trials());
        assertEquals(0, metrics.heads());
        assertEquals(0, metrics.tails());
        assertEquals(0.0, metrics.empiricalHeadsRate());
        assertEquals(0.5, metrics.theoreticalHeadsProbability());
        assertEquals(0.0, metrics.ci95Lower());
        assertEquals(0.0, metrics.ci95Upper());
    }

    @Test
    void sameSeedProducesDeterministicSequence() {
        var rng1 = RandomGeneratorFactory.of("L64X128MixRandom").create(12345L);
        var rng2 = RandomGeneratorFactory.of("L64X128MixRandom").create(12345L);

        var engine1 = new CoinFlipEngine(0.5, rng1);
        var engine2 = new CoinFlipEngine(0.5, rng2);

        engine1.applyTrial(new CoinFlipInput(50));
        engine2.applyTrial(new CoinFlipInput(50));

        assertEquals(engine1.computeMetrics(), engine2.computeMetrics());
    }

    @Test
    void empiricalRateConvergesTowardBiasedProbability() {
        var rng = RandomGeneratorFactory.of("L64X128MixRandom").create(99L);
        var engine = new CoinFlipEngine(0.75, rng);

        for (int i = 0; i < 100; i++) {
            engine.applyTrial(new CoinFlipInput(100)); // 10,000 flips total
        }

        CoinFlipMetrics metrics = engine.computeMetrics();
        assertEquals(10_000, metrics.trials());
        assertEquals(10_000, metrics.heads() + metrics.tails());
        assertEquals(0.75, metrics.empiricalHeadsRate(), 0.02);
        assertTrue(metrics.ci95Lower() <= 0.75 && 0.75 <= metrics.ci95Upper());
    }

    @Test
    void rejectsInvalidInputsAndProbabilities() {
        var rng = RandomGeneratorFactory.getDefault().create();

        assertThrows(IllegalArgumentException.class, () -> new CoinFlipEngine(-0.1, rng));
        assertThrows(IllegalArgumentException.class, () -> new CoinFlipEngine(1.1, rng));
        assertThrows(IllegalArgumentException.class, () -> new CoinFlipInput(0));
        assertThrows(IllegalArgumentException.class, () -> new CoinFlipInput(101));

        var engine = new CoinFlipEngine(0.5, rng);
        assertThrows(IllegalArgumentException.class, () -> engine.applyTrial(null));
    }

    @Test
    void exportsHeaderAndSummaryRowInCsvFormat() {
        var rng = RandomGeneratorFactory.of("L64X128MixRandom").create(7L);
        var engine = new CoinFlipEngine(0.5, rng);
        engine.applyTrial(new CoinFlipInput(10));

        List<String> rows = engine.toCsvRows();

        assertEquals(2, rows.size());
        assertTrue(rows.get(0).startsWith("experiment,trials,heads,tails"));
        assertTrue(rows.get(1).startsWith("coin-flip,10,"));
    }
}