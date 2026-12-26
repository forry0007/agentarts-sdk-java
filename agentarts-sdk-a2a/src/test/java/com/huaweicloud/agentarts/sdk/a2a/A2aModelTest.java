package com.huaweicloud.agentarts.sdk.a2a;

import com.huaweicloud.agentarts.sdk.a2a.model.*;
import com.huaweicloud.agentarts.sdk.core.util.JsonUtils;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Unit tests for the A2A model classes and {@link AgentCardBuilder}. */
class A2aModelTest {

    @Test
    @DisplayName("AgentCardBuilder applies defaults and all fluent fields")
    void agentCardBuilderBuildsFullCard() {
        AgentCard card = AgentCardBuilder.create()
                .name("agent")
                .description("desc")
                .url("http://localhost/a2a")
                .version("2.0")
                .protocolVersion("0.3.0")
                .preferredTransport("JSONRPC")
                .capabilities(true, true)
                .defaultInputModes("text", "text/plain")
                .defaultOutputModes("text")
                .addSkill("chat", "Chat", "General conversation")
                .provider("Huawei Cloud", "https://www.huaweicloud.com")
                .securityScheme("bearer", Map.of("type", "http"))
                .securityRequirement("bearer")
                .build();

        assertEquals("agent", card.getName());
        assertEquals("desc", card.getDescription());
        assertEquals("http://localhost/a2a", card.getUrl());
        assertEquals("2.0", card.getVersion());
        assertEquals("0.3.0", card.getProtocolVersion());
        assertEquals("JSONRPC", card.getPreferredTransport());
        assertTrue(card.getCapabilities().isStreaming());
        assertTrue(card.getCapabilities().isPushNotifications());
        assertEquals(List.of("text", "text/plain"), card.getDefaultInputModes());
        assertEquals(List.of("text"), card.getDefaultOutputModes());
        assertEquals(1, card.getSkills().size());
        assertEquals("chat", card.getSkills().get(0).getId());
        assertEquals("Huawei Cloud", card.getProvider().getOrganization());
        assertEquals("https://www.huaweicloud.com", card.getProvider().getUrl());
        assertTrue(card.getSecuritySchemes().containsKey("bearer"));
        assertEquals(1, card.getSecurity().size());
    }

    @Test
    @DisplayName("AgentCardBuilder has A2A 0.3 defaults and produces independent copies")
    void agentCardBuilderDefaultsAndDefensiveCopies() {
        AgentCardBuilder builder = AgentCardBuilder.create()
                .name("a").url("http://localhost/").version("1.0");
        AgentCard first = builder.build();
        assertEquals("0.3.0", first.getProtocolVersion());
        assertEquals("JSONRPC", first.getPreferredTransport());
        assertNotNull(first.getCapabilities());
        assertFalse(first.getCapabilities().isStreaming());

        builder.name("b").defaultInputModes("image");
        assertEquals("a", first.getName());
        assertEquals(List.of(), first.getDefaultInputModes());

        AgentCard.AgentSkill skill = new AgentCard.AgentSkill();
        skill.setId("s1");
        AgentCard second = AgentCardBuilder.create().addSkill(skill).build();
        assertEquals(1, second.getSkills().size());
        assertEquals("s1", second.getSkills().get(0).getId());
        assertTrue(AgentCardBuilder.create().addSkill((AgentCard.AgentSkill) null)
                .build().getSkills().isEmpty());
    }

    @Test
    @DisplayName("AgentCard serializes to JSON omitting null fields")
    void agentCardJsonSerialization() {
        String json = AgentCardBuilder.create()
                .name("demo").url("http://host/").version("1.0").build().toJson();
        assertTrue(json.contains("\"name\":\"demo\""));
        assertTrue(json.contains("\"protocolVersion\":\"0.3.0\""));
        assertTrue(json.contains("\"preferredTransport\":\"JSONRPC\""));
        assertFalse(json.contains("\"description\""));
        assertFalse(json.contains("\"provider\""));
    }

    @Test
    @DisplayName("TaskState parsing supports enum names, numeric codes and values")
    void taskStateParsing() {
        assertEquals(TaskState.TASK_STATE_SUBMITTED, TaskState.fromJson("TASK_STATE_SUBMITTED"));
        assertEquals(TaskState.TASK_STATE_COMPLETED, TaskState.fromJson(4));
        assertEquals(TaskState.TASK_STATE_WORKING, TaskState.fromJson("3"));
        assertEquals(TaskState.TASK_STATE_FAILED, TaskState.fromJson("TASK_STATE_FAILED"));
        assertNull(TaskState.fromJson(null));
        assertNull(TaskState.fromCode(99));
        assertNull(TaskState.fromValue("UNKNOWN"));

        assertEquals("SUBMITTED", TaskState.TASK_STATE_SUBMITTED.getValue());
        assertEquals(1, TaskState.TASK_STATE_SUBMITTED.getNumber());
        assertEquals(TaskState.TASK_STATE_INPUT_REQUIRED, TaskState.fromValue("INPUT-REQUIRED"));
    }

