package com.huaweicloud.agentarts.sdk.a2a;

import com.huaweicloud.agentarts.sdk.a2a.model.AgentCard;
import com.huaweicloud.agentarts.sdk.a2a.model.AgentCardBuilder;
import com.huaweicloud.agentarts.sdk.a2a.model.Artifact;
import com.huaweicloud.agentarts.sdk.a2a.model.Message;
import com.huaweicloud.agentarts.sdk.a2a.model.Part;
import io.vertx.core.Vertx;
import io.vertx.core.http.HttpClient;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.http.HttpServer;
import io.vertx.ext.web.Router;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** End-to-end HTTP tests for {@link A2aAdapter} mounted on a Vert.x Router. */
class A2aAdapterTest {

    private Vertx vertx;
    private HttpServer server;
    private int port;

    private record HttpResult(int statusCode, String contentType, String body) {
    }

    @BeforeEach
    void setUp() {
        vertx = Vertx.vertx();
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.close().toCompletionStage().toCompletableFuture().join();
        }
        vertx.close().toCompletionStage().toCompletableFuture().join();
    }

    private static AgentCard card() {
        return AgentCardBuilder.create()
                .name("test-agent")
                .description("desc")
                .url("http://localhost/a2a")
                .version("1.0")
                .protocolVersion("0.3.0")
                .build();
    }

    private void mount(A2aAdapter adapter) {
        Router router = Router.router(vertx);
        adapter.mount(router);
        server = vertx.createHttpServer().requestHandler(router)
                .listen(0, "127.0.0.1")
                .toCompletionStage().toCompletableFuture().join();
        port = server.actualPort();
    }

    private HttpResult send(HttpMethod method, String path, String body) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<HttpResult> result = new AtomicReference<>();
        AtomicReference<Throwable> error = new AtomicReference<>();
        HttpClient client = vertx.createHttpClient();
        client.request(method, port, "127.0.0.1", path)
                .compose(req -> {
                    if (body != null) {
                        req.putHeader("Content-Type", "application/json");
                        return req.send(body).compose(resp -> resp.body()
                                .map(buf -> new HttpResult(resp.statusCode(),
                                        resp.getHeader("Content-Type"), buf.toString())));
                    }
                    return req.send().compose(resp -> resp.body()
                            .map(buf -> new HttpResult(resp.statusCode(),
                                    resp.getHeader("Content-Type"), buf.toString())));
                })
                .onComplete(ar -> {
                    if (ar.succeeded()) result.set(ar.result());
                    else error.set(ar.cause());
                    client.close();
                    latch.countDown();
                });
        assertTrue(latch.await(10, TimeUnit.SECONDS), "HTTP request timed out");
        if (error.get() != null) throw new AssertionError(error.get());
        return result.get();
    }

    private static String rpc(String method, Object id, String paramsJson) {
        return "{\"jsonrpc\":\"2.0\",\"id\":" + id + ",\"method\":\"" + method + "\""
                + (paramsJson == null ? "" : ",\"params\":" + paramsJson) + "}";
    }

    @Test
    @DisplayName("builder validates required agentCard and executeHandler")
    void builderValidation() {
        assertThrows(IllegalArgumentException.class, () -> A2aAdapter.builder()
                .execute((msg, ctx, publish) -> { }).buildAdapter());
        assertThrows(IllegalArgumentException.class, () -> A2aAdapter.builder()
                .agentCard(card()).buildAdapter());
        assertNotNull(A2aAdapter.builder().agentCard(card())
                .execute((msg, ctx, publish) -> { }).buildAdapter());
    }

    @Test
    @DisplayName("GET /.well-known/agent-card.json returns the configured card")
    void agentCardDiscovery() throws Exception {
        mount(A2aAdapter.builder().agentCard(card())
                .execute((msg, ctx, publish) -> { }).buildAdapter());

        HttpResult res = send(HttpMethod.GET, "/.well-known/agent-card.json", null);

        assertEquals(200, res.statusCode());
        assertTrue(res.contentType().startsWith("application/json"));
        assertTrue(res.body().contains("\"name\":\"test-agent\""));
        assertTrue(res.body().contains("\"protocolVersion\":\"0.3.0\""));
    }

    @Test
    @DisplayName("message/send executes handler and returns COMPLETED with artifacts")
    void messageSendSuccess() throws Exception {
        A2aAdapter adapter = A2aAdapter.builder().agentCard(card())
                .execute((msg, ctx, publish) -> {
                    assertEquals("user", msg.getRole());
                    assertEquals("hello", msg.getParts().get(0).getText());
                    assertNotNull(ctx.taskId());
                    assertNotNull(ctx.contextId());
                    Artifact artifact = new Artifact();
                    artifact.setName("result");
                    artifact.setParts(java.util.List.of(Part.text("echo:hello")));
                    publish.accept(artifact);
                }).buildAdapter();
        mount(adapter);

        String params = "{\"message\":{\"role\":\"user\",\"parts\":[{\"kind\":\"text\",\"text\":\"hello\"}]}}";
        HttpResult res = send(HttpMethod.POST, "/a2a", rpc("message/send", 1, params));

        assertEquals(200, res.statusCode());
        assertTrue(res.body().contains("\"kind\":\"task\""));
        assertTrue(res.body().contains("\"state\":\"completed\""));
        assertTrue(res.body().contains("echo:hello"));
        assertTrue(res.body().contains("\"contextId\""));
    }

    @Test
    @DisplayName("message/send returns FAILED status when execute handler throws")
    void messageSendFailure() throws Exception {
        mount(A2aAdapter.builder().agentCard(card())
                .execute((msg, ctx, publish) -> {
                    throw new IllegalStateException("handler exploded");
                }).buildAdapter());

        String params = "{\"message\":{\"role\":\"user\",\"parts\":[{\"kind\":\"text\",\"text\":\"hi\"}]}}";
        HttpResult res = send(HttpMethod.POST, "/a2a", rpc("message/send", 2, params));

        assertEquals(200, res.statusCode());
        assertTrue(res.body().contains("\"kind\":\"task\""));
        assertTrue(res.body().contains("\"state\":\"failed\""));
    }

    @Test
    @DisplayName("message/stream emits SSE events for submitted, working, artifact and completed")
    void messageStreamSse() throws Exception {
        mount(A2aAdapter.builder().agentCard(card())
                .execute((msg, ctx, publish) -> {
                    Artifact artifact = new Artifact();
                    artifact.setParts(java.util.List.of(Part.text("chunk")));
                    publish.accept(artifact);
                }).buildAdapter());

        String params = "{\"message\":{\"role\":\"user\",\"parts\":[{\"kind\":\"text\",\"text\":\"hi\"}]}}";
        HttpResult res = send(HttpMethod.POST, "/a2a", rpc("message/stream", 3, params));

        assertEquals(200, res.statusCode());
        assertTrue(res.contentType().startsWith("text/event-stream"));
        assertTrue(res.body().contains("\"state\":\"TASK_STATE_SUBMITTED\""));
        assertTrue(res.body().contains("\"kind\":\"status-update\""));
        assertTrue(res.body().contains("\"state\":\"TASK_STATE_WORKING\""));
        assertTrue(res.body().contains("\"kind\":\"artifact-update\""));
        assertTrue(res.body().contains("chunk"));
        assertTrue(res.body().contains("\"state\":\"TASK_STATE_COMPLETED\""));
    }

    @Test
    @DisplayName("tasks/get retrieves a previously submitted task")
    void tasksGet() throws Exception {
        mount(A2aAdapter.builder().agentCard(card())
                .execute((msg, ctx, publish) -> { }).buildAdapter());

        String sendParams = "{\"message\":{\"role\":\"user\",\"parts\":[{\"kind\":\"text\",\"text\":\"hi\"}]}}";
        String sendBody = send(HttpMethod.POST, "/a2a", rpc("message/send", 4, sendParams)).body();
        String taskId = extractId(sendBody);
        assertNotNull(taskId);

        HttpResult res = send(HttpMethod.POST, "/a2a", rpc("tasks/get", 5, "{\"id\":\"" + taskId + "\"}"));
        assertEquals(200, res.statusCode());
        assertTrue(res.body().contains("\"id\":\"" + taskId + "\""));
        assertTrue(res.body().contains("\"state\":\"TASK_STATE_COMPLETED\""));
    }

    @Test
    @DisplayName("tasks/cancel cancels a task and rejects terminal tasks")
    void tasksCancel() throws Exception {
        mount(A2aAdapter.builder().agentCard(card())
                .execute((msg, ctx, publish) -> { }).buildAdapter());

        String sendParams = "{\"message\":{\"role\":\"user\",\"parts\":[{\"kind\":\"text\",\"text\":\"hi\"}]}}";
        String taskId = extractId(send(HttpMethod.POST, "/a2a", rpc("message/send", 6, sendParams)).body());

        HttpResult cancelCompleted = send(HttpMethod.POST, "/a2a",
                rpc("tasks/cancel", 7, "{\"id\":\"" + taskId + "\"}"));
        assertEquals(200, cancelCompleted.statusCode());
        assertTrue(cancelCompleted.body().contains("already in terminal state"));
    }

    @Test
    @DisplayName("JSON-RPC error cases: parse error, method not found, invalid params")
    void jsonRpcErrors() throws Exception {
        mount(A2aAdapter.builder().agentCard(card())
                .execute((msg, ctx, publish) -> { }).buildAdapter());

        assertTrue(send(HttpMethod.POST, "/a2a", "").body().contains("-32700"));
        assertTrue(send(HttpMethod.POST, "/a2a", "not-json").body().contains("-32700"));
        assertTrue(send(HttpMethod.POST, "/a2a", rpc("unknown/method", 9, null)).body().contains("-32601"));
        assertTrue(send(HttpMethod.POST, "/a2a", rpc("message/send", 10, null)).body().contains("-32602"));
        assertTrue(send(HttpMethod.POST, "/a2a", rpc("tasks/get", 11, "{}")).body().contains("taskId is required"));
        assertTrue(send(HttpMethod.POST, "/a2a", rpc("tasks/get", 12, "{\"id\":\"missing\"}"))
                .body().contains("Task not found"));
    }

    @Test
    @DisplayName("authentication handler rejecting with null returns error")
    void authenticationRejected() throws Exception {
        mount(A2aAdapter.builder().agentCard(card())
                .authenticate(headers -> null)
                .execute((msg, ctx, publish) -> { }).buildAdapter());

        HttpResult unauthorized = send(HttpMethod.POST, "/a2a", rpc("tasks/get", 13, "{}"));
        assertTrue(unauthorized.body().contains("Authentication required"));
    }

    @Test
    @DisplayName("authentication handler throwing exception returns error")
    void authenticationThrowing() throws Exception {
        mount(A2aAdapter.builder().agentCard(card())
                .authenticate(headers -> {
                    throw new RuntimeException("bad token");
                })
                .execute((msg, ctx, publish) -> { }).buildAdapter());

        HttpResult failed = send(HttpMethod.POST, "/a2a", rpc("tasks/get", 14, "{}"));
        assertTrue(failed.body().contains("Authentication failed"));
    }

    @Test
    @DisplayName("authentication handler accepting request proceeds to execution")
    void authenticationAccepted() throws Exception {
        java.util.concurrent.atomic.AtomicBoolean executed = new java.util.concurrent.atomic.AtomicBoolean(false);
        mount(A2aAdapter.builder().agentCard(card())
                .authenticate(headers -> "user-1")
                .execute((msg, ctx, publish) -> executed.set(true)).buildAdapter());

        String params = "{\"message\":{\"role\":\"user\",\"parts\":[{\"kind\":\"text\",\"text\":\"hi\"}]}}";
        HttpResult res = send(HttpMethod.POST, "/a2a", rpc("message/send", 15, params));
        assertTrue(res.body().contains("\"state\":\"completed\""));
        assertTrue(executed.get());
    }

    private static String extractId(String json) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"id\":\"([a-f0-9]{32})\"").matcher(json);
        return m.find() ? m.group(1) : null;
    }
}
