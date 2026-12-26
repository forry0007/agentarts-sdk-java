/*
 * Copyright (c) Huawei Technologio., Ltd. 2025-2025. All rights reserved.
 */

package com.huaweicloud.agentarts.sdk.a2a;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.huaweicloud.agentarts.sdk.a2a.model.*;
import com.huaweicloud.agentarts.sdk.core.util.JsonUtils;
import io.vertx.core.MultiMap;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.RoutingContext;
import io.vertx.ext.web.handler.BodyHandler;
import io.vertx.ext.web.handler.CorsHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.function.Consumer;

/**
 * Vert.x HTTP adapter implementing the A2A 0.3 JSON-RPC protocol.
 *
 * <p>Mount onto a Vert.x {@link Router} via {@link #mount(Router)} to expose an Agent Card
 * discovery endpoint ({@code GET /.well-known/agent-card.json} by default) and a JSON-RPC
 * endpoint ({@code POST /a2a} by default). Supported methods are {@code message/send},
 * {@code message/stream} (SSE), {@code tasks/get}, and {@code tasks/cancel}. Tasks are
 * tracked in an {@link InMemoryTaskStore}, and agent logic is supplied through an
 * {@link ExecuteHandler}. Create instances with {@link #builder()}.</p>
 */
public class A2aAdapter {

    /**
     * Logger for adapter diagnostics.
     */
    private static final Logger LOG = LoggerFactory.getLogger(A2aAdapter.class);
    /**
     * Default JSON-RPC endpoint path.
     */
    private static final String DEFAULT_PATH = "/a2a";
    /**
     * Default Agent Card discovery endpoint path.
     */
    private static final String DEFAULT_CARD_PATH = "/.well-known/agent-card.json";
    /**
     * Agent Card served at the discovery endpoint.
     */
    private final AgentCard agentCard;
    /**
     * JSON-RPC endpoint path.
     */
    private final String path;
    /**
     * Agent Card discovery endpoint path.
     */
    private final String cardPath;
    /**
     * Allowed CORS origins for the JSON-RPC endpoint.
     */
    private final List<String> allowedOrigins;

    /**
     * Optional authentication handler; when null, authentication is skipped.
     */
    private final AuthenticateHandler authenticateHandler;
    /**
     * Handler executing agent logic for incoming messages.
     */
    private final ExecuteHandler executeHandler;
    /**
     * In-memory store holding tasks created by this adapter.
     */
    private final InMemoryTaskStore taskStore;

    /**
     * Construct an adapter from a configured {@link Builder}.
     */
    private A2aAdapter(Builder builder) {
        this.agentCard = builder.agentCard;
        this.path = builder.path;
        this.cardPath = builder.cardPath;
        this.allowedOrigins = builder.allowedOrigins;
        this.authenticateHandler = builder.authenticateHandler;
        this.executeHandler = builder.executeHandler;
        this.taskStore = new InMemoryTaskStore(builder.maxTasks, builder.taskTtlMs);
    }

    /**
     * Mount the Agent Card discovery and JSON-RPC routes onto the given Vert.x router.
     *
     * @param router the router to register handlers on
     */
    public void mount(Router router) {
        // CORS handler
        if (allowedOrigins != null && !allowedOrigins.isEmpty()) {
            CorsHandler corsHandler = CorsHandler.create();
            for (String origin : allowedOrigins) {
                corsHandler.addOrigin(origin);
            }
            router.route(path).handler(corsHandler);
        }
        // Agent Card discovery endpoint
        router.get(cardPath).handler(this::handleAgentCard);
        // JSON-RPC endpoint
        router.post(path).handler(BodyHandler.create());
        router.post(path).handler(this::handleJsonRpc);
        LOG.info("A2A adapter mounted: cardPath={}, path={}", cardPath, path);
    }

    /**
     * Serve the configured Agent Card as JSON with {@code Cache-Control: no-cache}.
     */
    private void handleAgentCard(RoutingContext rc) {
        String json = agentCard.toJson();
        rc.response()
                .putHeader("Content-Type", "application/json")
                .putHeader("Cache-Control", "no-cache")
                .end(json);
        LOG.debug("Served Agent Card to {}", rc.request().remoteAddress());
    }

