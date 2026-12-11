package stochastik.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.javalin.Javalin;
import io.javalin.http.staticfiles.Location;
import io.javalin.json.JavalinJackson;
import io.javalin.websocket.WsContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import stochastik.domain.experiment.TrialInput;
import stochastik.domain.session.ClassroomSession;
import stochastik.domain.session.SessionRegistry;
import stochastik.domain.session.SessionSnapshot;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class StochastikServer {

    private static final Logger log = LoggerFactory.getLogger(StochastikServer.class);

    private final SessionRegistry registry;
    private final ObjectMapper mapper;
    private final ConcurrentHashMap<String, Set<WsContext>> roomSubscribers = new ConcurrentHashMap<>();
    private final ScheduledExecutorService cleanupScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "session-evictor");
        t.setDaemon(true);
        return t;
    });
    private final Javalin app;

    public StochastikServer(SessionRegistry registry) {
        this.registry = registry;
        this.mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        this.app = Javalin.create(config -> {
            config.jsonMapper(new JavalinJackson(mapper, false));
            config.staticFiles.add(staticFiles -> {
                staticFiles.hostedPath = "/";
                staticFiles.directory = "/public";
                staticFiles.location = Location.CLASSPATH;
            });
        });

        registerRoutes();
        registerWebSockets();
    }

    private void registerRoutes() {
        app.post("/api/sessions", ctx -> {
            CreateSessionRequest req = ctx.body().isBlank()
                    ? new CreateSessionRequest(null, null, null, null, null)
                    : ctx.bodyAsClass(CreateSessionRequest.class);

            ClassroomSession session = registry.createSession(req.toSpec(), req.seed());
            ctx.status(201).json(Map.of(
                    "code", session.code(),
                    "snapshot", session.snapshot()
            ));
        });

        app.get("/api/sessions/{code}", ctx -> {
            String code = ctx.pathParam("code");
            registry.findActiveSession(code)
                    .ifPresentOrElse(
                            session -> ctx.json(session.snapshot()),
                            () -> ctx.status(404).json(Map.of("error", "Session not found or expired"))
                    );
        });

        app.get("/api/sessions/{code}/export.csv", ctx -> {
            String code = ctx.pathParam("code").trim().toUpperCase();
            registry.findActiveSession(code)
                    .ifPresentOrElse(
                            session -> {
                                ctx.contentType("text/csv; charset=utf-8");
                                ctx.header("Content-Disposition",
                                        "attachment; filename=\"stochastik-" + session.code() + ".csv\"");
                                ctx.result(session.exportSummaryCsv());
                            },
                            () -> ctx.status(404).json(Map.of("error", "Session not found or expired"))
                    );
        });

        app.exception(IllegalArgumentException.class, (e, ctx) ->
                ctx.status(400).json(Map.of("error", e.getMessage()))
        );

        app.exception(IllegalStateException.class, (e, ctx) ->
                ctx.status(409).json(Map.of("error", e.getMessage()))
        );
    }

    private void registerWebSockets() {
        app.ws("/ws/sessions/{code}", ws -> {
            ws.onConnect(ctx -> {
                ctx.enableAutomaticPings();
                String code = ctx.pathParam("code").trim().toUpperCase();
                var sessionOpt = registry.findActiveSession(code);
                if (sessionOpt.isEmpty()) {
                    sendJson(ctx, Map.of("type", "error", "message", "Session not found or expired"));
                    ctx.closeSession(4004, "Session not found");
                    return;
                }

                roomSubscribers.computeIfAbsent(code, k -> ConcurrentHashMap.newKeySet()).add(ctx);
                sendJson(ctx, Map.of("type", "snapshot", "data", sessionOpt.get().snapshot()));
            });

            ws.onMessage(ctx -> {
                String code = ctx.pathParam("code").trim().toUpperCase();
                var sessionOpt = registry.findActiveSession(code);
                if (sessionOpt.isEmpty()) {
                    sendJson(ctx, Map.of("type", "error", "message", "Session expired"));
                    ctx.closeSession(4004, "Session expired");
                    return;
                }

                try {
                    ClassroomSession session = sessionOpt.get();
                    TrialPayload payload = mapper.readValue(ctx.message(), TrialPayload.class);
                    TrialInput input = payload.toDomainInput(session.snapshot().experimentId());
                    SessionSnapshot updated = session.submitTrial(input);
                    broadcastSnapshot(code, updated);
                } catch (Exception e) {
                    sendJson(ctx, Map.of("type", "error", "message", e.getMessage() != null ? e.getMessage() : "Invalid trial"));
                }
            });

            ws.onClose(ctx -> {
                String code = ctx.pathParam("code").trim().toUpperCase();
                Set<WsContext> subs = roomSubscribers.get(code);
                if (subs != null) {
                    subs.remove(ctx);
                    if (subs.isEmpty()) {
                        roomSubscribers.remove(code, subs);
                    }
                }
            });
        });
    }

    private void broadcastSnapshot(String code, SessionSnapshot snapshot) {
        Set<WsContext> subs = roomSubscribers.get(code);
        if (subs == null || subs.isEmpty()) {
            return;
        }
        String json;
        try {
            json = mapper.writeValueAsString(Map.of("type", "snapshot", "data", snapshot));
        } catch (Exception e) {
            log.error("Failed to serialize snapshot for room {}", code, e);
            return;
        }
        for (WsContext sub : subs) {
            if (sub.session.isOpen()) {
                sub.send(json);
            }
        }
    }

    private void sendJson(WsContext ctx, Object payload) {
        try {
            if (ctx.session.isOpen()) {
                ctx.send(mapper.writeValueAsString(payload));
            }
        } catch (Exception e) {
            log.debug("Failed to send WS message", e);
        }
    }

    public int start(int port) {
        cleanupScheduler.scheduleAtFixedRate(() -> {
            int evicted = registry.evictExpired();
            if (evicted > 0) {
                log.info("Evicted {} expired classroom session(s)", evicted);
            }
        }, 1, 1, TimeUnit.MINUTES);

        app.start(port);
        return app.port();
    }

    public void stop() {
        cleanupScheduler.shutdownNow();
        app.stop();
    }

    public static void main(String[] args) {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        var registry = new SessionRegistry(Clock.systemUTC(), Duration.ofMinutes(45));
        var server = new StochastikServer(registry);
        server.start(port);
        log.info("Stochastik Live running at http://localhost:{}", port);
    }
}