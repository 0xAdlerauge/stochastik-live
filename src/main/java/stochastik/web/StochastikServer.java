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

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Enumeration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class StochastikServer {

    private static final Logger log = LoggerFactory.getLogger(StochastikServer.class);

    private final SessionRegistry registry;
    private final ObjectMapper mapper;
    private final ConcurrentHashMap<String, Set<WsContext>> roomSubscribers = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String> hostTokens = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Boolean> lockedRooms = new ConcurrentHashMap<>();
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
        app.get("/api/network-info", ctx -> {
            String lanIp = detectLanIpAddress();
            int currentPort = app.port();
            String lanUrl = (lanIp != null) ? "http://" + lanIp + ":" + currentPort : null;
            ctx.json(Map.of(
                    "lanUrl", lanUrl != null ? lanUrl : "",
                    "port", currentPort
            ));
        });

        app.post("/api/sessions", ctx -> {
            CreateSessionRequest req = ctx.body().isBlank()
                    ? new CreateSessionRequest(null, null, null, null, null)
                    : ctx.bodyAsClass(CreateSessionRequest.class);

            ClassroomSession session = registry.createSession(req.toSpec(), req.seed());
            String hostToken = UUID.randomUUID().toString();
            hostTokens.put(session.code(), hostToken);
            lockedRooms.put(session.code(), false);

            ctx.status(201).json(Map.of(
                    "code", session.code(),
                    "hostToken", hostToken,
                    "locked", false,
                    "snapshot", session.snapshot()
            ));
        });

        app.get("/api/sessions/{code}", ctx -> {
            String code = ctx.pathParam("code").trim().toUpperCase();
            registry.findActiveSession(code)
                    .ifPresentOrElse(
                            session -> ctx.json(Map.of(
                                    "locked", lockedRooms.getOrDefault(code, false),
                                    "snapshot", session.snapshot()
                            )),
                            () -> ctx.status(404).json(Map.of("error", "Session not found or expired"))
                    );
        });

        app.post("/api/sessions/{code}/toggle-lock", ctx -> {
            String code = ctx.pathParam("code").trim().toUpperCase();
            String providedToken = ctx.header("X-Host-Token");
            String expectedToken = hostTokens.get(code);

            if (expectedToken == null || !expectedToken.equals(providedToken)) {
                ctx.status(403).json(Map.of("error", "Host privileges required"));
                return;
            }

            var sessionOpt = registry.findActiveSession(code);
            if (sessionOpt.isEmpty()) {
                ctx.status(404).json(Map.of("error", "Session not found or expired"));
                return;
            }

            boolean newState = !lockedRooms.getOrDefault(code, false);
            lockedRooms.put(code, newState);
            broadcastRoomState(code, sessionOpt.get().snapshot());
            ctx.json(Map.of("locked", newState));
        });

        app.get("/api/sessions/{code}/export.csv", ctx -> {
            String code = ctx.pathParam("code").trim().toUpperCase();
            registry.findActiveSession(code)
                    .ifPresentOrElse(
                            session -> {
                                // UTF-8 BOM + "sep=," hint so European Excel splits columns cleanly
                                String excelFriendlyCsv = "\uFEFFsep=,\n" + session.exportSummaryCsv();
                                ctx.contentType("text/csv; charset=utf-8");
                                ctx.header("Content-Disposition",
                                        "attachment; filename=\"stochastik-" + session.code() + ".csv\"");
                                ctx.result(excelFriendlyCsv.getBytes(StandardCharsets.UTF_8));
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
                sendJson(ctx, Map.of(
                        "type", "snapshot",
                        "locked", lockedRooms.getOrDefault(code, false),
                        "data", sessionOpt.get().snapshot()
                ));
            });

            ws.onMessage(ctx -> {
                String code = ctx.pathParam("code").trim().toUpperCase();
                var sessionOpt = registry.findActiveSession(code);
                if (sessionOpt.isEmpty()) {
                    sendJson(ctx, Map.of("type", "error", "message", "Session expired"));
                    ctx.closeSession(4004, "Session expired");
                    return;
                }

                if (lockedRooms.getOrDefault(code, false)) {
                    sendJson(ctx, Map.of("type", "error", "message", "Submissions are currently paused by the instructor"));
                    return;
                }

                try {
                    ClassroomSession session = sessionOpt.get();
                    TrialPayload payload = mapper.readValue(ctx.message(), TrialPayload.class);
                    TrialInput input = payload.toDomainInput(session.snapshot().experimentId());
                    SessionSnapshot updated = session.submitTrial(input);
                    broadcastRoomState(code, updated);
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

    private void broadcastRoomState(String code, SessionSnapshot snapshot) {
        Set<WsContext> subs = roomSubscribers.get(code);
        if (subs == null || subs.isEmpty()) {
            return;
        }
        String json;
        try {
            json = mapper.writeValueAsString(Map.of(
                    "type", "snapshot",
                    "locked", lockedRooms.getOrDefault(code, false),
                    "data", snapshot
            ));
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

    private static String detectLanIpAddress() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface iface = interfaces.nextElement();
                if (iface.isLoopback() || !iface.isUp() || iface.isVirtual()) {
                    continue;
                }
                Enumeration<InetAddress> addresses = iface.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress addr = addresses.nextElement();
                    if (addr instanceof Inet4Address ipv4 && ipv4.isSiteLocalAddress()) {
                        return ipv4.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return null;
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
        String lanIp = detectLanIpAddress();
        log.info("Stochastik Live local: http://localhost:{}", port);
        if (lanIp != null) {
            log.info("Stochastik Live LAN (for mobile QR): http://{}:{}", lanIp, port);
        }
    }
}