    @Test
    @DisplayName("TaskState terminal states are completed, canceled and failed")
    void taskStateTerminal() {
        assertTrue(TaskState.TASK_STATE_COMPLETED.isTerminal());
        assertTrue(TaskState.TASK_STATE_CANCELED.isTerminal());
        assertTrue(TaskState.TASK_STATE_FAILED.isTerminal());
        assertFalse(TaskState.TASK_STATE_SUBMITTED.isTerminal());
        assertFalse(TaskState.TASK_STATE_WORKING.isTerminal());
        assertFalse(TaskState.TASK_STATE_INPUT_REQUIRED.isTerminal());
    }

    @Test
    @DisplayName("Message factories and JSON serialization")
    void messageFactories() {
        Message user = Message.userText("hello", "world");
        assertEquals("user", user.getRole());
        assertEquals(2, user.getParts().size());
        assertEquals("hello", user.getParts().get(0).getText());
        assertEquals("text", user.getParts().get(0).getType());

        Message agent = Message.agentText("reply");
        assertEquals("agent", agent.getRole());
        assertEquals("reply", agent.getParts().get(0).getText());

        String json = JsonUtils.toJson(user);
        assertTrue(json.contains("\"role\":\"user\""));
        assertTrue(json.contains("\"text\":\"hello\""));
    }

    @Test
    @DisplayName("Part factory methods and getters/setters")
    void partFactories() {
        Part text = Part.text("hello");
        assertEquals("text", text.getType());
        assertEquals("hello", text.getText());
        assertNull(text.getData());

        Part data = Part.data("{\"k\":1}", "application/json");
        assertEquals("data", data.getType());
        assertEquals("{\"k\":1}", data.getData());
        assertEquals("application/json", data.getMimeType());

        Part empty = new Part();
        empty.setType("data");
        empty.setData(null);
        assertEquals("data", empty.getType());
        assertNull(empty.getData());
    }

    @Test
    @DisplayName("Artifact getters/setters and JSON serialization")
    void artifactModel() {
        Artifact artifact = new Artifact();
        artifact.setName("result");
        artifact.setDescription("output");
        artifact.setParts(List.of(Part.text("done")));

        assertEquals("result", artifact.getName());
        assertEquals("output", artifact.getDescription());
        assertEquals(1, artifact.getParts().size());

        String json = JsonUtils.toJson(artifact);
        assertTrue(json.contains("\"name\":\"result\""));
        assertTrue(json.contains("\"text\":\"done\""));
    }

    @Test
    @DisplayName("TaskStatus constructors set ISO-8601 timestamp")
    void taskStatusConstructors() {
        TaskStatus status = new TaskStatus(TaskState.TASK_STATE_WORKING);
        assertEquals(TaskState.TASK_STATE_WORKING, status.getState());
        assertNotNull(status.getTimestamp());
        assertDoesNotThrow(() -> java.time.Instant.parse(status.getTimestamp()));
        assertNull(status.getMessage());

        TaskStatus withMessage = new TaskStatus(TaskState.TASK_STATE_FAILED, "boom");
        assertEquals("boom", withMessage.getMessage());
        assertNotNull(withMessage.getTimestamp());
    }

    @Test
    @DisplayName("A2ATask getters/setters and JSON serialization")
    void a2aTaskModel() {
        A2ATask task = new A2ATask("t1", "ctx1", new TaskStatus(TaskState.TASK_STATE_COMPLETED));
        task.setArtifacts(List.of(new Artifact()));
        task.setHistory(List.of(Map.of("role", "user")));
        task.setMetadata(Map.of("k", "v"));

        String json = JsonUtils.toJson(task);
        assertTrue(json.contains("\"id\":\"t1\""));
        assertTrue(json.contains("\"contextId\":\"ctx1\""));
        assertTrue(json.contains("\"artifacts\""));
        assertTrue(json.contains("\"history\""));
        assertTrue(json.contains("\"metadata\""));

        assertEquals("t1", task.getId());
        assertEquals("ctx1", task.getContextId());
        assertEquals(TaskState.TASK_STATE_COMPLETED, task.getStatus().getState());
    }
}
