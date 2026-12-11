package stochastik.domain.experiment;

import org.junit.jupiter.api.Test;

import java.util.random.RandomGeneratorFactory;

import static org.junit.jupiter.api.Assertions.*;

class MontyHallEngineTest {

    @Test
    void stayConvergesToOneThirdAndSwitchConvergesToTwoThirds() {
        var rng = RandomGeneratorFactory.of("L64X128MixRandom").create(2026L);
        var engine = new MontyHallEngine(rng);

        for (int i = 0; i < 100; i++) {
            engine.applyTrial(new MontyHallInput(MontyHallInput.Strategy.STAY, 100));   // 10,000 rounds
            engine.applyTrial(new MontyHallInput(MontyHallInput.Strategy.SWITCH, 100)); // 10,000 rounds
        }

        MontyHallMetrics m = engine.computeMetrics();
        assertEquals(20_000, m.totalTrials());
        assertEquals(1.0 / 3.0, m.stayWinRate(), 0.02);
        assertEquals(2.0 / 3.0, m.switchWinRate(), 0.02);
    }

    @Test
    void rejectsInvalidInputs() {
        var rng = RandomGeneratorFactory.getDefault().create();
        var engine = new MontyHallEngine(rng);

        assertThrows(NullPointerException.class, () -> new MontyHallInput(null, 1));
        assertThrows(IllegalArgumentException.class, () -> new MontyHallInput(MontyHallInput.Strategy.STAY, 0));
        assertThrows(IllegalArgumentException.class, () -> new MontyHallInput(MontyHallInput.Strategy.SWITCH, 101));
        assertThrows(IllegalArgumentException.class, () -> engine.applyTrial(new CoinFlipInput(1)));
    }
}