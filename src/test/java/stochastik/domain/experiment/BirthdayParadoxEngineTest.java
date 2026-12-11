package stochastik.domain.experiment;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BirthdayParadoxEngineTest {

    @Test
    void detectsCollisionsAndTracksMatchingDatesWithoutPersonalData() {
        var engine = new BirthdayParadoxEngine();

        engine.applyTrial(new BirthdayInput(3, 14));
        engine.applyTrial(new BirthdayInput(7, 22));
        engine.applyTrial(new BirthdayInput(3, 14)); // Collision!

        BirthdayParadoxMetrics m = engine.computeMetrics();
        assertEquals(3, m.submissions());
        assertEquals(2, m.uniqueBirthdays());
        assertEquals(1, m.collisionsDetected());
        assertTrue(m.hasCollision());
        assertEquals(List.of("03-14"), m.matchingDates());
    }

    @Test
    void theoreticalProbabilityCrossesFiftyPercentAt23People() {
        var engine = new BirthdayParadoxEngine();
        for (int day = 1; day <= 23; day++) {
            engine.applyTrial(new BirthdayInput(1, day));
        }

        BirthdayParadoxMetrics m = engine.computeMetrics();
        assertFalse(m.hasCollision());
        assertEquals(0.507297, m.theoreticalCollisionProbability(), 0.0001);
    }

    @Test
    void rejectsInvalidCalendarDates() {
        assertThrows(IllegalArgumentException.class, () -> new BirthdayInput(2, 30));
        assertThrows(IllegalArgumentException.class, () -> new BirthdayInput(4, 31));
        assertThrows(IllegalArgumentException.class, () -> new BirthdayInput(13, 1));
        assertDoesNotThrow(() -> new BirthdayInput(2, 29));
    }
}