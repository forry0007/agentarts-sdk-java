package com.huaweicloud.agentarts.sdk.a2a;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.huaweicloud.agentarts.sdk.core.Constants;
import com.huaweicloud.agentarts.sdk.core.util.JsonUtils;
import com.huaweicloud.agentarts.sdk.runtime.context.RequestContext;
import io.vertx.core.Vertx;
import io.vertx.core.http.HttpServer;
import io.vertx.core.http.HttpServerOptions;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.RoutingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * AgentArts A2A Runtime Application — Vert.x-based HTTP server.
 *
 * <p>Exposes the A2A agent card discovery endpoint:</p>
 * <ul>
 *   <li>{@code GET /.well-known/agent-card.json} — agent card discovery</li>
 * </ul>
 *
 * <p>Unlike {@code AgentArtsRuntimeApp}, which owns the invocation semantics,
 * this runtime only exposes the discovery endpoint. The agent card content is
 * supplied by the SDK consumer through {@link #setAgentCardHandler(Supplier)}
 * or {@link #setAgentCardHandler(Function)} — analogous to
 * {@code AgentArtsRuntimeApp.setPingHandler(...)}.</p>
 *
 * <h2>Usage:</h2>
 * <pre>{@code
 * A2aRuntimeApp app = new A2aRuntimeApp();
 *
 * app.setAgentCardHandler(() -> AgentCardBuilder.create()
 *         .name("my-a2a-agent")
 *         .description("Java A2A agent on AgentArts")
 *         .url("http://localhost:9000/")
 *         .version("1.0.0")
 *         .protocolVersion("0.3.0")
 *         .build());
 *
 * app.runUntilShutdown();   // default port 9000
 * }</pre>
 */
public class A2aRuntimeApp {

    private static final Logger LOG = LoggerFactory.getLogger(A2aRuntimeApp.class);
    private static final ObjectMapper OBJECT_MAPPER = JsonUtils.MAPPER;

    /** Default A2A protocol port. */
    public static final int DEFAULT_A2A_PORT = 9000;

    /** A2A agent card discovery endpoint path. */
    public static final String AGENT_CARD_PATH = "/.well-known/agent-card.json";

    private final Vertx vertx;
    private final boolean ownVertx;

    // Handler registration (volatile: set on user thread, read on Vert.x event-loop thread)
    private volatile Supplier<Object> agentCardHandler;
    private volatile Function<RequestContext, Object> agentCardHandlerWithCtx;

    // Lifecycle state
    private final Object lifecycleLock = new Object();
    private final List<AutoCloseable> managedResources = new ArrayList<>();
    private volatile HttpServer httpServer;
    private volatile boolean closed;

    /**
     * Create an A2aRuntimeApp with the given Vert.x instance.
     *
     * @param vertx shared Vert.x instance (nullable — creates own if null)
     */
    public A2aRuntimeApp(Vertx vertx) {
        if (vertx != null) {
            this.vertx = vertx;
            this.ownVertx = false;
        } else {
            this.vertx = Vertx.vertx();
            this.ownVertx = true;
        }
    }

    public A2aRuntimeApp() {
        this(null);
    }

    /**
     * Register an application resource that is closed exactly once when this runtime stops.
     * Resources are closed in reverse registration order after the HTTP listener has stopped.
     *
     * @param resource resource owned by this application
     * @param <T>      resource type
     * @return the same resource for fluent construction
     */
    public <T extends AutoCloseable> T registerManagedResource(T resource) {
        Objects.requireNonNull(resource, "resource");
        synchronized (lifecycleLock) {
            if (closed) {
                throw new IllegalStateException("A2A Runtime is closed");
            }
            managedResources.add(resource);
        }
        return resource;
    }

    // ========================
    // Handler registration
    // ========================

    /**
     * Register the agent card handler.
     *
     * <p>The returned object is serialized to JSON via Jackson. It may be an
     * {@link AgentCard}, a {@link Map}, or any object whose JSON form matches
     * the A2A agent card schema. The handler is the SDK consumer's responsibility
     * — the runtime does not prescribe any content.</p>
     *
     * @param handler supplies the agent card (must not be null)
     */
    public void setAgentCardHandler(Supplier<Object> handler) {
        this.agentCardHandler = handler;
    }

    /**
     * Register the agent card handler with access to the request context.
     *
     * <p>Useful when the agent card depends on request-scoped information
     * (for example, resolving the card's {@code url} from the incoming Host header).</p>
     *
     * @param handler receives {@link RequestContext}, returns the agent card
     */
    public void setAgentCardHandler(Function<RequestContext, Object> handler) {
        this.agentCardHandlerWithCtx = handler;
    }

    // ========================
    // Server lifecycle
    // ========================

    /**
     * Start the HTTP server and block until it's listening.
     *
     * @param port the port to listen on (default 9000)
     */
    public void run(int port) {
        run(port, "0.0.0.0");
    }

    /**
     * Start the HTTP server on a specific interface and block until it is listening.
     *
     * @param port the port to listen on; {@code 0} selects an ephemeral port
     * @param host bind address or host name
     */
    public void run(int port, String host) {
        if (port < 0 || port > 65_535) {
            throw new IllegalArgumentException("port must be between 0 and 65535");
        }
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("host must not be blank");
        }

        synchronized (lifecycleLock) {
            if (closed) {
                throw new IllegalStateException("A2A Runtime is closed");
            }
            if (httpServer != null) {
                throw new IllegalStateException("A2A Runtime is already started");
            }
        }

        Router router = Router.router(vertx);

        // A2A agent card discovery endpoint
        router.get(AGENT_CARD_PATH).handler(this::handleAgentCard);

        HttpServer server = vertx.createHttpServer(new HttpServerOptions());
        server.requestHandler(router);

        synchronized (lifecycleLock) {
            httpServer = server;
        }
        try {
            server.listen(port, host).onSuccess(listening ->
                            LOG.info("A2A Runtime started on {}:{}", host, listening.actualPort()))
                    .toCompletionStage().toCompletableFuture().join();
        } catch (RuntimeException e) {
            synchronized (lifecycleLock) {
                if (httpServer == server) {
                    httpServer = null;
                }
            }
            try {
                server.close().toCompletionStage().toCompletableFuture().join();
            } catch (RuntimeException closeError) {
                e.addSuppressed(closeError);
            }
            throw e;
        }
    }

    public void run() {
        run(DEFAULT_A2A_PORT);
    }

    /**
     * Start the server and keep the calling thread alive until interruption or JVM shutdown.
     * The shutdown path always invokes {@link #stop()}, including managed-resource cleanup.
     */
    public void runUntilShutdown(int port, String host) {
        CountDownLatch stopped = new CountDownLatch(1);
        Thread shutdownHook = new Thread(() -> {
            try {
                stop();
            } finally {
                stopped.countDown();
            }
        }, "agentarts-a2a-shutdown");
        Runtime.getRuntime().addShutdownHook(shutdownHook);
        try {
            run(port, host);
            stopped.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            try {
                Runtime.getRuntime().removeShutdownHook(shutdownHook);
            } catch (IllegalStateException ignored) {
                // JVM shutdown is already in progress.
            }
            stop();
        }
    }

    public void runUntilShutdown(int port) {
        runUntilShutdown(port, "0.0.0.0");
    }

    public void runUntilShutdown() {
        runUntilShutdown(DEFAULT_A2A_PORT);
    }

    /**
     * Stop the HTTP server.
     */
    public void stop() {
        HttpServer server;
        boolean closeVertx;
        List<AutoCloseable> resources;
        synchronized (lifecycleLock) {
            server = httpServer;
            httpServer = null;
            closeVertx = !closed && ownVertx;
            closed = true;
            resources = new ArrayList<>(managedResources);
            managedResources.clear();
        }
        RuntimeException failure = null;
        if (server != null) {
            try {
                server.close().toCompletionStage().toCompletableFuture().join();
            } catch (RuntimeException e) {
                failure = e;
            }
        }
        for (int i = resources.size() - 1; i >= 0; i--) {
            try {
                resources.get(i).close();
            } catch (Exception e) {
                failure = appendFailure(failure,
                        new IllegalStateException("Failed to close a managed runtime resource", e));
            }
        }
        if (closeVertx) {
            try {
                vertx.close().toCompletionStage().toCompletableFuture().join();
            } catch (RuntimeException e) {
                failure = appendFailure(failure, e);
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    private static RuntimeException appendFailure(
            RuntimeException current, RuntimeException additional) {
        if (current == null) {
            return additional;
        }
        current.addSuppressed(additional);
        return current;
    }

    public int getPort() {
        return httpServer != null ? httpServer.actualPort() : 0;
    }

    // ========================
    // GET /.well-known/agent-card.json
    // ========================

    private void handleAgentCard(RoutingContext rc) {
        RequestContext ctx = RequestContext.fromHeaders(name ->
                rc.request().getHeader(name));

        Object card;
        try {
            card = resolveAgentCard(ctx);
        } catch (Exception e) {
            LOG.error("Agent card handler failed: {}", e.getMessage(), e);
            sendJsonError(rc, 500, e.getClass().getSimpleName(), e.getMessage());
            return;
        }

        if (card == null) {
            sendJsonError(rc, 503, "AgentCardUnavailable",
                    "No agent card handler registered");
            return;
        }

        try {
            String json = OBJECT_MAPPER.writeValueAsString(card);
            rc.response()
                    .setStatusCode(200)
                    .putHeader("Content-Type", "application/json");
            String sessionId = ctx.getSessionId();
            rc.response().putHeader(Constants.SESSION_HEADER,
                    sessionId != null ? sessionId : "");
            rc.response().end(json);
        } catch (JsonProcessingException e) {
            LOG.error("Failed to serialize agent card: {}", e.getMessage(), e);
            sendJsonError(rc, 500, "SerializationError", e.getMessage());
        }
    }

    /**
     * Priority: handler with ctx > handler without ctx > null (not configured).
     * Mirrors {@code AgentArtsRuntimeApp.getCurrentPingStatus} priority logic.
     */
    private Object resolveAgentCard(RequestContext ctx) {
        if (agentCardHandlerWithCtx != null) {
            return agentCardHandlerWithCtx.apply(ctx);
        }
        if (agentCardHandler != null) {
            return agentCardHandler.get();
        }
        return null;
    }

    private void sendJsonError(RoutingContext rc, int statusCode, String error, String message) {
        try {
            Map<String, String> body = Map.of(
                    "error", error != null ? error : "Unknown",
                    "message", message != null ? message : ""
            );
            String json = OBJECT_MAPPER.writeValueAsString(body);
            rc.response()
                    .setStatusCode(statusCode)
                    .putHeader("Content-Type", "application/json")
                    .end(json);
        } catch (JsonProcessingException e) {
            rc.response()
                    .setStatusCode(500)
                    .putHeader("Content-Type", "application/json")
                    .end("{\"error\":\"InternalError\",\"message\":\"Failed to serialize error\"}");
        }
    }
}