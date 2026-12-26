package com.huaweicloud.agentarts.sdk.a2a;

import com.huaweicloud.agentarts.sdk.a2a.model.A2ATask;
import com.huaweicloud.agentarts.sdk.a2a.model.InMemoryTaskStore;
import com.huaweicloud.agentarts.sdk.a2a.model.TaskState;
import com.huaweicloud.agentarts.sdk.a2a.model.TaskStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

/** Unit tests for {@link InMemoryTaskStore}. */
class InMemoryTaskStoreTest {

    private static A2ATask task(String id, String contextId, String timestamp) {
        A2ATask task = new A2ATask(id, contextId, new TaskStatus(TaskState.TASK_STATE_SUBMITTED));
        if (timestamp != null) {
            task.getStatus().setTimestamp(timestamp);
        }
        return task;
    }

    @Test
    @DisplayName("save and get return the stored task including context")
    void saveAndGet() {
        InMemoryTaskStore store = new InMemoryTaskStore();
        A2ATask saved = task("t1", "ctx1", Instant.now().toString());
        store.save(saved);

        A2ATask loaded = store.get("t1");
        assertSame(saved, loaded);
        assertEquals("ctx1", loaded.getContextId());
    }

    @Test
    @DisplayName("get returns null for unknown task")
    void getUnknown() {
        assertNull(new InMemoryTaskStore().get("missing"));
    }

    @Test
    @DisplayName("saving an existing task id overwrites the task")
    void overwriteTask() {
        InMemoryTaskStore store = new InMemoryTaskStore();
        A2ATask first = task("t1", "ctx1", Instant.now().toString());
        A2ATask second = task("t1", "ctx1", Instant.now().toString());
        second.setStatus(new TaskStatus(TaskState.TASK_STATE_COMPLETED));
        store.save(first);
        store.save(second);

        assertEquals(TaskState.TASK_STATE_COMPLETED, store.get("t1").getStatus().getState());
    }

    @Test
    @DisplayName("tasks older than TTL are treated as expired")
    void expiredTask() {
        InMemoryTaskStore store = new InMemoryTaskStore(100, 1000L);
        String old = Instant.now().minusSeconds(60).toString();
        store.save(task("old", "ctx1", old));
        store.save(task("fresh", "ctx2", Instant.now().toString()));

        assertNull(store.get("old"));
        assertNotNull(store.get("fresh"));
        assertNull(store.get("old"));
    }

    @Test
    @DisplayName("expired tasks are evicted on the next save")
    void saveEvictsExpiredTasks() {
        InMemoryTaskStore store = new InMemoryTaskStore(10, 1000L);
        store.save(task("old", "ctx1", Instant.now().minusSeconds(60).toString()));
        store.save(task("new", "ctx2", Instant.now().toString()));
        assertNull(store.get("old"));
        assertNotNull(store.get("new"));
    }

    @Test
    @DisplayName("maxTasks limit triggers eviction of the oldest task")
    void maxTasksEviction() {
        InMemoryTaskStore store = new InMemoryTaskStore(2, 0L);
        String base = "2025-01-01T00:00:0";
        store.save(task("t1", "ctx", base + "0Z"));
        store.save(task("t2", "ctx", base + "1Z"));
        store.save(task("t3", "ctx", base + "2Z"));

        assertNull(store.get("t1"));
        assertNotNull(store.get("t2"));
        assertNotNull(store.get("t3"));
    }

    @Test
    @DisplayName("tasks without timestamp or TTL are not expired")
    void noTimestampOrTtl() {
        InMemoryTaskStore shortTtl = new InMemoryTaskStore(10, 1L);
        shortTtl.save(task("no-ts", "ctx", null));
        assertNotNull(shortTtl.get("no-ts"));

        InMemoryTaskStore noTtl = new InMemoryTaskStore(10, 0L);
        noTtl.save(task("old", "ctx", Instant.now().minusSeconds(3600).toString()));
        assertNotNull(noTtl.get("old"));
    }
}