    /**
     * Parse a JSON-RPC request, run authentication, and dispatch to the requested method.
     *
     * <p>Responds with standard JSON-RPC error codes on parse failure (-32700),
     * authentication failure (-32000), unknown method (-32601), or unexpected errors (-32603).</p>
     */
    @SuppressWarnings("unchecked")
    private void handleJsonRpc(RoutingContext rc) {
        String body = rc.body().asString();
        if (body == null || body.isBlank()) {
            sendJsonRpcError(rc, null, -32700, "Parse error: empty request body");
            return;
        }
        Map<String, Object> request;
        try {
            request = JsonUtils.MAPPER.readValue(body, Map.class);
        } catch (JsonProcessingException e) {
            sendJsonRpcError(rc, null, -32700, "Parse error: " + e.getMessage());
            return;
        }
        String method = (String) request.get("method");
        Object id = request.get("id");
        Map<String, Object> params = (Map<String, Object>) request.get("params");

        LOG.debug("JSON-RPC request: method={}, id={}", method, id);

        // Authentication
        String userId;
        if (authenticateHandler != null) {
            try {
                userId = authenticateHandler.authenticate(rc.request().headers());
            } catch (Exception e) {
                sendJsonRpcError(rc, id, -32000, "Authentication failed: " + e.getMessage());
                return;
            }
            if (userId == null) {
                sendJsonRpcError(rc, id, -32000, "Authentication required");
                return;
            }
        }
        try {
            switch (method != null ? method : "") {
                case "message/send" -> handleTasksSendMessage(rc, id, params, false);
                case "message/stream" -> handleTasksSendMessage(rc, id, params, true);
                case "tasks/get" -> handleTasksGet(rc, id, params);
                case "tasks/cancel" -> handleTasksCancel(rc, id, params);
                default -> sendJsonRpcError(rc, id, -32601, "Method not found: " + method);
            }
        } catch (Exception e) {
            LOG.error("Error processing JSON-RPC method: {}", method, e);
            sendJsonRpcError(rc, id, -32603, "Internal error: " + e.getMessage());
        }
    }

    /**
     * Handle {@code message/send} and {@code message/stream}: validate params, create a
     * task with a generated ID, and delegate to either sync or SSE handling.
     *
     * @param id       the JSON-RPC request ID
     * @param params   the JSON-RPC params containing {@code message} and optional {@code contextId}
     * @param isStream true for SSE streaming, false for a synchronous JSON response
     */
    @SuppressWarnings("unchecked")
    private void handleTasksSendMessage(RoutingContext rc, Object id,
                                        Map<String, Object> params, boolean isStream) {
        if (params == null) {
            sendJsonRpcError(rc, id, -32602, "Invalid params: params is required");
            return;
        }
        Map<String, Object> messageMap = (Map<String, Object>) params.get("message");
        if (messageMap == null) {
            sendJsonRpcError(rc, id, -32602, "Invalid params: message is required");
            return;
        }
        // Parse message
        Message message = parseMessage(messageMap);

        // Generate task and context IDs
        String taskId = UUID.randomUUID().toString().replace("-", "");
        String contextId = (String) params.getOrDefault("contextId",
                UUID.randomUUID().toString().replace("-", ""));

        // Create task
        A2ATask task = new A2ATask(taskId, contextId, new TaskStatus(TaskState.TASK_STATE_SUBMITTED));
        taskStore.save(task);

        if (isStream) {
            handleSseResponse(rc, id, task, message);
        } else {
            handleSyncResponse(rc, id, task, message);
        }
    }

