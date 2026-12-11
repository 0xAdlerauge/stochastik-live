package stochastik.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import stochastik.domain.session.SessionRegistry;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class StochastikServerIntegrationTest {

    private StochastikServer server;
    private int port;
    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper mapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        var registry = new SessionRegistry(Clock.systemUTC(), Duration.ofMinutes(15));
        server = new StochastikServer(registry);
        port = server.start(0); // Random free port
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop();
        }
    }

    @Test
    void fullClassroomFlowOverHttpWebSocketAndCsvExport() throws Exception {
        // 1. Instructor creates a Monty Hall session via HTTP POST
        var createReq = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/sessions"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"experimentId\":\"monty-hall\",\"seed\":42}"))
                .build();

        HttpResponse<String> createRes = http.send(createReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(201, createRes.statusCode());

        JsonNode createdJson = mapper.readTree(createRes.body());
        String code = createdJson.get("code").asText();
        assertEquals(6, code.length());

        // 2. Student connects via WebSocket
        BlockingQueue<String> messages = new LinkedBlockingQueue<>();
        WebSocket ws = http.newWebSocketBuilder()
                .buildAsync(URI.create("ws://localhost:" + port + "/ws/sessions/" + code), new WebSocket.Listener() {
                    private final StringBuilder buffer = new StringBuilder();

                    @Override
                    public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                        buffer.append(data);
                        if (last) {
                            messages.add(buffer.toString());
                            buffer.setLength(0);
                        }
                        webSocket.request(1);
                        return CompletableFuture.completedFuture(null);
                    }
                }).join();

        // Initial snapshot upon connecting
        String initialMsg = messages.poll(3, TimeUnit.SECONDS);
        assertNotNull(initialMsg);
        assertEquals(0, mapper.readTree(initialMsg).get("data").get("metrics").get("totalTrials").asInt());

        // 3. Student submits 10 SWITCH rounds over WebSocket
        ws.sendText("{\"strategy\":\"SWITCH\",\"rounds\":10}", true).join();

        String updatedMsg = messages.poll(3, TimeUnit.SECONDS);
        assertNotNull(updatedMsg);
        JsonNode updatedMetrics = mapper.readTree(updatedMsg).get("data").get("metrics");
        assertEquals(10, updatedMetrics.get("totalTrials").asInt());
        assertEquals(10, updatedMetrics.get("switchTrials").asInt());

        // 4. Instructor downloads CSV summary
        var csvReq = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/sessions/" + code + "/export.csv"))
                .GET()
                .build();

        HttpResponse<String> csvRes = http.send(csvReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, csvRes.statusCode());
        assertTrue(csvRes.body().contains("monty-hall,SWITCH,10,"));

        ws.sendClose(WebSocket.NORMAL_CLOSURE, "done").join();
    }

    @Test
    void returns404ForUnknownSessionCode() throws Exception {
        var req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/sessions/ZZZZZZ"))
                .GET()
                .build();

        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(404, res.statusCode());
    }
}