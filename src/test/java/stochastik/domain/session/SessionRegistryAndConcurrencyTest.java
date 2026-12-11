package stochastik.domain.session;

import org.junit.jupiter.api.Test;
import stochastik.domain.experiment.CoinFlipInput;
import stochastik.domain.experiment.CoinFlipMetrics;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

class SessionRegistryAndConcurrencyTest {

    @Test
    void createsSessionAndFindsItCaseInsensitively() {
        var clock = new MutableClock(Instant.parse("2026-12-11T10:00:00Z"));
        var registry = new SessionRegistry(clock, Duration.ofMinutes(15));

        ClassroomSession created = registry.createSession(ExperimentSpec.fairCoin(), 42L);

        assertEquals(6, created.code().length());
        assertTrue(created.code().matches("[ABCDEFGHJKLMNPQRSTUVWXYZ23456789]{6}"));

        var found = registry.findActiveSession("  " + created.code().toLowerCase() + " ");
        assertTrue(found.isPresent());
        assertSame(created, found.get());
    }

    @Test
    void expiresInactiveSessionDeterministicallyUsingInjectedClock() {
        var clock = new MutableClock(Instant.parse("2026-12-11T10:00:00Z"));
        var registry = new SessionRegistry(clock, Duration.ofMinutes(15));

        ClassroomSession session = registry.createSession(ExperimentSpec.fairCoin(), 42L);
        String code = session.code();

        // Advance 10 minutes and submit a trial -> refreshes lastActivityAt
        clock.advance(Duration.ofMinutes(10));
        session.submitTrial(new CoinFlipInput(5));
        assertTrue(registry.findActiveSession(code).isPresent());

        // Advance 14 minutes since last activity -> still alive
        clock.advance(Duration.ofMinutes(14));
        assertTrue(registry.findActiveSession(code).isPresent());

        // Advance 1 more minute (15 min inactive) -> expired
        clock.advance(Duration.ofMinutes(1));
        assertTrue(registry.findActiveSession(code).isEmpty());
        assertEquals(0, registry.activeCount());
    }

    @Test
    void evictExpiredRemovesOnlyStaleSessions() {
        var clock = new MutableClock(Instant.parse("2026-12-11T10:00:00Z"));
        var registry = new SessionRegistry(clock, Duration.ofMinutes(10));

        ClassroomSession stale = registry.createSession(ExperimentSpec.fairCoin(), 1L);
        clock.advance(Duration.ofMinutes(6));
        ClassroomSession fresh = registry.createSession(ExperimentSpec.fairCoin(), 2L);

        clock.advance(Duration.ofMinutes(5)); // stale is 11 min old, fresh is 5 min old
        int evicted = registry.evictExpired();

        assertEquals(1, evicted);
        assertTrue(registry.findActiveSession(stale.code()).isEmpty());
        assertTrue(registry.findActiveSession(fresh.code()).isPresent());
    }

    @Test
    void concurrentSubmissionsFrom30StudentsDoNotLoseTrials() throws Exception {
        var clock = Clock.fixed(Instant.parse("2026-12-11T10:00:00Z"), ZoneOffset.UTC);
        var registry = new SessionRegistry(clock, Duration.ofMinutes(30));
        ClassroomSession session = registry.createSession(ExperimentSpec.fairCoin(), 99L);

        int students = 30;
        int flipsPerStudent = 20;
        var startGate = new CountDownLatch(1);

        try (var pool = Executors.newFixedThreadPool(students)) {
            List<Callable<SessionSnapshot>> tasks = new ArrayList<>();
            for (int i = 0; i < students; i++) {
                tasks.add(() -> {
                    startGate.await(); // All 30 threads fire at the exact same instant
                    return session.submitTrial(new CoinFlipInput(flipsPerStudent));
                });
            }

            List<Future<SessionSnapshot>> futures = new ArrayList<>();
            for (Callable<SessionSnapshot> task : tasks) {
                futures.add(pool.submit(task));
            }

            startGate.countDown();

            for (Future<SessionSnapshot> future : futures) {
                future.get();
            }
        }

        CoinFlipMetrics finalMetrics = (CoinFlipMetrics) session.snapshot().metrics();
        assertEquals(students * flipsPerStudent, finalMetrics.trials());
        assertEquals(finalMetrics.trials(), finalMetrics.heads() + finalMetrics.tails());
    }

    @Test
    void supportsAllFourExperimentEnginesThroughSessions() {
        var clock = Clock.fixed(Instant.parse("2026-12-11T10:00:00Z"), ZoneOffset.UTC);
        var registry = new SessionRegistry(clock, Duration.ofMinutes(15));

        var coin = registry.createSession(ExperimentSpec.fairCoin(), 1L);
        var monty = registry.createSession(ExperimentSpec.montyHall(), 2L);
        var birthday = registry.createSession(ExperimentSpec.birthdayParadox(), null);
        var die = registry.createSession(ExperimentSpec.standardDie(), 3L);

        assertEquals("coin-flip", coin.snapshot().experimentId());
        assertEquals("monty-hall", monty.snapshot().experimentId());
        assertEquals("birthday-paradox", birthday.snapshot().experimentId());
        assertEquals("configurable-urn", die.snapshot().experimentId());
    }

    /**
     * Deterministic test Clock that lets tests advance time without sleeping.
     */
    private static final class MutableClock extends Clock {
        private Instant current;

        private MutableClock(Instant initial) {
            this.current = initial;
        }

        void advance(Duration duration) {
            this.current = this.current.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}