    /**
     * Execute the agent synchronously and return a single JSON-RPC response containing
     * the final task status and any collected artifacts.
     */
    private void handleSyncResponse(RoutingContext rc, Object id, A2ATask task, Message message) {
        // Update to working
        task.setStatus(new TaskStatus(TaskState.TASK_STATE_WORKING));
        taskStore.save(task);
        // Execute
        List<Artifact> collectedArtifacts = new ArrayList<>();
        Consumer<Artifact> publish = collectedArtifacts::add;

        TaskState finalState;
        try {
            executeHandler.execute(message, new ExecutionContext(task.getId(), task.getContextId()), publish);
            finalState = TaskState.TASK_STATE_COMPLETED;
        } catch (Exception e) {
            LOG.error("Execute handler failed for task {}", task.getId(), e);
            task.setStatus(new TaskStatus(TaskState.TASK_STATE_FAILED, e.getMessage()));
            taskStore.save(task);

            Map<String, Object> response = Map.of(
                    "jsonrpc", "2.0",
                    "id", id != null ? id : "",
                    "result", Map.of(
                            "kind", "task",
                            "id", task.getId(),
                            "contextId", task.getContextId(),
                            "status", Map.of(
                                    "state", TaskState.TASK_STATE_FAILED.getValue()
                            )
                    )
            );
            rc.response()
                    .putHeader("Content-Type", "application/json")
                    .end(JsonUtils.toJson(response));
            return;
        }

        task.setStatus(new TaskStatus(finalState));
        if (!collectedArtifacts.isEmpty()) {
            collectedArtifacts.forEach(A2aAdapter::ensureArtifactId);
            task.setArtifacts(collectedArtifacts);
        }
        taskStore.save(task);

        Map<String, Object> statusMap = new java.util.LinkedHashMap<>();
        statusMap.put("state", finalState.getValue());
        statusMap.put("timestamp", task.getStatus().getTimestamp());

        Map<String, Object> resultMap = new java.util.LinkedHashMap<>();
        resultMap.put("kind", "task");
        resultMap.put("id", task.getId());
        resultMap.put("contextId", task.getContextId());
        resultMap.put("status", statusMap);
        if (!collectedArtifacts.isEmpty()) {
            resultMap.put("artifacts", collectedArtifacts);
        }

        Map<String, Object> response = Map.of(
                "jsonrpc", "2.0",
                "id", id != null ? id : "",
                "result", resultMap
        );

        rc.response()
                .putHeader("Content-Type", "application/json")
                .end(JsonUtils.toJson(response));
        LOG.info("tasks/send_message completed: taskId={}, state={}", taskId(task), finalState.getValue());
    }

    /**
     * Execute the agent on a worker thread and stream SSE events for SUBMITTED, WORKING,
     * each published artifact, and the final COMPLETED or FAILED status.
     */
    private void handleSseResponse(RoutingContext rc, Object id, A2ATask task, Message message) {
        rc.response()
                .putHeader("Content-Type", "text/event-stream")
                .putHeader("Cache-Control", "no-cache")
                .setChunked(true);

        // Send task created event
        sendSseEvent(rc, sseRpcResponse(id, task));

        // Update to working
        task.setStatus(new TaskStatus(TaskState.TASK_STATE_WORKING));
        taskStore.save(task);
        sendSseEvent(rc, sseRpcResponse(id, statusUpdateEvent(task, false)));

        // Execute on worker thread
        rc.vertx().executeBlocking(() -> {
            List<Artifact> collectedArtifacts = new ArrayList<>();
            Consumer<Artifact> publish = artifact -> {
                ensureArtifactId(artifact);
                collectedArtifacts.add(artifact);
                // Send artifact event in real-time
                sendSseEvent(rc, sseRpcResponse(id, artifactUpdateEvent(task, artifact)));
            };

            try {
                executeHandler.execute(message, new ExecutionContext(task.getId(), task.getContextId()), publish);
                task.setStatus(new TaskStatus(TaskState.TASK_STATE_COMPLETED));
                if (!collectedArtifacts.isEmpty()) {
                    task.setArtifacts(collectedArtifacts);
                }
                taskStore.save(task);
                // Send completion event
                sendSseEvent(rc, sseRpcResponse(id, statusUpdateEvent(task, true)));
            } catch (Exception e) {
                task.setStatus(new TaskStatus(TaskState.TASK_STATE_FAILED, e.getMessage()));
                taskStore.save(task);
                sendSseEvent(rc, sseRpcResponse(id, statusUpdateEvent(task, true)));
            }
            return null;
        }, false).onComplete(ar -> {
            try {
                rc.response().end();
            } catch (IllegalStateException ignored) {
                // Response already ended
            }
            LOG.info("tasks/send_message (SSE) completed: taskId={}", task.getId());
        });
    }

