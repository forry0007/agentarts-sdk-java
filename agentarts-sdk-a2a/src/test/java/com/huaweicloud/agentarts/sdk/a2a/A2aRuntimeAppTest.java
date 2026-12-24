package com.huaweicloud.agentarts.sdk.a2a;

import com.huaweicloud.agentarts.sdk.core.Constants;
import com.huaweicloud.agentarts.sdk.runtime.context.RequestContext;
import io.vertx.core.Vertx;
import io.vertx.core.http.HttpClient;
import io.vertx.core.http.HttpMethod;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link A2aRuntimeApp}.
 */
class A2aRuntimeAppTest {

    private Vertx vertx;
    private A2aRuntimeApp app;
    private int port;

    @BeforeEach
    void setUp() {
        vertx = Vertx.vertx();
        app = new A2aRuntimeApp(vertx);
        app.run(0, "127.0.0.1");
        port = app.getPort();
    }

    @AfterEach
    void tearDown() {
        if (app != null) {
            app.stop();
        }
        vertx.close();
    }

    private record HttpResult(int statusCode, String contentType, String sessionHeader, String body) {
    }

    private HttpResult request(HttpMethod method, String path, String sessionId) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<HttpResult> result = new AtomicReference<>();
        AtomicReference<Throwable> error = new AtomicReference<>();
        HttpClient client = vertx.createHttpClient();
        client.request(method, port, "127.0.0.1", path)
                .compose(req -> {
                    if (sessionId != null) {
                        req.putHeader(Constants.SESSION_HEADER, sessionId);
                    }
                    return req.send().compose(resp -> resp.body().map(body ->
                            new HttpResult(resp.statusCode(), resp.getHeader("Content-Type"),
                                    resp.getHeader(Constants.SESSION_HEADER), body.toString())));
                })
                .onComplete(ar -> {
                    if (ar.succeeded()) {
                        result.set(ar.result());
                    } else {
                        error.set(ar.cause());
                    }
                    client.close();
                    latch.countDown();
                });
        assertTrue(latch.await(10, TimeUnit.SECONDS), "HTTP request timed out");
        if (error.get() != null) {
            throw new AssertionError(error.get());
        }
        return result.get();
    }

    private HttpResult get(String path) throws Exception {
        return request(HttpMethod.GET, path, null);
    }

    @Test
    @DisplayName("constants expose the default A2A port and discovery path")
    void exposesConstants() {
        assertEquals(9000, A2aRuntimeApp.DEFAULT_A2A_PORT);
        assertEquals("/.well-known/agent-card.json", A2aRuntimeApp.AGENT_CARD_PATH);
        assertEquals(0, new A2aRuntimeApp(vertx).getPort());
    }

    @Test
    @DisplayName("run validates port range and host")
    void runValidatesPortAndHost() {
        A2aRuntimeApp fresh = new A2aRuntimeApp(vertx);
        assertThrows(IllegalArgumentException.class, () -> fresh.run(-1, "127.0.0.1"));
        assertThrows(IllegalArgumentException.class, () -> fresh.run(65_536, "127.0.0.1"));
        assertThrows(IllegalArgumentException.class, () -> fresh.run(0, " "));
        assertThrows(IllegalArgumentException.class, () -> fresh.run(0, null));
        assertEquals(0, fresh.getPort());
        fresh.stop();
    }

    @Test
    @DisplayName("run rejects duplicate start and start after stop")
    void runRejectsInvalidLifecycleTransitions() {
        assertThrows(IllegalStateException.class, () -> app.run(0, "127.0.0.1"));
        app.stop();
        assertThrows(IllegalStateException.class, () -> app.run(0, "127.0.0.1"));
        assertThrows(IllegalStateException.class,
                () -> app.registerManagedResource(() -> { }));
    }

    @Test
    @DisplayName("getPort returns the actual bound port for ephemeral port 0")
    void getPortReturnsActualPort() {
        assertNotEquals(0, port);
        assertTrue(port > 0 && port <= 65_535);
    }

    @Test
    @DisplayName("default constructor creates and owns its Vert.x instance")
    void defaultConstructorOwnsVertx() {
        A2aRuntimeApp owned = new A2aRuntimeApp();
        owned.run(0, "127.0.0.1");
        assertTrue(owned.getPort() > 0);
        owned.stop();
        assertEquals(0, owned.getPort());
    }

    @Test
    @DisplayName("managed resources close exactly once in reverse registration order")
    void managedResourcesCloseOnceInReverseOrder() {
        List<String> closed = new ArrayList<>();
        AutoCloseable first = app.registerManagedResource(() -> closed.add("first"));
        assertNotNull(first);
        app.registerManagedResource(() -> closed.add("second"));

        app.stop();
        app.stop();

        assertEquals(List.of("second", "first"), closed);
    }

    @Test
    @DisplayName("registerManagedResource rejects null")
    void registerManagedResourceRejectsNull() {
        assertThrows(NullPointerException.class, () -> app.registerManagedResource(null));
    }

    @Test
    @DisplayName("a failing managed resource does not skip remaining cleanup")
    void managedResourceFailureDoesNotSkipCleanup() {
        List<String> closed = new ArrayList<>();
        app.registerManagedResource(() -> closed.add("first"));
        app.registerManagedResource(() -> {
            closed.add("failing");
            throw new Exception("expected test failure");
        });
        app.registerManagedResource(() -> closed.add("last"));

        IllegalStateException failure = assertThrows(IllegalStateException.class, app::stop);

        assertTrue(failure.getMessage().contains("managed runtime resource"));
        assertEquals(List.of("last", "failing", "first"), closed);
    }

    @Test
    @DisplayName("runUntilShutdown cleans up managed resources when interrupted")
    void runUntilShutdownCleansUpOnInterrupt() throws Exception {
        app.stop();
        app = new A2aRuntimeApp(vertx);
        AtomicReference<Boolean> closed = new AtomicReference<>(false);
        app.registerManagedResource(() -> closed.set(true));
        A2aRuntimeApp blockingApp = app;
        Thread serverThread = new Thread(
                () -> blockingApp.runUntilShutdown(0, "127.0.0.1"),
                "a2a-runtime-blocking-test");

        serverThread.start();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (blockingApp.getPort() == 0 && System.nanoTime() < deadline) {
            Thread.onSpinWait();
        }
        assertNotEquals(0, blockingApp.getPort());
        serverThread.interrupt();
        serverThread.join(TimeUnit.SECONDS.toMillis(5));

        assertFalse(serverThread.isAlive());
        assertEquals(Boolean.TRUE, closed.get());
        assertThrows(IllegalStateException.class,
                () -> blockingApp.run(0, "127.0.0.1"));
    }

    @Test
    @DisplayName("GET /.well-known/agent-card.json returns the supplier card as JSON")
    void serveAgentCardFromSupplier() throws Exception {
        app.setAgentCardHandler(() -> AgentCardBuilder.create()
                .name("test-agent")
                .description("Unit test agent")
                .url("http://localhost:19000/")
                .version("1.0.0")
                .protocolVersion("0.3.0")
                .build());

        HttpResult response = get(A2aRuntimeApp.AGENT_CARD_PATH);

        assertEquals(200, response.statusCode());
        assertTrue(response.contentType().startsWith("application/json"));
        assertEquals("", response.sessionHeader());
        assertTrue(response.body().contains("\"name\":\"test-agent\""));
        assertTrue(response.body().contains("\"protocolVersion\":\"0.3.0\""));
    }

    @Test
    @DisplayName("GET /.well-known/agent-card.json returns 503 when no handler is registered")
    void return503WhenNoHandlerRegistered() throws Exception {
        HttpResult response = get(A2aRuntimeApp.AGENT_CARD_PATH);

        assertEquals(503, response.statusCode());
        assertTrue(response.contentType().startsWith("application/json"));
        assertTrue(response.body().contains("AgentCardUnavailable"));
    }

    @Test
    @DisplayName("context-aware handler takes priority and receives the session header")
    void contextHandlerTakesPriorityAndEchoesSession() throws Exception {
        AtomicReference<String> observedSession = new AtomicReference<>();
        app.setAgentCardHandler(() -> Map.of("name", "supplier-card"));
        app.setAgentCardHandler((RequestContext ctx) -> {
            observedSession.set(ctx.getSessionId());
            return Map.of("name", "context-card", "session", ctx.getSessionId());
        });

        HttpResult response = request(HttpMethod.GET, A2aRuntimeApp.AGENT_CARD_PATH, "session-123");

        assertEquals(200, response.statusCode());
        assertEquals("session-123", response.sessionHeader());
        assertEquals("session-123", observedSession.get());
        assertTrue(response.body().contains("\"name\":\"context-card\""));
        assertFalse(response.body().contains("supplier-card"));
    }

    @Test
    @DisplayName("a throwing agent card handler returns 500 with the error type")
    void handlerExceptionReturns500() throws Exception {
        app.setAgentCardHandler(() -> {
            throw new IllegalStateException("handler boom");
        });

        HttpResult response = get(A2aRuntimeApp.AGENT_CARD_PATH);

        assertEquals(500, response.statusCode());
        assertTrue(response.contentType().startsWith("application/json"));
        assertTrue(response.body().contains("IllegalStateException"));
        assertTrue(response.body().contains("handler boom"));
    }

    @Test
    @DisplayName("a card that cannot be serialized returns 500 SerializationError")
    void serializationFailureReturns500() throws Exception {
        app.setAgentCardHandler(UnserializableCard::new);

        HttpResult response = get(A2aRuntimeApp.AGENT_CARD_PATH);

        assertEquals(500, response.statusCode());
        assertTrue(response.body().contains("SerializationError"));
    }

    @Test
    @DisplayName("unknown paths return 404")
    void unknownPathReturns404() throws Exception {
        assertEquals(404, get("/does-not-exist").statusCode());
    }

    @Test
    @DisplayName("non-GET methods on the discovery path are rejected with 405")
    void postOnDiscoveryPathReturns405() throws Exception {
        assertEquals(405, request(HttpMethod.POST, A2aRuntimeApp.AGENT_CARD_PATH, null).statusCode());
    }

    @Test
    @DisplayName("a handler returning null is treated as unavailable")
    void nullCardReturns503() throws Exception {
        app.setAgentCardHandler(() -> null);

        HttpResult response = get(A2aRuntimeApp.AGENT_CARD_PATH);

        assertEquals(503, response.statusCode());
        assertTrue(response.body().contains("AgentCardUnavailable"));
    }

    @Test
    @DisplayName("replacing the handler uses the latest registration")
    void replacingHandlerUsesLatest() throws Exception {
        app.setAgentCardHandler(() -> Map.of("name", "first"));
        app.setAgentCardHandler(() -> Map.of("name", "second"));

        HttpResult response = get(A2aRuntimeApp.AGENT_CARD_PATH);

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"name\":\"second\""));
        assertFalse(response.body().contains("first"));
    }

    /** POJO whose getter always fails during Jackson serialization. */
    public static class UnserializableCard {
        @SuppressWarnings("unused")
        public String getBroken() {
            throw new IllegalStateException("cannot serialize");
        }
    }
}
