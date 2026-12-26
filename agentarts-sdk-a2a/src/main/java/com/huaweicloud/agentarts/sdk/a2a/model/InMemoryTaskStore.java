package com.huaweicloud.agentarts.sdk.a2a.model;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory store for {@link A2ATask} instances used by {@code A2aAdapter}.
 *
 * <p>Tasks are indexed by task ID and optionally by context ID. Capacity is bounded by
 * {@code maxTasks}, and tasks whose status timestamp exceeds {@code taskTtlMs} are
 * considered expired and evicted on access or on the next save. With {@code taskTtlMs <= 0}
 * or a missing/invalid timestamp, a task never expires.</p>
 */
public class InMemoryTaskStore {
    /**
     * Logger for task store diagnostics.
     */
    public static final Logger LOG = LoggerFactory.getLogger(InMemoryTaskStore.class);

    /**
     * Primary task index, keyed by task ID.
     */
    private final Map<String, A2ATask> tasks = new ConcurrentHashMap<>();

    /**
     * Secondary index mapping context ID to the list of task IDs in that context.
     */
    private final Map<String, List<String>> contextIndex = new ConcurrentHashMap<>();

    /**
     * Maximum number of tasks retained before the oldest task is evicted.
     */
    private final int maxTasks;

    /**
     * Task time-to-live in milliseconds; non-positive values disable expiration.
     */
    private final long taskTtlMs;

    /**
     * Create a store with a capacity of 1000 tasks and a 24-hour TTL.
     */
    public InMemoryTaskStore() {
        this(1000, 24 * 60 * 60 * 1000L);
    }

    /**
     * Create a store with explicit capacity and TTL.
     *
     * @param maxTasks  maximum number of tasks retained
     * @param taskTtlMs task time-to-live in milliseconds; non-positive disables expiration
     */
    public InMemoryTaskStore(int maxTasks, long taskTtlMs) {
        this.maxTasks = maxTasks;
        this.taskTtlMs = taskTtlMs;
    }

    /**
     * Store or replace a task, evicting expired tasks first and the oldest task if capacity
     * would be exceeded. Also updates the context index when the task has a context ID.
     *
     * @param task the task to store
     */
    public void save(A2ATask task) {
        evictExpiredTasks();
        if (!tasks.containsKey(task.getId()) && tasks.size() >= maxTasks) {
            evictOldest();
        }
        tasks.put(task.getId(), task);
        if (task.getContextId() != null) {
            contextIndex.compute(task.getContextId(), (k, ids) -> {
                if (ids == null) {
                    ids = new ArrayList<>();
                }
                if (!ids.contains(task.getId())) {
                    ids.add(task.getId());
                }
                return ids;
            });
            LOG.debug("Saved task {}", task.getId());
        }
    }

    /**
     * Retrieve a task by ID, deleting and returning {@code null} if it has expired.
     *
     * @param taskId the task identifier
     * @return the task, or {@code null} if not found or expired
     */
    public A2ATask get(String taskId) {
        A2ATask task = tasks.get(taskId);
        if (task != null && isExpired(task)) {
            delete(taskId);
            return null;
        }
        return task;
    }

    /**
     * Check whether a task's status timestamp is older than the configured TTL.
     */
    private boolean isExpired(A2ATask task) {
        if (taskTtlMs <= 0 || task.getStatus() == null || task.getStatus().getTimestamp() == null) {
            return false;
        }
        try {
            long epochMilli = Instant.parse(task.getStatus().getTimestamp()).toEpochMilli();
            return System.currentTimeMillis() - epochMilli > taskTtlMs;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Evict the task with the earliest status timestamp (empty string sorts first).
     */
    private void evictOldest() {
        tasks.entrySet().stream()
                .min(Comparator.comparing(e -> {
                    String ts = e.getValue().getStatus() != null ? e.getValue().getStatus().getTimestamp() : "";
                    return ts != null ? ts : "";
                })).ifPresent(e -> delete(e.getKey()));
    }

    /**
     * Remove all expired tasks from the store.
     */
    private void evictExpiredTasks() {
        List<String> expiredTaskIds = new ArrayList<>();
        tasks.forEach((taskId, task) -> {
            if (isExpired(task)) {
                expiredTaskIds.add(taskId);
            }
        });
        expiredTaskIds.forEach(this::delete);
    }

    /**
     * Remove a task and its entry from the context index.
     */
    private void delete(String taskId) {
        A2ATask task = tasks.remove(taskId);
        if (task != null && task.getContextId() != null) {
            List<String> strings = contextIndex.get(task.getContextId());
            if (strings != null) {
                strings.remove(taskId);
            }
        }
    }
}
