package com.huaweicloud.agentarts.examples;

import com.huaweicloud.agentarts.sdk.a2a.A2aAdapter;
import com.huaweicloud.agentarts.sdk.a2a.model.AgentCard;
import com.huaweicloud.agentarts.sdk.a2a.model.AgentCardBuilder;
import com.huaweicloud.agentarts.sdk.a2a.model.Artifact;
import com.huaweicloud.agentarts.sdk.a2a.model.Part;
import com.huaweicloud.agentarts.sdk.core.PingStatus;
import com.huaweicloud.agentarts.sdk.runtime.AgentArtsRuntimeApp;
import com.huaweicloud.agentarts.sdk.runtime.context.RequestContext;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.Map;
import java.util.Objects;

/**
 * Basic Runtime example: a standalone AgentArts agent using Vert.x HTTP server.
 *
 * <p>Demonstrates:</p>
 * <ul>
 *   <li>Registering an entrypoint handler (sync JSON + SSE streaming)</li>
 *   <li>Registering a ping handler</li>
 *   <li>Accessing RequestContext (sessionId, userId, requestId)</li>
 *   <li>Starting the server on port 8080</li>
 * </ul>
 *
 * <h2>Run:</h2>
 * <pre>
 * mvn compile exec:java -pl agentarts-sdk-examples \
 *   -Dexec.mainClass="com.huaweicloud.agentarts.examples.BasicRuntimeExample"
 * </pre>
 *
 * <h2>Test:</h2>
 * <pre>
 * # Health check
 * curl http://localhost:8080/ping
 * # → {"status":"Healthy","time_of_last_update":...}
 *
 * # Sync invocation
 * curl -X POST http://localhost:8080/invocations \
 *   -H "Content-Type: application/json" \
 *   -d '{"message":"Hello!"}'
 * # → {"reply":"Echo: Hello!","sessionId":"...","requestId":"..."}
 *
 * # Streaming invocation
 * curl -X POST http://localhost:8080/invocations \
 *   -H "Content-Type: application/json" \
 *   -d '{"stream":true,"message":"Hello!"}'
 * # → SSE stream: data: {"chunk":0,"text":"Hello!"}\n\n ...
 * </pre>
 */
public class BasicRuntimeExample {

    public static final String AGENT_NAME = "my-a2a-agent";
    public static final String AGENT_URL = "http://localhost:9000/";

    public static void main(String[] args) {
        AgentArtsRuntimeApp app = new AgentArtsRuntimeApp();
        A2aAdapter adapter = createAdapter();
        app.setA2aAdapter(adapter);

        // Register entrypoint: handles both sync and streaming modes
        app.setEntrypoint((Map<String, Object> payload, RequestContext ctx) -> {
            String message = (String) payload.getOrDefault("message", "");
            boolean stream = Boolean.TRUE.equals(payload.get("stream"));

            if (stream) {
                // SSE streaming: emit chunks with delay
                return Flux.interval(Duration.ofMillis(200))
                        .take(5)
                        .map(i -> Map.of(
                                "chunk", i,
                                "text", message + " (chunk " + i + ")",
                                "sessionId", ctx.getSessionId() != null ? ctx.getSessionId() : ""
                        ));
            } else {
                // Sync JSON response
                return Map.of(
                        "reply", "Echo: " + message,
                        "sessionId", ctx.getSessionId() != null ? ctx.getSessionId() : "",
                        "requestId", ctx.getRequestId()
                );
            }
        });

        // Register ping handler
        app.setPingHandler(() -> PingStatus.HEALTHY);

        // Start the server
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        System.out.println("Starting BasicRuntimeExample on port " + port + "...");
        System.out.println("  Health check:  GET  http://localhost:" + port + "/ping");
        System.out.println("  Invocation:    POST http://localhost:" + port + "/invocations");
        app.runUntilShutdown(port);
    }

    private static A2aAdapter createAdapter() {
        return A2aAdapter.builder()
                .agentCard(createAgentCard())
                .authenticate(headers -> {
                    String apiKey = headers.get("X-API-Key");
                    if (apiKey == null || !apiKey.equals("secret")) {
                        return "anonymous";
                    }
                    return "user-" + apiKey.hashCode();
                })
                .execute((message, ctx, publish) -> {
                    String input = message.getParts().stream()
                            .map(Part::getText)
                            .filter(Objects::nonNull)
                            .reduce("", (a, b) -> a + b);
                    String reply = "Echo! " + input;
                    Artifact artifact = new Artifact();
                    artifact.getParts().add(Part.text(reply));
                    publish.accept(artifact);
                })
                .path("/a2a")
                .maxTasks(1000)
                .buildAdapter();
    }


    private static AgentCard createAgentCard() {
        return AgentCardBuilder.create()
                .name(AGENT_NAME)
                .description("Java A2A agent on Huawei Cloud AgentArts")
                .url(AGENT_URL)
                .version("1.0.0")
                .protocolVersion("0.3.0")
                .capabilities(true, false)
                .defaultInputModes("text", "text/plain", "application/json")
                .defaultOutputModes("text", "text/plain", "application/json")
                .addSkill("chat", "Chat", "General conversation")
                .provider("Huawei Cloud", "https://www.huaweicloud.com")
                .build();
    }

}