    /**
     * Handle {@code tasks/get}: return the stored task for the given {@code taskId}.
     */
    private void handleTasksGet(RoutingContext rc, Object id, Map<String, Object> params) {
        if (params == null) {
            sendJsonRpcError(rc, id, -32602, "Invalid params: params is required");
            return;
        }
        String taskId = (String) params.get("id");
        if (taskId == null || taskId.isBlank()) {
            sendJsonRpcError(rc, id, -32602, "Invalid params: task id is required");
            return;
        }
        A2ATask task = taskStore.get(taskId);
        if (task == null) {
            sendJsonRpcError(rc, id, -32602, "Task not found: " + taskId);
            return;
        }

        Map<String, Object> response = Map.of(
                "jsonrpc", "2.0",
                "id", id != null ? id : "",
                "result", task
        );
        rc.response()
                .putHeader("Content-Type", "application/json")
                .end(JsonUtils.toJson(response));
    }

    /**
     * Handle {@code tasks/cancel}: mark a non-terminal task as CANCELED, or return an
     * error if the task does not exist or is already in a terminal state.
     */
    private void handleTasksCancel(RoutingContext rc, Object id, Map<String, Object> params) {
        if (params == null) {
            sendJsonRpcError(rc, id, -32602, "Invalid params: params is required");
            return;
        }
        String taskId = (String) params.get("id");
        if (taskId == null || taskId.isBlank()) {
            sendJsonRpcError(rc, id, -32602, "Invalid params: task id is required");
            return;
        }
        A2ATask task = taskStore.get(taskId);
        if (task == null) {
            sendJsonRpcError(rc, id, -32602, "Task not found: " + taskId);
            return;
        }
        if (task.getStatus().getState().isTerminal()) {
            sendJsonRpcError(rc, id, -32000, "Task already in terminal state: "
                    + task.getStatus().getState().getValue());
            return;
        }

        task.setStatus(new TaskStatus(TaskState.TASK_STATE_CANCELED, "Canceled by request"));
        taskStore.save(task);

        Map<String, Object> response = Map.of(
                "jsonrpc", "2.0",
                "id", id != null ? id : "",
                "result", task
        );

        rc.response()
                .putHeader("Content-Type", "application/json")
                .end(JsonUtils.toJson(response));
        LOG.info("tasks/cancel completed: taskId={}", taskId);
    }

    /**
     * Parse a JSON message map into a {@link Message} with its list of {@link Part}s.
     */
    @SuppressWarnings("unchecked")
    private static Message parseMessage(Map<String, Object> messageMap) {
        Message message = new Message();
        message.setRole((String) messageMap.get("role"));

        List<Map<String, Object>> partsList = (List<Map<String, Object>>) messageMap.get("parts");
        if (partsList != null) {
            List<Part> parts = new ArrayList<>();
            for (Map<String, Object> partMap : partsList) {
                Part part = new Part();
                part.setKind((String) partMap.get("kind"));
                part.setText((String) partMap.get("text"));
                part.setData(partMap.get("data"));
                parts.add(part);
            }
            message.setParts(parts);
        }
        return message;
    }

    /**
     * Wrap an SSE payload in a JSON-RPC response.
     */
    private static Map<String, Object> sseRpcResponse(Object id, Object result) {
        Map<String, Object> response = new HashMap<>();
        response.put("jsonrpc", "2.0");
        response.put("id", id != null ? id : "");
        response.put("result", result);
        return response;
    }

    /**
     * Build an A2A 0.3.0 {@code TaskStatusUpdateEvent} body
     */
    private static Map<String, Object> statusUpdateEvent(A2ATask task, boolean finalEvent) {
        Map<String, Object> event = new HashMap<>();
        event.put("taskId", task.getId());
        event.put("contextId", task.getContextId());
        event.put("kind", "status-update");
        event.put("status", task.getStatus());
        event.put("final", finalEvent);
        return event;
    }

    /**
     * Build an A2A 0.3.0 {@code TaskArtifactUpdateEvent} body
     */
    private static Map<String, Object> artifactUpdateEvent(A2ATask task, Artifact artifact) {
        Map<String, Object> event = new HashMap<>();
        event.put("taskId", task.getId());
        event.put("contextId", task.getContextId());
        event.put("kind", "artifact-update");
        event.put("artifact", artifact);
        event.put("lastChunk", true);
        return event;
    }

    /**
     * Ensure the artifact carries a non-empty.
     */
    private static void ensureArtifactId(Artifact artifact) {
        if (artifact.getArtifactId() == null || artifact.getArtifactId().isBlank()) {
            artifact.setArtifactId(UUID.randomUUID().toString().replace("-", ""));
        }
    }

