package stochastik.domain.session;

import stochastik.domain.experiment.BirthdayParadoxEngine;
import stochastik.domain.experiment.CoinFlipEngine;
import stochastik.domain.experiment.ConfigurableUrnEngine;
import stochastik.domain.experiment.ExperimentEngine;
import stochastik.domain.experiment.MontyHallEngine;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.random.RandomGenerator;
import java.util.random.RandomGeneratorFactory;

public class SessionRegistry {

    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 6;

    private final ConcurrentHashMap<String, ClassroomSession> sessions = new ConcurrentHashMap<>();
    private final Clock clock;
    private final Duration ttl;
    private final SecureRandom codeGenerator = new SecureRandom();

    public SessionRegistry(Clock clock, Duration ttl) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.ttl = Objects.requireNonNull(ttl, "ttl must not be null");
        if (ttl.isNegative() || ttl.isZero()) {
            throw new IllegalArgumentException("ttl must be positive");
        }
    }

    public ClassroomSession createSession(ExperimentSpec spec, Long seed) {
        Objects.requireNonNull(spec, "spec must not be null");
        ExperimentEngine engine = instantiateEngine(spec, seed);

        while (true) {
            String code = generateRoomCode();
            ClassroomSession session = new ClassroomSession(code, engine, clock);
            if (sessions.putIfAbsent(code, session) == null) {
                return session;
            }
        }
    }

    public Optional<ClassroomSession> findActiveSession(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        String normalized = code.trim().toUpperCase();
        ClassroomSession session = sessions.get(normalized);
        if (session == null) {
            return Optional.empty();
        }
        if (isExpired(session, Instant.now(clock))) {
            sessions.remove(normalized, session);
            return Optional.empty();
        }
        return Optional.of(session);
    }

    public int evictExpired() {
        Instant now = Instant.now(clock);
        int removed = 0;
        for (var entry : sessions.entrySet()) {
            if (isExpired(entry.getValue(), now) && sessions.remove(entry.getKey(), entry.getValue())) {
                removed++;
            }
        }
        return removed;
    }

    public int activeCount() {
        return sessions.size();
    }

    private boolean isExpired(ClassroomSession session, Instant now) {
        return Duration.between(session.lastActivityAt(), now).compareTo(ttl) >= 0;
    }

    private ExperimentEngine instantiateEngine(ExperimentSpec spec, Long seed) {
        RandomGenerator rng = (seed != null)
                ? RandomGeneratorFactory.of("L64X128MixRandom").create(seed)
                : RandomGeneratorFactory.getDefault().create();

        return switch (spec.experimentId()) {
            case CoinFlipEngine.ID -> new CoinFlipEngine(spec.parameter(), rng);
            case MontyHallEngine.ID -> new MontyHallEngine(rng);
            case BirthdayParadoxEngine.ID -> new BirthdayParadoxEngine();
            case ConfigurableUrnEngine.ID -> new ConfigurableUrnEngine(spec.items(), spec.withReplacement(), rng);
            default -> throw new IllegalArgumentException("Unsupported experiment: " + spec.experimentId());
        };
    }

    private String generateRoomCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            int idx = codeGenerator.nextInt(CODE_ALPHABET.length());
            sb.append(CODE_ALPHABET.charAt(idx));
        }
        return sb.toString();
    }
}