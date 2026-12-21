package com.huaweicloud.agentarts.sdk.a2a;

import io.vertx.core.Vertx;
import io.vertx.core.http.HttpClient;
import io.vertx.core.http.HttpMethod;
import io.vertx.junit5.VertxExtension;
import io.vertx.junit5.VertxTestContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(VertxExtension.class)
class A2aRuntimeAppTest {

    private static final int TEST_PORT = 19000;

    @Test
    void shouldServeAgentCardOnWellKnownPath(Vertx vertx, VertxTestContext ctx) {
        A2aRuntimeApp app = new A2aRuntimeApp();
        app.setAgentCardHandler(() -> AgentCardBuilder.create()
                .name("test-agent")
                .description("Unit test agent")
                .url("http://localhost:19000/")
                .version("1.0.0")
                .protocolVersion("0.3.0")
                .build());
        app.run(TEST_PORT);

        HttpClient client = vertx.createHttpClient();
        client.request(HttpMethod.GET, TEST_PORT, "localhost", A2aRuntimeApp.AGENT_CARD_PATH)
                .compose(req -> req.send().compose(resp -> {
                    assertEquals(200, resp.statusCode());
                    assertTrue(resp.getHeader("Content-Type").startsWith("application/json"));
                    return resp.body();
                }))
                .onSuccess(body -> ctx.verify(() -> {
                    String json = body.toString();
                    assertTrue(json.contains("\"name\":\"test-agent\""));
                    assertTrue(json.contains("\"protocolVersion\":\"0.3.0\""));
                    app.stop();
                    ctx.completeNow();
                }))
                .onFailure(ctx::failNow);
    }

    @Test
    void shouldReturn503WhenNoHandlerRegistered(Vertx vertx, VertxTestContext ctx) {
        A2aRuntimeApp app = new A2aRuntimeApp();
        app.run(TEST_PORT);

        HttpClient client = vertx.createHttpClient();
        client.request(HttpMethod.GET, TEST_PORT, "localhost", A2aRuntimeApp.AGENT_CARD_PATH)
                .compose(req -> req.send().compose(resp -> {
                    assertEquals(503, resp.statusCode());
                    return resp.body();
                }))
                .onSuccess(body -> ctx.verify(() -> {
                    assertTrue(body.toString().contains("AgentCardUnavailable"));
                    app.stop();
                    ctx.completeNow();
                }))
                .onFailure(ctx::failNow);
    }
}