    /**
     * Write a single SSE event ({@code data: <json>\n\n}) to the response.
     */
    private static void sendSseEvent(RoutingContext rc, Map<String, Object> data) {
        try {
            String json = JsonUtils.toJson(data);
            rc.response().write("data: " + json + "\n\n");
        } catch (Exception e) {
            LOG.error("Error writing SSE event", e);
        }
    }

    /**
     * Send a JSON-RPC 2.0 error response with the given code and message (HTTP 200).
     */
    private static void sendJsonRpcError(RoutingContext rc, Object id, int code, String message) {
        Map<String, Object> error = Map.of(
                "jsonrpc", "2.0",
                "id", id != null ? id : "",
                "error", Map.of(
                        "code", code,
                        "message", message
                )
        );
        rc.response()
                .setStatusCode(200)
                .putHeader("Content-Type", "application/json")
                .end(JsonUtils.toJson(error));
    }

    /**
     * Return the task ID for logging, or {@code "null"} when the task is null.
     */
    private static String taskId(A2ATask task) {
        return task != null ? task.getId() : "null";
    }

    @FunctionalInterface
    public interface AuthenticateHandler {
        /**
         * Authenticate the request and return a user identifier.
         *
         * @param headers the HTTP request headers
         * @return user identifier, or null to reject
         */
        String authenticate(MultiMap headers);
    }

    @FunctionalInterface
    public interface ExecuteHandler {
        /**
         * Execute the agent logic for the given message.
         *
         * @param message the incoming message
         * @param ctx     execution context with task and context IDs
         * @param publish consumer to publish artifacts during execution
         */
        void execute(Message message, ExecutionContext ctx, Consumer<Artifact> publish);
    }

    public record ExecutionContext(String taskId, String contextId) {
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {

        private AgentCard agentCard;
        private String path = DEFAULT_PATH;
        private String cardPath = DEFAULT_CARD_PATH;
        private int maxTasks = 1000;
        private long taskTtlMs = 24 * 60 * 60 * 1000L;
        private List<String> allowedOrigins = List.of("*");
        private AuthenticateHandler authenticateHandler;
        private ExecuteHandler executeHandler;

        private Builder() {
        }

        /**
         * Set the Agent Card to serve at the discovery endpoint.
         */
        public Builder agentCard(AgentCard agentCard) {
            this.agentCard = agentCard;
            return this;
        }

        /**
         * Set the JSON-RPC endpoint path (default: /a2a).
         */
        public Builder path(String path) {
            this.path = path;
            return this;
        }

        /**
         * Set the Agent Card discovery path (default: /.well-known/agent-card.json).
         */
        public Builder cardPath(String cardPath) {
            this.cardPath = cardPath;
            return this;
        }

        /**
         * Set the maximum number of tasks to store (default: 1000).
         */
        public Builder maxTasks(int maxTasks) {
            this.maxTasks = maxTasks;
            return this;
        }

        /**
         * Set the task TTL in milliseconds (default: 24 hours).
         */
        public Builder taskTtlMs(long taskTtlMs) {
            this.taskTtlMs = taskTtlMs;
            return this;
        }

        /**
         * Set allowed CORS origins (default: *).
         */
        public Builder allowedOrigins(List<String> allowedOrigins) {
            this.allowedOrigins = allowedOrigins;
            return this;
        }

        /**
         * Set the authentication handler.
         *
         * @param handler receives HTTP headers, returns user ID or null to reject
         */
        public Builder authenticate(AuthenticateHandler handler) {
            this.authenticateHandler = handler;
            return this;
        }

        /**
         * Set the execution handler for processing A2A messages.
         *
         * @param handler receives the message, context, and a publish consumer for artifacts
         */
        public Builder execute(ExecuteHandler handler) {
            this.executeHandler = handler;
            return this;
        }

        /**
         * Build the A2A adapter.
         *
         * @return a configured A2aAdapter ready to be mounted
         * @throws IllegalArgumentException if required fields are missing
         */
        public A2aAdapter buildAdapter() {
            if (agentCard == null) {
                throw new IllegalArgumentException("agentCard is required");
            }
            if (executeHandler == null) {
                throw new IllegalArgumentException("execute handler is required");
            }
            return new A2aAdapter(this);
        }
    }
}